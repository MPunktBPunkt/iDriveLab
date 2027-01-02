package lab.idrive.basic.navi

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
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
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

private const val STYLE_LIGHT = "https://tiles.openfreemap.org/styles/liberty"
private const val STYLE_DARK = "https://tiles.openfreemap.org/styles/dark"

@Composable
fun NaviMapView(
    position: CarPosition?,
    routeLine: List<Pair<Double, Double>>,
    sessionPath: List<LatLng>,
    bearingUp: Boolean,
    darkStyle: Boolean,
    recenterTick: Int,
    modifier: Modifier = Modifier,
    onLongPress: (LatLng) -> Unit,
) {
    val context = LocalContext.current
    remember { MapLibre.getInstance(context) }
    val mapView = remember { MapView(context) }
    var appliedRecenter by remember { mutableIntStateOf(-1) }
    val styleUrl = if (darkStyle) STYLE_DARK else STYLE_LIGHT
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
                if (map.style?.uri != styleUrl) {
                    map.setStyle(Style.Builder().fromUri(styleUrl)) { style ->
                        bindLayers(style)
                        updateMap(map, style, position, routeLine, sessionPath, bearingUp, recenterTick, appliedRecenter) { appliedRecenter = it }
                        map.addOnMapLongClickListener { point ->
                            onLongPress(point)
                            true
                        }
                    }
                } else {
                    map.style?.let { style ->
                        updateMap(map, style, position, routeLine, sessionPath, bearingUp, recenterTick, appliedRecenter) { appliedRecenter = it }
                    }
                }
            }
        },
    )
}

private fun bindLayers(style: Style) {
    if (style.getSource(SOURCE_ROUTE) == null) {
        style.addSource(GeoJsonSource(SOURCE_ROUTE))
        style.addLayer(
            LineLayer(LAYER_ROUTE, SOURCE_ROUTE).withProperties(
                PropertyFactory.lineColor("#4a90d9"),
                PropertyFactory.lineWidth(5f),
            ),
        )
    }
    if (style.getSource(SOURCE_TRACK) == null) {
        style.addSource(GeoJsonSource(SOURCE_TRACK))
        style.addLayer(
            LineLayer(LAYER_TRACK, SOURCE_TRACK).withProperties(
                PropertyFactory.lineColor("#88ffffff"),
                PropertyFactory.lineWidth(3f),
            ),
        )
    }
    if (style.getSource(SOURCE_CAR) == null) {
        if (style.getImage(ICON_CAR) == null) {
            style.addImage(ICON_CAR, carArrowBitmap())
        }
        style.addSource(GeoJsonSource(SOURCE_CAR))
        style.addLayer(
            SymbolLayer(LAYER_CAR, SOURCE_CAR).withProperties(
                PropertyFactory.iconImage(ICON_CAR),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
                PropertyFactory.iconSize(1.2f),
            ),
        )
    }
}

private fun updateMap(
    map: org.maplibre.android.maps.MapLibreMap,
    style: Style,
    position: CarPosition?,
    routeLine: List<Pair<Double, Double>>,
    sessionPath: List<LatLng>,
    bearingUp: Boolean,
    recenterTick: Int,
    appliedRecenter: Int,
    onApplied: (Int) -> Unit,
) {
    val routeSrc = style.getSourceAs<GeoJsonSource>(SOURCE_ROUTE)
    if (routeLine.size >= 2) {
        val coords = routeLine.map { Point.fromLngLat(it.second, it.first) }
        routeSrc?.setGeoJson(Feature.fromGeometry(LineString.fromLngLats(coords)))
    } else {
        routeSrc?.setGeoJson(FeatureCollection.fromFeatures(emptyArray()))
    }
    val trackSrc = style.getSourceAs<GeoJsonSource>(SOURCE_TRACK)
    if (sessionPath.size >= 2) {
        trackSrc?.setGeoJson(Feature.fromGeometry(LineString.fromLngLats(sessionPath.map { Point.fromLngLat(it.longitude, it.latitude) })))
    } else {
        trackSrc?.setGeoJson(FeatureCollection.fromFeatures(emptyArray()))
    }
    val carSrc = style.getSourceAs<GeoJsonSource>(SOURCE_CAR)
    val lat = position?.latitude
    val lon = position?.longitude
    if (lat != null && lon != null) {
        val bearing = (position.displayHeadingDeg ?: 0f).toDouble()
        carSrc?.setGeoJson(Feature.fromGeometry(Point.fromLngLat(lon, lat)))
        style.getLayerAs<SymbolLayer>(LAYER_CAR)?.setProperties(
            PropertyFactory.iconRotate(if (bearingUp) bearing.toFloat() else 0f),
        )
        if (appliedRecenter != recenterTick) {
            onApplied(recenterTick)
            map.cameraPosition = CameraPosition.Builder()
                .target(LatLng(lat, lon))
                .zoom(15.0)
                .bearing(if (bearingUp) bearing else 0.0)
                .build()
        }
    } else {
        carSrc?.setGeoJson(FeatureCollection.fromFeatures(emptyArray()))
    }
}

private fun carArrowBitmap(): Bitmap {
    val size = 64
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val path = Path().apply {
        moveTo(size / 2f, 8f)
        lineTo(size - 10f, size - 12f)
        lineTo(size / 2f, size - 22f)
        lineTo(10f, size - 12f)
        close()
    }
    canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#72DFFF") })
    return bmp
}

private const val SOURCE_ROUTE = "navi-route"
private const val LAYER_ROUTE = "navi-route-layer"
private const val SOURCE_TRACK = "navi-track"
private const val LAYER_TRACK = "navi-track-layer"
private const val SOURCE_CAR = "navi-car"
private const val LAYER_CAR = "navi-car-layer"
private const val ICON_CAR = "navi-car-arrow"