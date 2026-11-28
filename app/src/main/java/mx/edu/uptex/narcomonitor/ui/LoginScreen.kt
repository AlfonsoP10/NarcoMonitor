package mx.edu.uptex.narcomonitor.ui

import mx.edu.uptex.narcomonitor.ui.theme.*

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

private val VerdePrincipal: Color @Composable get() = IdentidadNarco
private val VerdeOscuro: Color @Composable get() = IdentidadNarco
private val FondoPantalla: Color @Composable get() = FondoNarco

@Composable
fun LoginScreen(
    authViewModel: AuthViewModel = viewModel()
) {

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
                .background(FondoPantalla),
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(FondoPantalla)
            .safeDrawingPadding()
            .imePadding(),
        contentAlignment = Alignment.Center
    ) {

        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),

            horizontalAlignment =
                Alignment.CenterHorizontally
        ) {

            // Identidad visual

            Surface(
                modifier = Modifier.size(72.dp),
                shape = RoundedCornerShape(22.dp),
                color = VerdePrincipal
            ) {

                Box(
                    contentAlignment = Alignment.Center
                ) {

                    Text(
                        text = "NM",
                        color = FondoNarco,
                        style = MaterialTheme
                            .typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            Text(
                text = "NarcoAlert IoT",
                style = MaterialTheme
                    .typography.headlineLarge,
                color = VerdeOscuro,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(4.dp))

            Text(
                text = "Monitoreo de somnolencia",
                color = VerdeOscuro,
                style = MaterialTheme
                    .typography.bodyMedium
            )

            Spacer(Modifier.height(28.dp))

            // Formulario de autenticación

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = SuperficieNarco,
                    contentColor = TextoNarco
                ),
                elevation = CardDefaults.cardElevation(
                    defaultElevation = 3.dp
                )
            ) {

                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement =
                        Arrangement.spacedBy(16.dp)
                ) {

                    Text(
                        text = if (registro)
                            "Crear cuenta"
                        else
                            "Bienvenido",

                        style = MaterialTheme
                            .typography.headlineSmall,

                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        text = if (registro)
                            "Completa tus datos para registrarte."
                        else
                            "Inicia sesión para acceder a tu cuenta.",

                        style = MaterialTheme
                            .typography.bodyMedium,

                        color = SecundarioNarco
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
                            shape = RoundedCornerShape(12.dp),
                            colors = coloresCampos()
                        )
                    }

                    OutlinedTextField(
                        value = correo,
                        onValueChange = {
                            correo = it
                        },
                        label = {
                            Text("Correo electrónico")
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !estado.cargando,
                        singleLine = true,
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

                        shape = RoundedCornerShape(12.dp),

                        colors = ButtonDefaults.buttonColors(
                            containerColor = VerdePrincipal,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {

                        if (estado.cargando) {

                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )

                            Spacer(Modifier.width(12.dp))

                            Text("Procesando...")

                        } else {

                            Text(
                                text = if (registro)
                                    "Registrarme"
                                else
                                    "Iniciar sesión",

                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    // Cambiar entre login y registro

                    TextButton(
                        onClick = {

                            registro = !registro

                            nombre = ""
                            password = ""
                            confirmacion = ""
                            mostrarPassword = false
                            mostrarConfirmacion = false

                            authViewModel.limpiarMensajes()
                        },

                        modifier = Modifier.fillMaxWidth(),

                        enabled = !estado.cargando,

                        colors = ButtonDefaults.textButtonColors(
                            contentColor = VerdeOscuro
                        )
                    ) {

                        Text(
                            text = if (registro)
                                "Ya tengo cuenta · Iniciar sesión"
                            else
                                "¿No tienes cuenta? Crear cuenta",

                            textAlign = TextAlign.Center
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

            Text(
                text = "Utiliza la misma cuenta de la plataforma web.",
                color = VerdeOscuro,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = "NarcoAlert IoT · Acceso personal",
                color = SecundarioNarco,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center
            )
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

        visualTransformation = if (visible)
            VisualTransformation.None
        else
            PasswordVisualTransformation(),

        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password
        ),

        trailingIcon = {

            TextButton(
                onClick = onCambiarVisibilidad,
                enabled = habilitado,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = VerdeOscuro
                )
            ) {

                Text(
                    text = if (visible)
                        "Ocultar"
                    else
                        "Ver",

                    style = MaterialTheme.typography.labelMedium
                )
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
        cursorColor = VerdePrincipal
    )
