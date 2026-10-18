package com.karan.anuj.feature.place.settings

import android.os.Bundle
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.karan.anuj.core.domain.place.LocationFix
import com.karan.anuj.core.domain.place.Place
import com.karan.anuj.core.domain.place.PlaceKind
import com.karan.anuj.core.ui.components.FieldCardInset
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon

/**
 * The map at the top of Places: the saved places with their circles, and a
 * dot for where the phone is with a ring for how sure the position is.
 *
 * It opens at once where it was last left (kept on the phone), even with no
 * internet, then glides to [here] when a position comes in. Every part of
 * the map that has been seen is kept on the phone, so it shows again without
 * the internet.
 *
 * @param here the latest position, or null until one is known
 * @param onMap hands over the map, for the area download (`PlaceMapStore`)
 */
@Composable
fun PlaceMap(places: List<Place>, here: LocationFix?, radiusMeters: Int, modifier: Modifier = Modifier, onMap: (MapLibreMap) -> Unit = {}) {
    val context = LocalContext.current
    val store = remember { PlaceMapStore.get(context) }
    val dark = MaterialTheme.colorScheme.surface.luminance() < HALF
    val accent = MaterialTheme.colorScheme.primary.toArgb()
    val ink = MaterialTheme.colorScheme.onSurface.toArgb()
    val halo = MaterialTheme.colorScheme.surface.toArgb()
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var style by remember { mutableStateOf<Style?>(null) }
    var centred by remember { mutableStateOf(false) }

    val view = remember {
        MapView(context).apply {
            onCreate(Bundle())
            getMapAsync { ready ->
                ready.uiSettings.isRotateGesturesEnabled = false
                ready.uiSettings.isTiltGesturesEnabled = false
                store.lastCamera()?.let { ready.cameraPosition = it }
                ready.addOnCameraIdleListener { store.keepCamera(ready.cameraPosition) }
                map = ready
                onMap(ready)
            }
        }
    }

    /** The map view follows the screen's life: started, paused and freed with it. */
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, view) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> view.onStart()
                Lifecycle.Event.ON_RESUME -> view.onResume()
                Lifecycle.Event.ON_PAUSE -> view.onPause()
                Lifecycle.Event.ON_STOP -> view.onStop()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            view.onStop()
            view.onDestroy()
        }
    }

    LaunchedEffect(map, dark) {
        val ready = map ?: return@LaunchedEffect
        style = null
        ready.setStyle(Style.Builder().fromUri(PlaceMapStore.styleUrl(dark))) { loaded ->
            addLayers(loaded, accent, ink, halo)
            style = loaded
        }
    }

    LaunchedEffect(style, places, here, radiusMeters) {
        val loaded = style ?: return@LaunchedEffect
        loaded.getSourceAs<GeoJsonSource>(PLACES)?.setGeoJson(placesCollection(places, radiusMeters))
        loaded.getSourceAs<GeoJsonSource>(HERE)?.setGeoJson(hereCollection(here))
    }

    /** The first position of this visit moves the map to it; after that the map stays where the user puts it. */
    LaunchedEffect(map, here) {
        val ready = map ?: return@LaunchedEffect
        val fix = here ?: return@LaunchedEffect
        if (centred) return@LaunchedEffect
        centred = true
        val zoom = maxOf(ready.cameraPosition.zoom, STREET_ZOOM)
        ready.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(fix.latitude, fix.longitude), zoom), GLIDE_MILLIS)
    }

    val shape = RoundedCornerShape(MapCorner)
    AndroidView(
        factory = { view },
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = FieldCardInset)
            .height(MapHeight)
            .clip(shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
    )
}

/** The layers for the places and the phone, drawn on top of the map in the app's colours. */
private fun addLayers(style: Style, accent: Int, ink: Int, halo: Int) {
    style.addSource(GeoJsonSource(PLACES, FeatureCollection.fromFeatures(emptyList())))
    style.addSource(GeoJsonSource(HERE, FeatureCollection.fromFeatures(emptyList())))
    style.addLayer(
        FillLayer("$PLACES-area", PLACES)
            .withFilter(Expression.eq(Expression.get(KIND), AREA))
            .withProperties(PropertyFactory.fillColor(accent), PropertyFactory.fillOpacity(0.15f)),
    )
    style.addLayer(
        LineLayer("$PLACES-edge", PLACES)
            .withFilter(Expression.eq(Expression.get(KIND), AREA))
            .withProperties(PropertyFactory.lineColor(accent), PropertyFactory.lineWidth(1.5f)),
    )
    style.addLayer(
        CircleLayer("$PLACES-dot", PLACES)
            .withFilter(Expression.eq(Expression.get(KIND), SPOT))
            .withProperties(
                PropertyFactory.circleRadius(6f),
                PropertyFactory.circleColor(accent),
                PropertyFactory.circleStrokeWidth(2f),
                PropertyFactory.circleStrokeColor(halo),
            ),
    )
    style.addLayer(
        SymbolLayer("$PLACES-name", PLACES)
            .withFilter(Expression.eq(Expression.get(KIND), SPOT))
            .withProperties(
                PropertyFactory.textField(Expression.get(NAME)),
                PropertyFactory.textSize(13f),
                PropertyFactory.textOffset(arrayOf(0f, 1.3f)),
                PropertyFactory.textAnchor("top"),
                PropertyFactory.textColor(ink),
                PropertyFactory.textHaloColor(halo),
                PropertyFactory.textHaloWidth(1.5f),
            ),
    )
    style.addLayer(
        FillLayer("$HERE-ring", HERE)
            .withFilter(Expression.eq(Expression.get(KIND), AREA))
            .withProperties(PropertyFactory.fillColor(HERE_BLUE), PropertyFactory.fillOpacity(0.15f)),
    )
    style.addLayer(
        CircleLayer("$HERE-dot", HERE)
            .withFilter(Expression.eq(Expression.get(KIND), SPOT))
            .withProperties(
                PropertyFactory.circleRadius(7f),
                PropertyFactory.circleColor(HERE_BLUE),
                PropertyFactory.circleStrokeWidth(3f),
                PropertyFactory.circleStrokeColor(WHITE),
            ),
    )
}

/** Each saved, visited or noticed place: a dot with its name, and the circle within which it counts as there. */
private fun placesCollection(places: List<Place>, radiusMeters: Int): FeatureCollection = FeatureCollection.fromFeatures(
    places.filter { it.kind != PlaceKind.IGNORED && !it.stamps.isDeleted }.flatMap { place ->
        listOf(
            Feature.fromGeometry(circle(place.latitude, place.longitude, place.radiusMeters.takeIf { it > 0 } ?: radiusMeters)).apply {
                addStringProperty(KIND, AREA)
            },
            Feature.fromGeometry(Point.fromLngLat(place.longitude, place.latitude)).apply {
                addStringProperty(KIND, SPOT)
                addStringProperty(NAME, place.name)
            },
        )
    },
)

/** The phone's position as a dot, and a ring as wide as the position is unsure. */
private fun hereCollection(here: LocationFix?): FeatureCollection = FeatureCollection.fromFeatures(
    here?.let { fix ->
        listOf(
            Feature.fromGeometry(circle(fix.latitude, fix.longitude, fix.accuracyMeters.toInt().coerceAtLeast(1))).apply { addStringProperty(KIND, AREA) },
            Feature.fromGeometry(Point.fromLngLat(fix.longitude, fix.latitude)).apply { addStringProperty(KIND, SPOT) },
        )
    }.orEmpty(),
)

/** A circle on the map as a polygon of short sides, close enough to round at any zoom a place is looked at. */
private fun circle(latitude: Double, longitude: Double, radiusMeters: Int): Polygon {
    val latStep = radiusMeters / METRES_PER_DEGREE
    val lonStep = latStep / cos(latitude * PI / 180)
    val ring = (0..CIRCLE_SIDES).map { i ->
        val angle = 2 * PI * i / CIRCLE_SIDES
        Point.fromLngLat(longitude + lonStep * cos(angle), latitude + latStep * sin(angle))
    }
    return Polygon.fromLngLats(listOf(ring))
}

private const val PLACES = "anuj-places"
private const val HERE = "anuj-here"
private const val KIND = "kind"
private const val NAME = "name"
private const val AREA = "area"
private const val SPOT = "spot"
private const val CIRCLE_SIDES = 48
private const val METRES_PER_DEGREE = 111_320.0
private const val STREET_ZOOM = 15.0
private const val GLIDE_MILLIS = 900
private const val HALF = 0.5f
private const val HERE_BLUE = 0xFF1A73E8.toInt()
private const val WHITE = 0xFFFFFFFF.toInt()
private val MapHeight = 300.dp
private val MapCorner = 16.dp

/** The camera as saved on the phone, read back so the map opens where it was left. */
internal fun cameraOf(latitude: Double, longitude: Double, zoom: Double): CameraPosition =
    CameraPosition.Builder().target(LatLng(latitude, longitude)).zoom(zoom).build()
