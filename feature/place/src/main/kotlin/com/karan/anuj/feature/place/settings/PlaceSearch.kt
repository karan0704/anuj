package com.karan.anuj.feature.place.settings

import org.maplibre.android.geometry.LatLng
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runInterruptible
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.json.JSONObject

/**
 * A place found by a search.
 *
 * @property name its own name, such as "Phoenix Mall"
 * @property detail the full address, for the grey line under the name
 */
data class FoundPlace(val name: String, val detail: String, val latitude: Double, val longitude: Double)

/**
 * Finds places by name or address with Photon, a search over OpenStreetMap's
 * data made for searching as you type (komoot's public server: free, no
 * key). Its fair use is kept: a search goes only after a pause in typing, a
 * new letter drops the one on its way, and every request names the app (the
 * map's own User-Agent). Places near the middle of the map come first.
 * OpenStreetMap's own search (Nominatim) is not used: its rules forbid
 * searching as you type.
 */
class PlaceSearch(private val store: PlaceMapStore) {

    /** @return the places found, best first; empty when none; an error when the search could not be made (no internet) */
    suspend fun find(words: String, near: LatLng?): Result<List<FoundPlace>> = runCatching {
        val url = SEARCH.toHttpUrl().newBuilder()
            .addQueryParameter("q", words.trim())
            .addQueryParameter("limit", MOST_RESULTS.toString())
            .apply {
                near?.let {
                    addQueryParameter("lat", it.latitude.toString())
                    addQueryParameter("lon", it.longitude.toString())
                }
                Locale.getDefault().language.takeIf { it in LANGUAGES }?.let { addQueryParameter("lang", it) }
            }
            .build()
        /** Interruptible, so a search dropped by the next letter stops its request too. */
        runInterruptible(Dispatchers.IO) {
            store.http.newCall(Request.Builder().url(url).build()).execute().use { response ->
                if (!response.isSuccessful) throw IOException("Search answered ${response.code}")
                read(response.body?.string().orEmpty())
            }
        }
    }.onFailure { if (it is CancellationException) throw it }

    /** Photon answers in GeoJSON: each place a point with its name and the parts of its address. */
    private fun read(body: String): List<FoundPlace> {
        val features = JSONObject(body).optJSONArray("features") ?: return emptyList()
        return (0 until features.length()).mapNotNull { i ->
            val feature = features.getJSONObject(i)
            val point = feature.optJSONObject("geometry")?.optJSONArray("coordinates") ?: return@mapNotNull null
            val about = feature.optJSONObject("properties") ?: JSONObject()
            val street = listOf(about.optString("housenumber"), about.optString("street")).filter { it.isNotBlank() }.joinToString(" ")
            val parts = listOf(street, about.optString("district"), about.optString("city"), about.optString("state"), about.optString("country"))
                .filter { it.isNotBlank() }
                .distinct()
            val name = about.optString("name").ifBlank { parts.firstOrNull().orEmpty() }
            if (name.isBlank()) return@mapNotNull null
            FoundPlace(name = name, detail = parts.filter { it != name }.joinToString(", "), latitude = point.getDouble(1), longitude = point.getDouble(0))
        }
    }

    private companion object {
        const val SEARCH = "https://photon.komoot.io/api/"
        const val MOST_RESULTS = 8

        /** The languages Photon writes names in; any other phone language gets the names as written locally. */
        val LANGUAGES = setOf("en", "de", "fr")
    }
}
