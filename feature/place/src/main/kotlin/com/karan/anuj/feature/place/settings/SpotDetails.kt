package com.karan.anuj.feature.place.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.karan.anuj.core.ui.components.AnujBottomSheet
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.SettingsFact
import com.karan.anuj.core.ui.components.SettingsGroup
import com.karan.anuj.core.ui.components.SettingsLink
import com.karan.anuj.core.ui.components.SettingsRule
import com.karan.anuj.core.ui.components.TextGap
import com.karan.anuj.feature.place.R
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

/**
 * What OpenStreetMap knows of a spot beyond its name: its address, when it
 * is open, a phone number and a website. Any of them may be missing; many
 * small shops have only an address.
 */
data class SpotDetails(val address: String?, val hours: String?, val phone: String?, val website: String?)

/**
 * Looks a tapped spot up in Nominatim by its name, only in a small box
 * around where it was tapped, so the answer is that shop and not another
 * of the same name. With no match there, the address of the point itself
 * is read instead. The map's own connection is used, so the request names
 * the app and stops when the internet for maps is off.
 */
internal suspend fun lookUp(store: PlaceMapStore, spot: MapPoi): Result<SpotDetails> = withContext(Dispatchers.IO) {
    runCatching {
        val box = "${spot.longitude - NEAR},${spot.latitude + NEAR},${spot.longitude + NEAR},${spot.latitude - NEAR}"
        val search = SEARCH.toHttpUrl().newBuilder()
            .addQueryParameter("q", spot.name)
            .addQueryParameter("format", "jsonv2")
            .addQueryParameter("viewbox", box)
            .addQueryParameter("bounded", "1")
            .addQueryParameter("extratags", "1")
            .addQueryParameter("limit", "1")
            .build()
        val found = JSONArray(fetch(store, search.toString())).optJSONObject(0)
        if (found != null) return@runCatching details(found)
        val reverse = REVERSE.toHttpUrl().newBuilder()
            .addQueryParameter("lat", spot.latitude.toString())
            .addQueryParameter("lon", spot.longitude.toString())
            .addQueryParameter("format", "jsonv2")
            .addQueryParameter("zoom", "18")
            .addQueryParameter("extratags", "1")
            .build()
        details(JSONObject(fetch(store, reverse.toString())))
    }
}

private fun fetch(store: PlaceMapStore, url: String): String {
    val request = Request.Builder().url(url).header("Accept-Language", Locale.getDefault().toLanguageTag()).build()
    return store.http.newCall(request).execute().use { response ->
        if (!response.isSuccessful) throw IOException("Lookup answered ${response.code}")
        response.body?.string().orEmpty()
    }
}

private fun details(one: JSONObject): SpotDetails {
    val tags = one.optJSONObject("extratags")
    fun tag(vararg keys: String) = keys.firstNotNullOfOrNull { key -> tags?.optString(key)?.takeIf { it.isNotBlank() } }
    return SpotDetails(
        address = one.optString("display_name").takeIf { it.isNotBlank() },
        hours = tag("opening_hours"),
        phone = tag("phone", "contact:phone"),
        website = tag("website", "contact:website", "url"),
    )
}

private const val SEARCH = "https://nominatim.openstreetmap.org/search"
private const val REVERSE = "https://nominatim.openstreetmap.org/reverse"

/** Half the side of the box a spot is looked for in, in degrees: about 300 m. */
private const val NEAR = 0.003

/**
 * The sheet of a spot tapped on the map, as map apps show one: its name and
 * kind, then whatever OpenStreetMap knows (address, hours, phone, website),
 * then what can be done with it: save it as a place, or get directions in
 * the phone's map app.
 */
@Composable
internal fun SpotSheet(spot: MapPoi, store: PlaceMapStore, onSave: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var details by remember(spot) { mutableStateOf<Result<SpotDetails>?>(null) }
    LaunchedEffect(spot) { details = if (store.online()) lookUp(store, spot) else Result.failure(IOException("offline")) }

    AnujBottomSheet(onDismiss = onDismiss, title = spot.name) {
        if (spot.kind.isNotBlank()) {
            Text(
                spot.kind,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = RowGap),
            )
        }
        val known = details
        val line = when {
            !store.online() -> stringResource(R.string.spot_offline)
            known == null -> stringResource(R.string.spot_looking)
            known.isFailure -> stringResource(R.string.spot_failed)
            else -> null
        }
        if (line != null) {
            Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = RowGap))
        }
        known?.getOrNull()?.let { found ->
            val facts = listOfNotNull(
                found.address?.let { Fact(Icons.Filled.Place, it, null) },
                found.hours?.let { Fact(Icons.Filled.Schedule, it, null) },
                found.phone?.let { Fact(Icons.Filled.Call, it) { dial(context, it) } },
                found.website?.let { Fact(Icons.Filled.Language, it) { browse(context, it) } },
            )
            if (facts.isNotEmpty()) {
                SettingsGroup(title = null) {
                    facts.forEachIndexed { index, fact ->
                        if (index > 0) SettingsRule()
                        val tap = fact.onTap
                        if (tap != null) SettingsLink(label = fact.words, value = null, onClick = tap, icon = fact.icon) else SettingsFact(fact.words, fact.icon)
                    }
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(TextGap)) {
            SettingsGroup(title = null) {
                SettingsLink(label = stringResource(R.string.spot_save), value = null, onClick = onSave, icon = Icons.Filled.AddLocationAlt)
                SettingsRule()
                SettingsLink(
                    label = stringResource(R.string.spot_directions),
                    value = null,
                    onClick = { directions(context, spot) },
                    icon = Icons.Filled.Directions,
                )
            }
        }
    }
}

private class Fact(val icon: ImageVector, val words: String, val onTap: (() -> Unit)? = null)

private fun dial(context: Context, number: String) = start(context, Intent(Intent.ACTION_DIAL, Uri.parse("tel:${number.substringBefore(';').trim()}")))

private fun browse(context: Context, address: String) {
    val url = if (address.startsWith("http")) address else "https://$address"
    start(context, Intent(Intent.ACTION_VIEW, Uri.parse(url)))
}

/** Directions open in whatever map app the phone has, which asks how to travel; Anuj has no routes of its own. */
private fun directions(context: Context, spot: MapPoi) =
    start(context, Intent(Intent.ACTION_VIEW, Uri.parse("geo:${spot.latitude},${spot.longitude}?q=${spot.latitude},${spot.longitude}(${Uri.encode(spot.name)})")))

private fun start(context: Context, intent: Intent) {
    try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (none: ActivityNotFoundException) {
        // No app on the phone takes it; the line simply does nothing.
    }
}
