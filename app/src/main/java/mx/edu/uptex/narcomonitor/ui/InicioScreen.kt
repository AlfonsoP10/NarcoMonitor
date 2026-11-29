package mx.edu.uptex.narcomonitor.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import mx.edu.uptex.narcomonitor.R
import mx.edu.uptex.narcomonitor.viewmodel.NarcoMonitorViewModel
import mx.edu.uptex.narcomonitor.data.local.entity.EventoEntity
import kotlinx.coroutines.CancellationException
import java.time.LocalTime
import java.time.LocalDate
import java.time.ZoneId
import java.time.Instant
import java.util.Locale

private val Navy = Color(0xFF092D43)
private val Teal = Color(0xFF007C79)
private val Aqua = Color(0xFF20DCD2)
private val Head = FontFamily(Font(R.font.narco_montserrat_bold, FontWeight.Bold))
private val Body = FontFamily(Font(R.font.narco_inter_regular), Font(R.font.narco_inter_bold, FontWeight.Bold))

@Composable
private fun Glyph(kind: String, color: Color, size: Int = 24) {
    Canvas(Modifier.size(size.dp)) {
        val w = this.size.width; val h = this.size.height
        val stroke = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun line(vararg p: Pair<Float,Float>) { drawPath(Path().apply { moveTo(p[0].first*w,p[0].second*h); p.drop(1).forEach { lineTo(it.first*w,it.second*h) } },color,style=stroke) }
        when(kind) {
            "eye" -> { drawPath(Path().apply { moveTo(.06f*w,.5f*h); quadraticBezierTo(.5f*w,-.05f*h,.94f*w,.5f*h); quadraticBezierTo(.5f*w,1.05f*h,.06f*w,.5f*h) },color,style=stroke); line(.25f to .5f,.4f to .5f,.46f to .3f,.55f to .7f,.61f to .5f,.75f to .5f) }
            "home" -> line(.1f to .45f,.5f to .1f,.9f to .45f,.85f to .9f,.6f to .9f,.6f to .6f,.4f to .6f,.4f to .9f,.15f to .9f,.1f to .45f)
            "chart" -> { line(.15f to .9f,.15f to .55f); line(.5f to .9f,.5f to .35f); line(.85f to .9f,.85f to .12f) }
            "bell" -> { drawPath(Path().apply { moveTo(.15f*w,.75f*h); quadraticBezierTo(.28f*w,.62f*h,.28f*w,.35f*h); quadraticBezierTo(.5f*w,-.05f*h,.72f*w,.35f*h); quadraticBezierTo(.72f*w,.62f*h,.85f*w,.75f*h); close() },color,style=stroke); line(.42f to .9f,.58f to .9f) }
            "user" -> { drawCircle(color,w*.19f,Offset(w*.5f,h*.28f),style=stroke); drawPath(Path().apply { moveTo(.15f*w,.9f*h); quadraticBezierTo(.15f*w,.5f*h,.5f*w,.55f*h); quadraticBezierTo(.85f*w,.5f*h,.85f*w,.9f*h); close() },color,style=stroke) }
            "clock" -> { drawCircle(color,w*.38f,style=stroke); line(.5f to .25f,.5f to .5f,.7f to .6f) }
            "calendar" -> { drawRoundRect(color, Offset(w*.12f,h*.2f), Size(w*.76f,h*.7f), androidx.compose.ui.geometry.CornerRadius(w*.09f),style=stroke); line(.12f to .4f,.88f to .4f); line(.32f to .08f,.32f to .3f); line(.68f to .08f,.68f to .3f) }
            "shield" -> { line(.5f to .08f,.85f to .22f,.8f to .65f,.5f to .92f,.2f to .65f,.15f to .22f,.5f to .08f) }
            "bolt" -> line(.57f to .06f,.18f to .56f,.46f to .56f,.38f to .94f,.83f to .39f,.54f to .39f,.57f to .06f)
            "scan" -> { line(.08f to .3f,.08f to .08f,.3f to .08f); line(.7f to .08f,.92f to .08f,.92f to .3f); line(.08f to .7f,.08f to .92f,.3f to .92f); line(.7f to .92f,.92f to .92f,.92f to .7f); drawPath(Path().apply { moveTo(w*.22f,h*.5f); quadraticBezierTo(w*.5f,h*.18f,w*.78f,h*.5f); quadraticBezierTo(w*.5f,h*.82f,w*.22f,h*.5f) },color,style=stroke); drawCircle(color,w*.095f,style=stroke) }
            "play" -> drawPath(Path().apply { moveTo(.25f*w,.12f*h); lineTo(.88f*w,.5f*h); lineTo(.25f*w,.88f*h); close() },color)
            else -> line(.1f to .8f,.4f to .45f,.6f to .6f,.9f to .15f)
        }
    }
}

@Composable
private fun MonitorIllustration(modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier,contentAlignment=Alignment.Center) {
    Canvas(Modifier.matchParentSize()) {
        val w=size.width; val h=size.height; val r=minOf(w,h)*.36f
        drawCircle(Color.White.copy(alpha=.06f),r)
        repeat(4) { i -> drawArc(Color.White.copy(alpha=.24f), i*90f+2f,86f,false,Offset(center.x-r,center.y-r),Size(r*2,r*2),style=Stroke(6.dp.toPx())) }
    }
    Glyph("scan",Color.White,minOf(maxWidth.value.toInt(),88).coerceAtLeast(1))
    }
}

@Composable
internal fun InicioNavigation(tab: Int, onTab: (Int)->Unit) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth().heightIn(min=88.dp)) {
        Canvas(Modifier.matchParentSize()) {
            val w=size.width; val h=size.height; val y=22.dp.toPx(); val c=w/2; val r=43.dp.toPx()
            val path=Path().apply { moveTo(0f,y+12.dp.toPx()); quadraticBezierTo(0f,y,18.dp.toPx(),y); lineTo(c-r,y); cubicTo(c-r*.45f,y,c-r*.7f,0f,c,0f); cubicTo(c+r*.7f,0f,c+r*.45f,y,c+r,y); lineTo(w-18.dp.toPx(),y); quadraticBezierTo(w,y,w,y+12.dp.toPx()); lineTo(w,h); lineTo(0f,h); close() }
            drawPath(path,colors.surface)
        }
        Row(Modifier.fillMaxWidth().selectableGroup().padding(horizontal=4.dp),verticalAlignment=Alignment.Bottom) {
            listOf("Inicio","Actividad","Monitoreo","Alertas","Perfil").forEachIndexed { i,label ->
                val selected=tab==i
                val tint by animateColorAsState(if(selected) colors.primary else colors.onSurfaceVariant, animationSpec=tween(160))
                val selectionFill by animateColorAsState(if(selected) colors.primary.copy(alpha=.12f) else Color.Transparent, animationSpec=tween(160))
                Column(Modifier.weight(1f).heightIn(min=88.dp).clip(RoundedCornerShape(16.dp)).selectable(selected=selected, interactionSource=remember { MutableInteractionSource() }, indication=null, role=Role.Tab, onClick={onTab(i)}).padding(top=if(i==2) 4.dp else 23.dp,bottom=6.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Bottom) {
                    val shape=RoundedCornerShape(22.dp)
                    Box(Modifier.size(if(i==2) 56.dp else 38.dp).then(if(i==2) Modifier.shadow(4.dp,CircleShape).background(Brush.linearGradient(listOf(Color(0xFF009C98),Color(0xFF00666B))),CircleShape).border(3.dp,colors.surface,CircleShape) else Modifier.background(selectionFill,shape)),contentAlignment=Alignment.Center) { Glyph(listOf("home","chart","scan","bell","user")[i],if(i==2) Color.White else tint,if(i==2) 30 else 25) }
                    Text(label,fontFamily=Body,fontSize=11.sp,color=tint,fontWeight=if(selected) FontWeight.Bold else FontWeight.Normal,textAlign=TextAlign.Center)
                }
            }
        }
    }
}

@Composable
internal fun InicioScreen(viewModel: NarcoMonitorViewModel, nombre: String, onMonitoreo: ()->Unit, onHistorial: ()->Unit, onAlertas: ()->Unit, onPerfil: ()->Unit, sincronizacion: EstadoSync) {
    val colors=MaterialTheme.colorScheme
    var eventos by remember(viewModel) { mutableStateOf<List<EventoEntity>?>(null) }
    var error by remember(viewModel) { mutableStateOf(false) }
    LaunchedEffect(viewModel) { try { viewModel.historialEventos.collect { eventos=it; error=false } } catch(e:CancellationException) { throw e } catch(e:Exception) { error=true; eventos=null } }
    var hoy by remember { mutableStateOf(true) }
    val fecha=LocalDate.now()
    val lista=eventos?.filter { !hoy || Instant.ofEpochMilli(it.fechaHoraInicio).atZone(ZoneId.systemDefault()).toLocalDate()==fecha }
    val finalizados=lista?.filter { it.estado=="FINALIZADO" }
    Column(Modifier.fillMaxSize().background(colors.background).verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).background(Navy,RoundedCornerShape(13.dp)),contentAlignment=Alignment.Center) { Glyph("eye",Aqua,36) }
            Column(Modifier.weight(1f).padding(start=9.dp)) { Row { Text("Narco",fontFamily=Head,fontWeight=FontWeight.Bold,fontSize=20.sp,color=colors.onBackground); Text("Alert",fontFamily=Head,fontWeight=FontWeight.Bold,fontSize=20.sp,color=colors.primary) }; Text("MONITOREO INTELIGENTE",fontFamily=Body,fontSize=9.sp,letterSpacing=.8.sp,color=colors.onSurfaceVariant) }
            IndicadorSync(sincronizacion)
            IconButton(onClick=onAlertas,modifier=Modifier.semantics { contentDescription="Alertas" }) { Glyph("bell",colors.onBackground) }; IconButton(onClick=onPerfil,modifier=Modifier.semantics { contentDescription="Perfil" }) { Box(Modifier.size(40.dp).background(colors.onSurfaceVariant.copy(alpha=.12f),CircleShape),contentAlignment=Alignment.Center) { Glyph("user",colors.onBackground) } }
        }
        Box(Modifier.fillMaxWidth()) {
            Canvas(Modifier.matchParentSize()) { val w=size.width; val h=size.height; repeat(2) { i -> drawPath(Path().apply { moveTo(w*.28f,h); cubicTo(w*.62f,h,w*.55f,h*.12f+i*h*.23f,w,h*.03f+i*h*.24f); lineTo(w,h); close() },Color(0xFF28B9BC).copy(alpha=if(i==0) .12f else .18f)) } }
            Column(Modifier.padding(vertical=4.dp)) { Text(when(LocalTime.now().hour) { in 5..11 -> "Buenos días,"; in 12..18 -> "Buenas tardes,"; else -> "Buenas noches," },fontFamily=Head,fontWeight=FontWeight.Bold,fontSize=28.sp,color=colors.onBackground); Text(nombre,fontFamily=Body,fontWeight=FontWeight.Bold,fontSize=20.sp,color=colors.onSurfaceVariant) } }
        val shape=RoundedCornerShape(24.dp)
        Column(Modifier.fillMaxWidth().shadow(5.dp,shape).clip(shape).background(colors.surface)) {
            Row(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Navy,Color(0xFF10566A)))).padding(18.dp),verticalAlignment=Alignment.CenterVertically) {
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp)) { Text("Monitoreo ocular",fontFamily=Head,fontWeight=FontWeight.Bold,fontSize=23.sp,color=Color.White); Text("Análisis del cierre ocular",fontFamily=Body,fontSize=14.sp,color=Color(0xFFC6DBE7)); Row(Modifier.background(Color.White.copy(alpha=.17f),RoundedCornerShape(20.dp)).padding(horizontal=12.dp,vertical=6.dp),verticalAlignment=Alignment.CenterVertically) { Box(Modifier.size(10.dp).background(Color(0xFFB8CBD5),CircleShape)); Spacer(Modifier.width(7.dp)); Text(if(viewModel.monitoreando) "Monitoreo en curso" else "Inactivo",fontFamily=Body,color=Color.White,fontWeight=FontWeight.Bold) } }
                BoxWithConstraints(Modifier.weight(.48f), contentAlignment=Alignment.Center) {
                    MonitorIllustration(Modifier.size(minOf(maxWidth, 94.dp)))
                }
            }
            Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    listOf("Análisis\nocular", "Avisos\nlocales", "Registro de\neventos").forEachIndexed { i, titulo ->
                        Row(
                            Modifier.weight(1f).padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Glyph(listOf("bolt", "shield", "chart")[i], colors.primary, 20)
                            Spacer(Modifier.width(4.dp))
                            Text(titulo, Modifier.weight(1f), fontFamily = Body,
                                fontSize = 11.sp, lineHeight = 14.sp, color = colors.onSurfaceVariant)
                        }
                        if (i < 2) Box(Modifier.width(1.dp).height(30.dp).background(colors.outlineVariant))
                    }
                }
                Row(Modifier.fillMaxWidth().heightIn(min=52.dp).shadow(3.dp,RoundedCornerShape(17.dp)).clip(RoundedCornerShape(17.dp)).background(Brush.horizontalGradient(listOf(Color(0xFF008B87),Color(0xFF005C65)))).clickable(role=Role.Button,onClick=onMonitoreo).padding(12.dp),horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically) { Glyph("play",Color.White); Spacer(Modifier.width(8.dp)); Text(if(viewModel.monitoreando) "Ver monitoreo" else "Iniciar monitoreo",fontFamily=Body,fontWeight=FontWeight.Bold,fontSize=17.sp,color=Color.White) }
            }
        }
        Row(verticalAlignment=Alignment.CenterVertically) { Text("Resumen de actividad",Modifier.weight(1f),fontFamily=Head,fontWeight=FontWeight.Bold,fontSize=19.sp,color=colors.onBackground); Surface(shape=RoundedCornerShape(24.dp),shadowElevation=2.dp,color=colors.surface) { TextButton(onClick={hoy=!hoy}) { Glyph("calendar",colors.onSurfaceVariant,19); Spacer(Modifier.width(5.dp)); Text(if(hoy) "Hoy ▾" else "Todo ▾",fontFamily=Body) } } }
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            val valores=listOf(lista?.size?.toString() ?: "—",finalizados?.let { String.format(Locale.getDefault(),"%.1f s",it.sumOf { e -> e.duracionMs }/1000.0) } ?: "—",finalizados?.takeIf { it.isNotEmpty() }?.let { String.format(Locale.getDefault(),"%.3f",it.map { e -> e.earMinimo.toDouble() }.average()) } ?: "—")
            listOf("Eventos","Cierre finalizado","EAR mín. medio").forEachIndexed { i,t -> val tint=if (colors.background == Color(0xFF081C29)) listOf(Color(0xFF5EEAD4),Color(0xFF93C5FD),Color(0xFFC4B5FD))[i] else listOf(Color(0xFF00857D),Color(0xFF1976B8),Color(0xFF7955C5))[i]; Column(Modifier.weight(1f).background(tint.copy(alpha=.09f),RoundedCornerShape(18.dp)).border(1.dp,colors.surface,RoundedCornerShape(18.dp)).padding(10.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) { Glyph(listOf("eye","clock","trend")[i],tint,25); Text(valores[i],fontFamily=Head,fontWeight=FontWeight.Bold,fontSize=22.sp,color=colors.onBackground); Text(t,fontFamily=Body,fontSize=11.sp,color=colors.onSurfaceVariant) } }
        }
        if(error || eventos==null) Text(if(error) "No se pudo consultar la actividad." else "Consultando actividad…",fontFamily=Body,color=colors.onSurfaceVariant,fontSize=12.sp)
        Row(verticalAlignment=Alignment.CenterVertically) { Text("Alertas recientes",Modifier.weight(1f),fontFamily=Head,fontWeight=FontWeight.Bold,fontSize=19.sp,color=colors.onBackground); TextButton(onClick=onAlertas) { Text("Ver todas ›") } }
        Row(Modifier.fillMaxWidth().shadow(2.dp,RoundedCornerShape(18.dp)).background(colors.surface,RoundedCornerShape(18.dp)).clickable(role=Role.Button,onClick=onAlertas).padding(10.dp),verticalAlignment=Alignment.CenterVertically) { Box(Modifier.size(44.dp).background(colors.primary.copy(alpha=.12f),RoundedCornerShape(12.dp)),contentAlignment=Alignment.Center) { Glyph("bell",colors.primary) }; Column(Modifier.padding(start=12.dp)) { Text("Centro de alertas",fontFamily=Body,fontWeight=FontWeight.Bold,color=colors.onSurface); Text("Consulta los avisos registrados.",fontFamily=Body,fontSize=13.sp,color=colors.onSurfaceVariant) } }
        Text("Prototipo de apoyo. No sustituye la evaluación médica ni garantiza la detección de episodios.",fontFamily=Body,fontSize=11.sp,color=colors.onSurfaceVariant)
    }
}
