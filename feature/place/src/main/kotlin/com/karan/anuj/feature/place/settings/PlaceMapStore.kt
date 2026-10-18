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
import org.maplibre.android.module.http.HttpRequestUtil
import org.maplibre.android.offline.OfflineManager
import org.maplibre.android.offline.OfflineRegion
import org.maplibre.android.offline.OfflineRegionError
import org.maplibre.android.offline.OfflineRegionStatus
import org.maplibre.android.offline.OfflineTilePyramidRegionDefinition

/** One map area kept on the phone for use with no internet. */
data class SavedArea(val id: Long, val name: String, val bytes: Long, val complete: Boolean)

/** How a "Download this area" went: under way with its share done, finished, or why it could not start or go on. */
sealed interface AreaDownload {
    data class Going(val done: Float) : AreaDownload
    data object Finished : AreaDownload
    data object TooBig : AreaDownload
    data class Failed(val reason: String) : AreaDownload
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

    init {
        MapLibre.getInstance(context)
        val version = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "1"
        val dispatcher = Dispatcher().apply {
            maxRequestsPerHost = MOST_CONNECTIONS
            maxRequests = MOST_CONNECTIONS
        }
        val client = OkHttpClient.Builder()
            .dispatcher(dispatcher)
            .addInterceptor { chain ->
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
        HttpRequestUtil.setOkHttpClient(client)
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

    fun areas(onList: (List<SavedArea>) -> Unit) {
        offline.listOfflineRegions(
            object : OfflineManager.ListOfflineRegionsCallback {
                override fun onList(offlineRegions: Array<OfflineRegion>?) {
                    val regions = offlineRegions.orEmpty().toList()
                    if (regions.isEmpty()) {
                        onList(emptyList())
                        return
                    }
                    val found = sortedMapOf<Long, SavedArea>()
                    regions.forEach { region ->
                        region.getStatus(
                            object : OfflineRegion.OfflineRegionStatusCallback {
                                override fun onStatus(status: OfflineRegionStatus?) {
                                    found[region.id] = SavedArea(region.id, nameOf(region), status?.completedResourceSize ?: 0, status?.isComplete == true)
                                    if (found.size == regions.size) onList(found.values.toList())
                                }

                                override fun onError(error: String?) {
                                    found[region.id] = SavedArea(region.id, nameOf(region), 0, false)
                                    if (found.size == regions.size) onList(found.values.toList())
                                }
                            },
                        )
                    }
                }

                override fun onError(error: String) = onList(emptyList())
            },
        )
    }

    fun remove(id: Long, onDone: () -> Unit) {
        offline.listOfflineRegions(
            object : OfflineManager.ListOfflineRegionsCallback {
                override fun onList(offlineRegions: Array<OfflineRegion>?) {
                    val region = offlineRegions?.firstOrNull { it.id == id } ?: return onDone()
                    region.delete(
                        object : OfflineRegion.OfflineRegionDeleteCallback {
                            override fun onDelete() = onDone()
                            override fun onError(error: String) = onDone()
                        },
                    )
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
     */
    fun download(bounds: LatLngBounds, zoom: Double, dark: Boolean, onProgress: (AreaDownload) -> Unit) {
        val low = floor(zoom).coerceIn(0.0, MOST_DETAIL) - LEVELS_ABOVE
        val from = low.coerceAtLeast(0.0)
        if (tileCount(bounds, from.toInt(), MOST_DETAIL.toInt()) > MOST_TILES) {
            onProgress(AreaDownload.TooBig)
            return
        }
        val pixelRatio = context.resources.displayMetrics.density
        val definition = OfflineTilePyramidRegionDefinition(styleUrl(dark), bounds, from, MOST_DETAIL, pixelRatio)
        val name = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date())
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
                            val needed = status.requiredResourceCount.coerceAtLeast(1)
                            onProgress(AreaDownload.Going(status.completedResourceCount.toFloat() / needed))
                        }
                    }
                }

                override fun onError(error: OfflineRegionError) = onProgress(AreaDownload.Failed(error.message))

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
        private const val KEY_LAT = "lat"
        private const val KEY_LON = "lon"
        private const val KEY_ZOOM = "zoom"
        private const val KEY_KEPT = "kept_mb"
        private const val META_NAME = "name"
        private const val MOST_CONNECTIONS = 4
        private const val MOST_TILES = 3_000L
        private const val MOST_BYTES = 50L * 1024 * 1024
        private const val BYTES_PER_MB = 1024L * 1024

        /** OpenFreeMap's tiles stop at level 14; closer views draw from those. */
        private const val MOST_DETAIL = 14.0
        private const val LEVELS_ABOVE = 3.0
        const val DEFAULT_KEPT_MB = 50
        val KEPT_CHOICES = listOf(25, 50, 100, 200)

        fun styleUrl(dark: Boolean): String = "https://tiles.openfreemap.org/styles/" + if (dark) "dark" else "liberty"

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
