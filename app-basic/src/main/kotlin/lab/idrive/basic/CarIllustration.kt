package lab.idrive.basic

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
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
            .aspectRatio(DRIVE_CAR_ASPECT)
            .clip(shape)
            .background(Color(0xFF101828)),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.radialGradient(listOf(accent.copy(alpha = 0.38f), Color(0xFF101828)))),
        )
        Image(
            painter = painterResource(R.drawable.drive_car_front),
            contentDescription = stringResource(R.string.drive_car_content_description),
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit,
            colorFilter = ColorFilter.tint(accent, BlendMode.SrcIn),
        )
    }
}

/** Matches [R.drawable.drive_car_front] (`docs/basic/drive_car_front_source.png`). */
private const val DRIVE_CAR_ASPECT = 746f / 488f