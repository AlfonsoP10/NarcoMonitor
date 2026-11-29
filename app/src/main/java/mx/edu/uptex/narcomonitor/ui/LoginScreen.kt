package mx.edu.uptex.narcomonitor.ui

import android.app.Activity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowCompat
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import mx.edu.uptex.narcomonitor.R
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import mx.edu.uptex.narcomonitor.viewmodel.AuthViewModel

private val VerdePrincipal = Color(0xFF25E4D8)
private val VerdeOscuro = VerdePrincipal
private val FondoPantalla = Color(0xFF061C2B)
private val SuperficieNarco = Color(0xFF143343)
private val TextoNarco = Color(0xFFF4FAFF)
private val SecundarioNarco = Color(0xFFB6CEDD)
private val AlertaFondoNarco = Color(0xFF502530)
private val ErrorTextoNarco = Color(0xFFFFC4C9)
private val ExitoNarco = Color(0xFF8CF5D5)

private val MarcaFuente = FontFamily(Font(R.font.narco_montserrat_bold, FontWeight.Bold))
private val CuerpoFuente = FontFamily(Font(R.font.narco_inter_regular), Font(R.font.narco_inter_bold, FontWeight.Bold))

@Composable
fun LoginScreen(
    authViewModel: AuthViewModel = viewModel()
) {

    val activity = LocalContext.current as? Activity
    DisposableEffect(activity) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        val oldStatus = window?.statusBarColor
        val oldNav = window?.navigationBarColor
        val oldLightStatus = controller?.isAppearanceLightStatusBars
        val oldLightNav = controller?.isAppearanceLightNavigationBars
        window?.statusBarColor = FondoPantalla.toArgb()
        window?.navigationBarColor = FondoPantalla.toArgb()
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            if (oldStatus != null) window?.statusBarColor = oldStatus
            if (oldNav != null) window?.navigationBarColor = oldNav
            if (oldLightStatus != null) controller?.isAppearanceLightStatusBars = oldLightStatus
            if (oldLightNav != null) controller?.isAppearanceLightNavigationBars = oldLightNav
        }
    }
    val estado by authViewModel.uiState.collectAsState()

    var registro by rememberSaveable {
        mutableStateOf(false)
    }

    var nombre by rememberSaveable {
        mutableStateOf("")
    }

    var correo by rememberSaveable {
        mutableStateOf("")
    }

    var password by remember {
        mutableStateOf("")
    }

    var confirmacion by remember {
        mutableStateOf("")
    }

    var mostrarPassword by remember {
        mutableStateOf(false)
    }

    var mostrarConfirmacion by remember {
        mutableStateOf(false)
    }

    LaunchedEffect(estado.mensaje, estado.autenticado) {

        if (
            estado.mensaje ==
            "Cuenta creada. Ahora inicia sesión."
        ) {
            registro = false
            nombre = ""
            password = ""
            confirmacion = ""
            mostrarPassword = false
            mostrarConfirmacion = false
        }

        if (estado.autenticado) {
            password = ""
            confirmacion = ""
        }
    }

    if (estado.verificandoSesion) {

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF073747), FondoPantalla, Color(0xFF063341)))),
            contentAlignment = Alignment.Center
        ) {

            Column(
                horizontalAlignment =
                    Alignment.CenterHorizontally
            ) {

                CircularProgressIndicator(
                    color = VerdePrincipal
                )

                Spacer(Modifier.height(16.dp))

                Text(
                    text = "Verificando sesión...",
                    color = VerdeOscuro
                )
            }
        }

        return
    }

    ProvideTextStyle(MaterialTheme.typography.bodyMedium.copy(fontFamily = CuerpoFuente)) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF073747), FondoPantalla, Color(0xFF063341))))
            .safeDrawingPadding()
            .imePadding(),
        contentAlignment = Alignment.Center
    ) {

        OndasAcceso(Modifier.matchParentSize())
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 26.dp, vertical = 18.dp),

            horizontalAlignment =
                Alignment.CenterHorizontally
        ) {

            MarcaAcceso(Modifier.size(104.dp))
            Spacer(Modifier.height(8.dp))
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = TextoNarco)) { append("Narco") }
                    withStyle(SpanStyle(color = VerdePrincipal)) { append("Alert") }
                },
                fontSize = 39.sp,
                fontFamily = MarcaFuente,
                fontStyle = FontStyle.Italic,
                fontWeight = FontWeight.Bold
            )
            Text("MONITOREO DE SOMNOLENCIA", color = SecundarioNarco,
                fontSize = 11.sp, letterSpacing = 2.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(32.dp))

            // Formulario de autenticación

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color.Transparent,
                    contentColor = TextoNarco
                ),
                elevation = CardDefaults.cardElevation(
                    defaultElevation = 0.dp
                )
            ) {

                Column(
                    modifier = Modifier.padding(horizontal = 0.dp, vertical = 8.dp),
                    verticalArrangement =
                        Arrangement.spacedBy(12.dp)
                ) {

                    Text(
                        text = if (registro)
                            "Crear cuenta"
                        else
                            "Bienvenido",

                        style = MaterialTheme
                            .typography.headlineSmall,

                        fontWeight = FontWeight.Bold,
                        color = TextoNarco,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                        fontSize = 32.sp,
                        fontFamily = MarcaFuente
                    )

                    Text(
                        text = if (registro)
                            "Completa tus datos para registrarte."
                        else
                            "Inicia sesión para acceder a tu cuenta y comenzar el monitoreo.",

                        style = MaterialTheme
                            .typography.bodyMedium.copy(fontFamily = CuerpoFuente),

                        color = SecundarioNarco,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center
                    )

                    if (registro) {

                        OutlinedTextField(
                            value = nombre,
                            onValueChange = {
                                nombre = it
                            },
                            label = {
                                Text("Nombre completo")
                            },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !estado.cargando,
                            singleLine = true,
                        textStyle = LocalTextStyle.current.copy(fontFamily = CuerpoFuente, fontSize = 15.sp),
                            shape = RoundedCornerShape(12.dp),
                            colors = coloresCampos()
                        )
                    }

                    OutlinedTextField(
                        value = correo,
                        onValueChange = {
                            correo = it
                        },
                        label = { Text("Correo electrónico") },
                        leadingIcon = { IconoAcceso("correo") },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !estado.cargando,
                        singleLine = true,
                        textStyle = LocalTextStyle.current.copy(fontFamily = CuerpoFuente, fontSize = 15.sp),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email
                        ),
                        shape = RoundedCornerShape(12.dp),
                        colors = coloresCampos()
                    )

                    CampoPassword(
                        valor = password,
                        etiqueta = "Contraseña",
                        visible = mostrarPassword,
                        habilitado = !estado.cargando,
                        onValueChange = {
                            password = it
                        },
                        onCambiarVisibilidad = {
                            mostrarPassword = !mostrarPassword
                        }
                    )

                    if (registro) {

                        CampoPassword(
                            valor = confirmacion,
                            etiqueta = "Confirmar contraseña",
                            visible = mostrarConfirmacion,
                            habilitado = !estado.cargando,
                            onValueChange = {
                                confirmacion = it
                            },
                            onCambiarVisibilidad = {
                                mostrarConfirmacion =
                                    !mostrarConfirmacion
                            }
                        )

                        Text(
                            text = "Utiliza al menos 12 caracteres " +
                                    "y un máximo de 72 bytes.",
                            style = MaterialTheme
                                .typography.bodySmall,
                            color = SecundarioNarco
                        )
                    }

                    // Mensajes de error

                    estado.error?.let { error ->

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = AlertaFondoNarco,
                            shape = RoundedCornerShape(12.dp)
                        ) {

                            Text(
                                text = error,
                                modifier = Modifier.padding(12.dp),
                                color = ErrorTextoNarco,
                                style = MaterialTheme
                                    .typography.bodySmall
                            )
                        }
                    }

                    // Mensajes de confirmación

                    estado.mensaje?.let { mensaje ->

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = SuperficieNarco,
                            shape = RoundedCornerShape(12.dp)
                        ) {

                            Text(
                                text = mensaje,
                                modifier = Modifier.padding(12.dp),
                                color = ExitoNarco,
                                style = MaterialTheme
                                    .typography.bodySmall
                            )
                        }
                    }

                    // Botón principal

                    Button(
                        onClick = {

                            if (registro) {

                                authViewModel.registrarUsuario(
                                    nombre = nombre,
                                    correo = correo,
                                    password = password,
                                    confirmacion = confirmacion
                                )

                            } else {

                                authViewModel.iniciarSesion(
                                    correo = correo,
                                    password = password
                                )
                            }
                        },

                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp),

                        enabled = !estado.cargando,

                        shape = RoundedCornerShape(22.dp),
                        contentPadding = PaddingValues(0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Transparent,
                            contentColor = Color.White,
                            disabledContainerColor = Color(0xFF36515C),
                            disabledContentColor = TextoNarco
                        )
                    ) {

                        Row(Modifier.fillMaxWidth().heightIn(min = 54.dp)
                            .background(Brush.horizontalGradient(if (estado.cargando)
                                listOf(Color(0xFF36515C), Color(0xFF36515C))
                            else listOf(Color(0xFF087E79), Color(0xFF006B70))))
                            .padding(12.dp), horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically) {
                        if (estado.cargando) {

                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = TextoNarco,
                                strokeWidth = 2.dp
                            )

                            Spacer(Modifier.width(12.dp))

                            Text("Procesando...")

                        } else {

                            IconoAcceso(if (registro) "usuario" else "entrar", Color.White)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = if (registro)
                                    "Registrarme"
                                else
                                    "Iniciar sesión",

                                fontWeight = FontWeight.Bold, fontFamily = CuerpoFuente, fontSize = 17.sp
                            )
                        }
                    }

                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        HorizontalDivider(Modifier.weight(1f), color = Color(0xFF547A8B))
                        Text("o", Modifier.padding(horizontal = 14.dp), color = SecundarioNarco)
                        HorizontalDivider(Modifier.weight(1f), color = Color(0xFF547A8B))
                    }
                    // Cambiar entre login y registro

                    OutlinedButton(
                        onClick = {

                            registro = !registro

                            nombre = ""
                            password = ""
                            confirmacion = ""
                            mostrarPassword = false
                            mostrarConfirmacion = false

                            authViewModel.limpiarMensajes()
                        },

                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),

                        enabled = !estado.cargando,

                        shape = RoundedCornerShape(22.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF7199AC)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TextoNarco)
                    ) {

                        IconoAcceso(if (registro) "entrar" else "usuario", Color.White)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (registro)
                                "Ya tengo cuenta · Iniciar sesión"
                            else
                                "Crear cuenta",

                            textAlign = TextAlign.Center, fontFamily = CuerpoFuente, fontWeight = FontWeight.Bold, fontSize = 16.sp
                        )
                    }

                    if (!registro && estado.error != null) {

                        TextButton(
                            onClick = {
                                authViewModel.verificarSesion()
                            },
                            enabled = !estado.cargando,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = VerdeOscuro
                            )
                        ) {
                            Text("Verificar sesión guardada")
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                IconoAcceso("escudo", VerdePrincipal, 34)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Tus datos están protegidos", color = TextoNarco, fontFamily = CuerpoFuente, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text("Cifrado local y acceso autenticado", color = Color(0xFF79B7D0), fontFamily = CuerpoFuente, fontSize = 12.sp)
                }
            }
        }
    }
    }
}

@Composable
private fun CampoPassword(
    valor: String,
    etiqueta: String,
    visible: Boolean,
    habilitado: Boolean,
    onValueChange: (String) -> Unit,
    onCambiarVisibilidad: () -> Unit
) {

    OutlinedTextField(
        value = valor,
        onValueChange = onValueChange,

        label = {
            Text(etiqueta)
        },

        modifier = Modifier.fillMaxWidth(),

        enabled = habilitado,

        singleLine = true,
                        textStyle = LocalTextStyle.current.copy(fontFamily = CuerpoFuente, fontSize = 15.sp),

        visualTransformation = if (visible)
            VisualTransformation.None
        else
            PasswordVisualTransformation(),

        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password
        ),

        leadingIcon = { IconoAcceso("clave") },
        trailingIcon = {

            IconButton(onClick = onCambiarVisibilidad, enabled = habilitado,
                modifier = Modifier.semantics { contentDescription = if (visible) "Ocultar contraseña" else "Mostrar contraseña" }) {
                IconoAcceso(if (visible) "ojo" else "ojo_cerrado")
            }
        },

        shape = RoundedCornerShape(12.dp),

        colors = coloresCampos()
    )
}

@Composable
private fun coloresCampos() =
    OutlinedTextFieldDefaults.colors(
        focusedBorderColor = VerdePrincipal,
        unfocusedBorderColor = SecundarioNarco,
        focusedLabelColor = VerdeOscuro,
        unfocusedLabelColor = SecundarioNarco,
        focusedTextColor = TextoNarco,
        unfocusedTextColor = TextoNarco,
        cursorColor = VerdePrincipal,
        focusedContainerColor = SuperficieNarco,
        unfocusedContainerColor = SuperficieNarco,
        disabledContainerColor = SuperficieNarco
    )

@Composable
private fun MarcaAcceso(modifier: Modifier) {
    Canvas(modifier) {
        val u = size.minDimension / 100f
        fun p(x: Float, y: Float) = Offset(x*u,y*u)
        val c = VerdePrincipal
        val eye = Path().apply { moveTo(7*u,50*u); quadraticBezierTo(50*u,8*u,93*u,50*u); quadraticBezierTo(50*u,92*u,7*u,50*u); close() }
        drawPath(eye,c,style=Stroke(5.2f*u, cap = StrokeCap.Round, join = StrokeJoin.Round))
        val pulse = Path().apply { moveTo(24*u,50*u); lineTo(39*u,50*u); lineTo(45*u,40*u); lineTo(51*u,65*u); lineTo(57*u,33*u); lineTo(63*u,50*u); lineTo(76*u,50*u) }
        drawPath(pulse,c,style=Stroke(3.8f*u, cap = StrokeCap.Round, join = StrokeJoin.Round))
        for (x in listOf(4f,96f)) for (y in listOf(4f,96f)) {
            drawLine(c,p(x,y),p(x + if(x<50) 15f else -15f,y),4.5f*u, cap = StrokeCap.Round)
            drawLine(c,p(x,y),p(x,y + if(y<50) 15f else -15f),4.5f*u, cap = StrokeCap.Round)
        }
    }
}
@Composable
private fun OndasAcceso(modifier: Modifier) {
    Canvas(modifier) {
        val w=size.width; val h=size.height
        for (base in listOf(.32f,.96f)) {
            val wave=Path().apply { moveTo(0f,h*base); cubicTo(w*.36f,h*(base-.10f),w*.43f,h*(base+.11f),w,h*(base-.055f)) }
            val fill=Path().apply { addPath(wave); lineTo(w,h*(base+.13f)); cubicTo(w*.45f,h*(base+.18f),w*.25f,h*(base-.02f),0f,h*(base+.04f)); close() }
            drawPath(fill, Brush.verticalGradient(listOf(Color(0xFF0BCFC9).copy(alpha=.25f), Color.Transparent), startY=h*(base-.08f), endY=h*(base+.14f)))
            for (i in 24 downTo 1) drawPath(wave, VerdePrincipal.copy(alpha=.012f), style=Stroke(i.dp.toPx()))
            drawPath(wave, VerdePrincipal.copy(alpha=.8f), style=Stroke(1.2.dp.toPx()))
        }
    }
}
@Composable
private fun IconoAcceso(tipo: String, c: Color = SecundarioNarco, tam: Int = 23) {
    Canvas(Modifier.size(tam.dp)) {
        val w=size.width; val h=size.height
        fun trazo(vararg pts: Pair<Float,Float>) {
            val path = Path().apply { moveTo(pts[0].first*w,pts[0].second*h); pts.drop(1).forEach { lineTo(it.first*w,it.second*h) } }
            drawPath(path,c,style=Stroke(1.8.dp.toPx(),cap=StrokeCap.Round,join=StrokeJoin.Round))
        }
        if (tipo == "escudo") {
            val path = Path().apply { moveTo(w*.5f,h*.06f); quadraticBezierTo(w*.72f,h*.2f,w*.9f,h*.22f); lineTo(w*.86f,h*.58f); quadraticBezierTo(w*.82f,h*.8f,w*.5f,h*.95f); quadraticBezierTo(w*.18f,h*.8f,w*.14f,h*.58f); lineTo(w*.1f,h*.22f); quadraticBezierTo(w*.28f,h*.2f,w*.5f,h*.06f); close() }
            drawPath(path,c,style=Stroke(2.dp.toPx(),join=StrokeJoin.Round)); trazo(.29f to .5f,.45f to .65f,.72f to .37f)
        } else if (tipo == "entrar") {
            trazo(.58f to .12f,.9f to .12f,.9f to .88f,.58f to .88f); trazo(.08f to .5f,.65f to .5f); trazo(.43f to .28f,.65f to .5f,.43f to .72f)
        } else if (tipo == "usuario") {
            drawCircle(c,w*.18f,Offset(w*.36f,h*.28f),style=Stroke(1.8.dp.toPx())); drawArc(c,180f,180f,false,Offset(w*.06f,h*.52f),androidx.compose.ui.geometry.Size(w*.6f,h*.55f),style=Stroke(1.8.dp.toPx())); trazo(.82f to .34f,.82f to .66f); trazo(.66f to .5f,.98f to .5f)
        } else if (tipo.startsWith("ojo")) {
            val eye=Path().apply { moveTo(w*.06f,h*.5f); quadraticBezierTo(w*.5f,h*.05f,w*.94f,h*.5f); quadraticBezierTo(w*.5f,h*.95f,w*.06f,h*.5f); close() }; drawPath(eye,c,style=Stroke(1.8.dp.toPx())); drawCircle(c,w*.13f,Offset(w*.5f,h*.5f),style=Stroke(1.8.dp.toPx())); if(tipo=="ojo_cerrado") trazo(.12f to .12f,.88f to .88f)
        } else if(tipo=="correo") {
            drawRoundRect(c,Offset(w*.08f,h*.20f),androidx.compose.ui.geometry.Size(w*.84f,h*.60f),androidx.compose.ui.geometry.CornerRadius(w*.08f),style=Stroke(1.6.dp.toPx()))
            drawLine(c,Offset(w*.10f,h*.25f),Offset(w*.50f,h*.53f),1.6.dp.toPx())
            drawLine(c,Offset(w*.50f,h*.53f),Offset(w*.90f,h*.25f),1.6.dp.toPx())
        } else {
            drawArc(c,180f,180f,false,Offset(w*.25f,h*.05f),androidx.compose.ui.geometry.Size(w*.50f,h*.65f),style=Stroke(1.6.dp.toPx()))
            drawRoundRect(c,Offset(w*.12f,h*.43f),androidx.compose.ui.geometry.Size(w*.76f,h*.48f),androidx.compose.ui.geometry.CornerRadius(w*.08f),style=Stroke(1.6.dp.toPx()))
            drawCircle(c,w*.07f,Offset(w*.5f,h*.66f))
        }
    }
}
