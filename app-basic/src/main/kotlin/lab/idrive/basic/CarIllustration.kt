package lab.idrive.basic

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp

@Composable
fun CarIllustration(accent: Color) {
    Canvas(Modifier.fillMaxWidth().aspectRatio(1.6f).clip(RoundedCornerShape(30.dp))) {
        drawRect(Color(0xFF101828))
        drawRect(Brush.radialGradient(listOf(accent.copy(alpha = 0.38f), Color(0xFF101828))))
        scale(size.width / 320f, pivot = Offset.Zero) {
            repeat(3) { index ->
                val r = 24f + 17f * index
                drawArc(
                    accent.copy(alpha = 0.95f - index * 0.28f), 227f, 86f, false,
                    Offset(160f - r, 76f - r), Size(2 * r, 2 * r),
                    style = Stroke(3f, cap = StrokeCap.Round)
                )
            }
            repeat(11) { index ->
                val x = (index - 5) * 48f
                drawLine(accent.copy(alpha = 0.12f), Offset(160f + x / 3, 139f), Offset(160f + x, 200f))
            }
            drawOval(accent.copy(alpha = 0.15f), Offset(60f, 140f), Size(200f, 19f))
            val body = Path().apply {
                moveTo(68f, 145f)
                quadraticTo(58f, 113f, 83f, 105f)
                lineTo(104f, 80f)
                cubicTo(114f, 69f, 206f, 69f, 216f, 80f)
                lineTo(237f, 105f)
                quadraticTo(262f, 113f, 252f, 145f)
                quadraticTo(160f, 151f, 68f, 145f)
                close()
            }
            drawPath(body, Color(0xFF101E31))
            drawPath(body, accent, style = Stroke(1.6f))
            drawLine(accent.copy(alpha = 0.5f), Offset(83f, 105f), Offset(237f, 105f))
            for (side in listOf(-1f, 1f)) {
                val outer = Offset(160f + side * 79f, 117f)
                val inner = Offset(160f + side * 36f, 122f)
                drawLine(accent.copy(alpha = 0.22f), outer, inner, 11f, StrokeCap.Round)
                drawLine(accent, outer, inner, 3f, StrokeCap.Round)
            }
        }
    }
}
