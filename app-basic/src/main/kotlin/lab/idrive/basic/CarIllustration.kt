package lab.idrive.basic

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

/** Front outline on the Fahrt tab; [accent] is theme green when authenticated. */
@Composable
fun CarIllustration(accent: Color) {
    val shape = RoundedCornerShape(30.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(DRIVE_CARD_ASPECT)
            .clip(shape)
            .background(Color(0xFF101828)),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.radialGradient(listOf(accent.copy(alpha = 0.38f), Color(0xFF101828)))),
        )
        Canvas(Modifier.fillMaxSize()) {
            val centerX = size.width / 2f
            val pivotY = size.height * 0.38f
            val unit = size.width / 320f
            repeat(3) { index ->
                val r = (24f + 17f * index) * unit
                drawArc(
                    accent.copy(alpha = 0.95f - index * 0.28f),
                    startAngle = 227f,
                    sweepAngle = 86f,
                    useCenter = false,
                    topLeft = Offset(centerX - r, pivotY - r),
                    size = Size(2 * r, 2 * r),
                    style = Stroke(width = 3f * unit, cap = StrokeCap.Round),
                )
            }
        }
        Image(
            painter = painterResource(R.drawable.drive_car_front),
            contentDescription = stringResource(R.string.drive_car_content_description),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(DRIVE_CAR_WIDTH_FRACTION)
                .padding(bottom = 12.dp)
                .aspectRatio(DRIVE_CAR_ASPECT),
            contentScale = ContentScale.Fit,
            colorFilter = ColorFilter.tint(accent, BlendMode.SrcIn),
        )
    }
}

/** Matches [R.drawable.drive_car_front] (`docs/basic/assets/drive_car_front_source.png`). */
private const val DRIVE_CAR_ASPECT = 746f / 488f

/** Taller card so connection arcs sit above a scaled-down front graphic. */
private const val DRIVE_CARD_ASPECT = 1.72f

private const val DRIVE_CAR_WIDTH_FRACTION = 0.68f