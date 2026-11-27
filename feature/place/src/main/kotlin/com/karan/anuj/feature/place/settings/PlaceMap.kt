package com.karan.anuj.feature.place.settings

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animate
import kotlinx.coroutines.delay
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.expandHorizontally
import androidx.compose.material.icons.filled.LocationSearching
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.outlined.Info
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
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon
import android.graphics.Color
import android.graphics.RectF
import org.maplibre.android.style.layers.FillExtrusionLayer
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlin.math.abs
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp

/** The colours of the places' badges on the map, from the app's theme; [count] is the small count of tied things, [picked] the dropped pin. */
private class PinColours(val accent: Int, val visited: Int, val noticed: Int, val ring: Int, val count: Int, val onCount: Int, val picked: Int)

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
 * badge opens that place; a badge with tasks or notes tied to it carries
 * their count. Round buttons sit in the corner, as in map apps: full screen,
 * save the area in view, and back to where the phone is. Held down, the map
 * hands over that spot (to save it as a place), and a dropped pin marks it.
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
 * @param height how tall the map is, unless [fullScreen]
 * @param counts how many tasks and notes are tied to each place
 * @param picked a spot to mark with a dropped pin (held down, or found by a search); the map glides to it
 * @param onLongPress the map was held down at a spot; null leaves holding down to the map
 * @param fullScreen the map fills what it is given, with no frame
 * @param onFullScreen shows the button that opens or closes the full-screen map; null hides it
 * @param controlsInset how far up the corner buttons sit, to clear what is drawn over the map's bottom
 * @param onPoi a shop, park or other named spot of the map itself was tapped; null leaves such taps to the map
 * @param onLook shows the map-type button on the map, which picks among the looks; null hides it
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
    counts: Map<PlaceId, Int> = emptyMap(),
    picked: LatLng? = null,
    onLongPress: ((LatLng) -> Unit)? = null,
    fullScreen: Boolean = false,
    onFullScreen: (() -> Unit)? = null,
    controlsInset: Dp = 0.dp,
    onPoi: ((MapPoi) -> Unit)? = null,
    onLook: ((MapLook) -> Unit)? = null,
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
        count = MaterialTheme.colorScheme.error.toArgb(),
        onCount = MaterialTheme.colorScheme.onError.toArgb(),
        picked = MaterialTheme.colorScheme.error.toArgb(),
    )
    val tapped by rememberUpdatedState(onPlace)
    val held by rememberUpdatedState(onLongPress)
    val spotTapped by rememberUpdatedState(onPoi)

    /** Whether the map is leaning back, as the 3D view; read when the map comes to rest. */
    var tilted by remember { mutableStateOf(false) }

    /** Which way the map is turned, in degrees from north, followed as it moves so the compass turns with it. */
    var bearing by remember { mutableStateOf(0f) }
    var choosingLook by remember { mutableStateOf(false) }

    /**
     * Where am I, as in Google Maps: the first tap centres the map on the
     * phone ([onMe]); a second tap turns the map with the phone ([following]),
     * so what is ahead points up the screen. Moving the map by hand, or the
     * compass, ends both.
     */
    var onMe by remember { mutableStateOf(false) }
    var following by remember { mutableStateOf(false) }

    /** Counts the taps that brought the map to the phone; each sends one ring out from the dot. */
    var pulses by remember { mutableIntStateOf(0) }

    /** The map's credit shows when the map opens, then folds into a small ⓘ that shows it again when tapped. */
    var creditOpen by remember { mutableStateOf(true) }
    LaunchedEffect(creditOpen) {
        if (creditOpen) {
            delay(CREDIT_SHOWN_MILLIS)
            creditOpen = false
        }
    }

    /** Whether the map's buttons are out; one button stays to bring them back, so the map can be seen whole. */
    var buttonsShown by rememberSaveable { mutableStateOf(true) }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var style by remember { mutableStateOf<Style?>(null) }
    var centred by remember { mutableStateOf(false) }

    /** True once the map has somewhere sensible to show: where it was left, the places, or the phone. */
    var placed by remember { mutableStateOf(false) }

    val view = remember {
        HeldMapView(context).apply {
            onCreate(Bundle())
            getMapAsync { ready ->
                /**
                 * Two fingers turn the map and, dragged up or down together, lean it
                 * back, as in map apps. The library's own compass is replaced by one
                 * drawn in the app's colours, beside the other buttons.
                 */
                ready.uiSettings.isRotateGesturesEnabled = true
                ready.uiSettings.isTiltGesturesEnabled = true
                ready.uiSettings.isCompassEnabled = false
                ready.addOnCameraMoveListener { bearing = ready.cameraPosition.bearing.toFloat() }
                ready.addOnCameraMoveStartedListener { reason ->
                    if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) {
                        onMe = false
                        following = false
                    }
                }
                ready.addOnCameraIdleListener {
                    tilted = ready.cameraPosition.tilt > FLAT_TILT
                    bearing = ready.cameraPosition.bearing.toFloat()
                }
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
                    if (id != null) return@addOnMapClickListener true
                    val onSpot = spotTapped ?: return@addOnMapClickListener false
                    val spot = poiAt(ready, point) ?: return@addOnMapClickListener false
                    onSpot(spot)
                    true
                }
                ready.addOnMapLongClickListener { point ->
                    val hold = held ?: return@addOnMapLongClickListener false
                    hold(point)
                    true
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

    LaunchedEffect(style, places, radiusMeters, counts) {
        val loaded = style ?: return@LaunchedEffect
        loaded.getSourceAs<GeoJsonSource>(PLACES)?.setGeoJson(placesCollection(places, radiusMeters, counts))
    }

    /**
     * The blue dot, its ring of how sure the position is, and the beam of
     * which way the phone faces. The dot glides to each new position over
     * about a second instead of jumping, as in map apps; in compass mode the
     * map moves with it frame by frame, so the dot stays where it is on screen.
     */
    val heading = rememberHeading()
    val headingNow by rememberUpdatedState(heading)
    val followingNow by rememberUpdatedState(following)
    val drawn = remember { DrawnDot() }
    LaunchedEffect(style, here) {
        val loaded = style ?: return@LaunchedEffect
        val source = loaded.getSourceAs<GeoJsonSource>(HERE) ?: return@LaunchedEffect
        val to = here
        val from = drawn.fix
        if (to == null || from == null || metresApart(from, to) < STILL_METRES) {
            drawn.fix = to
            source.setGeoJson(hereCollection(to, headingNow))
            return@LaunchedEffect
        }
        animate(0f, 1f, animationSpec = tween(DOT_GLIDE_MILLIS, easing = LinearEasing)) { part, _ ->
            val now = between(from, to, part)
            drawn.fix = now
            source.setGeoJson(hereCollection(now, headingNow))
            val ready = map
            if (ready != null && followingNow && !drawn.entering) {
                val bearing = headingNow?.degrees?.toDouble() ?: ready.cameraPosition.bearing
                ready.moveCamera(
                    CameraUpdateFactory.newCameraPosition(
                        CameraPosition.Builder(ready.cameraPosition).target(LatLng(now.latitude, now.longitude)).bearing(bearing).build(),
                    ),
                )
            }
        }
    }

    /** The beam turns with the phone; in compass mode the map turns with it, in a short glide. */
    LaunchedEffect(style, heading) {
        val loaded = style ?: return@LaunchedEffect
        loaded.getSourceAs<GeoJsonSource>(HERE)?.setGeoJson(hereCollection(drawn.fix, heading))
        val ready = map ?: return@LaunchedEffect
        if (following && !drawn.entering && heading != null) {
            val turned = CameraPosition.Builder(ready.cameraPosition).bearing(heading.degrees.toDouble()).build()
            ready.easeCamera(CameraUpdateFactory.newCameraPosition(turned), TURN_MILLIS)
        }
    }

    /** One ring spreads out from the dot and fades, once the map has glided to the phone. */
    LaunchedEffect(style, pulses) {
        val loaded = style ?: return@LaunchedEffect
        if (pulses == 0) return@LaunchedEffect
        val ring = loaded.getLayerAs<CircleLayer>(PULSE_LAYER) ?: return@LaunchedEffect
        delay(GLIDE_MILLIS.toLong())
        animate(0f, 1f, animationSpec = tween(PULSE_MILLIS, easing = FastOutSlowInEasing)) { part, _ ->
            ring.setProperties(
                PropertyFactory.circleRadius(DOT_RADIUS + (PULSE_RADIUS - DOT_RADIUS) * part),
                PropertyFactory.circleOpacity(PULSE_ALPHA * (1f - part)),
            )
        }
        ring.setProperties(PropertyFactory.circleOpacity(0f))
    }

    LaunchedEffect(style, picked) {
        val loaded = style ?: return@LaunchedEffect
        loaded.getSourceAs<GeoJsonSource>(PICKED)?.setGeoJson(
            FeatureCollection.fromFeatures(listOfNotNull(picked?.let { Feature.fromGeometry(Point.fromLngLat(it.longitude, it.latitude)) })),
        )
    }

    /** A new pin brings the map to it, close enough to see the streets around. */
    LaunchedEffect(map, picked) {
        val ready = map ?: return@LaunchedEffect
        val spot = picked ?: return@LaunchedEffect
        placed = true
        centred = true
        ready.animateCamera(CameraUpdateFactory.newLatLngZoom(spot, maxOf(ready.cameraPosition.zoom, STREET_ZOOM)), GLIDE_MILLIS)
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
        modifier = if (fullScreen) {
            modifier.fillMaxSize()
        } else {
            modifier
                .fillMaxWidth()
                .padding(horizontal = FieldCardInset)
                .height(height)
                .clip(shape)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
        },
    ) {
        AndroidView(factory = { view }, modifier = Modifier.fillMaxSize())

        /**
         * OpenStreetMap's licence asks for its name on the map, so it cannot be
         * hidden; this small line is all that is shown. It sits inside the
         * rounded corner, in a pill of its own, so the corner never cuts it.
         */
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TextGap),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(bottom = controlsInset)
                .padding(start = CreditInset, bottom = CreditInset),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(CreditButton)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = CREDIT_BACKING))
                    .clickable(role = Role.Button) { creditOpen = !creditOpen },
            ) {
                Icon(
                    Icons.Outlined.Info,
                    contentDescription = stringResource(R.string.map_credit_show),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(CreditButton * 2 / 3),
                )
            }
            /** It grows out of the ⓘ and folds back into it, so its words are never cut from the start. */
            AnimatedVisibility(
                visible = creditOpen,
                enter = fadeIn() + expandHorizontally(expandFrom = Alignment.Start),
                exit = fadeOut() + shrinkHorizontally(shrinkTowards = Alignment.Start),
            ) {
                Text(
                    stringResource(if (look.savesAreas) R.string.map_credit else R.string.map_credit_osm),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = CREDIT_BACKING), RoundedCornerShape(MapCorner / 2))
                        .padding(horizontal = TextGap, vertical = TextGap / 2),
                )
            }
        }

        /** Shown only while the map is turned or leaning; a tap stands it up and turns it to north. */
        if (abs(bearing) > TURNED_DEGREES || tilted || following) {
            MapButtonStack(modifier = Modifier.align(Alignment.TopEnd).padding(RowGap)) {
                MapStackButton(
                    label = stringResource(R.string.map_north),
                    onClick = {
                        val ready = map ?: return@MapStackButton
                        following = false
                        val upright = CameraPosition.Builder(ready.cameraPosition).bearing(0.0).tilt(0.0).build()
                        ready.animateCamera(CameraUpdateFactory.newCameraPosition(upright), GLIDE_MILLIS)
                    },
                ) {
                    Icon(
                        Icons.Filled.Navigation,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.rotate(-bearing),
                    )
                }
            }
        }

        /**
         * The full-screen map has every button, in stacks in the thumb's
         * corner, the most used nearest the thumb: a show/hide button that is
         * always there, where am I, the map's size and saving the area, then
         * how it looks (type and 3D). The small map on Places and the close-up
         * in a place's sheet have room for only one short stack: full screen,
         * back to the place, where am I.
         */
        Column(
            modifier = Modifier.align(Alignment.BottomEnd).padding(bottom = controlsInset).padding(RowGap),
            verticalArrangement = Arrangement.spacedBy(RowGap),
            horizontalAlignment = Alignment.End,
        ) {
            /**
             * As in Google Maps: the first tap glides the map to the phone and
             * sends one ring out from the dot; the second is compass mode, the
             * map turned to face the way the phone faces and leaned back into
             * 3D; the third lays it flat again with north up.
             */
            val goHere = {
                val ready = map
                val fix = drawn.fix ?: here
                if (ready != null && fix != null) {
                    val spot = LatLng(fix.latitude, fix.longitude)
                    when {
                        following -> {
                            following = false
                            val flat = CameraPosition.Builder(ready.cameraPosition).target(spot).bearing(0.0).tilt(0.0).build()
                            ready.animateCamera(CameraUpdateFactory.newCameraPosition(flat), GLIDE_MILLIS)
                        }
                        onMe -> {
                            drawn.entering = true
                            following = true
                            val into = CameraPosition.Builder(ready.cameraPosition)
                                .target(spot)
                                .bearing(heading?.degrees?.toDouble() ?: ready.cameraPosition.bearing)
                                .tilt(COMPASS_TILT)
                                .zoom(maxOf(ready.cameraPosition.zoom, COMPASS_ZOOM))
                                .build()
                            ready.animateCamera(
                                CameraUpdateFactory.newCameraPosition(into),
                                GLIDE_MILLIS,
                                object : MapLibreMap.CancelableCallback {
                                    override fun onFinish() {
                                        drawn.entering = false
                                    }

                                    override fun onCancel() {
                                        drawn.entering = false
                                    }
                                },
                            )
                        }
                        else -> {
                            ready.animateCamera(CameraUpdateFactory.newLatLngZoom(spot, maxOf(ready.cameraPosition.zoom, STREET_ZOOM)), GLIDE_MILLIS)
                            onMe = true
                            pulses++
                        }
                    }
                }
                Unit
            }
            /** Blue while the map is on the phone, grey while it is elsewhere or the position is not known yet. */
            val hereTint = if (here != null && (onMe || following)) ComposeColor(HERE_BLUE) else MaterialTheme.colorScheme.onSurfaceVariant
            val hereIcon = when {
                following -> Icons.Filled.Explore
                onMe -> Icons.Filled.MyLocation
                else -> Icons.Filled.LocationSearching
            }
            val hereLabel = stringResource(if (onMe && !following) R.string.map_follow else R.string.map_my_location)
            if (!fullScreen) {
                if (onFullScreen != null || focus != null) {
                    MapButtonStack {
                        if (onFullScreen != null) {
                            MapStackButton(label = stringResource(R.string.map_full_screen), onClick = onFullScreen) {
                                Icon(Icons.Filled.Fullscreen, contentDescription = null)
                            }
                        }
                        if (focus != null) {
                            if (onFullScreen != null) StackRule()
                            MapStackButton(
                                label = stringResource(R.string.map_back_to_place),
                                onClick = { map?.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(focus.latitude, focus.longitude), FOCUS_ZOOM), GLIDE_MILLIS) },
                            ) { Icon(Icons.Filled.Place, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                        }
                    }
                }
                HereButton(label = hereLabel, icon = hereIcon, tint = hereTint, onClick = goHere)
            } else {
                AnimatedVisibility(
                    visible = buttonsShown,
                    enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
                    exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(RowGap), horizontalAlignment = Alignment.End) {
                        MapButtonStack {
                            if (onLook != null) {
                                MapStackButton(label = stringResource(R.string.map_type), on = choosingLook, onClick = { choosingLook = !choosingLook }) {
                                    Icon(Icons.Filled.Layers, contentDescription = null)
                                }
                                StackRule()
                            }
                            /** Leans the map back so buildings stand up, or lays it flat again; close enough in to see the buildings. */
                            MapStackButton(
                                label = stringResource(if (tilted) R.string.map_flat else R.string.map_3d),
                                on = tilted,
                                onClick = {
                                    val ready = map ?: return@MapStackButton
                                    val now = ready.cameraPosition
                                    val next = CameraPosition.Builder(now)
                                        .tilt(if (tilted) 0.0 else THREE_D_TILT)
                                        .zoom(if (tilted) now.zoom else maxOf(now.zoom, THREE_D_ZOOM))
                                        .build()
                                    ready.animateCamera(CameraUpdateFactory.newCameraPosition(next), GLIDE_MILLIS)
                                },
                            ) {
                                Text(stringResource(if (tilted) R.string.map_flat else R.string.map_3d), style = MaterialTheme.typography.labelLarge)
                            }
                        }
                        MapButtonStack {
                            if (onFullScreen != null) {
                                MapStackButton(label = stringResource(R.string.map_full_screen_close), onClick = onFullScreen) {
                                    Icon(Icons.Filled.FullscreenExit, contentDescription = null)
                                }
                            }
                            if (onDownload != null) {
                                if (onFullScreen != null) StackRule()
                                MapStackButton(label = stringResource(R.string.map_download_area), onClick = onDownload) {
                                    Icon(Icons.Filled.Download, contentDescription = null)
                                }
                            }
                        }
                        HereButton(label = hereLabel, icon = hereIcon, tint = hereTint, onClick = goHere)
                    }
                }
                /** The one button that is always there: it puts the others away and brings them back. */
                MapButtonStack {
                    MapStackButton(
                        label = stringResource(if (buttonsShown) R.string.map_hide_buttons else R.string.map_show_buttons),
                        on = !buttonsShown,
                        onClick = {
                            buttonsShown = !buttonsShown
                            if (!buttonsShown) choosingLook = false
                        },
                    ) { Icon(if (buttonsShown) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, contentDescription = null) }
                }
            }
        }

        /** The map types, as picture cards beside the buttons; a tap takes one and closes the cards. */
        if (fullScreen && choosingLook && onLook != null) {
            LookCards(
                current = look,
                onPick = { picked ->
                    choosingLook = false
                    onLook(picked)
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = controlsInset)
                    .padding(end = StackWidth + RowGap * 2, bottom = RowGap, start = RowGap, top = RowGap),
            )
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
    turnPointNamesWithMap(style)
    addBuildings(style, ink)
    style.addImage(PIN_HOME, badge(context, R.drawable.ic_pin_home, pins.accent, pins.ring))
    style.addImage(PIN_SAVED, badge(context, R.drawable.ic_pin_saved, pins.accent, pins.ring))
    style.addImage(PIN_VISITED, badge(context, R.drawable.ic_pin_visited, pins.visited, pins.ring))
    style.addImage(PIN_NOTICED, badge(context, R.drawable.ic_pin_noticed, pins.noticed, pins.ring))
    style.addSource(GeoJsonSource(PLACES, FeatureCollection.fromFeatures(emptyList())))
    style.addSource(GeoJsonSource(HERE, FeatureCollection.fromFeatures(emptyList())))
    style.addSource(GeoJsonSource(PICKED, FeatureCollection.fromFeatures(emptyList())))

    /** Each circle in its badge's colour, so a saved place, a visited one and a new spot tell apart at a glance. */
    val tint = Expression.match(
        Expression.get(TINT),
        Expression.color(accent),
        Expression.stop(TINT_VISITED, Expression.color(pins.visited)),
        Expression.stop(TINT_NOTICED, Expression.color(pins.noticed)),
    )
    style.addLayer(
        FillLayer("$PLACES-area", PLACES)
            .withFilter(Expression.eq(Expression.get(KIND), AREA))
            .withProperties(PropertyFactory.fillColor(tint), PropertyFactory.fillOpacity(0.15f)),
    )
    style.addLayer(
        LineLayer("$PLACES-edge", PLACES)
            .withFilter(Expression.eq(Expression.get(KIND), AREA))
            .withProperties(PropertyFactory.lineColor(tint), PropertyFactory.lineWidth(1.5f)),
    )
    style.addLayer(
        FillLayer("$HERE-ring", HERE)
            .withFilter(Expression.eq(Expression.get(KIND), AREA))
            .withProperties(PropertyFactory.fillColor(HERE_BLUE), PropertyFactory.fillOpacity(0.15f)),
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

    /** The count of tied tasks and notes: a small disc at the badge's top right, as on an app icon. */
    val counted = Expression.all(Expression.eq(Expression.get(KIND), SPOT), Expression.has(COUNT))
    style.addLayer(
        CircleLayer("$PLACES-count", PLACES)
            .withFilter(counted)
            .withProperties(
                PropertyFactory.circleRadius(8f),
                PropertyFactory.circleColor(pins.count),
                PropertyFactory.circleStrokeWidth(1.5f),
                PropertyFactory.circleStrokeColor(pins.ring),
                PropertyFactory.circleTranslate(COUNT_SHIFT),
            ),
    )
    style.addLayer(
        SymbolLayer("$PLACES-count-text", PLACES)
            .withFilter(counted)
            .withProperties(
                PropertyFactory.textFont(arrayOf(LABEL_FONT)),
                PropertyFactory.textField(Expression.toString(Expression.get(COUNT))),
                PropertyFactory.textSize(10f),
                PropertyFactory.textColor(pins.onCount),
                PropertyFactory.textAllowOverlap(true),
                PropertyFactory.textIgnorePlacement(true),
                PropertyFactory.textTranslate(COUNT_SHIFT),
            ),
    )

    /** The dropped pin of a spot held down or found by a search. */
    style.addLayer(
        CircleLayer("$PICKED-pin", PICKED).withProperties(
            PropertyFactory.circleRadius(9f),
            PropertyFactory.circleColor(pins.picked),
            PropertyFactory.circleStrokeWidth(3f),
            PropertyFactory.circleStrokeColor(WHITE),
        ),
    )

    /**
     * The names are a layer of their own: the map draws nothing of a symbol
     * layer while its font is missing, and the badges must never wait on
     * that. The font is one OpenFreeMap serves; the library's default
     * (Open Sans) is not there.
     */
    /**
     * Each place's name as Google Maps writes saved places: beside the badge,
     * in the badge's colour, with an outline of the page colour round the
     * letters so it reads over roads and circles, and no box. It goes to the
     * right of the badge, or left, above or below where there is room, and is
     * left out where it would cover another name. Like the map's own names,
     * they turn with the map; when it leans back they still stand up.
     */
    style.addLayer(
        SymbolLayer("$PLACES-name", PLACES)
            .withFilter(Expression.eq(Expression.get(KIND), SPOT))
            .withProperties(
                PropertyFactory.textFont(arrayOf(LABEL_FONT)),
                PropertyFactory.textField(Expression.get(NAME)),
                PropertyFactory.textSize(NAME_SIZE),
                PropertyFactory.textMaxWidth(NAME_WIDTH_EMS),
                PropertyFactory.textVariableAnchor(
                    arrayOf(Property.TEXT_ANCHOR_LEFT, Property.TEXT_ANCHOR_RIGHT, Property.TEXT_ANCHOR_TOP, Property.TEXT_ANCHOR_BOTTOM),
                ),
                PropertyFactory.textRadialOffset(NAME_OFFSET_EMS),
                PropertyFactory.textJustify(Property.TEXT_JUSTIFY_AUTO),
                PropertyFactory.textColor(tint),
                PropertyFactory.textHaloColor(halo),
                PropertyFactory.textHaloWidth(NAME_OUTLINE),
                PropertyFactory.textHaloBlur(NAME_OUTLINE_BLUR),
                PropertyFactory.textRotationAlignment(Property.TEXT_ROTATION_ALIGNMENT_MAP),
                PropertyFactory.textPitchAlignment(Property.TEXT_PITCH_ALIGNMENT_VIEWPORT),
            ),
    )

    /** The phone last of all, so its dot and beam are never hidden under a place's badge or name. */
    style.addImage(HEADING_BEAM, headingBeam(context, HERE_BLUE, wide = false))
    style.addImage(HEADING_BEAM_UNSURE, headingBeam(context, HERE_BLUE, wide = true))
    style.addLayer(
        SymbolLayer("$HERE-heading", HERE)
            .withFilter(Expression.all(Expression.eq(Expression.get(KIND), SPOT), Expression.has(HEADING)))
            .withProperties(
                PropertyFactory.iconImage(Expression.get(BEAM)),
                PropertyFactory.iconRotate(Expression.get(HEADING)),
                PropertyFactory.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
                PropertyFactory.iconPitchAlignment(Property.ICON_PITCH_ALIGNMENT_MAP),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
            ),
    )
    style.addLayer(
        CircleLayer(PULSE_LAYER, HERE)
            .withFilter(Expression.eq(Expression.get(KIND), SPOT))
            .withProperties(
                PropertyFactory.circleRadius(DOT_RADIUS),
                PropertyFactory.circleColor(HERE_BLUE),
                PropertyFactory.circleOpacity(0f),
            ),
    )
    /** A soft shadow under the dot, so it stands off the map as Google's does. */
    style.addLayer(
        CircleLayer("$HERE-shadow", HERE)
            .withFilter(Expression.eq(Expression.get(KIND), SPOT))
            .withProperties(
                PropertyFactory.circleRadius(DOT_RADIUS + DOT_RING + SHADOW_SPREAD),
                PropertyFactory.circleColor(BLACK),
                PropertyFactory.circleOpacity(SHADOW_ALPHA),
                PropertyFactory.circleBlur(SHADOW_BLUR),
                PropertyFactory.circleTranslate(arrayOf(0f, SHADOW_DROP)),
            ),
    )
    style.addLayer(
        CircleLayer("$HERE-dot", HERE)
            .withFilter(Expression.eq(Expression.get(KIND), SPOT))
            .withProperties(
                PropertyFactory.circleRadius(DOT_RADIUS),
                PropertyFactory.circleColor(HERE_BLUE),
                PropertyFactory.circleStrokeWidth(DOT_RING),
                PropertyFactory.circleStrokeColor(WHITE),
            ),
    )
}

/**
 * The map's own names at a point (shops, places, areas) turn with the map,
 * as chosen for Anuj (Google Maps keeps them upright); when the map leans
 * back they still stand up to be read. Names along a road already follow
 * the road. Only the map's own layers are changed, before Anuj's are added.
 */
private fun turnPointNamesWithMap(style: Style) {
    style.layers.filterIsInstance<SymbolLayer>().forEach { layer ->
        val placement = layer.symbolPlacement
        val atPoint = !placement.isExpression && (placement.value == null || placement.value == Property.SYMBOL_PLACEMENT_POINT)
        if (atPoint) {
            layer.setProperties(
                PropertyFactory.textRotationAlignment(Property.TEXT_ROTATION_ALIGNMENT_MAP),
                PropertyFactory.textPitchAlignment(Property.TEXT_PITCH_ALIGNMENT_VIEWPORT),
                PropertyFactory.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
                PropertyFactory.iconPitchAlignment(Property.ICON_PITCH_ALIGNMENT_VIEWPORT),
            )
        }
    }
}

/**
 * Each saved, visited or noticed place: a badge with its icon, name and
 * count of tied things, and the circle within which it counts as there.
 */
private fun placesCollection(places: List<Place>, radiusMeters: Int, counts: Map<PlaceId, Int>): FeatureCollection = FeatureCollection.fromFeatures(
    places.filter { it.kind != PlaceKind.IGNORED && !it.stamps.isDeleted }.flatMap { place ->
        listOf(
            Feature.fromGeometry(circle(place.latitude, place.longitude, place.radiusMeters.takeIf { it > 0 } ?: radiusMeters)).apply {
                addStringProperty(KIND, AREA)
                addStringProperty(TINT, tintOf(place))
            },
            Feature.fromGeometry(Point.fromLngLat(place.longitude, place.latitude)).apply {
                addStringProperty(KIND, SPOT)
                addStringProperty(NAME, mapName(place.name))
                addStringProperty(ID, place.id.value)
                addStringProperty(ICON, pinOf(place))
                counts[place.id]?.let { addNumberProperty(COUNT, it) }
            },
        )
    },
)

/** A name short enough for the map: cut with "…" after [MAP_NAME_LETTERS] letters, as map apps do. */
private fun mapName(name: String): String =
    if (name.length <= MAP_NAME_LETTERS) name else name.take(MAP_NAME_LETTERS).trimEnd() + "…"

private fun tintOf(place: Place): String = when (place.kind) {
    PlaceKind.VISITED -> TINT_VISITED
    PlaceKind.NOTICED, PlaceKind.SEEN -> TINT_NOTICED
    else -> TINT_SAVED
}

private fun pinOf(place: Place): String = when {
    place.isHome -> PIN_HOME
    place.kind == PlaceKind.SAVED -> PIN_SAVED
    place.kind == PlaceKind.VISITED -> PIN_VISITED
    else -> PIN_NOTICED
}

/** The phone's position as a dot, and a ring as wide as the position is unsure. */
private fun hereCollection(here: LocationFix?, heading: CompassReading?): FeatureCollection = FeatureCollection.fromFeatures(
    here?.let { fix ->
        listOf(
            Feature.fromGeometry(circle(fix.latitude, fix.longitude, fix.accuracyMeters.toInt().coerceAtLeast(1))).apply { addStringProperty(KIND, AREA) },
            Feature.fromGeometry(Point.fromLngLat(fix.longitude, fix.latitude)).apply {
                addStringProperty(KIND, SPOT)
                heading?.let { reading ->
                    addNumberProperty(HEADING, reading.degrees)
                    addStringProperty(BEAM, if (reading.unsure) HEADING_BEAM_UNSURE else HEADING_BEAM)
                }
            },
        )
    }.orEmpty(),
)

/**
 * Where the dot is drawn now, which lags the newest position while it
 * glides, and whether the map is gliding into compass mode (nothing else
 * moves the map until it is there). Plain fields: they change every frame
 * and nothing is drawn again because of them.
 */
private class DrawnDot {
    var fix: LocationFix? = null
    var entering = false
}

/** The point [part] of the way from [from] to [to] (0 to 1), with the newer position's time. */
private fun between(from: LocationFix, to: LocationFix, part: Float): LocationFix = LocationFix(
    latitude = from.latitude + (to.latitude - from.latitude) * part,
    longitude = from.longitude + (to.longitude - from.longitude) * part,
    accuracyMeters = from.accuracyMeters + (to.accuracyMeters - from.accuracyMeters) * part,
    at = to.at,
)

/** Metres between two positions, close enough over the few metres a dot moves between readings. */
private fun metresApart(a: LocationFix, b: LocationFix): Double {
    val north = (b.latitude - a.latitude) * METRES_PER_DEGREE
    val east = (b.longitude - a.longitude) * METRES_PER_DEGREE * cos(Math.toRadians(a.latitude))
    return kotlin.math.sqrt(north * north + east * east)
}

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
private const val HEADING = "heading"
private const val HEADING_BEAM = "anuj-heading-beam"
private const val HEADING_BEAM_UNSURE = "anuj-heading-beam-unsure"
private const val BEAM = "beam"
private const val PULSE_LAYER = "anuj-here-pulse"

/** The blue dot and its white ring, a little larger than before, as Google's. */
private const val DOT_RADIUS = 8f
private const val DOT_RING = 3f
private const val SHADOW_SPREAD = 2f
private const val SHADOW_ALPHA = 0.3f
private const val SHADOW_BLUR = 0.6f
private const val SHADOW_DROP = 1.5f

/** The ring sent out from the dot when the map arrives on the phone. */
private const val PULSE_RADIUS = 36f
private const val PULSE_ALPHA = 0.35f
private const val PULSE_MILLIS = 900

/** About as long as the time between two readings, so the dot is always moving and never waits. */
private const val DOT_GLIDE_MILLIS = 1_000

/** A move smaller than this is the reading wobbling, not the phone moving: the dot is just put there. */
private const val STILL_METRES = 0.5

/** Compass mode leans the map back about as far as Google Maps does, close enough in to see the streets. */
private const val COMPASS_TILT = 45.0
private const val COMPASS_ZOOM = 17.0

private const val NAME_SIZE = 13f

/** How far a name stands from the middle of its badge, in letter heights: clear of the badge's edge. */
private const val NAME_OFFSET_EMS = 1.45f
private const val NAME_OUTLINE = 1.6f
private const val NAME_OUTLINE_BLUR = 0.4f
private const val MAP_NAME_LETTERS = 20
private const val NAME_WIDTH_EMS = 10f

/** How long the map takes to turn after the phone in compass mode. */
private const val TURN_MILLIS = 250
private const val CREDIT_SHOWN_MILLIS = 4_000L
private val CreditButton = 26.dp
private const val PICKED = "anuj-picked"
private const val TINT = "tint"
private const val TINT_SAVED = "saved"
private const val TINT_VISITED = "visited"
private const val TINT_NOTICED = "noticed"
private const val COUNT = "count"
private val COUNT_SHIFT = arrayOf(11f, -11f)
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
private const val THREE_D_TILT = 60.0
private const val THREE_D_ZOOM = 16.5
private const val FLAT_TILT = 5.0
private const val COMPASS_MARGIN_DP = 12
private const val BUILDINGS_3D = "anuj-buildings-3d"
private const val BUILDING_SHADE = 0.12f
private const val BUILDINGS_FROM_ZOOM = 14f
private const val HALF = 0.5f
private const val CREDIT_BACKING = 0.7f
private const val HERE_BLUE = 0xFF1A73E8.toInt()
private const val WHITE = 0xFFFFFFFF.toInt()
private const val BLACK = 0xFF000000.toInt()
private val MapHeight = 300.dp

/** The map in a place's own sheet: smaller, so the name and buttons still fit under it. */
val PlaceCloseUpHeight = 200.dp
private val MapCorner = 16.dp

/** Far enough in from the map's edge that its rounded corner leaves the credit whole. */
private val CreditInset = 8.dp

/** The camera as saved on the phone, read back so the map opens where it was left. */
internal fun cameraOf(latitude: Double, longitude: Double, zoom: Double): CameraPosition =
    CameraPosition.Builder().target(LatLng(latitude, longitude)).zoom(zoom).build()

/**
 * Buildings that stand up with their real height when the map leans back.
 * A look whose style already draws them is left alone; a look with no
 * vector map (OpenStreetMap's own pictures) has no buildings to raise.
 * They go under the first line of words, so names stay readable over them.
 */
private fun addBuildings(style: Style, ink: Int) {
    if (style.layers.any { it is FillExtrusionLayer }) return
    if (style.getSource(VECTOR_SOURCE) == null) return
    val shade = Color.argb((BUILDING_SHADE * 255).roundToInt(), Color.red(ink), Color.green(ink), Color.blue(ink))
    val buildings = FillExtrusionLayer(BUILDINGS_3D, VECTOR_SOURCE).apply {
        sourceLayer = "building"
        minZoom = BUILDINGS_FROM_ZOOM
        setProperties(
            PropertyFactory.fillExtrusionColor(shade),
            PropertyFactory.fillExtrusionHeight(Expression.coalesce(Expression.get("render_height"), Expression.literal(BUILDING_HEIGHT_GUESS))),
            PropertyFactory.fillExtrusionBase(Expression.coalesce(Expression.get("render_min_height"), Expression.literal(0))),
            PropertyFactory.fillExtrusionOpacity(BUILDING_OPACITY),
        )
    }
    val firstWords = style.layers.firstOrNull { it is SymbolLayer }?.id
    if (firstWords != null) style.addLayerBelow(buildings, firstWords) else style.addLayer(buildings)
}

private const val VECTOR_SOURCE = "openmaptiles"
private const val BUILDING_HEIGHT_GUESS = 8
private const val BUILDING_OPACITY = 0.85f

/**
 * A named spot of the map itself, tapped: a shop, a park, a station.
 *
 * @property kind what OpenStreetMap calls it ("Supermarket", "Park"), in plain words, or empty
 */
data class MapPoi(val name: String, val kind: String, val latitude: Double, val longitude: Double)

/** The named spot drawn under [point], if there is one: the map's own icons and names, not the app's place badges. */
private fun poiAt(map: MapLibreMap, point: LatLng): MapPoi? {
    val screen = map.projection.toScreenLocation(point)
    val box = RectF(screen.x - POI_REACH_PX, screen.y - POI_REACH_PX, screen.x + POI_REACH_PX, screen.y + POI_REACH_PX)
    val found = map.queryRenderedFeatures(box).firstOrNull { feature ->
        feature.geometry() is Point && !feature.getStringProperty(NAME).isNullOrBlank() &&
            (feature.hasProperty("class") || feature.hasProperty("subclass"))
    } ?: return null
    val at = found.geometry() as Point
    val kind = (found.getStringProperty("subclass") ?: found.getStringProperty("class")).orEmpty()
    return MapPoi(
        name = found.getStringProperty(NAME),
        kind = kind.replace('_', ' ').replaceFirstChar { it.uppercase() },
        latitude = at.latitude(),
        longitude = at.longitude(),
    )
}

private const val POI_REACH_PX = 24f

private val StackWidth: Dp = 46.dp
private val StackCorner: Dp = 14.dp
private val StackShadow: Dp = 10.dp
private val StackShadowInk = ComposeColor(0xFF0F172A)
private val ON_GREEN = ComposeColor(0xFF1B8755)
private const val ON_BLEND = 0.7f
private const val RULE_SOFT = 0.5f
private const val TURNED_DEGREES = 1f

/** A column of map buttons on one white card with a soft shadow, the buttons divided by thin lines. */
@Composable
private fun MapButtonStack(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(StackCorner),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .width(StackWidth)
            .shadow(StackShadow, RoundedCornerShape(StackCorner), ambientColor = StackShadowInk, spotColor = StackShadowInk),
    ) { Column(content = content) }
}

/**
 * The where-am-I button as Google Maps draws it: round and white on its
 * own, never filled; a grey crosshair while the map is away from the phone,
 * a blue one on it, a compass in compass mode.
 */
@Composable
private fun HereButton(label: String, icon: ImageVector, tint: ComposeColor, onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .size(StackWidth)
            .shadow(StackShadow, CircleShape, ambientColor = StackShadowInk, spotColor = StackShadowInk),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
                .semantics { contentDescription = label },
        ) { Icon(icon, contentDescription = null, tint = tint) }
    }
}

@Composable
private fun StackRule() {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = RULE_SOFT))
}

/**
 * One button of a stack. While [on] (a menu it opened is open, the map is
 * in 3D) it is filled with the main colour, so its state is seen.
 *
 * @param label read aloud, as the button shows only an icon or a short word
 */
@Composable
private fun MapStackButton(label: String, onClick: () -> Unit, on: Boolean = false, face: @Composable () -> Unit) {
    /** On, the button takes the blue-to-green of the Geofence page's chosen buttons; off, it is white with a slate icon. */
    val onFill = Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, lerp(MaterialTheme.colorScheme.primary, ON_GREEN, ON_BLEND)))
    val ink = if (on) ComposeColor.White else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(StackWidth)
            .then(if (on) Modifier.background(onFill) else Modifier)
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
    ) {
        CompositionLocalProvider(LocalContentColor provides ink) { face() }
    }
}

/**
 * The map types as cards, each with a small drawn picture of how it looks,
 * its name and one line on what it is best for; the one in use is outlined.
 */
@Composable
private fun LookCards(current: MapLook, onPick: (MapLook) -> Unit, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(StackCorner),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 6.dp,
        modifier = modifier.widthIn(max = LookCardsWidth),
    ) {
        Column(
            modifier = Modifier.padding(RowGap).heightIn(max = LookCardsHeight).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(TextGap * 3),
        ) {
            Text(
                stringResource(R.string.map_type),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = TextGap * 2, bottom = TextGap),
            )
            MapLook.entries.forEach { one ->
                val chosen = one == current
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(RowGap),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(StackCorner - TextGap))
                        .border(
                            2.dp,
                            if (chosen) MaterialTheme.colorScheme.primary else ComposeColor.Transparent,
                            RoundedCornerShape(StackCorner - TextGap),
                        )
                        .background(if (chosen) MaterialTheme.colorScheme.primaryContainer.copy(alpha = CHOSEN_WASH) else MaterialTheme.colorScheme.surfaceContainerLow)
                        .clickable(role = Role.RadioButton) { onPick(one) }
                        .padding(TextGap * 3),
                ) {
                    LookPicture(one)
                    Column(verticalArrangement = Arrangement.spacedBy(TextGap)) {
                        Text(stringResource(one.label()), style = MaterialTheme.typography.titleSmall)
                        Text(stringResource(one.detail()), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

private val LookCardsWidth: Dp = 280.dp
private val LookCardsHeight: Dp = 340.dp
private val LookPictureSize: Dp = 48.dp
private const val CHOSEN_WASH = 0.45f

/**
 * A small picture of a map type, drawn in its own colours: the land, a park,
 * a river and two roads. Drawn, not downloaded, so the cards show with no
 * internet.
 */
@Composable
private fun LookPicture(look: MapLook) {
    val paint = when (look) {
        MapLook.BRIGHT -> LookPaint(0xFFF8F4F0, 0xFFC8E6A0, 0xFFA5CFEF, 0xFFF9C66B)
        MapLook.LIBERTY -> LookPaint(0xFFF2EFE9, 0xFFD8E8C8, 0xFFA9D4F2, 0xFFFFFFFF)
        MapLook.POSITRON -> LookPaint(0xFFF2F3F4, 0xFFE3E8E3, 0xFFD4DADC, 0xFFFFFFFF)
        MapLook.OSM -> LookPaint(0xFFF2EFE9, 0xFFADD19E, 0xFFAAD3DF, 0xFFFCD6A4)
    }
    Canvas(Modifier.size(LookPictureSize).clip(RoundedCornerShape(StackCorner - TextGap * 2))) {
        drawRect(ComposeColor(paint.land))
        drawCircle(ComposeColor(paint.park), radius = size.width * 0.3f, center = Offset(size.width * 0.25f, size.height * 0.28f))
        val river = Path().apply {
            moveTo(size.width * 0.55f, 0f)
            cubicTo(size.width * 0.75f, size.height * 0.35f, size.width * 0.45f, size.height * 0.65f, size.width * 0.70f, size.height)
        }
        drawPath(river, ComposeColor(paint.water), style = Stroke(size.width * 0.12f))
        drawLine(ComposeColor(paint.road), Offset(0f, size.height * 0.7f), Offset(size.width, size.height * 0.55f), size.width * 0.09f)
        drawLine(ComposeColor(paint.road), Offset(size.width * 0.3f, size.height), Offset(size.width * 0.38f, 0f), size.width * 0.06f)
        drawRect(ComposeColor.Black.copy(alpha = 0.08f), style = Stroke(1f))
    }
}

private class LookPaint(val land: Long, val park: Long, val water: Long, val road: Long)

