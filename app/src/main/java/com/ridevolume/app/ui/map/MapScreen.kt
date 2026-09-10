package com.ridevolume.app.ui.map

import android.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.ridevolume.app.data.RideSettings
import com.ridevolume.app.engine.TrackPoint
import com.ridevolume.app.engine.accelToColorArgb
import com.ridevolume.app.service.RideUiState
import com.ridevolume.app.ui.theme.Accent
import com.ridevolume.app.ui.theme.Bg
import com.ridevolume.app.ui.theme.Fg
import com.ridevolume.app.ui.theme.Muted
import com.ridevolume.app.ui.theme.Ok
import com.ridevolume.app.ui.theme.Panel
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

private const val STYLE_URL = "https://tiles.openfreemap.org/styles/dark"
private const val SOURCE_ID = "ride-trail"
private const val LAYER_ID = "ride-trail-line"
private const val RIDER_SOURCE = "rider-point"
private const val RIDER_LAYER = "rider-circle"

@Composable
fun MapScreen(
    runtime: RideUiState,
    settings: RideSettings,
    onStop: () -> Unit,
) {
    val context = LocalContext.current
    remember {
        MapLibre.getInstance(context)
        true
    }

    var followCamera by remember { mutableStateOf(true) }
    var mapRef by remember { mutableStateOf<MapLibreMap?>(null) }
    var styleReady by remember { mutableStateOf(false) }
    val mapView = remember {
        MapView(context).apply {
            onCreate(null)
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        mapView.onStart()
        mapView.onResume()
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onStop()
            mapView.onDestroy()
        }
    }

    LaunchedEffect(mapView) {
        mapView.getMapAsync { map ->
            mapRef = map
            map.uiSettings.isCompassEnabled = true
            map.uiSettings.isAttributionEnabled = true
            map.uiSettings.isLogoEnabled = false
            map.addOnCameraMoveStartedListener {
                if (it == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) {
                    followCamera = false
                }
            }
            map.setStyle(Style.Builder().fromUri(STYLE_URL)) { style ->
                if (style.getSource(SOURCE_ID) == null) {
                    style.addSource(GeoJsonSource(SOURCE_ID, FeatureCollection.fromFeatures(emptyArray())))
                    style.addLayer(
                        LineLayer(LAYER_ID, SOURCE_ID).withProperties(
                            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
                            PropertyFactory.lineWidth(5f),
                            PropertyFactory.lineColor(Expression.get("color")),
                        ),
                    )
                }
                if (style.getSource(RIDER_SOURCE) == null) {
                    style.addSource(GeoJsonSource(RIDER_SOURCE))
                    style.addLayer(
                        CircleLayer(RIDER_LAYER, RIDER_SOURCE).withProperties(
                            PropertyFactory.circleRadius(7f),
                            PropertyFactory.circleColor(Color.parseColor("#F5A623")),
                            PropertyFactory.circleStrokeWidth(2f),
                            PropertyFactory.circleStrokeColor(Color.WHITE),
                        ),
                    )
                }
                styleReady = true
                updateTrail(map, runtime.trackPoints, settings.accelColorSensitivity, followCamera)
            }
        }
    }

    LaunchedEffect(runtime.trackPoints, runtime.followCameraTick, styleReady, followCamera, settings.accelColorSensitivity) {
        val map = mapRef ?: return@LaunchedEffect
        if (!styleReady) return@LaunchedEffect
        updateTrail(map, runtime.trackPoints, settings.accelColorSensitivity, followCamera)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.fillMaxSize(),
        )

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(12.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Panel.copy(alpha = 0.92f))
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = when {
                        runtime.isRunning -> "LIVE MAP"
                        runtime.selectedHistoryRideId != null -> "HISTORY RIDE"
                        else -> "LAST RIDE"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = if (runtime.isRunning) Ok else Muted,
                )
                if (runtime.isRunning) {
                    TextButton(onClick = onStop) {
                        Text("STOP", color = Accent)
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                MetricChip("%.0f km/h".format(runtime.smoothedSpeedKmh), "speed")
                MetricChip("%.1f km".format(runtime.stats.distanceKm), "distance")
                MetricChip("${runtime.stats.stopCount}", "stops")
            }
            Text(
                text = "Trail: green = braking · red = accelerating",
                style = MaterialTheme.typography.bodyMedium,
                color = Muted,
                modifier = Modifier.padding(top = 6.dp),
            )
        }

        FloatingActionButton(
            onClick = {
                followCamera = true
                mapRef?.let { map ->
                    updateTrail(map, runtime.trackPoints, settings.accelColorSensitivity, follow = true)
                }
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
            containerColor = Accent,
            contentColor = Bg,
        ) {
            Icon(Icons.Default.MyLocation, contentDescription = "Follow me")
        }
    }
}

@Composable
private fun MetricChip(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = MaterialTheme.typography.titleLarge, color = Fg)
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = Muted)
    }
}

private fun updateTrail(
    map: MapLibreMap,
    points: List<TrackPoint>,
    sensitivity: Float,
    follow: Boolean,
) {
    val style = map.style ?: return
    val source = style.getSourceAs<GeoJsonSource>(SOURCE_ID) ?: return
    val riderSource = style.getSourceAs<GeoJsonSource>(RIDER_SOURCE)

    if (points.size < 2) {
        source.setGeoJson(FeatureCollection.fromFeatures(emptyArray()))
        points.lastOrNull()?.let { last ->
            riderSource?.setGeoJson(Point.fromLngLat(last.longitude, last.latitude))
            if (follow) {
                map.animateCamera(
                    CameraUpdateFactory.newLatLngZoom(LatLng(last.latitude, last.longitude), 16.0),
                    600,
                )
            }
        }
        return
    }

    val features = ArrayList<Feature>(points.size - 1)
    for (i in 1 until points.size) {
        val a = points[i - 1]
        val b = points[i]
        val color = argbToCss(accelToColorArgb(b.accelMs2, sensitivity))
        val line = LineString.fromLngLats(
            listOf(
                Point.fromLngLat(a.longitude, a.latitude),
                Point.fromLngLat(b.longitude, b.latitude),
            ),
        )
        val feature = Feature.fromGeometry(line)
        feature.addStringProperty("color", color)
        features.add(feature)
    }
    source.setGeoJson(FeatureCollection.fromFeatures(features))

    val last = points.last()
    riderSource?.setGeoJson(Point.fromLngLat(last.longitude, last.latitude))
    if (follow) {
        map.animateCamera(
            CameraUpdateFactory.newLatLngZoom(LatLng(last.latitude, last.longitude), 16.5),
            450,
        )
    }
}

private fun argbToCss(argb: Int): String {
    val r = (argb shr 16) and 0xFF
    val g = (argb shr 8) and 0xFF
    val b = argb and 0xFF
    return String.format("#%02X%02X%02X", r, g, b)
}
