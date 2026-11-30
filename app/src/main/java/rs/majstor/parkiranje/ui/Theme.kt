package rs.majstor.parkiranje.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val SerbianBlue = Color(0xFF0C4076)
val SerbianRed = Color(0xFFC6363C)
val PlateBlue = Color(0xFF003399)

private val Light = lightColorScheme(
    primary = SerbianBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E3FF),
    onPrimaryContainer = Color(0xFF001B3E),
    secondary = SerbianRed,
    onSecondary = Color.White,
    background = Color(0xFFF4F6FA),
    surface = Color(0xFFF4F6FA),
    surfaceContainer = Color.White,
    surfaceContainerLow = Color.White,
)

private val Dark = darkColorScheme(
    primary = Color(0xFFA9C7FF),
    onPrimary = Color(0xFF003063),
    primaryContainer = Color(0xFF1B4A85),
    onPrimaryContainer = Color(0xFFD6E3FF),
    secondary = Color(0xFFFFB3B0),
)

@Composable
fun ParkingTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}
