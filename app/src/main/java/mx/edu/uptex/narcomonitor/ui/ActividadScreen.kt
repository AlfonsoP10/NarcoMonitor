package mx.edu.uptex.narcomonitor.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.platform.LocalContext
import mx.edu.uptex.narcomonitor.R
import mx.edu.uptex.narcomonitor.data.local.entity.EventoEntity
import mx.edu.uptex.narcomonitor.data.session.SessionManager
import mx.edu.uptex.narcomonitor.export.ExportadorCsv
import mx.edu.uptex.narcomonitor.viewmodel.NarcoMonitorViewModel
import kotlinx.coroutines.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

private val actHead=FontFamily(Font(R.font.narco_montserrat_bold,FontWeight.Bold))
private val actBody=FontFamily(Font(R.font.narco_inter_regular),Font(R.font.narco_inter_bold,FontWeight.Bold))
private val actZone=ZoneId.of("America/Mexico_City")
private val actShape=RoundedCornerShape(20.dp)
private fun actDate(ms:Long)=Instant.ofEpochMilli(ms).atZone(actZone).toLocalDate()
private fun actTime(ms:Long)=Instant.ofEpochMilli(ms).atZone(actZone).format(DateTimeFormatter.ofPattern("dd/MM/yyyy · HH:mm:ss"))
private fun actNum(n:Number)=String.format(Locale.getDefault(),"%.3f",n.toDouble())
private fun actSec(n:Number)=String.format(Locale.getDefault(),"%.2f s",n.toDouble()/1000)

@Composable
internal fun ActividadScreen(viewModel:NarcoMonitorViewModel,sync:EstadoSync,onBack:()->Unit,onAlerts:()->Unit,onProfile:()->Unit,onVolver:()->Unit) {
    val c=MaterialTheme.colorScheme
    var eventos by remember(viewModel){mutableStateOf<List<EventoEntity>?>(null)}
    var error by remember(viewModel){mutableStateOf(false)}
    var vista by rememberSaveable { mutableStateOf(0) }
    var periodo by rememberSaveable { mutableStateOf(7) }
    var desde by rememberSaveable { mutableStateOf<Long?>(null) }
    var hasta by rememberSaveable { mutableStateOf<Long?>(null) }
    var calendario by remember { mutableStateOf(false) }
    var estado by rememberSaveable { mutableStateOf("Todos") }
    var hoy by remember { mutableStateOf(LocalDate.now(actZone)) }
    var detalle by remember { mutableStateOf<EventoEntity?>(null) }
    var exportando by remember { mutableStateOf(false) }
    var confirmar by remember { mutableStateOf(false) }
    var mensaje by remember { mutableStateOf<String?>(null) }
    var token by remember(viewModel){mutableStateOf<String?>(null)}
    var copia by remember(viewModel){mutableStateOf<List<EventoEntity>>(emptyList())}
    val context=LocalContext.current.applicationContext
    val scope=rememberCoroutineScope()
    LaunchedEffect(viewModel){try{viewModel.historialEventos.collect{eventos=it;error=false}}catch(e:CancellationException){throw e}catch(e:Exception){error=true;eventos=null}}
    LaunchedEffect(Unit){while(true){hoy=LocalDate.now(actZone);delay(30000)}}
    val lista=remember(eventos,periodo,estado,hoy,desde,hasta){eventos.orEmpty().filter{e->(when(periodo){0->true;-1->desde!=null && hasta!=null && actDate(e.fechaHoraInicio) in actDateUtc(desde!!)..actDateUtc(hasta!!);else->actDate(e.fechaHoraInicio) in hoy.minusDays(periodo.toLong()-1)..hoy}) && (estado=="Todos" || e.estado==estado)}.sortedByDescending{it.fechaHoraInicio}}
    val crear=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")){uri->
        val t=token; val datos=copia; token=null;copia=emptyList()
        if(uri==null){exportando=false;mensaje="Exportación cancelada."}else scope.launch{try{ExportadorCsv.exportar(context,uri,datos,requireNotNull(t),viewModel.propietarioHistorial);mensaje="CSV guardado: ${datos.size} eventos."}catch(e:CancellationException){throw e}catch(e:Exception){mensaje="No se pudo exportar. El archivo podría estar incompleto."}finally{exportando=false}}
    }
    if(confirmar) AlertDialog(onDismissRequest={confirmar=false},title={Text("Exportar CSV",fontFamily=actHead)},text={Text("Se exportarán ${lista.size} eventos del filtro actual. El CSV contiene datos personales sin cifrar. Guárdalo en un lugar privado.",fontFamily=actBody)},confirmButton={TextButton(onClick={confirmar=false;exportando=true;mensaje=null;copia=lista.toList();scope.launch{try{token=withContext(Dispatchers.IO){val sesion=requireNotNull(SessionManager(context).obtenerSesionGuardada());check(sesion.usuario?.get("id")?.asString==viewModel.propietarioHistorial);sesion.token};crear.launch("NarcoAlert_${LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"))}.csv")}catch(e:CancellationException){throw e}catch(e:Exception){token=null;copia=emptyList();exportando=false;mensaje="No se pudo iniciar la exportación."}}}){Text("Exportar")}},dismissButton={TextButton(onClick={confirmar=false}){Text("Cancelar")}})
    detalle?.let{ActDetail(it){detalle=null}}
    if(calendario) ActCalendar(desde,hasta,{a,b->desde=a;hasta=b;periodo=-1;calendario=false},{calendario=false})
    if(vista==2){ActEpisodes(sync,{vista=0},onAlerts,onProfile);return}
    LazyColumn(Modifier.fillMaxSize().padding(horizontal=12.dp),verticalArrangement=Arrangement.spacedBy(12.dp),contentPadding=PaddingValues(bottom=16.dp)){
        item { MonitorHeader(if(vista==1) ({vista=0}) else onBack,sync,onAlerts,onProfile, titulo=if(vista==1) "Estadísticas avanzadas" else "Actividad y estadísticas", subtitulo=if(vista==1) "Análisis de tus registros históricos" else "Resumen del historial ocular", icono=if(vista==1) "trend" else "chart", regreso=if(vista==1) "Volver a Actividad" else "Volver a Inicio") }
        item { Row(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically){var abierto by remember{mutableStateOf(false)};Box(Modifier.weight(1f)){OutlinedButton(onClick={abierto=true},modifier=Modifier.fillMaxWidth()){ActGlyph("Calendario",c.primary);Spacer(Modifier.width(6.dp));Text(when(periodo){1->"Hoy";7->"Últimos 7 días";30->"Últimos 30 días";-1->"Fechas personalizadas";else->"Todo el historial"})};DropdownMenu(expanded=abierto,onDismissRequest={abierto=false}){listOf(1 to "Hoy",7 to "Últimos 7 días",30 to "Últimos 30 días",0 to "Todo el historial").forEach{(n,l)->DropdownMenuItem(text={Text(l)},onClick={periodo=n;abierto=false})};DropdownMenuItem(text={Text("Elegir fechas…")},onClick={abierto=false;calendario=true})}};OutlinedButton(enabled=!exportando&&!error&&lista.isNotEmpty(),onClick={confirmar=true}){ActGlyph("Descarga",c.primary);Spacer(Modifier.width(5.dp));Text(if(exportando)"Exportando…" else "CSV")}} }
        item { var abierto by remember{mutableStateOf(false)};Box{OutlinedButton(onClick={abierto=true}){ActGlyph("Filtro",c.primary);Spacer(Modifier.width(6.dp));Text("Estado: ${actState(estado)} ▾")};DropdownMenu(expanded=abierto,onDismissRequest={abierto=false}){listOf("Todos","FINALIZADO","INTERRUMPIDO","EN_CURSO").forEach{e->DropdownMenuItem(text={Text(actState(e))},onClick={estado=e;abierto=false})}}};mensaje?.let{Text(it,fontFamily=actBody)};viewModel.errorAlmacenamiento?.let{Text("Error de almacenamiento: $it",color=c.error)} }
        if(error||eventos==null){item{Text(if(error)"No se pudo consultar el historial." else "Consultando historial…")}}
        else {
            item { val ears=lista.map{it.earMinimo.toDouble()}.filter{it.isFinite()};Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){ActMetric("Eventos",lista.size.toString(),Modifier.weight(1f),true);ActMetric("Duración registrada",actSec(lista.sumOf{it.duracionMs.toLong()}),Modifier.weight(1f))};Spacer(Modifier.height(8.dp));Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){ActMetric("EAR mín. medio",if(ears.isEmpty())"—" else actNum(ears.average()),Modifier.weight(1f));ActMetric("Con alarma",lista.count{it.alarmaActivada}.toString(),Modifier.weight(1f))} }
            if(vista==0) item { ActQuickLinks(onStatistics={vista=1}, onEpisodes={vista=2}) }
            if(vista==1) item { ActAdvanced(lista) }
            item { ActChart(lista){detalle=it} }
            item { ActDonut(lista) }
            if(vista==0) item { Text("Historial de eventos · ${lista.size}",fontFamily=actHead,fontSize=20.sp);if(lista.isEmpty())Text("Sin eventos para este filtro.",fontFamily=actBody) }
            if(vista==0) items(lista,key={it.id}){e->Surface(shape=actShape,color=c.surface,shadowElevation=2.dp,modifier=Modifier.fillMaxWidth().clickable{detalle=e}){Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){Box(Modifier.size(42.dp).background(c.errorContainer,RoundedCornerShape(12.dp)),contentAlignment=Alignment.Center){ActGlyph("Cierre",c.onErrorContainer)};Column(Modifier.weight(1f)){Text("Cierre ocular prolongado",fontFamily=actBody,fontWeight=FontWeight.Bold);Text(actTime(e.fechaHoraInicio),fontFamily=actBody,fontSize=11.sp,color=c.onSurfaceVariant);Surface(shape=RoundedCornerShape(8.dp),color=(if(e.estado=="FINALIZADO")c.primary else if(e.estado=="INTERRUMPIDO")Color(0xFFB45309) else c.onSurfaceVariant).copy(alpha=.10f)){Text(actState(e.estado),Modifier.padding(horizontal=7.dp,vertical=3.dp),fontSize=11.sp,color=c.onSurface)}};Text(actSec(e.duracionMs),fontFamily=actHead,color=c.error);Text("›",fontSize=22.sp)}}}
        }
        item { Text("Historial local · America/Mexico_City. Puede diferir temporalmente de la web. Las duraciones incluyen registros no finalizados. No constituye un diagnóstico médico.",fontFamily=actBody,fontSize=11.sp,color=c.onSurfaceVariant) }
        if(vista==1) item { TextButton(onClick={vista=0}) { Text("Volver a Actividad") } }
    }
}

@Composable
private fun ActQuickLinks(onStatistics: () -> Unit, onEpisodes: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val purple = if (c.surface.luminance() < 0.5f) Color(0xFFC4B5FD) else Color(0xFF6941B5)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Explorar actividad", fontFamily = actHead, fontSize = 18.sp, color = c.onSurface)
        Surface(shape = actShape, color = c.surface, shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()) {
            Column {
                ActQuickLink("Estadísticas avanzadas", "Explora tus métricas y tendencias",
                    "EAR mín. medio", c.primary, onStatistics)
                HorizontalDivider(modifier = Modifier.padding(horizontal = 14.dp), color = c.outlineVariant.copy(alpha = .5f))
                ActQuickLink("Episodios", "Consulta los registros de tu cuenta",
                    "Episodios", purple, onEpisodes)
            }
        }
    }
}

@Composable
private fun ActQuickLink(title: String, subtitle: String, glyph: String, accent: Color, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
            .heightIn(min = 76.dp).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.size(48.dp).background(accent.copy(alpha = .12f), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center) { ActGlyph(glyph, accent) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, fontFamily = actHead, fontSize = 14.sp, color = c.onSurface)
            Text(subtitle, fontFamily = actBody, fontSize = 12.sp, color = c.onSurfaceVariant)
        }
        Canvas(Modifier.size(20.dp)) {
            drawPath(Path().apply {
                moveTo(size.width * .35f, size.height * .2f)
                lineTo(size.width * .65f, size.height * .5f)
                lineTo(size.width * .35f, size.height * .8f)
            }, accent, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

@Composable private fun ActMetric(label:String,value:String,modifier:Modifier,hero:Boolean=false){
 val c=MaterialTheme.colorScheme
 val accent=when(label){"Duración registrada","Duración promedio","Duración máxima","Duración mínima"->if(c.surface.luminance()<.5f) Color(0xFF93C5FD) else Color(0xFF1976B5);"EAR mín. medio","EAR mínimo global"->if(c.surface.luminance()<.5f) Color(0xFFC4B5FD) else Color(0xFF7954C7);"Con alarma","Con alarma (%)"->c.error;else->c.primary}
 Surface(modifier=modifier,shape=actShape,color=if(hero)Color(0xFF092D43) else c.surface,shadowElevation=2.dp){
 Column(Modifier.background(Brush.linearGradient(listOf(accent.copy(alpha=.12f),Color.Transparent))).padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
 ActGlyph(label,if(hero)Color(0xFF42E5D8) else accent)
 Text(label,fontFamily=actBody,fontSize=12.sp,color=if(hero)Color(0xFFC6DBE7) else c.onSurfaceVariant)
 Text(value,fontFamily=actHead,fontSize=22.sp,color=if(hero)Color(0xFF42E5D8) else c.onSurface)}}}
@Composable private fun ActChart(lista:List<EventoEntity>,onDetail:(EventoEntity)->Unit){
 val c=MaterialTheme.colorScheme;val datos=lista.asReversed().filter{it.earMinimo.isFinite()&&it.umbralEar.isFinite()&&it.earMinimo>=0&&it.umbralEar>=0}.takeLast(30)
 var selected by remember(datos){mutableStateOf<Int?>(null)}
 Surface(shape=actShape,color=c.surface,shadowElevation=2.dp){Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
 Text("EAR mínimo por evento",fontFamily=actHead,fontSize=18.sp);Text("Últimos ${datos.size} registros del filtro",fontFamily=actBody,fontSize=12.sp)
 if(datos.isEmpty())Text("Sin mediciones registradas")else{
 val maximo=maxOf(.5f,datos.maxOf{maxOf(it.earMinimo.toFloat(),it.umbralEar.toFloat())})
 Row(Modifier.fillMaxWidth().height(160.dp)){
 Column(Modifier.width(42.dp).fillMaxHeight(),verticalArrangement=Arrangement.SpaceBetween){for(i in 0..4)Text(actNum(maximo*(4-i)/4),fontSize=10.sp,color=c.onSurfaceVariant)}
 Canvas(Modifier.weight(1f).fillMaxHeight().semantics{contentDescription="Gráfica EAR; selecciona una barra o utiliza el selector inferior"}.pointerInput(datos){detectTapGestures{pos->selected=(pos.x/size.width*datos.size).toInt().coerceIn(0,datos.lastIndex)}}){
 val paso=size.width/datos.size;val h=size.height-12.dp.toPx();val top=6.dp.toPx();for(i in 0..4){val y=top+h*i/4;drawLine(c.outlineVariant,Offset(0f,y),Offset(size.width,y))}
 datos.forEachIndexed{i,e->val x=paso*(i+.5f);val y=top+h*(1-e.earMinimo.toFloat()/maximo);val u=top+h*(1-e.umbralEar.toFloat()/maximo);val bw=paso*.58f;drawRoundRect(if(selected==i)c.tertiary else c.primary,Offset(x-bw/2,y),Size(bw,(top+h-y).coerceAtLeast(0f)),androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()));drawCircle(if(c.surface.luminance()<.5f) Color(0xFFFBBF24) else Color(0xFFD97706),radius=3.dp.toPx(),center=Offset(x,u))}}
 }
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("1",fontSize=10.sp);Text("Evento (orden temporal)",fontSize=10.sp);Text(datos.size.toString(),fontSize=10.sp)}
 Text("Barras: EAR mínimo · Puntos: umbral registrado",fontSize=11.sp,color=c.onSurfaceVariant)
 Row(verticalAlignment=Alignment.CenterVertically){TextButton(onClick={selected=((selected?:0)-1).coerceAtLeast(0)}){Text("Anterior")};Text("${(selected?:0)+1}/${datos.size}",Modifier.weight(1f),textAlign=TextAlign.Center);TextButton(onClick={selected=((selected?:-1)+1).coerceAtMost(datos.lastIndex)}){Text("Siguiente")}}
 val e=datos[selected?:0];Text("${actTime(e.fechaHoraInicio)} · EAR ${actNum(e.earMinimo)} · Umbral ${actNum(e.umbralEar)}",fontSize=12.sp);TextButton(onClick={onDetail(e)}){Text("Ver detalle")}
 }}}}
@Composable private fun ActDonut(lista:List<EventoEntity>){val c=MaterialTheme.colorScheme;val grupos=listOf("Finalizados" to lista.count{it.estado=="FINALIZADO"},"Interrumpidos" to lista.count{it.estado=="INTERRUMPIDO"},"Otros" to lista.count{it.estado!="FINALIZADO"&&it.estado!="INTERRUMPIDO"});val colores=listOf(c.primary,if(c.surface.luminance()<.5f) Color(0xFFFBBF24) else Color(0xFFD97706),c.onSurfaceVariant);Surface(shape=actShape,color=c.surface,shadowElevation=2.dp){Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){Text("Clasificación de eventos",fontFamily=actHead,fontSize=18.sp);Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)){Box(Modifier.size(112.dp),contentAlignment=Alignment.Center){Canvas(Modifier.fillMaxSize().padding(8.dp)){drawCircle(c.outlineVariant,style=Stroke(13.dp.toPx()));if(lista.isNotEmpty()){var ang=-90f;grupos.forEachIndexed{i,g->val arco=360f*g.second/lista.size;drawArc(colores[i],ang,arco,false,style=Stroke(13.dp.toPx()));ang+=arco}}};Text(lista.size.toString(),fontFamily=actHead,fontSize=24.sp)};Column(Modifier.weight(1f)){grupos.forEachIndexed{i,g->Text("${g.first}: ${g.second}",color=colores[i],fontFamily=actBody,fontSize=12.sp)}}};Text("Distribución de registros, no porcentaje de atención.",fontSize=11.sp,color=c.onSurfaceVariant)}}}

private fun actDateUtc(ms:Long)=Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
private fun actState(s:String)=when(s){"FINALIZADO"->"Finalizado";"INTERRUMPIDO"->"Interrumpido";"EN_CURSO"->"En curso";else->s}
@Composable private fun ActGlyph(kind:String,tint:Color){Canvas(Modifier.size(24.dp)){val w=size.width;val h=size.height;val stroke=Stroke(2.dp.toPx(),cap=StrokeCap.Round);when(kind){
 "Calendario","Eventos de hoy"->{drawRoundRect(tint,Offset(w*.12f,h*.2f),Size(w*.76f,h*.7f),androidx.compose.ui.geometry.CornerRadius(w*.08f),style=stroke);drawLine(tint,Offset(w*.12f,h*.42f),Offset(w*.88f,h*.42f),stroke.width);for(x in listOf(.32f,.68f))drawLine(tint,Offset(w*x,h*.08f),Offset(w*x,h*.3f),stroke.width)}
 "Descarga"->{drawLine(tint,Offset(w*.5f,h*.1f),Offset(w*.5f,h*.68f),stroke.width);drawPath(Path().apply{moveTo(w*.25f,h*.45f);lineTo(w*.5f,h*.7f);lineTo(w*.75f,h*.45f);moveTo(w*.15f,h*.75f);lineTo(w*.15f,h*.9f);lineTo(w*.85f,h*.9f);lineTo(w*.85f,h*.75f)},tint,style=stroke)}
 "Filtro"->{for(i in 0..2){val y=h*(.2f+i*.3f);drawLine(tint,Offset(w*.12f,y),Offset(w*.88f,y),stroke.width);drawCircle(tint,w*.09f,Offset(w*(if(i==1).65f else .35f),y))}}
 "Episodios"->{drawRoundRect(tint,Offset(w*.18f,h*.15f),Size(w*.64f,h*.75f),androidx.compose.ui.geometry.CornerRadius(w*.06f),style=stroke);for(i in 0..2){val y=h*(.4f+i*.16f);drawLine(tint,Offset(w*.32f,y),Offset(w*.68f,y),stroke.width)}}
 "Actualizar"->{drawArc(tint,35f,285f,false,Offset(w*.15f,h*.15f),Size(w*.7f,h*.7f),style=stroke);drawPath(Path().apply{moveTo(w*.6f,h*.08f);lineTo(w*.86f,h*.2f);lineTo(w*.85f,h*.45f)},tint,style=stroke)}
 "Cierre"->{drawPath(Path().apply{moveTo(w*.05f,h*.45f);quadraticBezierTo(w*.5f,h*.9f,w*.95f,h*.45f);moveTo(w*.25f,h*.64f);lineTo(w*.18f,h*.8f);moveTo(w*.5f,h*.7f);lineTo(w*.5f,h*.88f);moveTo(w*.75f,h*.64f);lineTo(w*.82f,h*.8f)},tint,style=stroke)}
 "Duración registrada","Duración promedio","Duración máxima","Duración mínima"->{drawCircle(tint,w*.38f,style=stroke);drawLine(tint,Offset(w*.5f,h*.5f),Offset(w*.5f,h*.24f),stroke.width);drawLine(tint,Offset(w*.5f,h*.5f),Offset(w*.72f,h*.6f),stroke.width)};"EAR mín. medio","EAR mínimo global"->drawPath(Path().apply{moveTo(0f,h*.7f);lineTo(w*.3f,h*.4f);lineTo(w*.55f,h*.65f);lineTo(w*.95f,h*.15f)},tint,style=stroke);"Con alarma","Con alarma (%)"->{drawPath(Path().apply{moveTo(w*.15f,h*.75f);quadraticBezierTo(w*.3f,h*.65f,w*.3f,h*.35f);quadraticBezierTo(w*.5f,0f,w*.7f,h*.35f);quadraticBezierTo(w*.7f,h*.65f,w*.85f,h*.75f);close()},tint,style=stroke);drawCircle(tint,w*.07f,Offset(w*.5f,h*.9f))};else->{drawPath(Path().apply{moveTo(0f,h*.5f);quadraticBezierTo(w*.5f,0f,w,h*.5f);quadraticBezierTo(w*.5f,h,0f,h*.5f)},tint,style=stroke);drawCircle(tint,w*.14f,style=stroke)}}}}
@Composable private fun ActCalendar(desde:Long?,hasta:Long?,onApply:(Long,Long)->Unit,onClose:()->Unit){
 var start by remember{mutableStateOf(desde?.let(::actDateUtc)?:LocalDate.now(actZone).minusDays(6))};var end by remember{mutableStateOf(hasta?.let(::actDateUtc)?:LocalDate.now(actZone))}
 val ctx=LocalContext.current
 fun pick(date:LocalDate,apply:(LocalDate)->Unit){android.app.DatePickerDialog(ctx,{_,y,m,d->apply(LocalDate.of(y,m+1,d))},date.year,date.monthValue-1,date.dayOfMonth).apply{datePicker.maxDate=System.currentTimeMillis()}.show()}
 AlertDialog(onDismissRequest=onClose,title={Text("Período personalizado",fontFamily=actHead)},text={Column{OutlinedButton(onClick={pick(start){start=it}}){Text("Desde: $start")};OutlinedButton(onClick={pick(end){end=it}}){Text("Hasta: $end")};if(start>end)Text("La fecha inicial debe preceder a la final.",color=MaterialTheme.colorScheme.error)}},confirmButton={TextButton(enabled=start<=end&&end<=LocalDate.now(actZone),onClick={onApply(start.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),end.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())}){Text("Aplicar")}},dismissButton={TextButton(onClick=onClose){Text("Cancelar")}})
}
@Composable private fun ActDetail(e:EventoEntity,onClose:()->Unit){val c=MaterialTheme.colorScheme;Dialog(onDismissRequest=onClose){Surface(shape=RoundedCornerShape(28.dp),color=c.surface){Column(Modifier.padding(22.dp).verticalScroll(rememberScrollState()),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(10.dp)){Box(Modifier.size(54.dp).background(c.primary.copy(alpha=.12f),RoundedCornerShape(27.dp)),contentAlignment=Alignment.Center){ActGlyph("Eventos",c.primary)};Text("Detalle del evento",fontFamily=actHead,fontSize=21.sp);Text(actSec(e.duracionMs),fontFamily=actHead,fontSize=32.sp,color=c.primary);Text(actState(e.estado),color=c.onSurfaceVariant);HorizontalDivider();listOf("Inicio" to actTime(e.fechaHoraInicio),"Fin" to (e.fechaHoraFin?.let(::actTime)?:"Sin registro"),"EAR mínimo" to actNum(e.earMinimo),"Umbral EAR" to actNum(e.umbralEar),"Alarma" to (if(e.alarmaActivada)"Activada" else "No activada"),"Motivo" to when(e.motivoFinalizacion){"OJOS_ABIERTOS"->"Ojos abiertos según el umbral";null->"Sin registro";else->e.motivoFinalizacion.toString().replace('_',' ').lowercase().replaceFirstChar{it.uppercase()}}).forEach{(k,v)->Column(Modifier.fillMaxWidth()){Text(k,fontSize=11.sp,color=c.onSurfaceVariant);Text(v,fontFamily=actBody,fontSize=14.sp)}};if(e.estado!="FINALIZADO")Text("Duración registrada, no necesariamente total.",fontSize=11.sp);Button(onClick=onClose,modifier=Modifier.fillMaxWidth()){Text("Entendido")}}}}}
@Composable private fun ActAdvanced(lista:List<EventoEntity>){val ears=lista.map{it.earMinimo.toDouble()}.filter{it.isFinite()};Column(verticalArrangement=Arrangement.spacedBy(8.dp)){Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){ActMetric("Duración promedio",if(lista.isEmpty())"—" else actSec(lista.map{it.duracionMs.toDouble()}.average()),Modifier.weight(1f));ActMetric("Duración máxima",lista.maxOfOrNull{it.duracionMs}?.let(::actSec)?:"—",Modifier.weight(1f))};Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){ActMetric("Duración mínima",lista.minOfOrNull{it.duracionMs}?.let(::actSec)?:"—",Modifier.weight(1f));ActMetric("EAR mínimo global",ears.minOrNull()?.let(::actNum)?:"—",Modifier.weight(1f))};Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){ActMetric("Con alarma (%)",if(lista.isEmpty())"—" else String.format(Locale.getDefault(),"%.1f %%",100.0*lista.count{it.alarmaActivada}/lista.size),Modifier.weight(1f));ActMetric("Eventos de hoy",lista.count{actDate(it.fechaHoraInicio)==LocalDate.now(actZone)}.toString(),Modifier.weight(1f))};val c=MaterialTheme.colorScheme;Surface(shape=actShape,color=c.surface,shadowElevation=2.dp){Column(Modifier.fillMaxWidth().padding(14.dp)){Text("Eventos de los últimos 7 días",fontFamily=actHead);val days=(6 downTo 0).map{LocalDate.now(actZone).minusDays(it.toLong())};val counts=days.map{d->lista.count{actDate(it.fechaHoraInicio)==d}};val max=counts.maxOrNull()?.coerceAtLeast(1)?:1;Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){days.forEachIndexed{i,d->Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally){Text(counts[i].toString(),fontSize=11.sp);Box(Modifier.height(90.dp),contentAlignment=Alignment.BottomCenter){Box(Modifier.width(18.dp).height((90f*counts[i]/max).dp).background(c.primary,RoundedCornerShape(4.dp)))};Text(d.format(DateTimeFormatter.ofPattern("dd/MM")),fontSize=10.sp)}}};Text("Registros del filtro actual",fontSize=11.sp)}}}}
@Composable private fun ActEpisodes(sync:EstadoSync,onBack:()->Unit,onAlerts:()->Unit,onProfile:()->Unit){val c=MaterialTheme.colorScheme;val ctx=LocalContext.current.applicationContext;val manager=remember(ctx){SessionManager(ctx)};var rows by remember{mutableStateOf<List<com.google.gson.JsonObject>>(emptyList())};var offset by remember{mutableStateOf(0)};var request by remember{mutableStateOf(0)};var status by remember{mutableStateOf("Consultando…")};var busy by remember{mutableStateOf(true)};LaunchedEffect(request,offset){busy=true;status="Consultando…";rows=emptyList();try{val session=withContext(Dispatchers.IO){manager.obtenerSesionGuardada()}?:error("Sin sesión");val result=mx.edu.uptex.narcomonitor.data.remote.ApiClient.iotApi.get("api/episodios?limite=20&offset=$offset","Bearer ${session.token}");check(withContext(Dispatchers.IO){manager.esTokenActual(session.token)});rows=result.getAsJsonArray("episodios").map{it.asJsonObject};status="Consulta completada"}catch(e:CancellationException){throw e}catch(e:Exception){status="No se pudo consultar los episodios. Verifica la conexión y la sesión."}finally{busy=false}};LazyColumn(Modifier.fillMaxSize().padding(horizontal=12.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){item{MonitorHeader(onBack,sync,onAlerts,onProfile,titulo="Episodios",subtitulo="Registros de la cuenta · servidor",icono="clipboard",regreso="Volver a Actividad")};item{OutlinedButton(onClick={request++},enabled=!busy){ActGlyph("Actualizar",c.primary);Spacer(Modifier.width(6.dp));Text("Actualizar")}};if(rows.isEmpty())item{Surface(shape=actShape,color=c.surface,shadowElevation=2.dp){Column(Modifier.fillMaxWidth().padding(24.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)){Box(Modifier.size(64.dp).background(c.primary.copy(alpha=.12f),RoundedCornerShape(20.dp)),contentAlignment=Alignment.Center){ActGlyph("Episodios",c.primary)};Text(if(status=="Consulta completada")"Sin episodios en esta página" else status,fontFamily=actHead,textAlign=TextAlign.Center);if(status=="Consulta completada")Text("Los eventos oculares no se convierten automáticamente en episodios.",fontSize=12.sp,textAlign=TextAlign.Center)}}};items(rows){r->
        fun field(k:String):String { return r.get(k)?.takeUnless{it.isJsonNull}?.asString?:"—" }
        Surface(shape=actShape,color=c.surface,shadowElevation=2.dp){Column(Modifier.fillMaxWidth().padding(16.dp)){Text(field("tipo"),fontFamily=actHead);Text("Inicio: ${field("fecha_inicio")}");Text("Fin: ${field("fecha_fin")}")}}};if(offset>0||rows.size==20)item{Row{OutlinedButton(enabled=!busy&&offset>0,onClick={offset=(offset-20).coerceAtLeast(0)}){Text("Anterior")};OutlinedButton(enabled=!busy&&rows.size==20&&offset<1000000,onClick={offset+=20}){Text("Siguiente")}}}}}
