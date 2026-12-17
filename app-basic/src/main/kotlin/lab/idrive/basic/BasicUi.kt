package lab.idrive.basic

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val BasicLiveGreen = Color(0xFF52F3B7)
val BasicNeedlePurple = Color(0xFFB6A3FF)
val BasicActionPurple = Color(0xFF4A3D6E)

@Composable
fun basicCardColor(): Color {
    return if (isSystemInDarkTheme()) {
        Color(0xFF141C28)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
    }
}

@Composable
fun BasicCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier,
        shape = RoundedCornerShape(22.dp),
        color = basicCardColor(),
        content = content,
    )
}