package lab.idrive.basic.navi

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import lab.idrive.domain.CarPosition
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

private const val STYLE_LIGHT = "https://tiles.openfreemap.org/styles/liberty"
private const val STYLE_DARK = "https://tiles.openfreemap.org/styles/dark"

@SuppressLint("ClickableViewAccessibility")
@Composable
fun NaviMapView(
    position: CarPosition?,
    routeLine: List<Pair<Double, Double>>,
    sessionPath: List<LatLng>,
    bearingUp: Boolean,
    darkStyle: Boolean,
    followCar: Boolean,
    recenterTick: Int,
    modifier: Modifier = Modifier,
    onUserPan: () -> Unit,
    onLongPress: (LatLng) -> Unit,
) {
    val context = LocalContext.current
    remember { MapLibre.getInstance(context) }
    val mapView = remember { MapView(context) }
    var appliedRecenter by remember { mutableIntStateOf(-1) }
    var mapListenersAttached by remember { mutableStateOf(false) }
    val styleUrl = if (darkStyle) STYLE_DARK else STYLE_LIGHT
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(mapView, lifecycle) {
        mapView.onCreate(null)
        // Replays ON_START/ON_RESUME for the current state, then follows the screen.
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        // The map sits inside a scrolling page: keep vertical drags on the map.
        mapView.setOnTouchListener { view, event ->
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                view.parent?.requestDisallowInterceptTouchEvent(true)
            }
            false
        }
        onDispose {
            lifecycle.removeObserver(observer)
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) mapView.onPause()
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) mapView.onStop()
            mapView.onDestroy()
        }
    }
    AndroidView(
        factory = { mapView },
        modifier = modifier,
        update = { view ->
            view.getMapAsync { map ->
                if (!mapListenersAttached) {
                    map.addOnMapLongClickListener { point ->
                        onLongPress(point)
                        true
                    }
                    map.addOnCameraMoveStartedListener { reason ->
                        if (reason == org.maplibre.android.maps.MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) {
                            onUserPan()
                        }
                    }
                    mapListenersAttached = true
                }
                if (map.style?.uri != styleUrl) {
                    map.setStyle(Style.Builder().fromUri(styleUrl)) { style ->
                        bindLayers(style)
                        updateMap(
                            map,
                            style,
                            position,
                            routeLine,
                            sessionPath,
                            bearingUp,
                            followCar,
                            recenterTick,
                            appliedRecenter,
                            onApplied = { appliedRecenter = it },
                        )
                    }
                } else {
                    map.style?.let { style ->
                        updateMap(
                            map,
                            style,
                            position,
                            routeLine,
                            sessionPath,
                            bearingUp,
                            followCar,
                            recenterTick,
                            appliedRecenter,
                            onApplied = { appliedRecenter = it },
                        )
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
                // Heading is relative to north, so rotate with the map and not with the screen.
                PropertyFactory.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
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
    followCar: Boolean,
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
            PropertyFactory.iconRotate(bearing.toFloat()),
        )
        val recenterNow = appliedRecenter != recenterTick
        if (recenterNow) onApplied(recenterTick)
        if (followCar || recenterNow) {
            val zoom = if (recenterNow) 15.0 else map.cameraPosition.zoom
            map.cameraPosition = CameraPosition.Builder()
                .target(LatLng(lat, lon))
                .zoom(zoom)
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