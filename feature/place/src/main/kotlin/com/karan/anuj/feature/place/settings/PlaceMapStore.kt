package com.karan.anuj.feature.place.settings

import android.content.Context
import java.io.IOException
import java.text.DateFormat
import java.util.Date
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.tan
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import org.json.JSONObject
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.Style
import org.maplibre.android.module.http.HttpRequestUtil
import org.maplibre.android.offline.OfflineManager
import org.maplibre.android.offline.OfflineRegion
import org.maplibre.android.offline.OfflineRegionError
import org.maplibre.android.offline.OfflineRegionStatus
import org.maplibre.android.offline.OfflineTilePyramidRegionDefinition

/**
 * One map area kept on the phone for use with no internet. It is saved once
 * for the light map and once for the dark one, so [ids] holds both; the
 * tiles themselves are shared, only the look is kept twice.
 */
data class SavedArea(val ids: List<Long>, val name: String, val bytes: Long, val complete: Boolean)

/** How a "Download this area" went: under way with its share done, finished, or why it could not start or go on. */
sealed interface AreaDownload {
    /** @property waiting a part could not be fetched just now; the map engine keeps trying on its own */
    data class Going(val done: Float, val waiting: Boolean = false) : AreaDownload
    data object Finished : AreaDownload

    /** The area on screen was already saved; it was brought up to date instead of being saved twice. */
    data object Updated : AreaDownload

    /** The chosen map's rules do not allow saving areas (OpenStreetMap's own map). */
    data object NotAllowed : AreaDownload
    data object TooBig : AreaDownload

    /** The saved areas already use the space the user set for them; a new one is not started. */
    data object OverLimit : AreaDownload
    data class Failed(val reason: String) : AreaDownload
}

/**
 * Which map service draws the map, and in which look. The first three are
 * OpenFreeMap's free styles: all draw the same tiles, so a saved area serves
 * each of them once its look has been fetched, and the dark theme uses
 * OpenFreeMap's dark style. The last is OpenStreetMap's own map, the one on
 * openstreetmap.org: its rules allow apps to show it but not to download
 * areas, so with it only what has been looked at is kept.
 *
 * @property path the OpenFreeMap style's name; null for OpenStreetMap's own map
 */
enum class MapLook(val path: String?) {
    /** Colourful, like a printed street map; roads, parks and water stand out. */
    BRIGHT("bright"),

    /** Softer colours, with buildings in 3D when tilted. */
    LIBERTY("liberty"),

    /** Quiet greys that let the places stand out. */
    POSITRON("positron"),

    /** OpenStreetMap's own map, as on openstreetmap.org; dimmed a little in the dark theme. */
    OSM(null),
    ;

    /** Whether "Download this area" is allowed with this map. */
    val savesAreas: Boolean get() = path != null
}

/**
 * Everything about the Places map that is kept on the phone: where it was
 * last left, how much of what has been seen is kept, and the areas saved
 * for offline use.
 *
 * The map is OpenFreeMap's, made from OpenStreetMap data, with no key.
 * OpenFreeMap allows offline downloads of at most 3,000 tiles or 50 MB each,
 * over at most 4 connections, from an app that names itself; all map traffic
 * here keeps to that. (OpenStreetMap's own tile servers do not allow apps to
 * download areas, which is why they are not used.)
 */
class PlaceMapStore private constructor(private val context: Context) {

    private val memory get() = context.getSharedPreferences(MEMORY, Context.MODE_PRIVATE)
    private val offline get() = OfflineManager.getInstance(context)

    /** The one connection pool for everything the map fetches: tiles, styles and searches, all named as this app. */
    internal val http: OkHttpClient

    init {
        MapLibre.getInstance(context)
        MapLibre.setConnected(online())
        val version = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "1"
        val dispatcher = Dispatcher().apply {
            maxRequestsPerHost = MOST_CONNECTIONS
            maxRequests = MOST_CONNECTIONS
        }
        http = OkHttpClient.Builder()
            .dispatcher(dispatcher)
            .addInterceptor { chain ->
                // With the internet for maps off, nothing leaves the phone: the map shows only what it kept.
                if (!online()) throw IOException(OFFLINE)
                val request = chain.request().newBuilder().header("User-Agent", "Anuj/$version (${context.packageName}; Android)").build()
                // A network blocked for the app (MIUI's data restriction, a firewall) is a SecurityException,
                // which OkHttp does not catch; as an IOException the map just shows what it kept.
                try {
                    chain.proceed(request)
                } catch (blocked: SecurityException) {
                    throw IOException(blocked)
                }
            }
            .build()
        HttpRequestUtil.setOkHttpClient(http)
        applyKeptSpace(keptMegabytes())
    }

    fun lastCamera(): CameraPosition? {
        if (!memory.contains(KEY_LAT)) return null
        return cameraOf(memory.getFloat(KEY_LAT, 0f).toDouble(), memory.getFloat(KEY_LON, 0f).toDouble(), memory.getFloat(KEY_ZOOM, 0f).toDouble())
    }

    fun keepCamera(camera: CameraPosition) {
        val target = camera.target ?: return
        memory.edit()
            .putFloat(KEY_LAT, target.latitude.toFloat())
            .putFloat(KEY_LON, target.longitude.toFloat())
            .putFloat(KEY_ZOOM, camera.zoom.toFloat())
            .apply()
    }

    /** Whether the map may use the internet for its pictures, place search and area downloads; on by default. */
    fun online(): Boolean = memory.getBoolean(KEY_ONLINE, true)

    fun setOnline(on: Boolean) {
        memory.edit().putBoolean(KEY_ONLINE, on).apply()
        MapLibre.setConnected(on)
    }

    fun look(): MapLook = MapLook.entries.firstOrNull { it.name == memory.getString(KEY_LOOK, null) } ?: DEFAULT_LOOK

    fun setLook(look: MapLook) {
        memory.edit().putString(KEY_LOOK, look.name).apply()
    }

    /** The OpenFreeMap style for [dark]; only asked for when the chosen look saves areas. */
    fun styleUrl(dark: Boolean): String = STYLES + if (dark) DARK_STYLE else look().path

    /** The map's style: OpenFreeMap's by address, or OpenStreetMap's own map as a style written here. */
    fun style(dark: Boolean): Style.Builder =
        if (look().savesAreas) Style.Builder().fromUri(styleUrl(dark)) else Style.Builder().fromJson(osmStyle(dark))

    /**
     * OpenStreetMap's own tiles as a style. The names of places are drawn
     * with OpenFreeMap's fonts, which OpenStreetMap does not serve. In the
     * dark theme the map is dimmed so it does not glare.
     */
    private fun osmStyle(dark: Boolean): String {
        val paint = if (dark) """, "paint": {"raster-brightness-max": $OSM_DARK_BRIGHTNESS, "raster-saturation": $OSM_DARK_SATURATION}""" else ""
        return """{"version": 8, "glyphs": "${FONTS}{fontstack}/{range}.pbf",
            "sources": {"osm": {"type": "raster", "tiles": ["$OSM_TILES"], "tileSize": 256, "maxzoom": 19}},
            "layers": [{"id": "osm", "type": "raster", "source": "osm"$paint}]}"""
    }

    /** How many megabytes of the map seen while browsing are kept on the phone. */
    fun keptMegabytes(): Int = memory.getInt(KEY_KEPT, DEFAULT_KEPT_MB)

    fun setKeptMegabytes(megabytes: Int) {
        memory.edit().putInt(KEY_KEPT, megabytes).apply()
        applyKeptSpace(megabytes)
    }

    private fun applyKeptSpace(megabytes: Int) {
        offline.setMaximumAmbientCacheSize(
            megabytes * BYTES_PER_MB,
            object : OfflineManager.FileSourceCallback {
                override fun onSuccess() = Unit
                override fun onError(message: String) = Unit
            },
        )
    }

    /** How many megabytes the saved areas may use together; 0 is no limit, the default, as nothing is deleted unless asked. */
    fun areaLimitMegabytes(): Int = memory.getInt(KEY_AREA_LIMIT, NO_LIMIT)

    fun setAreaLimitMegabytes(megabytes: Int) {
        memory.edit().putInt(KEY_AREA_LIMIT, megabytes).apply()
    }

    fun areas(onList: (List<SavedArea>) -> Unit) {
        offline.listOfflineRegions(
            object : OfflineManager.ListOfflineRegionsCallback {
                override fun onList(offlineRegions: Array<OfflineRegion>?) {
                    val regions = offlineRegions.orEmpty().toList()
                    if (regions.isEmpty()) {
                        onList(emptyList())
                        return
                    }
                    val found = sortedMapOf<Long, Pair<Long, Boolean>>()
                    fun reportWhenAll() {
                        if (found.size < regions.size) return
                        onList(
                            regions.groupBy(::nameOf).map { (name, group) ->
                                val states = group.map { found.getValue(it.id) }
                                SavedArea(group.map { it.id }, name, states.sumOf { it.first }, states.all { it.second })
                            }.sortedBy { it.ids.min() },
                        )
                    }
                    regions.forEach { region ->
                        region.getStatus(
                            object : OfflineRegion.OfflineRegionStatusCallback {
                                override fun onStatus(status: OfflineRegionStatus?) {
                                    found[region.id] = (status?.completedResourceSize ?: 0) to (status?.isComplete == true)
                                    reportWhenAll()
                                }

                                override fun onError(error: String?) {
                                    found[region.id] = 0L to false
                                    reportWhenAll()
                                }
                            },
                        )
                    }
                }

                override fun onError(error: String) = onList(emptyList())
            },
        )
    }

    /** Removes every part of one saved area (its light and dark copies). */
    fun remove(ids: List<Long>, onDone: () -> Unit) {
        offline.listOfflineRegions(
            object : OfflineManager.ListOfflineRegionsCallback {
                override fun onList(offlineRegions: Array<OfflineRegion>?) {
                    val doomed = offlineRegions.orEmpty().filter { it.id in ids }
                    if (doomed.isEmpty()) return onDone()
                    var left = doomed.size
                    val one = object : OfflineRegion.OfflineRegionDeleteCallback {
                        override fun onDelete() = next()
                        override fun onError(error: String) = next()
                        fun next() {
                            left -= 1
                            if (left == 0) onDone()
                        }
                    }
                    doomed.forEach { it.delete(one) }
                }

                override fun onError(error: String) = onDone()
            },
        )
    }

    /**
     * Saves the area of [bounds] for offline use, from the level shown down
     * to street detail. An area of more than 3,000 tiles is refused (zoom in
     * for a smaller one); one that passes 50 MB while downloading is stopped
     * there, what came so far kept.
     *
     * The look of the theme in use ([dark]) is saved first, then the other
     * one, so switching theme with no internet still shows the area. The
     * second pass reuses the tiles already saved and fetches only the look.
     *
     * When a saved area already covers what is on screen, it is brought up
     * to date instead (only what changed is fetched again), so the same
     * map is never kept twice.
     *
     * A new area is not started once the saved areas use the space set for
     * them ([areaLimitMegabytes]); bringing one up to date still is.
     */
    fun download(bounds: LatLngBounds, zoom: Double, dark: Boolean, onProgress: (AreaDownload) -> Unit) {
        val low = floor(zoom).coerceIn(0.0, MOST_DETAIL) - LEVELS_ABOVE
        val from = low.coerceAtLeast(0.0)
        if (tileCount(bounds, from.toInt(), MOST_DETAIL.toInt()) > MOST_TILES) {
            onProgress(AreaDownload.TooBig)
            return
        }
        if (!look().savesAreas) {
            onProgress(AreaDownload.NotAllowed)
            return
        }
        val looks = listOf(styleUrl(dark), styleUrl(!dark))
        offline.listOfflineRegions(
            object : OfflineManager.ListOfflineRegionsCallback {
                override fun onList(offlineRegions: Array<OfflineRegion>?) {
                    val covering = offlineRegions.orEmpty().filter { covers(it, bounds, from) }
                    val name = covering.firstOrNull()?.let(::nameOf)
                        ?: DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date())
                    val done = if (covering.isEmpty()) AreaDownload.Finished else AreaDownload.Updated
                    fun step(index: Int) {
                        if (index == looks.size) return onProgress(done)
                        val base = if (index == 0) 0f else FIRST_SHARE
                        val share = if (index == 0) FIRST_SHARE else 1f - FIRST_SHARE
                        val report = { progress: AreaDownload ->
                            when (progress) {
                                AreaDownload.Finished -> step(index + 1)
                                is AreaDownload.Going -> onProgress(progress.copy(done = base + progress.done * share))
                                else -> onProgress(progress)
                            }
                        }
                        val existing = covering.firstOrNull { styleOf(it) == looks[index] }
                        if (existing != null) refresh(existing, report) else create(bounds, from, looks[index], name, report)
                    }
                    val limit = areaLimitMegabytes()
                    if (covering.isEmpty() && limit > NO_LIMIT) {
                        areas { kept -> if (kept.sumOf { it.bytes } >= limit * BYTES_PER_MB) onProgress(AreaDownload.OverLimit) else step(0) }
                    } else {
                        step(0)
                    }
                }

                override fun onError(error: String) = onProgress(AreaDownload.Failed(error))
            },
        )
    }

    /** True when [region] already holds all of [bounds] from level [from] down. */
    private fun covers(region: OfflineRegion, bounds: LatLngBounds, from: Double): Boolean {
        val definition = region.definition as? OfflineTilePyramidRegionDefinition ?: return false
        val kept = definition.bounds ?: return false
        return kept.latitudeNorth >= bounds.latitudeNorth && kept.latitudeSouth <= bounds.latitudeSouth &&
            kept.longitudeEast >= bounds.longitudeEast && kept.longitudeWest <= bounds.longitudeWest &&
            definition.minZoom <= from
    }

    private fun styleOf(region: OfflineRegion): String? = (region.definition as? OfflineTilePyramidRegionDefinition)?.styleURL

    /** Marks what [region] holds as old, then downloads it again; whatever has not changed comes back as "not modified". */
    private fun refresh(region: OfflineRegion, onProgress: (AreaDownload) -> Unit) {
        region.invalidate(
            object : OfflineRegion.OfflineRegionInvalidateCallback {
                override fun onInvalidate() = follow(region, onProgress)
                override fun onError(error: String) = follow(region, onProgress)
            },
        )
    }

    private fun create(bounds: LatLngBounds, from: Double, style: String, name: String, onProgress: (AreaDownload) -> Unit) {
        val pixelRatio = context.resources.displayMetrics.density
        val definition = OfflineTilePyramidRegionDefinition(style, bounds, from, MOST_DETAIL, pixelRatio)
        val metadata = JSONObject().put(META_NAME, name).toString().toByteArray()
        offline.createOfflineRegion(
            definition,
            metadata,
            object : OfflineManager.CreateOfflineRegionCallback {
                override fun onCreate(offlineRegion: OfflineRegion) = follow(offlineRegion, onProgress)
                override fun onError(error: String) = onProgress(AreaDownload.Failed(error))
            },
        )
    }

    private fun follow(region: OfflineRegion, onProgress: (AreaDownload) -> Unit) {
        var waiting = false
        var done = 0f
        region.setObserver(
            object : OfflineRegion.OfflineRegionObserver {
                override fun onStatusChanged(status: OfflineRegionStatus) {
                    when {
                        status.isComplete -> {
                            region.setDownloadState(OfflineRegion.STATE_INACTIVE)
                            onProgress(AreaDownload.Finished)
                        }
                        status.completedResourceSize > MOST_BYTES -> {
                            region.setDownloadState(OfflineRegion.STATE_INACTIVE)
                            onProgress(AreaDownload.TooBig)
                        }
                        else -> {
                            done = status.completedResourceCount.toFloat() / status.requiredResourceCount.coerceAtLeast(1)
                            onProgress(AreaDownload.Going(done, waiting))
                            waiting = false
                        }
                    }
                }

                /** A part that failed is tried again by the map engine, so the download goes on; the line only says it is waiting. */
                override fun onError(error: OfflineRegionError) {
                    waiting = true
                    onProgress(AreaDownload.Going(done, waiting = true))
                }

                override fun mapboxTileCountLimitExceeded(limit: Long) {
                    region.setDownloadState(OfflineRegion.STATE_INACTIVE)
                    onProgress(AreaDownload.TooBig)
                }
            },
        )
        region.setDownloadState(OfflineRegion.STATE_ACTIVE)
    }

    private fun nameOf(region: OfflineRegion): String =
        runCatching { JSONObject(String(region.metadata)).optString(META_NAME) }.getOrNull().orEmpty()

    companion object {
        private const val MEMORY = "place_map"
        private const val KEY_ONLINE = "online"
        private const val OFFLINE = "The internet for maps is off"
        private const val KEY_LAT = "lat"
        private const val KEY_LON = "lon"
        private const val KEY_ZOOM = "zoom"
        private const val KEY_KEPT = "kept_mb"
        private const val KEY_LOOK = "look"
        private const val KEY_AREA_LIMIT = "area_limit_mb"
        const val NO_LIMIT = 0
        val AREA_LIMIT_CHOICES = listOf(NO_LIMIT, 100, 250, 500, 1000)
        private const val STYLES = "https://tiles.openfreemap.org/styles/"
        private const val DARK_STYLE = "dark"
        private const val FONTS = "https://tiles.openfreemap.org/fonts/"
        private const val OSM_TILES = "https://tile.openstreetmap.org/{z}/{x}/{y}.png"
        private const val OSM_DARK_BRIGHTNESS = 0.7
        private const val OSM_DARK_SATURATION = -0.3
        val DEFAULT_LOOK = MapLook.BRIGHT
        private const val META_NAME = "name"
        private const val MOST_CONNECTIONS = 4
        private const val MOST_TILES = 3_000L
        private const val MOST_BYTES = 50L * 1024 * 1024
        private const val BYTES_PER_MB = 1024L * 1024

        /** OpenFreeMap's tiles stop at level 14; closer views draw from those. */
        private const val MOST_DETAIL = 14.0
        private const val LEVELS_ABOVE = 3.0

        /** How much of the progress the first look takes; the second fetches little beyond it. */
        private const val FIRST_SHARE = 0.9f
        const val DEFAULT_KEPT_MB = 50
        val KEPT_CHOICES = listOf(25, 50, 100, 200)

        @Volatile
        private var only: PlaceMapStore? = null

        fun get(context: Context): PlaceMapStore = only ?: synchronized(this) {
            only ?: PlaceMapStore(context.applicationContext).also { only = it }
        }

        /**
         * The store, or null where the map's native engine cannot load (a
         * phone without it, or the walk-through test on the computer); the
         * Places screen then leaves the map out and works as before.
         */
        fun getOrNull(context: Context): PlaceMapStore? = try {
            get(context)
        } catch (missing: UnsatisfiedLinkError) {
            null
        }

        /** How many tiles cover [bounds] at every level from [from] to [to]. */
        internal fun tileCount(bounds: LatLngBounds, from: Int, to: Int): Long = (from..to).sumOf { z ->
            val n = 1 shl z
            fun x(lon: Double) = floor((lon + 180) / 360 * n).toLong().coerceIn(0, n - 1L)
            fun y(lat: Double): Long {
                val r = lat * PI / 180
                return floor((1 - ln(tan(r) + 1 / kotlin.math.cos(r)) / PI) / 2 * n).toLong().coerceIn(0, n - 1L)
            }
            (x(bounds.longitudeEast) - x(bounds.longitudeWest) + 1) * (y(bounds.latitudeSouth) - y(bounds.latitudeNorth) + 1)
        }
    }
}
