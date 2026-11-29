package mx.edu.uptex.narcomonitor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import com.google.gson.JsonObject
import kotlinx.coroutines.*
import mx.edu.uptex.narcomonitor.R
import mx.edu.uptex.narcomonitor.data.remote.ApiClient
import mx.edu.uptex.narcomonitor.data.session.SessionManager
import mx.edu.uptex.narcomonitor.viewmodel.NarcoMonitorViewModel
import java.time.*
import java.time.format.DateTimeFormatter

private val alertHead = FontFamily(Font(R.font.narco_montserrat_bold, FontWeight.Bold))
private val alertBody = FontFamily(Font(R.font.narco_inter_regular), Font(R.font.narco_inter_bold, FontWeight.Bold))
private val alertShape = RoundedCornerShape(20.dp)
private val alertZone = ZoneId.of("America/Mexico_City")
private fun JsonObject.field(key: String): String? = get(key)?.takeUnless { it.isJsonNull }?.asString
private fun alertDate(value: String?): LocalDate? = runCatching { Instant.parse(value).atZone(alertZone).toLocalDate() }.getOrNull()
private fun alertTime(value: String?): String = runCatching { Instant.parse(value).atZone(alertZone).format(DateTimeFormatter.ofPattern("dd/MM/yyyy · HH:mm:ss")) }.getOrElse { value ?: "Sin fecha" }

@Composable
internal fun AlertasScreen(vm: NarcoMonitorViewModel, sync: EstadoSync, onBack: () -> Unit, onProfile: () -> Unit, vibradorDisponible: Boolean) {
    val c = MaterialTheme.colorScheme
    val context = LocalContext.current.applicationContext
    val manager = remember(context) { SessionManager(context) }
    val scope = rememberCoroutineScope()
    var remote by remember(vm) { mutableStateOf<List<JsonObject>>(emptyList()) }
    var local by remember(vm) { mutableStateOf<List<JsonObject>>(emptyList()) }
    var localLoaded by remember(vm) { mutableStateOf(false) }
    var localError by remember(vm) { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }
    var offset by remember { mutableStateOf(0) }
    var period by remember { mutableStateOf("Últimos 7 días") }
    var filter by remember { mutableStateOf("Todas") }
    var selected by remember { mutableStateOf<JsonObject?>(null) }
    LaunchedEffect(vm) {
        try {
            vm.historialEventos.collect { events ->
                local = events.filter { it.alarmaActivada }.map { event ->
                    JsonObject().apply {
                        addProperty("id", event.id)
                        addProperty("tipo", "CIERRE_OCULAR_PROLONGADO")
                        addProperty("fecha", Instant.ofEpochMilli(event.fechaHoraInicio).toString())
                    }
                }
                localLoaded = true
            }
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { localError = true }
    }
    val remoteIds = remote.mapNotNull { it.field("id") }.toSet()
    val rows = (remote + local.filter { it.field("id") !in remoteIds })
        .distinctBy { it.field("id") }.sortedByDescending { it.field("fecha")?.let { date -> runCatching { Instant.parse(date) }.getOrNull() } ?: Instant.EPOCH }
    fun load(page: Int = offset, ack: String? = null) {
        if (busy) return
        busy = true; failure = null
        if (ack != null) selected = null
        scope.launch {
            try {
                val session = withContext(Dispatchers.IO) { manager.obtenerSesionGuardada() } ?: error("Sin sesión")
                val token = "Bearer ${session.token}"
                val api = ApiClient.iotApi
                if (ack != null) {
                    check(withContext(Dispatchers.IO) { manager.esTokenActual(session.token) })
                    val result = api.post("api/alertas/$ack/reconocer", token, JsonObject()).getAsJsonObject("alerta")
                    check(withContext(Dispatchers.IO) { manager.esTokenActual(session.token) })
                    remote = remote.filterNot { it.field("id") == ack } + result
                }
                val fetched = mutableListOf<JsonObject>()
                var pos = 0
                while (true) {
                    check(withContext(Dispatchers.IO) { manager.esTokenActual(session.token) })
                    val result = api.get("api/alertas?limite=100&offset=$pos", token)
                    val batch = result.getAsJsonArray("alertas").map { it.asJsonObject }
                    fetched.addAll(batch)
                    if (batch.size < 100) break
                    pos += 100
                    check(pos < 10000) { "Consulta incompleta" }
                }
                check(withContext(Dispatchers.IO) { manager.esTokenActual(session.token) })
                remote = fetched; offset = page; loaded = true
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { failure = "Servidor no confirmado. Se conservan los registros locales y la última consulta." }
            finally { busy = false }
        }
    }
    LaunchedEffect(vm) {
        while (true) { load(); delay(5000) }
    }
    val today = LocalDate.now(alertZone)
    val filtered = rows.filter { r ->
        val date = alertDate(r.field("fecha"))
        val dateOk = when (period) { "Hoy" -> date == today; "Últimos 7 días" -> date != null && !date.isBefore(today.minusDays(6)) && !date.isAfter(today); else -> true }
        dateOk && when (filter) { "Pendientes" -> r.field("fecha_reconocimiento") == null; "Reconocidas" -> r.field("fecha_reconocimiento") != null; else -> true }
    }
    val visible = filtered.drop(offset).take(20)
    LaunchedEffect(period, filter) { offset = 0 }
    val detector = vm.estadoSomnolencia
    val ocular = vm.estadoOcular
    val critical = vm.monitoreando && detector.alertaActiva
    val valid = ocular.medicionValida && ocular.rostroDetectado
    val state = when {
        critical -> "Cierre ocular prolongado"
        !vm.monitoreando -> "Monitoreo detenido"
        vm.tipoCalibracion != null -> "Calibración en curso"
        !valid -> "Sin lectura válida"
        !detector.calibrado -> "Calibración pendiente"
        detector.ojosCerrados -> "Ojos cerrados"
        else -> "Monitoreo activo"
    }
    val tint = if (critical) c.error else if (vm.monitoreando && valid && detector.calibrado && !detector.ojosCerrados && vm.tipoCalibracion == null) c.primary else c.onSurfaceVariant
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
        item { MonitorHeader(onBack, sync, { load(0) }, onProfile, titulo = "Centro de alertas", subtitulo = "Avisos del monitoreo ocular", icono = "bell") }
        item {
            AlertPanel(if (critical) c.errorContainer else c.surfaceVariant) {
                Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        MonitorGlyph("eye", tint, Modifier.size(38.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Estado del detector", fontFamily = alertBody, color = c.onSurfaceVariant)
                            Text(state, fontFamily = alertHead, fontSize = 19.sp, color = tint)
                            Text(if (critical) "ALERTA ACTIVA · %.2f s".format(detector.duracionCierreMs / 1000f) else if (!vm.monitoreando) "Sin análisis ocular activo" else "Estado local del análisis ocular", fontFamily = alertBody, color = tint, fontSize = 12.sp)
                        }
                    }
                    HorizontalDivider(color = tint.copy(alpha = .2f))
                    Text("Eventos del detector: ${detector.eventosRegistrados}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Resumen disponible", fontFamily = alertHead, fontSize = 16.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AlertMetric("Hoy", if (loaded || localLoaded) rows.count { alertDate(it.field("fecha")) == today }.toString() else "—", c.error, Modifier.weight(1f))
                    AlertMetric("Pendientes", if (loaded || localLoaded) rows.count { it.field("fecha_reconocimiento") == null }.toString() else "—", Color(0xFF9A6100).let { if (c.surface.red < .4f) Color(0xFFFFD59A) else it }, Modifier.weight(1f))
                    AlertMetric("Reconocidas", if (loaded || localLoaded) rows.count { it.field("fecha_reconocimiento") != null }.toString() else "—", c.primary, Modifier.weight(1f))
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AlertFilter(period, listOf("Hoy", "Últimos 7 días", "Todo el historial"), { period = it }, Modifier.weight(1f))
                AlertFilter(filter, listOf("Todas", "Pendientes", "Reconocidas"), { filter = it }, Modifier.weight(1f))
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Historial de alertas", fontFamily = alertHead, fontSize = 20.sp)
                    Text("Eventos locales y alertas del servidor", style = MaterialTheme.typography.bodySmall)
                }
                TextButton(onClick = { load(0) }, enabled = !busy) { MonitorGlyph("refresh", c.primary, Modifier.size(18.dp)); Spacer(Modifier.width(5.dp)); Text("Actualizar") }
            }
        }
        if (failure != null || localError) item { Text(if (localError) "No se pudo leer el historial local." else failure.orEmpty(), color = c.onSurfaceVariant, fontSize = 12.sp) }
        if (visible.isEmpty()) item {
            AlertPanel(c.surface) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (busy && !localLoaded && !loaded) CircularProgressIndicator(Modifier.size(28.dp)) else Box(Modifier.size(56.dp).background(c.primaryContainer, RoundedCornerShape(18.dp)), contentAlignment = Alignment.Center) { MonitorGlyph("bell", c.onPrimaryContainer, Modifier.size(30.dp)) }
                    Text(if (busy && !localLoaded && !loaded) "Consultando alertas…" else if (rows.isEmpty()) "Sin alertas disponibles" else "Sin coincidencias con los filtros", fontFamily = alertHead)
                    if (loaded || localLoaded) Text("La ausencia de alertas no garantiza ausencia de riesgo.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        items(visible) { row ->
            val pending = row.field("fecha_reconocimiento") == null
            val accent = if (pending) c.tertiary else c.primary
            Surface(Modifier.fillMaxWidth().clickable { selected = row }, shape = alertShape, color = c.surface, shadowElevation = 2.dp) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(42.dp).background(accent.copy(alpha = .12f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) { Text(if (pending) "!" else "✓", color = accent, fontSize = 24.sp, fontFamily = alertHead) }
                    Column(Modifier.weight(1f)) {
                        Text(if (row.field("tipo") == "CIERRE_OCULAR_PROLONGADO") "Cierre ocular prolongado" else row.field("tipo")?.replace('_', ' ') ?: "Alerta", fontFamily = alertHead)
                        Text(alertTime(row.field("fecha")), style = MaterialTheme.typography.bodySmall)
                        Text(if (row.field("id") !in remoteIds) "Pendiente de sincronizar" else if (pending) "Pendiente" else "Reconocida", color = accent, fontFamily = alertBody, fontSize = 12.sp)
                    }
                    Text("›", fontSize = 24.sp, color = accent)
                }
            }
        }
        if (offset > 0 || filtered.size > offset + 20) item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { offset = (offset - 20).coerceAtLeast(0) }, enabled = !busy && offset > 0) { Text("Anterior") }
                Text("Página ${offset / 20 + 1}", fontSize = 12.sp)
                OutlinedButton(onClick = { offset += 20 }, enabled = filtered.size > offset + 20) { Text("Siguiente") }
            }
        }
        item {
            AlertPanel(c.surface) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Canales de notificación", fontFamily = alertHead, fontSize = 18.sp)
                    Text("Preferencias locales del detector", style = MaterialTheme.typography.bodySmall)
                    AlertSwitch("Sonido", vm.sonidoHabilitado, !vm.monitoreando, vm::establecerSonidoHabilitado)
                    HorizontalDivider()
                    AlertSwitch(if (vibradorDisponible) "Vibración" else "Vibración no disponible", vm.vibracionHabilitada && vibradorDisponible, !vm.monitoreando && vibradorDisponible, vm::establecerVibracionHabilitada)
                    Text(if (vm.monitoreando) "Detén el monitoreo para cambiar estos avisos." else "Desactivar avisos puede impedir que percibas una alerta.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item { Text("Prototipo de apoyo. El resumen incluye los registros disponibles; puede estar incompleto sin conexión. No constituye un diagnóstico médico.", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant) }
    }
    selected?.let { row ->
        AlertDialog(onDismissRequest = { selected = null }, title = { Text("Detalle de alerta", fontFamily = alertHead) }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(row.field("tipo") ?: "Alerta")
                Text("Fecha: ${alertTime(row.field("fecha"))}")
                Text("Reconocimiento: ${row.field("fecha_reconocimiento")?.let(::alertTime) ?: "Pendiente"}")
                if (row.field("id") !in remoteIds) Text("Disponible para reconocer cuando se sincronice el evento.")
                Text("Reconocer el registro no desactiva la alarma ocular.", style = MaterialTheme.typography.bodySmall)
            }
        }, confirmButton = {
            val id = row.field("id")
            if (row.field("fecha_reconocimiento") == null && id != null) Button(onClick = { load(offset, id) }, enabled = !busy && id in remoteIds) { Text("Reconocer") }
            else TextButton(onClick = { selected = null }) { Text("Cerrar") }
        }, dismissButton = { TextButton(onClick = { selected = null }) { Text("Volver") } })
    }
}

@Composable private fun AlertPanel(color: Color, content: @Composable () -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = alertShape, color = color, shadowElevation = 0.dp) { Box(Modifier.padding(16.dp)) { content() } }
}
@Composable private fun AlertMetric(label: String, value: String, accent: Color, modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    Surface(modifier, shape = RoundedCornerShape(16.dp), color = c.surface, shadowElevation = 1.dp) {
        Column(Modifier.background(accent.copy(alpha = .07f)).padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            MonitorGlyph(when(label) { "Hoy" -> "bell"; "Pendientes" -> "clock"; else -> "check" }, accent, Modifier.size(24.dp))
            Text(value, fontFamily = alertHead, fontSize = 25.sp, color = accent)
            Text(label, fontFamily = alertBody, fontSize = 11.sp, color = c.onSurface)
        }
    }
}
@Composable private fun AlertFilter(value: String, options: List<String>, change: (String) -> Unit, modifier: Modifier) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)) { MonitorGlyph(if (options.contains("Hoy")) "calendar" else "filter", MaterialTheme.colorScheme.primary, Modifier.size(18.dp)); Spacer(Modifier.width(5.dp)); Text("$value ▾", fontSize = 12.sp) }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) { options.forEach { option -> DropdownMenuItem(text = { Text(option) }, onClick = { change(option); expanded = false }) } }
    }
}
@Composable private fun AlertSwitch(label: String, checked: Boolean, enabled: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) { MonitorGlyph(if (label == "Sonido") "sound" else "vibrate", MaterialTheme.colorScheme.onPrimaryContainer, Modifier.size(24.dp)) }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) { Text(label, fontFamily = alertHead, fontSize = 14.sp); Text(if (checked) "Activado" else "Desactivado", style = MaterialTheme.typography.bodySmall) }
        Switch(checked = checked, onCheckedChange = change, enabled = enabled, modifier = Modifier.semantics { contentDescription = label })
    }
}
