package mx.edu.uptex.narcomonitor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import mx.edu.uptex.narcomonitor.ui.NarcoMonitorScreen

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
