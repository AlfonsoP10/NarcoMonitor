package mx.edu.uptex.narcomonitor.ui.theme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import android.app.Activity
import androidx.core.view.WindowCompat
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext

val LocalThemeSettings = staticCompositionLocalOf<Pair<Boolean, (Boolean) -> Unit>> { false to {} }
@Composable
fun PersistentNarcoTheme(content: @Composable () -> Unit) {
    val prefs = LocalContext.current.applicationContext.getSharedPreferences("narco_appearance", 0)
    var dark by remember { mutableStateOf(prefs.getBoolean("dark", false)) }
    CompositionLocalProvider(LocalThemeSettings provides (dark to { value: Boolean ->
        dark = value
        prefs.edit().putBoolean("dark", value).apply()
    })) { NarcoMonitorTheme(darkTheme = dark, content = content) }
}
private val Light = lightColorScheme(
    primary = Color(0xFF0F766E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE0F2F1),
    onPrimaryContainer = Color(0xFF134E4A),
    background = Color(0xFFF5F7FA),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF172B3A),
    surfaceVariant = Color(0xFFE7EEF2),
    onSurfaceVariant = Color(0xFF526477),
    outline = Color(0xFF64748B),
    error = Color(0xFFB91C1C),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF991B1B),
    onBackground = Color(0xFF172B3A)
)
private val Dark = darkColorScheme(
    secondary = Color(0xFFB4C8D7),
    onSecondary = Color(0xFF102B39),
    secondaryContainer = Color(0xFF1B3949),
    onSecondaryContainer = Color(0xFFE0EDF5),
    tertiary = Color(0xFFC4B5FD),
    onTertiary = Color(0xFF302052),
    tertiaryContainer = Color(0xFF392D56),
    onTertiaryContainer = Color(0xFFE9DDFF),
    outlineVariant = Color(0xFF496575),
    surfaceTint = Color(0xFF5EEAD4),
    primary = Color(0xFF5EEAD4),
    onPrimary = Color(0xFF081C29),
    primaryContainer = Color(0xFF134E4A),
    onPrimaryContainer = Color(0xFFCCFBF1),
    background = Color(0xFF081C29),
    surface = Color(0xFF102B39),
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF1B3949),
    onSurfaceVariant = Color(0xFFB4C8D7),
    outline = Color(0xFFB4C8D7),
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
    onBackground = Color(0xFFF8FAFC)
)
@Composable
fun NarcoMonitorTheme(darkTheme: Boolean = false, dynamicColor: Boolean = false, content: @Composable () -> Unit) {
    val activity = LocalContext.current as? Activity
    SideEffect {
        activity?.window?.let { window ->
            val barColor = (if (darkTheme) Dark.background else Light.background).toArgb()
            window.statusBarColor = barColor
            window.navigationBarColor = barColor
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }
    MaterialTheme(colorScheme = if (darkTheme) Dark else Light, typography = Typography,
        shapes = Shapes(small = RoundedCornerShape(8.dp), medium = RoundedCornerShape(12.dp), large = RoundedCornerShape(16.dp)), content = content)
}
