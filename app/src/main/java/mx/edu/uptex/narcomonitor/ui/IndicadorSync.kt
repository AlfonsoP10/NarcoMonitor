package mx.edu.uptex.narcomonitor.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import mx.edu.uptex.narcomonitor.R
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.work.WorkInfo
import mx.edu.uptex.narcomonitor.worker.EventoSyncWorker

 data class EstadoSync(val offline: Boolean, val pendientes: Int?, val trabajos: List<WorkInfo>?)

@Composable
internal fun IndicadorSync(estado: EstadoSync) {
    var abierto by remember { mutableStateOf(false) }
    val activos = estado.trabajos.orEmpty().filter { it.state == WorkInfo.State.RUNNING }
    val fallo = estado.trabajos.orEmpty().any { it.state == WorkInfo.State.FAILED }
    val consultando = estado.pendientes == null || estado.trabajos == null
    val titulo = when {
        estado.offline -> "Modo sin conexión"
        activos.isNotEmpty() -> "Sincronizando"
        fallo -> "Fallo de sincronización registrado"
        consultando -> "Consultando sincronización"
        estado.pendientes != 0 -> "Eventos pendientes"
        else -> "Sin eventos pendientes"
    }
    val colores = MaterialTheme.colorScheme
    val tinta = when {
        estado.offline -> colores.onSurfaceVariant
        fallo -> colores.error
        activos.isNotEmpty() || consultando -> colores.tertiary
        estado.pendientes != 0 -> if (colores.surface.luminance() < .5f) Color(0xFFFBBF24) else Color(0xFFB26A00)
        else -> colores.primary
    }
    IconButton(onClick = { abierto = true }, modifier = Modifier.semantics { contentDescription = "Sincronización: $titulo" }) {
        SyncGlifo(estado, activos.isNotEmpty() || consultando, fallo, tinta, 25.dp)
    }
    val visible = remember { MutableTransitionState(false) }
    visible.targetState = abierto
    if (abierto || visible.currentState || !visible.isIdle) {
        Dialog(onDismissRequest = { abierto = false }) {
            AnimatedVisibility(visibleState = visible,
                enter = fadeIn(tween(180)) + scaleIn(tween(180), initialScale = .95f),
                exit = fadeOut(tween(140)) + scaleOut(tween(140), targetScale = .95f)) {
                val oscuro = colores.surface.luminance() < .5f
                val fondo = if (oscuro) Color(0xFF102B39) else Color.White
                val texto = if (oscuro) Color(0xFFF4F8FC) else Color(0xFF102B39)
                val secundario = if (oscuro) Color(0xFFB4C8D7) else Color(0xFF526477)
                val estadoColor = when {
                    estado.offline -> secundario
                    fallo -> if (oscuro) Color(0xFFFCA5A5) else Color(0xFFB91C1C)
                    activos.isNotEmpty() || consultando -> if (oscuro) Color(0xFF7DD3FC) else Color(0xFF0369A1)
                    estado.pendientes != 0 -> if (oscuro) Color(0xFFFBBF24) else Color(0xFF92400E)
                    else -> if (oscuro) Color(0xFF5EEAD4) else Color(0xFF087F78)
                }
                val inter = FontFamily(Font(R.font.narco_inter_regular), Font(R.font.narco_inter_bold, FontWeight.Bold))
                val montserrat = FontFamily(Font(R.font.narco_montserrat_bold, FontWeight.Bold))
                Surface(shape = RoundedCornerShape(28.dp), color = fondo, shadowElevation = 12.dp) {
                    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Box(Modifier.size(72.dp).background(estadoColor.copy(alpha = .12f), CircleShape), contentAlignment = Alignment.Center) {
                            SyncGlifo(estado, activos.isNotEmpty() || consultando, fallo, estadoColor, 40.dp)
                        }
                        Text("Sincronización", fontFamily = montserrat, fontWeight = FontWeight.Bold, fontSize = 23.sp, color = texto, textAlign = TextAlign.Center)
                        Text(titulo, fontFamily = inter, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = estadoColor, textAlign = TextAlign.Center)
                        HorizontalDivider(color = secundario.copy(alpha = .2f))
                        SyncFila("Servidor", if (estado.offline) "Sin conexión" else "Disponible*", false, inter, secundario, texto)
                        SyncFila("Pendientes", estado.pendientes?.toString() ?: "Consultando…", true, inter, secundario, texto)
                        if (activos.isNotEmpty()) Text("Enviados en este intento: ${activos.maxOf { it.progress.getInt(EventoSyncWorker.KEY_SINCRONIZADOS, 0) }}", fontFamily = inter, color = secundario, fontSize = 13.sp)
                        if (fallo) Text("Hay un trabajo de sincronización fallido registrado.", fontFamily = inter, color = estadoColor, fontSize = 13.sp)
                        Box(Modifier.fillMaxWidth().background(secundario.copy(alpha = .09f), RoundedCornerShape(12.dp)).padding(12.dp)) {
                            Text((if (estado.offline) "" else "*Disponibilidad según la última verificación.\n") + "Este estado no indica si el monitoreo ocular está activo.", fontFamily = inter, color = secundario, fontSize = 12.sp, lineHeight = 18.sp)
                        }
                        Box(Modifier.fillMaxWidth().heightIn(min = 50.dp).clip(RoundedCornerShape(16.dp))
                            .background(Brush.horizontalGradient(listOf(Color(0xFF087F78), Color(0xFF005B65))))
                            .clickable(role = Role.Button) { abierto = false }.padding(12.dp), contentAlignment = Alignment.Center) {
                            Text("Entendido", color = Color.White, fontFamily = inter, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncFila(etiqueta: String, valor: String, datos: Boolean, fuente: FontFamily, secundario: Color, texto: Color) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Canvas(Modifier.size(22.dp)) {
            val w = size.width; val h = size.height
            val stroke = Stroke(1.7.dp.toPx(), cap = StrokeCap.Round)
            if (datos) {
                drawOval(secundario, Offset(w*.15f,h*.08f), androidx.compose.ui.geometry.Size(w*.7f,h*.32f), style = stroke)
                drawLine(secundario, Offset(w*.15f,h*.24f), Offset(w*.15f,h*.75f), stroke.width)
                drawLine(secundario, Offset(w*.85f,h*.24f), Offset(w*.85f,h*.75f), stroke.width)
                drawArc(secundario, 0f, 180f, false, Offset(w*.15f,h*.59f), androidx.compose.ui.geometry.Size(w*.7f,h*.32f), style = stroke)
            } else {
                for (y in listOf(.1f,.55f)) {
                    drawRoundRect(secundario, Offset(w*.1f,h*y), androidx.compose.ui.geometry.Size(w*.8f,h*.35f), androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()), style = stroke)
                    drawCircle(secundario, 1.4.dp.toPx(), Offset(w*.25f,h*(y+.175f)))
                }
            }
        }
        Text(etiqueta, Modifier.weight(1f), fontFamily = fuente, color = secundario, fontSize = 14.sp)
        Text(valor, Modifier.weight(1f), fontFamily = fuente, fontWeight = FontWeight.Bold, color = texto, fontSize = 14.sp, textAlign = TextAlign.End)
    }
}

@Composable
private fun SyncGlifo(estado: EstadoSync, consultando: Boolean, fallo: Boolean, tinta: Color, tamano: androidx.compose.ui.unit.Dp) {
        if (!estado.offline && consultando) {
            CircularProgressIndicator(Modifier.size(tamano), color = tinta, strokeWidth = 2.dp)
        } else Canvas(Modifier.size(tamano)) {
            val w = size.width; val h = size.height
            val trazo = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawPath(Path().apply {
                moveTo(w*.24f,h*.76f); cubicTo(-w*.05f,h*.76f,0f,h*.39f,w*.24f,h*.39f)
                cubicTo(w*.28f,h*.04f,w*.76f,h*.04f,w*.78f,h*.39f)
                cubicTo(w*1.04f,h*.39f,w*1.04f,h*.76f,w*.76f,h*.76f)
            }, tinta, style = trazo)
            val marca = Path().apply {
                when {
                    estado.offline -> { moveTo(w*.15f,h*.15f); lineTo(w*.85f,h*.85f) }
                    fallo -> { moveTo(w*.5f,h*.43f); lineTo(w*.5f,h*.67f) }
                    estado.pendientes != 0 -> { moveTo(w*.5f,h*.88f); lineTo(w*.5f,h*.48f); moveTo(w*.34f,h*.64f); lineTo(w*.5f,h*.48f); lineTo(w*.66f,h*.64f) }
                    else -> { moveTo(w*.33f,h*.65f); lineTo(w*.46f,h*.8f); lineTo(w*.69f,h*.49f) }
                }
            }
            drawPath(marca,tinta,style=trazo)
            if (fallo && !estado.offline) drawCircle(tinta,2.dp.toPx(),Offset(w*.5f,h*.83f))
        }
}
