package mx.edu.uptex.narcomonitor.ui
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.gson.JsonObject
import kotlinx.coroutines.*
import mx.edu.uptex.narcomonitor.data.remote.ApiClient
import mx.edu.uptex.narcomonitor.data.session.SessionManager
import mx.edu.uptex.narcomonitor.ui.theme.LocalThemeSettings

@Composable
internal fun IotPanel(kind: String) {
 val context = LocalContext.current.applicationContext
 val manager = remember(context) { SessionManager(context) }
 val scope = rememberCoroutineScope()
 val (dark, setDark) = LocalThemeSettings.current
 var rows by remember(kind) { mutableStateOf<List<JsonObject>>(emptyList()) }
 var status by remember(kind) { mutableStateOf("Sin consulta") }
 var busy by remember(kind) { mutableStateOf(false) }
 var name by remember { mutableStateOf("") }
 var type by remember { mutableStateOf("") }
 var readings by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
 var selected by remember { mutableStateOf<String?>(null) }
 var offset by remember(kind) { mutableStateOf(0) }
 var remoteTheme by remember { mutableStateOf<String?>(null) }
 fun text(o: JsonObject, k: String): String = o.get(k)?.takeUnless { it.isJsonNull }?.asString ?: "—"
 fun run(action: String = "", id: String = "", page: Int = offset) {
  if (busy) return
  busy = true; status = "Consultando…"
  scope.launch {
   try {
    val session = withContext(Dispatchers.IO) { manager.obtenerSesionGuardada() } ?: error("Sin sesión")
    val token = "Bearer ${session.token}"
    val api = ApiClient.iotApi
    val body = JsonObject()
    if (action == "register") { body.addProperty("nombre", name.trim()); body.addProperty("tipo", type.trim()); api.post("api/dispositivos/vincular",token,body) }
    if (action == "unlink") api.post("api/dispositivos/$id/desvincular",token,body)
    if (action == "ack") api.post("api/alertas/$id/reconocer",token,body)
    if (action == "save") { body.addProperty("tema",if(dark) "OSCURO" else "CLARO"); api.patch("api/preferencias",token,body) }
    val result = api.get(if(kind == "preferencias") "api/preferencias" else "api/$kind?limite=20&offset=$page",token)
    val detail = if(action == "read") api.get("api/dispositivos/$id/lecturas?limite=20",token) else null
    check(withContext(Dispatchers.IO) { manager.esTokenActual(session.token) })
    if(kind == "preferencias") {
     val value = result.getAsJsonObject("preferencias").get("tema").asString
     check(value == "CLARO" || value == "OSCURO")
     remoteTheme = value
     if(action == "apply") setDark(value == "OSCURO")
    } else { rows = result.getAsJsonArray(kind).map { it.asJsonObject }; offset = page }
    if(detail != null) { readings = detail.getAsJsonArray("lecturas").map { it.asJsonObject }; selected = id }
    else { readings = emptyList(); selected = null }
    if(action == "register") { name = ""; type = "" }
    status = "Consulta completada"
   } catch(e: CancellationException) { throw e } catch(e: Exception) {
    rows = emptyList(); readings = emptyList(); selected = null; remoteTheme = null
    status = if(e is retrofit2.HttpException && e.code() == 401) "Sesión no válida. Verifica tu sesión." else "No se pudo confirmar la operación. Actualiza antes de reintentar."
   } finally { busy = false }
  }
 }
 LaunchedEffect(kind) { run() }
 if(kind == "preferencias") {
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
   Box(Modifier.weight(1f)) { ProfileThemeSummary("Este dispositivo",if(dark) "OSCURO" else "CLARO") }
   Box(Modifier.weight(1f)) { ProfileThemeSummary("Tu cuenta",remoteTheme) }
  }
  Button(onClick={run("save")},enabled=!busy,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),shape=androidx.compose.foundation.shape.RoundedCornerShape(14.dp)) { Text("Guardar tema en mi cuenta") }
  OutlinedButton(onClick={run("apply")},enabled=!busy,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),shape=androidx.compose.foundation.shape.RoundedCornerShape(14.dp)) { Text("Aplicar tema de mi cuenta") }
  TextButton(onClick={run()},enabled=!busy,modifier=Modifier.fillMaxWidth()) { Text("Actualizar preferencias") }
  if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
  ProfileNotice(status)
 } else {
  Text(status, style = MaterialTheme.typography.bodySmall)
  Button(onClick = { run() }, enabled = !busy) { Text("Actualizar") }
  if(kind == "dispositivos") {
   Text("Registro lógico; conexión física no verificada.")
   OutlinedTextField(name,{name=it},label={Text("Nombre")},singleLine=true)
   OutlinedTextField(type,{type=it},label={Text("Tipo")},singleLine=true)
   Button(onClick={run("register",page=0)},enabled=!busy && name.isNotBlank() && name.length<=80 && type.isNotBlank() && type.length<=40){Text("Registrar dispositivo")}
  }
  if(rows.isEmpty() && status == "Consulta completada") Text("Sin registros en esta página")
  rows.forEach { row ->
   val id = text(row,"id")
   Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
    Text(if(kind=="dispositivos") text(row,"nombre") else text(row,"tipo"),style=MaterialTheme.typography.titleMedium)
    when(kind) {
     "dispositivos" -> { Text("Tipo: ${text(row,"tipo")}"); Text(if(text(row,"fecha_desvinculacion")=="—") "Registrado · conexión no verificada" else "Desvinculado")
      Button(onClick={run("read",id)},enabled=!busy){Text("Consultar lecturas")}
      if(text(row,"fecha_desvinculacion")=="—") OutlinedButton(onClick={run("unlink",id)},enabled=!busy){Text("Desvincular registro")}
      if(selected==id) { Text("Últimas 20 lecturas almacenadas (no en vivo)"); if(readings.isEmpty()) Text("Sin lecturas"); readings.forEach { l -> Text("${text(l,"magnitud")}: ${text(l,"valor")} ${text(l,"unidad")} · ${text(l,"fecha_medicion")}") } }
     }
     "alertas" -> { Text(text(row,"fecha")); Text(if(text(row,"fecha_reconocimiento")=="—") "Sin reconocer" else "Reconocida"); if(text(row,"fecha_reconocimiento")=="—") Button(onClick={run("ack",id)},enabled=!busy){Text("Reconocer registro")} }
     else -> Text("${text(row,"fecha_inicio")} — ${text(row,"fecha_fin")}")
    }
   } }
  }
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
   OutlinedButton(onClick={run(page=(offset-20).coerceAtLeast(0))},enabled=!busy && offset>0){Text("Anterior")}
   OutlinedButton(onClick={run(page=offset+20)},enabled=!busy && rows.size==20 && offset<1000000){Text("Siguiente")}
  }
 }
}
