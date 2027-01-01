package lab.idrive.basic.navi

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import lab.idrive.domain.CarPosition
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style

private const val STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"

@Composable
fun NaviMapView(
    position: CarPosition?,
    destination: LatLng?,
    path: List<LatLng>,
    bearingUp: Boolean,
    recenterTick: Int,
    modifier: Modifier = Modifier,
    onLongPress: (LatLng) -> Unit,
) {
    val context = LocalContext.current
    remember { MapLibre.getInstance(context) }
    val mapView = remember { MapView(context) }
    var appliedRecenter by remember { mutableIntStateOf(-1) }
    DisposableEffect(mapView) {
        mapView.onCreate(null)
        mapView.onStart()
        onDispose {
            mapView.onStop()
            mapView.onDestroy()
        }
    }
    AndroidView(
        factory = { mapView },
        modifier = modifier,
        update = { view ->
            view.getMapAsync { map ->
                if (map.style?.uri != STYLE_URL) {
                    map.setStyle(Style.Builder().fromUri(STYLE_URL))
                }
                val lat = position?.latitude
                val lon = position?.longitude
                if (lat != null && lon != null) {
                    val target = LatLng(lat, lon)
                    val bearing = if (bearingUp) (position.displayHeadingDeg ?: 0f).toDouble() else 0.0
                    val shouldMove = appliedRecenter != recenterTick
                    if (shouldMove) {
                        appliedRecenter = recenterTick
                        map.cameraPosition = CameraPosition.Builder()
                            .target(target)
                            .zoom(15.0)
                            .bearing(bearing)
                            .build()
                    }
                }
                map.uiSettings.isAttributionEnabled = true
                map.uiSettings.setAttributionMargins(8, 0, 0, 8)
                map.addOnMapLongClickListener { point ->
                    onLongPress(point)
                    true
                }
            }
        },
    )
}