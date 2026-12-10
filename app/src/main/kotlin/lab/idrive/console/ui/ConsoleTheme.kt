package lab.idrive.console.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Ink = Color(0xFF0B0E13)
val Panel = Color(0xFF12171F)
val PanelRaised = Color(0xFF1A212C)
val Line = Color(0xFF2A3442)
val Mist = Color(0xFF9AA6B5)
val Paper = Color(0xFFE7EDF5)
val Signal = Color(0xFF8EBCFF)
val Live = Color(0xFF3DDC97)
val Amber = Color(0xFFE6B325)
val Fault = Color(0xFFFF6B6B)

private val LabScheme = darkColorScheme(
    primary = Signal,
    onPrimary = Color(0xFF062044),
    primaryContainer = Color(0xFF1A3358),
    onPrimaryContainer = Color(0xFFD6E6FF),
    secondary = Live,
    onSecondary = Color(0xFF00331F),
    secondaryContainer = Color(0xFF0E3A2A),
    onSecondaryContainer = Color(0xFFB8F5D8),
    background = Ink,
    onBackground = Paper,
    surface = Panel,
    onSurface = Paper,
    surfaceVariant = PanelRaised,
    onSurfaceVariant = Mist,
    outline = Line,
    outlineVariant = Color(0xFF232C38),
    error = Fault,
    onError = Color(0xFF3B0508),
    errorContainer = Color(0xFF4A1518),
    onErrorContainer = Color(0xFFFFD5D5),
)

private val LabType = Typography(
    headlineSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 18.sp),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 1.2.sp,
    ),
)

@Composable
fun LabTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = LabScheme, typography = LabType, content = content)
}
