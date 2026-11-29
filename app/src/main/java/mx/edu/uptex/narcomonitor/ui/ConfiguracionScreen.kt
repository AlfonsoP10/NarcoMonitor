package mx.edu.uptex.narcomonitor.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import androidx.work.WorkInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import mx.edu.uptex.narcomonitor.R
import mx.edu.uptex.narcomonitor.data.session.SessionManager
import mx.edu.uptex.narcomonitor.ui.theme.LocalThemeSettings
import mx.edu.uptex.narcomonitor.viewmodel.NarcoMonitorViewModel

private val profileHead = FontFamily(Font(R.font.narco_montserrat_bold, FontWeight.Bold))
private val profileBody = FontFamily(Font(R.font.narco_inter_regular), Font(R.font.narco_inter_bold, FontWeight.Bold))
private val profileShape = RoundedCornerShape(20.dp)

@Composable
internal fun ConfiguracionScreen(viewModel: NarcoMonitorViewModel, vibradorDisponible: Boolean,
    nombre: String, sync: EstadoSync, onBack: () -> Unit, onAlerts: () -> Unit,
    onMonitor: () -> Unit, onSalir: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val context = LocalContext.current.applicationContext
    val (dark, setDark) = LocalThemeSettings.current
    var correo by remember(viewModel) { mutableStateOf<String?>(null) }
    var rol by remember(viewModel) { mutableStateOf<String?>(null) }
    var dialog by remember { mutableStateOf<String?>(null) }
    val version = remember(context) { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() }
    LaunchedEffect(viewModel) {
        try {
            val user = withContext(Dispatchers.IO) { SessionManager(context).obtenerSesionGuardada()?.usuario }
            correo = user?.get("correo")?.takeIf { it.isJsonPrimitive }?.asString
            rol = user?.get("rol")?.takeIf { it.isJsonPrimitive }?.asString
        } catch (e: CancellationException) { throw e } catch (e: Exception) { correo = null; rol = null }
    }
    val activo = viewModel.monitoreando
    val syncText = when {
        sync.offline -> "Modo sin conexión"
        sync.trabajos.orEmpty().any { it.state == WorkInfo.State.RUNNING } -> "Sincronizando"
        sync.trabajos.orEmpty().any { it.state == WorkInfo.State.FAILED } -> "Fallo registrado"
        sync.pendientes == null || sync.trabajos == null -> "Consultando estado"
        sync.pendientes != 0 -> "${sync.pendientes} eventos pendientes"
        else -> "Sin eventos pendientes"
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        MonitorHeader(onBack, sync, onAlerts, {}, "Perfil y ajustes", "Configura tu experiencia en NarcoAlert", "user")
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            ProfileCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(60.dp).background(c.primary.copy(alpha=.13f), CircleShape), contentAlignment=Alignment.Center) { MonitorGlyph("user",c.primary,Modifier.size(36.dp)) }
                    Column(Modifier.weight(1f), verticalArrangement=Arrangement.spacedBy(4.dp)) {
                        Text(nombre,fontFamily=profileHead,fontSize=18.sp,color=c.onSurface)
                        Text(correo ?: "Correo no disponible",fontFamily=profileBody,fontSize=13.sp,color=c.onSurfaceVariant)
                        Surface(color=c.primary.copy(alpha=.10f),shape=CircleShape) { Text(when(rol){"ADMIN"->"Administrador";"USUARIO"->"Usuario";else->rol ?: "Rol no disponible"},Modifier.padding(horizontal=10.dp,vertical=4.dp),fontFamily=profileBody,fontSize=11.sp,color=c.primary) }
                    }
                }
            }
            ProfileHeading("Apariencia", "Selecciona el tema de la aplicación")
            Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                ThemeTile("Claro",false,!dark,Modifier.weight(1f)) { setDark(false) }
                ThemeTile("Oscuro",true,dark,Modifier.weight(1f)) { setDark(true) }
            }
            ProfileHeading("Monitoreo y avisos", "Configura los avisos del detector ocular")
            ProfileCard {
                ProfileSwitch("sound","Sonido","Aviso audible ante una alerta",viewModel.sonidoHabilitado,!activo,viewModel::establecerSonidoHabilitado)
                HorizontalDivider(color=c.outlineVariant)
                ProfileSwitch("vibrate","Vibración",if(vibradorDisponible) "Aviso por vibración ante una alerta" else "No disponible en este dispositivo",viewModel.vibracionHabilitada && vibradorDisponible,!activo && vibradorDisponible,viewModel::establecerVibracionHabilitada)
                HorizontalDivider(color=c.outlineVariant)
                ProfileLink("target","Calibración del detector","Ajusta el umbral ocular únicamente en reposo",onMonitor)
                Text(if(activo) "Detén el monitoreo para cambiar los avisos." else "Desactivar avisos puede impedir que percibas una alerta.",fontFamily=profileBody,fontSize=11.sp,color=c.onSurfaceVariant)
            }
            ProfileHeading("Sincronización", "Estado de conexión y actualización de datos")
            ProfileCard { ProfileLink("refresh","Sincronización de datos",syncText,{dialog="sync"}) }
            ProfileHeading("Preferencias de cuenta", "Opciones generales de tu cuenta")
            ProfileCard { ProfileLink("clipboard","Preferencias generales","Tema local y tema de la cuenta",{dialog="prefs"}) }
            ProfileHeading("Privacidad y seguridad", "Información sobre el manejo de tus datos")
            ProfileCard {
                ProfileLink("shield","Protección de datos","Cómo se protege tu información",{dialog="privacy"})
                HorizontalDivider(color=c.outlineVariant)
                ProfileLink("info","Acerca de NarcoAlert",version?.let { "Versión $it · Monitoreo ocular" } ?: "Monitoreo ocular",{dialog="about"})
            }
            Surface(shape=profileShape,color=c.error.copy(alpha=.09f),modifier=Modifier.fillMaxWidth()) {
                Box(Modifier.padding(horizontal=12.dp,vertical=4.dp)) { ProfileLink("logout","Cerrar sesión","Finaliza tu sesión en este dispositivo",onSalir,c.error) }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
    if(dialog != null) {
        val title = when(dialog){"sync"->"Sincronización";"prefs"->"Preferencias de cuenta";"privacy"->"Protección de datos";else->"Acerca de NarcoAlert"}
        val glyph = when(dialog) { "sync" -> "refresh"; "prefs" -> "clipboard"; "privacy" -> "shield"; else -> "info" }
        Dialog(onDismissRequest={dialog=null}) {
            Surface(shape=RoundedCornerShape(26.dp), color=c.surface, modifier=Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp).verticalScroll(rememberScrollState()), verticalArrangement=Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                        ProfileIcon(glyph,c.primary)
                        Text(title,Modifier.weight(1f),fontFamily=profileHead,fontSize=19.sp,color=c.onSurface)
                        IconButton(onClick={dialog=null}) { Text("×",fontSize=26.sp,color=c.onSurfaceVariant) }
                    }
                    when(dialog) {
                        "sync" -> {
                            val tint=if(sync.offline || sync.trabajos.orEmpty().any { it.state == WorkInfo.State.FAILED }) c.error else c.primary
                            Surface(shape=profileShape,color=lerp(c.surface,tint,.10f)) {
                                Row(Modifier.fillMaxWidth().padding(14.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                                    ProfileGlyph("refresh",tint,Modifier.size(28.dp))
                                    Text(syncText,fontFamily=profileHead,fontSize=15.sp,color=tint)
                                }
                            }
                            ProfileFact("Servidor",if(sync.offline) "Sin conexión" else "Disponible en la última verificación")
                            HorizontalDivider(color=c.outlineVariant)
                            ProfileFact("Eventos pendientes",sync.pendientes?.toString() ?: "No verificado")
                            ProfileNotice("Este estado no indica si el monitoreo ocular está activo.")
                        }
                        "prefs" -> { IotPanel("preferencias") }
                        "privacy" -> {
                            ProfileNotice("El historial local utiliza almacenamiento cifrado y la sesión se protege mediante Android Keystore.")
                            ProfileNotice("Los archivos CSV exportados no están cifrados. Guárdalos en un lugar privado.")
                            ProfileNotice("La protección de datos no sustituye las medidas de seguridad del dispositivo.")
                        }
                        else -> {
                            ProfileFact("NarcoAlert","Prototipo universitario")
                            ProfileFact("Versión instalada",version ?: "No disponible")
                            ProfileNotice("Sistema de apoyo basado en el análisis ocular. No constituye un diagnóstico médico ni garantiza la detección de episodios.")
                        }
                    }
                    Button(onClick={dialog=null},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),shape=RoundedCornerShape(14.dp)) { Text("Entendido",fontFamily=profileBody,fontWeight=FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable private fun ProfileHeading(title:String, subtitle:String) {
    Column(verticalArrangement=Arrangement.spacedBy(2.dp)) { Text(title,fontFamily=profileHead,fontSize=19.sp,color=MaterialTheme.colorScheme.onBackground); Text(subtitle,fontFamily=profileBody,fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant) }
}
@Composable private fun ProfileCard(content:@Composable ColumnScope.()->Unit) {
    Surface(modifier=Modifier.fillMaxWidth(),shape=profileShape,color=MaterialTheme.colorScheme.surface,shadowElevation=2.dp) { Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp),content=content) }
}
@Composable private fun ThemeTile(label:String, night:Boolean, selected:Boolean, modifier:Modifier, action:()->Unit) {
    val c=MaterialTheme.colorScheme
    Surface(onClick=action, modifier=modifier.heightIn(min=112.dp).semantics { this.selected=selected; role=Role.RadioButton }, shape=profileShape,
        color=if(selected) lerp(c.surface,c.primary,.10f) else c.surface,
        border=BorderStroke(if(selected) 2.dp else 1.dp,if(selected)c.primary else c.outlineVariant),shadowElevation=0.dp) {
        Box(Modifier.padding(12.dp)) {
            Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(5.dp)) {
                ProfileGlyph(if(night) "moon" else "sun",if(selected)c.primary else c.onSurfaceVariant,Modifier.size(32.dp))
                Text(label,fontFamily=profileHead,fontSize=16.sp,color=c.onSurface)
                Text(if(selected) "Seleccionado" else "Elegir tema",fontFamily=profileBody,fontSize=11.sp,color=if(selected)c.primary else c.onSurfaceVariant)
            }
            if(selected) MonitorGlyph("check",c.primary,Modifier.align(Alignment.TopEnd).size(18.dp))
        }
    }
}
@Composable private fun ProfileIcon(kind:String,tint:Color) { Box(Modifier.size(42.dp).background(tint.copy(alpha=.10f),RoundedCornerShape(12.dp)),contentAlignment=Alignment.Center){ProfileGlyph(kind,tint,Modifier.size(26.dp))} }
@Composable private fun ProfileLink(kind:String,title:String,subtitle:String,action:()->Unit,tint:Color=MaterialTheme.colorScheme.primary) {
    Row(Modifier.fillMaxWidth().heightIn(min=56.dp).clickable(role=Role.Button,onClick=action).padding(vertical=4.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        ProfileIcon(kind,tint); Column(Modifier.weight(1f)){Text(title,fontFamily=profileBody,fontWeight=FontWeight.Bold,fontSize=14.sp,color=if(kind=="logout")tint else MaterialTheme.colorScheme.onSurface);Text(subtitle,fontFamily=profileBody,fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}; Text("›",fontSize=24.sp,color=tint)
    }
}
@Composable private fun ProfileSwitch(kind:String,title:String,subtitle:String,checked:Boolean,enabled:Boolean,change:(Boolean)->Unit) {
    val c=MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().heightIn(min=56.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        ProfileIcon(kind,c.primary); Column(Modifier.weight(1f)){Text(title,fontFamily=profileBody,fontWeight=FontWeight.Bold,fontSize=14.sp,color=c.onSurface);Text(subtitle,fontFamily=profileBody,fontSize=12.sp,color=c.onSurfaceVariant)}; Switch(checked,change,enabled=enabled,modifier=Modifier.semantics { contentDescription=title })
    }
}
@Composable private fun ProfileGlyph(kind:String,tint:Color,modifier:Modifier) {
    if(kind !in listOf("sun","moon","shield","info","logout")){MonitorGlyph(kind,tint,modifier);return}
    Canvas(modifier) {
        val w=size.width; val h=size.height; val stroke=Stroke(2.dp.toPx())
        fun line(vararg points:Pair<Float,Float>){drawPath(Path().apply{moveTo(points[0].first*w,points[0].second*h);points.drop(1).forEach{lineTo(it.first*w,it.second*h)}},tint,style=stroke)}
        when(kind){
            "sun"->{drawCircle(tint,w*.23f,style=stroke); for(i in 0..7){val a=i*Math.PI/4; val x=kotlin.math.cos(a).toFloat();val y=kotlin.math.sin(a).toFloat();drawLine(tint,Offset(w*(.5f+x*.33f),h*(.5f+y*.33f)),Offset(w*(.5f+x*.46f),h*(.5f+y*.46f)),2.dp.toPx())}}
            "moon"->drawPath(Path().apply{moveTo(w*.55f,h*.08f);cubicTo(w*.02f,h*.06f,w*.01f,h*.9f,w*.57f,h*.92f);quadraticBezierTo(w*.85f,h*.92f,w*.94f,h*.65f);cubicTo(w*.5f,h*.78f,w*.25f,h*.35f,w*.55f,h*.08f);close()},tint,style=stroke)
            "shield"->{line(.5f to .08f,.88f to .23f,.82f to .65f,.5f to .93f,.18f to .65f,.12f to .23f,.5f to .08f);line(.3f to .49f,.45f to .64f,.72f to .36f)}
            "info"->{drawCircle(tint,w*.4f,style=stroke);drawCircle(tint,w*.045f,Offset(w*.5f,h*.28f));line(.5f to .43f,.5f to .73f)}
            "logout"->{line(.55f to .12f,.12f to .12f,.12f to .88f,.55f to .88f);line(.36f to .5f,.91f to .5f,.7f to .29f);line(.91f to .5f,.7f to .71f)}
        }
    }
}

@Composable internal fun ProfileFact(label:String,value:String) {
    val c=MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(4.dp)) {
        Text(label,fontFamily=profileBody,fontSize=12.sp,color=c.onSurfaceVariant)
        Text(value,fontFamily=profileBody,fontWeight=FontWeight.Bold,fontSize=15.sp,color=c.onSurface)
    }
}
@Composable internal fun ProfileNotice(message:String) {
    val c=MaterialTheme.colorScheme
    Surface(shape=RoundedCornerShape(14.dp),color=lerp(c.surface,c.primary,.06f)) {
        Row(Modifier.fillMaxWidth().padding(12.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            ProfileGlyph("info",c.primary,Modifier.size(20.dp))
            Text(message,Modifier.weight(1f),fontFamily=profileBody,fontSize=12.sp,color=c.onSurfaceVariant)
        }
    }
}
@Composable internal fun ProfileThemeSummary(label:String,theme:String?) {
    val c=MaterialTheme.colorScheme
    Surface(shape=RoundedCornerShape(14.dp),color=lerp(c.surface,c.primary,.08f),modifier=Modifier.fillMaxWidth()) {
        Column(Modifier.padding(10.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(6.dp)) {
            ProfileGlyph(when(theme){"CLARO"->"sun";"OSCURO"->"moon";else->"info"},c.primary,Modifier.size(26.dp))
            Text(label,fontFamily=profileBody,fontSize=11.sp,color=c.onSurfaceVariant)
            Text(when(theme){"CLARO"->"Claro";"OSCURO"->"Oscuro";else->"No verificado"},fontFamily=profileHead,fontSize=13.sp,color=c.onSurface)
        }
    }
}
