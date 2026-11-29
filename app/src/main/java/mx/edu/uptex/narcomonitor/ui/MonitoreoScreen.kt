package mx.edu.uptex.narcomonitor.ui

import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.*
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import mx.edu.uptex.narcomonitor.R
import mx.edu.uptex.narcomonitor.camera.CameraPreview
import mx.edu.uptex.narcomonitor.detection.EstadoOcular
import mx.edu.uptex.narcomonitor.viewmodel.NarcoMonitorViewModel
import mx.edu.uptex.narcomonitor.ui.components.CalibracionCard
import mx.edu.uptex.narcomonitor.data.local.entity.EventoEntity
import kotlinx.coroutines.CancellationException
import java.util.Locale

private val monitorHead = FontFamily(Font(R.font.narco_montserrat_bold, FontWeight.Bold))
private val monitorBody = FontFamily(Font(R.font.narco_inter_regular), Font(R.font.narco_inter_bold, FontWeight.Bold))
private val navy = Color(0xFF092D43)
private val aqua = Color(0xFF42E5D8)
private val panelShape = RoundedCornerShape(20.dp)

@Composable
internal fun MonitorGlyph(kind: String, tint: Color, modifier: Modifier = Modifier.size(26.dp)) {
    Canvas(modifier) {
        val w=size.width; val h=size.height
        val stroke=Stroke(2.dp.toPx(),cap=StrokeCap.Round,join=StrokeJoin.Round)
        fun line(vararg p: Pair<Float,Float>) { drawPath(Path().apply { moveTo(p[0].first*w,p[0].second*h); p.drop(1).forEach { lineTo(it.first*w,it.second*h) } },tint,style=stroke) }
        when(kind) {
            "check" -> { drawCircle(tint,w*.40f,style=stroke); line(.28f to .5f,.44f to .66f,.73f to .34f) }
            "calendar" -> { line(.12f to .23f,.88f to .23f,.88f to .88f,.12f to .88f,.12f to .23f); line(.12f to .43f,.88f to .43f); line(.32f to .1f,.32f to .3f); line(.68f to .1f,.68f to .3f) }
            "filter" -> line(.1f to .18f,.9f to .18f,.6f to .5f,.6f to .84f,.4f to .72f,.4f to .5f,.1f to .18f)
            "sound" -> { line(.12f to .37f,.32f to .37f,.56f to .15f,.56f to .85f,.32f to .63f,.12f to .63f,.12f to .37f); line(.72f to .32f,.82f to .5f,.72f to .68f); line(.85f to .18f,.96f to .5f,.85f to .82f) }
            "vibrate" -> { line(.3f to .12f,.7f to .12f,.7f to .88f,.3f to .88f,.3f to .12f); line(.45f to .75f,.55f to .75f); line(.12f to .28f,.06f to .5f,.12f to .72f); line(.88f to .28f,.94f to .5f,.88f to .72f) }
            "refresh" -> { drawArc(tint,40f,290f,false,topLeft=Offset(w*.15f,h*.15f),size=androidx.compose.ui.geometry.Size(w*.7f,h*.7f),style=stroke); line(.85f to .1f,.85f to .4f,.55f to .4f) }
            "back" -> { line(.65f to .18f,.25f to .5f,.65f to .82f); line(.25f to .5f,.9f to .5f) }
            "bell" -> { drawPath(Path().apply { moveTo(.15f*w,.75f*h); quadraticBezierTo(.28f*w,.62f*h,.28f*w,.35f*h); quadraticBezierTo(.5f*w,-.05f*h,.72f*w,.35f*h); quadraticBezierTo(.72f*w,.62f*h,.85f*w,.75f*h); close() },tint,style=stroke); line(.42f to .9f,.58f to .9f) }
            "user" -> { drawCircle(tint,w*.18f,Offset(w*.5f,h*.27f),style=stroke); drawPath(Path().apply { moveTo(.15f*w,.9f*h); quadraticBezierTo(.15f*w,.5f*h,.5f*w,.55f*h); quadraticBezierTo(.85f*w,.5f*h,.85f*w,.9f*h); close() },tint,style=stroke) }
            "clock" -> { drawCircle(tint,w*.39f,style=stroke); line(.5f to .24f,.5f to .5f,.7f to .6f) }
            "chart" -> { line(.2f to .9f,.2f to .6f); line(.5f to .9f,.5f to .4f); line(.8f to .9f,.8f to .15f) }
            "clipboard" -> { line(.25f to .2f,.15f to .2f,.15f to .9f,.85f to .9f,.85f to .2f,.75f to .2f); line(.32f to .1f,.68f to .1f,.68f to .28f,.32f to .28f,.32f to .1f); line(.32f to .48f,.68f to .48f); line(.32f to .65f,.68f to .65f) }
            "trend" -> line(.12f to .8f,.38f to .45f,.58f to .6f,.88f to .15f)
            "target" -> { drawCircle(tint,w*.31f,style=stroke); drawCircle(tint,w*.09f); line(.5f to .05f,.5f to .2f); line(.5f to .8f,.5f to .95f); line(.05f to .5f,.2f to .5f); line(.8f to .5f,.95f to .5f) }
            "stop" -> drawRoundRect(tint, topLeft=Offset(w*.22f,h*.22f), size=androidx.compose.ui.geometry.Size(w*.56f,h*.56f), cornerRadius=androidx.compose.ui.geometry.CornerRadius(w*.06f))
            "play" -> drawPath(Path().apply { moveTo(w*.25f,h*.15f); lineTo(w*.85f,h*.5f); lineTo(w*.25f,h*.85f); close() },tint)
            else -> { drawPath(Path().apply { moveTo(w*.08f,h*.5f); quadraticBezierTo(w*.5f,h*.02f,w*.92f,h*.5f); quadraticBezierTo(w*.5f,h*.98f,w*.08f,h*.5f) },tint,style=stroke); drawCircle(tint,w*.13f,style=stroke) }
        }
    }
}

@Composable
internal fun MonitorHeader(onBack: ()->Unit, sync: EstadoSync, onAlerts: ()->Unit, onProfile: ()->Unit, titulo: String = "Monitoreo ocular", subtitulo: String = "Análisis del cierre ocular en tiempo real", icono: String = "eye", regreso: String = "Volver a Inicio") {
    val c=MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=8.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            IconButton(onClick=onBack,modifier=Modifier.semantics { contentDescription=regreso }) { MonitorGlyph("back",c.onBackground) }
            Column(Modifier.weight(1f)) {
                Text("NarcoAlert",fontFamily=monitorHead,fontSize=20.sp,color=c.onBackground,fontWeight=FontWeight.Bold)
                Text("MONITOREO INTELIGENTE",fontFamily=monitorBody,fontSize=8.sp,letterSpacing=.6.sp,color=c.onSurfaceVariant)
            }
            IndicadorSync(sync)
            IconButton(onClick=onAlerts,modifier=Modifier.semantics { contentDescription="Alertas" }) { MonitorGlyph("bell",c.onBackground) }
            IconButton(onClick=onProfile,modifier=Modifier.semantics { contentDescription="Perfil" }) { Box(Modifier.size(36.dp).background(c.onSurfaceVariant.copy(alpha=.12f),CircleShape),contentAlignment=Alignment.Center) { MonitorGlyph("user",c.onBackground) } }
        }
        Box(Modifier.fillMaxWidth().padding(top=10.dp)) {
            Canvas(Modifier.matchParentSize()) { val w=size.width; val h=size.height; repeat(2) { i -> drawPath(Path().apply { moveTo(w*.32f,h); cubicTo(w*.65f,h,w*.66f,h*.15f+i*h*.2f,w,h*.03f+i*h*.2f); lineTo(w,h); close() },Color(0xFF28B9BC).copy(alpha=if(i==0) .07f else .12f)) } }
            Row(Modifier.padding(vertical=8.dp),verticalAlignment=Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).background(navy,RoundedCornerShape(14.dp)),contentAlignment=Alignment.Center) { MonitorGlyph(icono,aqua,Modifier.size(32.dp)) }
                Column(Modifier.weight(1f).padding(start=10.dp)) { Text(titulo,fontFamily=monitorHead,fontSize=23.sp,fontWeight=FontWeight.Bold,color=c.onBackground); Text(subtitulo,fontFamily=monitorBody,fontSize=12.sp,color=c.onSurfaceVariant) }
            }
        }
    }
}

// This call remains in the same composition slot across tabs. Only its dimensions change.
@Composable
internal fun MonitorCapture(vm: NarcoMonitorViewModel, permiso: Boolean, recibido: Boolean, completo: Boolean, muestras: List<MuestraEAR>, onEstado: (EstadoOcular)->Unit, onError: ()->Unit, onOpen: ()->Unit = {}) {
    val activo=vm.monitoreando && permiso
    val ocular=vm.estadoOcular; val detector=vm.estadoSomnolencia
    val valido=activo && recibido && ocular.medicionValida && ocular.rostroDetectado && ocular.earPromedio.isFinite()
    val estado=when { detector.alertaActiva && activo -> "Cierre prolongado"; !activo -> "Inactivo"; !recibido -> "Iniciando cámara"; vm.tipoCalibracion!=null -> "Calibrando"; !valido -> "Sin lectura válida"; !detector.calibrado -> "Calibración pendiente"; detector.ojosCerrados -> "Ojos cerrados"; else -> "Sin cierre prolongado" }
    val tinta=when { detector.alertaActiva && activo -> Color(0xFFFFB4B4); !valido || !detector.calibrado || detector.ojosCerrados || vm.tipoCalibracion!=null -> Color(0xFFFFD59A); else -> aqua }
    Column(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=4.dp)) {
        if (completo && detector.alertaActiva && activo) Surface(color=Color(0xFF9F1828),shape=RoundedCornerShape(12.dp),modifier=Modifier.fillMaxWidth().padding(bottom=6.dp).semantics { liveRegion=LiveRegionMode.Assertive }) { Text("ALERTA: CIERRE OCULAR PROLONGADO",Modifier.padding(10.dp),fontFamily=monitorBody,fontWeight=FontWeight.Bold,color=Color.White) }
        Row(Modifier.fillMaxWidth().heightIn(min=if(completo) 244.dp else 72.dp).height(if(completo) 244.dp else 80.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            Box((if(completo) Modifier.weight(1.55f) else Modifier.width(76.dp)).fillMaxHeight().clip(panelShape).background(navy),contentAlignment=Alignment.Center) {
                if(activo) {
                    CameraPreview(onEstadoOcular=onEstado,onError=onError)
                    if(completo) Canvas(Modifier.fillMaxSize()) { val w=size.width; val h=size.height; val l=w*.19f; val r=w*.81f; val t=h*.24f; val b=h*.84f; val d=minOf(w,h)*.12f; val path=Path().apply { moveTo(l,t+d); lineTo(l,t); lineTo(l+d,t); moveTo(r-d,t); lineTo(r,t); lineTo(r,t+d); moveTo(l,b-d); lineTo(l,b); lineTo(l+d,b); moveTo(r-d,b); lineTo(r,b); lineTo(r,b-d) }; drawPath(path,aqua,style=Stroke(3.dp.toPx(),cap=StrokeCap.Round,join=StrokeJoin.Round)) }
                    if(completo) Row(Modifier.align(Alignment.TopStart).padding(8.dp).background(Color.Black.copy(alpha=.78f),RoundedCornerShape(12.dp)).padding(6.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                        if(recibido) { val pulso=rememberInfiniteTransition(); val alpha by pulso.animateFloat(.55f,1f,infiniteRepeatable(tween(850),RepeatMode.Reverse)); Box(Modifier.size(7.dp).background(aqua.copy(alpha=alpha),CircleShape)) }
                        Text(if(recibido) "Captura en curso" else "Iniciando…",fontFamily=monitorBody,fontSize=10.sp,color=Color.White)
                    }
                    if(completo) Text("Guía de posición",Modifier.align(Alignment.BottomCenter).padding(6.dp).background(Color.Black.copy(alpha=.7f),RoundedCornerShape(8.dp)).padding(4.dp),fontSize=10.sp,color=Color.White)
                } else Column(horizontalAlignment=Alignment.CenterHorizontally,modifier=Modifier.padding(12.dp)) { MonitorGlyph("eye",aqua,Modifier.size(52.dp)); Spacer(Modifier.height(10.dp)); Text(if(permiso) "Cámara detenida" else "Permiso de cámara pendiente",fontFamily=monitorBody,color=Color.White,textAlign=TextAlign.Center,fontSize=13.sp) }
            }
            if (!completo) {
                val critico = detector.alertaActiva && activo
                val c = MaterialTheme.colorScheme
                Surface(onClick=onOpen, modifier=Modifier.weight(1f).fillMaxHeight(), shape=RoundedCornerShape(16.dp), color=if(critico) Color(0xFF9F1828) else c.primaryContainer, contentColor=if(critico) Color.White else c.onPrimaryContainer) {
                    Row(Modifier.padding(10.dp).semantics { liveRegion=if(critico) LiveRegionMode.Assertive else LiveRegionMode.Polite }, verticalAlignment=Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if(critico) "Cierre ocular prolongado" else estado, fontFamily=monitorBody, fontWeight=FontWeight.Bold, fontSize=13.sp)
                            Text("Ver monitoreo ›", fontFamily=monitorBody, fontSize=11.sp)
                        }
                    }
                }
            } else Column(Modifier.weight(1f).fillMaxHeight().clip(panelShape).background(Brush.verticalGradient(listOf(Color(0xFF10566A),navy))).padding(10.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.SpaceEvenly) {
                if(completo) MonitorGlyph("eye",Color.White,Modifier.size(20.dp))
                Text("EAR actual",fontFamily=monitorBody,color=Color(0xFFC6DBE7),fontSize=12.sp)
                Text(if(valido) String.format(Locale.getDefault(),"%.3f",ocular.earPromedio) else "—",fontFamily=monitorHead,fontWeight=FontWeight.Bold,fontSize=if(completo) 30.sp else 23.sp,color=aqua)
                if(completo) GraficaEAR(muestras, if(detector.calibrado) detector.umbralEAR else null)
                Surface(color=if(detector.alertaActiva && activo) Color(0xFF9F1828) else Color.White.copy(alpha=.09f),shape=RoundedCornerShape(12.dp)) { Text(estado,Modifier.fillMaxWidth().padding(7.dp),fontFamily=monitorBody,fontWeight=FontWeight.Bold,color=tinta,fontSize=12.sp,textAlign=TextAlign.Center) }
            }
        }
    }
}

@Composable
internal fun MonitoreoScreen(viewModel: NarcoMonitorViewModel, permisoConcedido: Boolean, segundos: Long, solicitarPermiso: ()->Unit, onHistorial: ()->Unit, abrirCalibracion: Boolean = false, onCalibracionAbierta: ()->Unit = {}) {
    val c=MaterialTheme.colorScheme; val activo=viewModel.monitoreando; val ocular=viewModel.estadoOcular; val detector=viewModel.estadoSomnolencia
    var calibrar by remember { mutableStateOf(abrirCalibracion) }
    LaunchedEffect(abrirCalibracion) { if (abrirCalibracion) { calibrar = true; onCalibracionAbierta() } }
    var eventos by remember(viewModel) { mutableStateOf<List<EventoEntity>?>(null) }
    var error by remember(viewModel) { mutableStateOf(false) }
    LaunchedEffect(viewModel) { try { viewModel.historialEventos.collect { eventos=it; error=false } } catch(e:CancellationException) { throw e } catch(e:Exception) { error=true; eventos=null } }
    Column(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=6.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth().shadow(3.dp,panelShape).background(c.surface,panelShape).padding(10.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            val vals=listOf(if(activo && ocular.medicionValida && ocular.rostroDetectado) String.format(Locale.getDefault(),"%.2f s",detector.duracionCierreMs/1000f) else "—",if(activo) String.format(Locale.ROOT,"%02d:%02d:%02d",segundos/3600,segundos/60%60,segundos%60) else "—",detector.eventosRegistrados.toString())
            listOf("Cierre actual","Tiempo activo","Contador detector").forEachIndexed { i,label ->
                Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(4.dp)) { MonitorGlyph(listOf("eye","clock","chart")[i],c.primary,Modifier.size(22.dp)); Text(vals[i],fontFamily=monitorHead,fontWeight=FontWeight.Bold,fontSize=16.sp,color=c.onSurface); Text(label,fontFamily=monitorBody,fontSize=10.sp,color=c.onSurfaceVariant,textAlign=TextAlign.Center) }
                if(i<2) Box(Modifier.width(1.dp).height(56.dp).background(c.outlineVariant))
            }
        }
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
            Button(onClick={ if(activo) viewModel.detenerMonitoreo() else if(permisoConcedido) viewModel.iniciarMonitoreo() else solicitarPermiso() },modifier=Modifier.weight(1.6f).heightIn(min=54.dp).shadow(3.dp,RoundedCornerShape(16.dp)).background(Brush.horizontalGradient(listOf(Color(0xFF008B87),Color(0xFF005C65))),RoundedCornerShape(16.dp)),shape=RoundedCornerShape(16.dp),colors=ButtonDefaults.buttonColors(containerColor=Color.Transparent,contentColor=Color.White),contentPadding=PaddingValues(8.dp)) { MonitorGlyph(if(activo) "stop" else "play",Color.White,Modifier.size(20.dp)); Spacer(Modifier.width(6.dp)); Text(if(activo) "Detener monitoreo" else if(permisoConcedido) "Iniciar monitoreo" else "Permitir cámara",fontFamily=monitorBody,fontWeight=FontWeight.Bold,fontSize=13.sp) }
            OutlinedButton(onClick={calibrar=!calibrar},modifier=Modifier.weight(1f).heightIn(min=54.dp),shape=RoundedCornerShape(16.dp),contentPadding=PaddingValues(6.dp)) { MonitorGlyph("target",c.primary,Modifier.size(20.dp)); Spacer(Modifier.width(4.dp)); Text("Calibrar",fontFamily=monitorBody,fontWeight=FontWeight.Bold,fontSize=13.sp) }
        }
        if(calibrar || viewModel.tipoCalibracion!=null) CalibracionPremium(viewModel, permisoConcedido)
        viewModel.errorAlmacenamiento?.let { Text("Error de almacenamiento: $it",color=c.error,fontFamily=monitorBody) }
        Surface(color=c.primary.copy(alpha=.08f),shape=RoundedCornerShape(16.dp)) { Column(Modifier.fillMaxWidth().padding(12.dp)) { Text("Mantén la mirada al frente y una iluminación adecuada.",fontFamily=monitorBody,fontSize=13.sp,color=c.onSurface); Text("Calibra únicamente en reposo. No garantiza la detección de somnolencia.",fontFamily=monitorBody,fontSize=11.sp,color=c.onSurfaceVariant) } }

        Row(verticalAlignment=Alignment.CenterVertically) { Text("Últimos eventos",Modifier.weight(1f),fontFamily=monitorHead,fontWeight=FontWeight.Bold,fontSize=19.sp,color=c.onBackground); TextButton(onClick=onHistorial) { Text("Ver historial ›",fontFamily=monitorBody) } }
        Surface(shape=panelShape,color=c.surface,shadowElevation=2.dp) { Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            val recientes=eventos?.sortedByDescending { it.fechaHoraInicio }?.take(3).orEmpty()
            if(recientes.isEmpty()) {
                Text(when { error -> "No se pudo consultar el historial"; eventos==null -> "Consultando historial…"; else -> "Sin eventos registrados" },fontFamily=monitorBody,fontWeight=FontWeight.Bold,color=c.onSurface)
                Text("El historial no garantiza ausencia de riesgo.",fontFamily=monitorBody,fontSize=12.sp,color=c.onSurfaceVariant)
            }
            recientes.forEachIndexed { i, evento ->
                if(i>0) HorizontalDivider(color=c.outlineVariant)
                Row(Modifier.fillMaxWidth().padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(44.dp).background(c.primary.copy(alpha=.10f),RoundedCornerShape(12.dp)),contentAlignment=Alignment.Center) { MonitorGlyph("eye",c.primary) }
                    Column(Modifier.weight(1f)) {
                        Text("Cierre ocular",fontFamily=monitorBody,fontWeight=FontWeight.Bold,color=c.onSurface)
                        Text(java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT,java.text.DateFormat.SHORT).format(java.util.Date(evento.fechaHoraInicio)),fontFamily=monitorBody,fontSize=11.sp,color=c.onSurfaceVariant)
                        Text(evento.estado.toString(),fontFamily=monitorBody,fontSize=11.sp,color=c.onSurfaceVariant)
                    }
                    Text("%.2f s".format(evento.duracionMs/1000f),fontFamily=monitorHead,fontSize=17.sp,color=c.onSurface)
                }
            }
        } }
    }
}


internal data class MuestraEAR(val tiempo: Long, val valor: Float?)

@Composable
private fun GraficaEAR(muestras: List<MuestraEAR>, umbral: Float?) {
    val validas=muestras.mapNotNull { it.valor }
    val limite=umbral?.takeIf { it.isFinite() && it>=0f }
    val maximo=maxOf(.5f, validas.maxOrNull() ?: 0f, limite ?: 0f)
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(2.dp)) {
        Canvas(Modifier.fillMaxWidth().height(48.dp).semantics { contentDescription="Gráfica EAR de mediciones recientes" }) {
            val w=size.width; val h=size.height
            for(i in 1..3) drawLine(Color.White.copy(alpha=.12f),Offset(0f,h*i/4),Offset(w,h*i/4))
            val fin=muestras.lastOrNull()?.tiempo ?: 0L
            fun punto(m:MuestraEAR): Offset = Offset(w*(1f-(fin-m.tiempo)/12000f),h*(1f-(m.valor ?: 0f)/maximo))
            limite?.let { val y=h*(1f-it/maximo); drawLine(Color(0xFFFFD59A),Offset(0f,y),Offset(w,y),strokeWidth=1.dp.toPx(),pathEffect=PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(),4.dp.toPx()))) }
            muestras.zipWithNext().forEach { (a,b) -> if(a.valor!=null && b.valor!=null && b.tiempo-a.tiempo<=500L) drawLine(aqua,punto(a),punto(b),strokeWidth=2.dp.toPx(),cap=StrokeCap.Round) }
            muestras.lastOrNull()?.takeIf { it.valor!=null }?.let { drawCircle(aqua,2.dp.toPx(),punto(it)) }
        }
        Text(if(validas.isEmpty()) "Sin muestras válidas" else "Últimos 12 s",fontFamily=monitorBody,fontSize=9.sp,color=Color(0xFFC6DBE7))
        if(limite!=null) Text("Umbral %.3f".format(limite),fontFamily=monitorBody,fontSize=9.sp,color=Color(0xFFFFD59A))
    }
}

@Composable
private fun CalibracionPremium(vm: NarcoMonitorViewModel, permiso: Boolean) {
    val c=MaterialTheme.colorScheme; val estado=vm.estadoSomnolencia; val tipo=vm.tipoCalibracion
    val habilitado=vm.monitoreando && permiso && tipo==null
    var confirmar by remember { mutableStateOf(false) }
    Surface(shape=panelShape,color=c.surface,shadowElevation=2.dp) {
        Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) { MonitorGlyph("target",c.primary); Text("Calibración personalizada",fontFamily=monitorHead,fontSize=18.sp,color=c.onSurface) }
            Text(if(estado.calibrado) "Calibración completada" else "Calibración pendiente",fontFamily=monitorBody,fontWeight=FontWeight.Bold,color=if(estado.calibrado) c.primary else c.onSurfaceVariant)
            Surface(color=c.primary.copy(alpha=.08f),shape=RoundedCornerShape(12.dp)) {
                Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                    Text("Cómo calibrar",style=MaterialTheme.typography.titleMedium,color=c.onSurface)
                    Text("1. En reposo, coloca el rostro frente a la cámara con buena iluminación.",style=MaterialTheme.typography.bodyMedium)
                    Text("2. Inicia la captura y pulsa Medir en Ojos abiertos. Mantén la mirada al frente hasta completar las muestras.",style=MaterialTheme.typography.bodyMedium)
                    Text("3. Pulsa Medir en Ojos cerrados y completa la referencia. Después abre los ojos y revisa el umbral EAR.",style=MaterialTheme.typography.bodyMedium)
                    Text("No conduzcas durante la calibración: la detección de cierres se interrumpe.",style=MaterialTheme.typography.bodyMedium,color=c.error)
                }
            }
            if(!vm.monitoreando) Text("Inicia el monitoreo para tomar las referencias.",fontFamily=monitorBody,fontSize=12.sp,color=c.onSurfaceVariant)
            listOf("abiertos","cerrados").forEachIndexed { i, paso ->
                Row(Modifier.fillMaxWidth().background(c.primary.copy(alpha=.06f),RoundedCornerShape(12.dp)).padding(10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(32.dp).background(c.primary.copy(alpha=.13f),CircleShape),contentAlignment=Alignment.Center) { Text(if(estado.calibrado && tipo==null) "✓" else "${i+1}",fontFamily=monitorHead,color=c.primary) }
                    Column(Modifier.weight(1f)) { Text("Ojos $paso",fontFamily=monitorBody,fontWeight=FontWeight.Bold,color=c.onSurface); Text(if(tipo==paso) "Tomando muestras…" else if(estado.calibrado && tipo==null) "Referencia calibrada" else "Referencia de calibración",fontFamily=monitorBody,fontSize=11.sp,color=c.onSurfaceVariant) }
                    TextButton(modifier=Modifier.heightIn(min=48.dp),enabled=habilitado,onClick={ if(i==0) vm.iniciarCalibracionAbiertos() else vm.iniciarCalibracionCerrados() }) { Text("Medir",fontFamily=monitorBody) }
                }
            }
            if(tipo!=null) {
                val n=vm.muestrasCalibracion.size.coerceIn(0,30)
                Text("Ojos $tipo · $n/30 muestras",fontFamily=monitorBody,color=c.onSurface)
                LinearProgressIndicator(progress=n/30f,modifier=Modifier.fillMaxWidth())
                OutlinedButton(onClick=vm::cancelarCalibracion,modifier=Modifier.fillMaxWidth()) { Text("Cancelar calibración",fontFamily=monitorBody) }
            }
            if(estado.calibrado) Row(Modifier.fillMaxWidth().background(c.primary.copy(alpha=.08f),RoundedCornerShape(12.dp)).padding(12.dp),verticalAlignment=Alignment.CenterVertically) { Text("Umbral EAR",Modifier.weight(1f),fontFamily=monitorBody,color=c.onSurface); Text("%.3f".format(estado.umbralEAR),fontFamily=monitorHead,fontSize=24.sp,color=c.primary) }
            Text("Calibra en reposo. Durante la calibración se interrumpe la detección de cierres.",fontFamily=monitorBody,fontSize=12.sp,color=c.onSurfaceVariant)
            OutlinedButton(onClick={ confirmar=true },enabled=tipo==null,modifier=Modifier.fillMaxWidth()) { Text("Reiniciar calibración y contador",fontFamily=monitorBody) }
        }
    }
    if(confirmar) AlertDialog(onDismissRequest={ confirmar=false },title={ Text("Reiniciar calibración",fontFamily=monitorHead) },text={ Text("Se borrarán las referencias de calibración y se reiniciará el contador del detector.",fontFamily=monitorBody) },confirmButton={ TextButton(onClick={ confirmar=false; vm.reiniciarCalibracionYContador() }) { Text("Reiniciar") } },dismissButton={ TextButton(onClick={ confirmar=false }) { Text("Cancelar") } })
}
