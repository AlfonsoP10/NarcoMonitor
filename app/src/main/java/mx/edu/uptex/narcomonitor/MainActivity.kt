package mx.edu.uptex.narcomonitor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme {
                NarcoMonitorScreen()
            }
        }
    }
}

@Composable
fun NarcoMonitorScreen() {

    var monitoreando by remember {
        mutableStateOf(false)
    }

    val fondo = Color(0xFF101827)
    val tarjeta = Color(0xFF1E293B)
    val verde = Color(0xFF4ADE80)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(fondo)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Spacer(modifier = Modifier.height(30.dp))

        Text(
            text = "NarcoMonitor",
            color = Color.White,
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = "Sistema inteligente de monitoreo",
            color = Color.LightGray,
            fontSize = 14.sp
        )

        Spacer(modifier = Modifier.height(35.dp))

        Card(
            colors = CardDefaults.cardColors(
                containerColor = tarjeta
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {

                Text(
                    text = "Estado del sistema",
                    color = Color.White,
                    fontSize = 20.sp
                )

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = if (monitoreando)
                        "MONITOREO SIMULADO"
                    else
                        "MONITOREO DETENIDO",
                    color = if (monitoreando)
                        verde
                    else
                        Color.LightGray,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "Eventos registrados: 0",
                    color = Color.White
                )

                Spacer(modifier = Modifier.height(25.dp))

                Button(
                    onClick = {
                        monitoreando = !monitoreando
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (monitoreando)
                            "Detener monitoreo"
                        else
                            "Iniciar monitoreo"
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(25.dp))

        Card(
            colors = CardDefaults.cardColors(
                containerColor = tarjeta
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Vista de cámara\nPróximamente",
                    color = Color.LightGray,
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "Prototipo universitario v0.1",
            color = Color.Gray,
            fontSize = 12.sp
        )
    }
}
