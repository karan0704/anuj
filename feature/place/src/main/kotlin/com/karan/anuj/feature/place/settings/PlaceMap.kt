package com.karan.anuj.feature.place.settings

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Bundle
import android.view.MotionEvent
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.karan.anuj.core.domain.place.LocationFix
import com.karan.anuj.core.domain.place.Place
import com.karan.anuj.core.domain.place.PlaceId
import com.karan.anuj.core.domain.place.PlaceKind
import com.karan.anuj.core.ui.components.FieldCardInset
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.TextGap
import com.karan.anuj.feature.place.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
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

/** The colours of the places' badges on the map, from the app's theme. */
private class PinColours(val accent: Int, val visited: Int, val noticed: Int, val ring: Int)

/**
 * A map view that keeps the finger once it lands on it: a drag up or down
 * moves the map, not the page the map sits in.
 */
private class HeldMapView(context: Context) : MapView(context) {
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) parent?.requestDisallowInterceptTouchEvent(true)
        return super.dispatchTouchEvent(event)
    }
}

/**
 * The map at the top of Places: every place as a badge with its icon (home,
 * saved, only visited, new spot), its name and its circle, and a dot for
 * where the phone is with a ring for how sure the position is. A tap on a
 * badge opens that place. Two round buttons sit in the corner, as in map
 * apps: back to where the phone is, and save the area in view.
 *
 * It opens at once where it was last left (kept on the phone), even with no
 * internet. The first time, with nothing kept, it frames the places; when a
 * position comes in it glides there. Every part of the map that has been
 * seen is kept on the phone, so it shows again without the internet.
 *
 * @param here the latest position, or null until one is known
 * @param onMap hands over the map, for the area download (`PlaceMapStore`)
 * @param look the light map's style; the map is drawn again when it changes
 * @param onPlace a place's badge was tapped
 * @param onDownload shows a download button on the map that saves the area in view; null hides it
 * @param focus a place to show close up (in its own sheet): the map opens on it, does not move to the
 *   phone by itself, and does not change where the big map was left
 * @param height how tall the map is
 */
@Composable
fun PlaceMap(
    places: List<Place>,
    here: LocationFix?,
    radiusMeters: Int,
    modifier: Modifier = Modifier,
    look: MapLook = PlaceMapStore.DEFAULT_LOOK,
    onMap: (MapLibreMap) -> Unit = {},
    onPlace: (PlaceId) -> Unit = {},
    onDownload: (() -> Unit)? = null,
    focus: Place? = null,
    height: Dp = MapHeight,
) {
    val context = LocalContext.current
    val store = remember { PlaceMapStore.get(context) }
    val dark = MaterialTheme.colorScheme.surface.luminance() < HALF
    val accent = MaterialTheme.colorScheme.primary.toArgb()
    val ink = MaterialTheme.colorScheme.onSurface.toArgb()
    val halo = MaterialTheme.colorScheme.surface.toArgb()
    val pins = PinColours(
        accent = accent,
        visited = MaterialTheme.colorScheme.outline.toArgb(),
        noticed = MaterialTheme.colorScheme.tertiary.toArgb(),
        ring = halo,
    )
    val tapped by rememberUpdatedState(onPlace)
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var style by remember { mutableStateOf<Style?>(null) }
    var centred by remember { mutableStateOf(false) }

    /** True once the map has somewhere sensible to show: where it was left, the places, or the phone. */
    var placed by remember { mutableStateOf(false) }

    val view = remember {
        HeldMapView(context).apply {
            onCreate(Bundle())
            getMapAsync { ready ->
                ready.uiSettings.isRotateGesturesEnabled = false
                ready.uiSettings.isTiltGesturesEnabled = false
                ready.uiSettings.isLogoEnabled = false
                ready.uiSettings.isAttributionEnabled = false
                if (focus != null) {
                    ready.cameraPosition = cameraOf(focus.latitude, focus.longitude, FOCUS_ZOOM)
                    placed = true
                    centred = true
                } else {
                    store.lastCamera()?.let {
                        ready.cameraPosition = it
                        placed = true
                    }
                    ready.addOnCameraIdleListener { if (placed) store.keepCamera(ready.cameraPosition) }
                }
                ready.addOnMapClickListener { point ->
                    val id = ready.queryRenderedFeatures(ready.projection.toScreenLocation(point), PIN_LAYER)
                        .firstNotNullOfOrNull { it.getStringProperty(ID) }
                    id?.let { tapped(PlaceId(it)) }
                    id != null
                }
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

    LaunchedEffect(map, dark, look) {
        val ready = map ?: return@LaunchedEffect
        style = null
        ready.setStyle(store.style(dark)) { loaded ->
            addLayers(context, loaded, accent, ink, halo, pins)
            style = loaded
        }
    }

    LaunchedEffect(style, places, here, radiusMeters) {
        val loaded = style ?: return@LaunchedEffect
        loaded.getSourceAs<GeoJsonSource>(PLACES)?.setGeoJson(placesCollection(places, radiusMeters))
        loaded.getSourceAs<GeoJsonSource>(HERE)?.setGeoJson(hereCollection(here))
    }

    /** With nothing kept and no position yet, the map frames the places instead of showing the whole world. */
    LaunchedEffect(map, places) {
        val ready = map ?: return@LaunchedEffect
        if (placed) return@LaunchedEffect
        val shown = places.filter { it.kind != PlaceKind.IGNORED && !it.stamps.isDeleted }.map { LatLng(it.latitude, it.longitude) }
        when {
            shown.isEmpty() -> return@LaunchedEffect
            shown.size == 1 -> ready.cameraPosition = cameraOf(shown[0].latitude, shown[0].longitude, STREET_ZOOM)
            else -> ready.moveCamera(CameraUpdateFactory.newLatLngBounds(LatLngBounds.Builder().includes(shown).build(), FRAME_PADDING))
        }
        placed = true
    }

    /** The first position of this visit moves the map to it; after that the map stays where the user puts it. */
    LaunchedEffect(map, here) {
        val ready = map ?: return@LaunchedEffect
        val fix = here ?: return@LaunchedEffect
        if (centred) return@LaunchedEffect
        centred = true
        placed = true
        val zoom = maxOf(ready.cameraPosition.zoom, STREET_ZOOM)
        ready.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(fix.latitude, fix.longitude), zoom), GLIDE_MILLIS)
    }

    val shape = RoundedCornerShape(MapCorner)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = FieldCardInset)
            .height(height)
            .clip(shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
    ) {
        AndroidView(factory = { view }, modifier = Modifier.fillMaxSize())

        /** OpenStreetMap's licence asks for its name on the map; this small line is all that is shown. */
        Text(
            stringResource(if (look.savesAreas) R.string.map_credit else R.string.map_credit_osm),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = CREDIT_BACKING), RoundedCornerShape(topEnd = MapCorner / 2))
                .padding(horizontal = TextGap, vertical = TextGap / 2),
        )

        Column(
            modifier = Modifier.align(Alignment.BottomEnd).padding(RowGap),
            verticalArrangement = Arrangement.spacedBy(RowGap),
        ) {
            if (onDownload != null) {
                SmallFloatingActionButton(onClick = onDownload, containerColor = MaterialTheme.colorScheme.surface) {
                    Icon(Icons.Filled.Download, contentDescription = stringResource(R.string.map_download_area))
                }
            }
            if (focus != null) {
                SmallFloatingActionButton(
                    onClick = { map?.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(focus.latitude, focus.longitude), FOCUS_ZOOM), GLIDE_MILLIS) },
                    containerColor = MaterialTheme.colorScheme.surface,
                ) {
                    Icon(Icons.Filled.Place, contentDescription = stringResource(R.string.map_back_to_place), tint = MaterialTheme.colorScheme.primary)
                }
            }
            SmallFloatingActionButton(
                onClick = {
                    val fix = here ?: return@SmallFloatingActionButton
                    map?.animateCamera(
                        CameraUpdateFactory.newLatLngZoom(LatLng(fix.latitude, fix.longitude), maxOf(map?.cameraPosition?.zoom ?: 0.0, STREET_ZOOM)),
                        GLIDE_MILLIS,
                    )
                },
                containerColor = MaterialTheme.colorScheme.surface,
            ) {
                Icon(
                    Icons.Filled.MyLocation,
                    contentDescription = stringResource(R.string.map_my_location),
                    tint = if (here != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * A round badge for a place on the map: a coloured disc in a ring of the
 * page's colour, with the place's icon in white.
 */
private fun badge(context: Context, @DrawableRes glyph: Int, fill: Int, ring: Int): Bitmap {
    val density = context.resources.displayMetrics.density
    val size = (BADGE_DP * density).roundToInt()
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val middle = size / 2f
    paint.color = ring
    canvas.drawCircle(middle, middle, middle, paint)
    paint.color = fill
    canvas.drawCircle(middle, middle, middle - RING_DP * density, paint)
    ContextCompat.getDrawable(context, glyph)?.mutate()?.let { icon ->
        val inset = (size * GLYPH_INSET).roundToInt()
        icon.setBounds(inset, inset, size - inset, size - inset)
        icon.draw(canvas)
    }
    return bitmap
}

/** The layers for the places and the phone, drawn on top of the map in the app's colours. */
private fun addLayers(context: Context, style: Style, accent: Int, ink: Int, halo: Int, pins: PinColours) {
    style.addImage(PIN_HOME, badge(context, R.drawable.ic_pin_home, pins.accent, pins.ring))
    style.addImage(PIN_SAVED, badge(context, R.drawable.ic_pin_saved, pins.accent, pins.ring))
    style.addImage(PIN_VISITED, badge(context, R.drawable.ic_pin_visited, pins.visited, pins.ring))
    style.addImage(PIN_NOTICED, badge(context, R.drawable.ic_pin_noticed, pins.noticed, pins.ring))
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
    style.addLayer(
        SymbolLayer(PIN_LAYER, PLACES)
            .withFilter(Expression.eq(Expression.get(KIND), SPOT))
            .withProperties(
                PropertyFactory.iconImage(Expression.get(ICON)),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
            ),
    )

    /**
     * The names are a layer of their own: the map draws nothing of a symbol
     * layer while its font is missing, and the badges must never wait on
     * that. The font is one OpenFreeMap serves; the library's default
     * (Open Sans) is not there.
     */
    style.addLayer(
        SymbolLayer("$PLACES-name", PLACES)
            .withFilter(Expression.eq(Expression.get(KIND), SPOT))
            .withProperties(
                PropertyFactory.textFont(arrayOf(LABEL_FONT)),
                PropertyFactory.textField(Expression.get(NAME)),
                PropertyFactory.textSize(13f),
                PropertyFactory.textOffset(arrayOf(0f, 1.6f)),
                PropertyFactory.textAnchor("top"),
                PropertyFactory.textOptional(true),
                PropertyFactory.textColor(ink),
                PropertyFactory.textHaloColor(halo),
                PropertyFactory.textHaloWidth(1.5f),
            ),
    )
}

/** Each saved, visited or noticed place: a badge with its icon and name, and the circle within which it counts as there. */
private fun placesCollection(places: List<Place>, radiusMeters: Int): FeatureCollection = FeatureCollection.fromFeatures(
    places.filter { it.kind != PlaceKind.IGNORED && !it.stamps.isDeleted }.flatMap { place ->
        listOf(
            Feature.fromGeometry(circle(place.latitude, place.longitude, place.radiusMeters.takeIf { it > 0 } ?: radiusMeters)).apply {
                addStringProperty(KIND, AREA)
            },
            Feature.fromGeometry(Point.fromLngLat(place.longitude, place.latitude)).apply {
                addStringProperty(KIND, SPOT)
                addStringProperty(NAME, place.name)
                addStringProperty(ID, place.id.value)
                addStringProperty(ICON, pinOf(place))
            },
        )
    },
)

private fun pinOf(place: Place): String = when {
    place.isHome -> PIN_HOME
    place.kind == PlaceKind.SAVED -> PIN_SAVED
    place.kind == PlaceKind.VISITED -> PIN_VISITED
    else -> PIN_NOTICED
}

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
private const val ID = "id"
private const val ICON = "icon"
private const val AREA = "area"
private const val SPOT = "spot"
private const val PIN_LAYER = "$PLACES-pin"
private const val LABEL_FONT = "Noto Sans Regular"
private const val PIN_HOME = "anuj-pin-home"
private const val PIN_SAVED = "anuj-pin-saved"
private const val PIN_VISITED = "anuj-pin-visited"
private const val PIN_NOTICED = "anuj-pin-noticed"
private const val BADGE_DP = 30
private const val RING_DP = 2.5f
private const val GLYPH_INSET = 0.24f
private const val FRAME_PADDING = 120
private const val CIRCLE_SIDES = 48
private const val METRES_PER_DEGREE = 111_320.0
private const val STREET_ZOOM = 15.0

/** Close enough to see the streets around one place and its circle. */
private const val FOCUS_ZOOM = 16.0
private const val GLIDE_MILLIS = 900
private const val HALF = 0.5f
private const val CREDIT_BACKING = 0.7f
private const val HERE_BLUE = 0xFF1A73E8.toInt()
private const val WHITE = 0xFFFFFFFF.toInt()
private val MapHeight = 300.dp

/** The map in a place's own sheet: smaller, so the name and buttons still fit under it. */
val PlaceCloseUpHeight = 200.dp
private val MapCorner = 16.dp

/** The camera as saved on the phone, read back so the map opens where it was left. */
internal fun cameraOf(latitude: Double, longitude: Double, zoom: Double): CameraPosition =
    CameraPosition.Builder().target(LatLng(latitude, longitude)).zoom(zoom).build()
