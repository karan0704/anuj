package com.karan.anuj.screens

import com.karan.anuj.core.ui.components.GradientSegments
import com.karan.anuj.core.ui.components.fieldCard
import com.karan.anuj.core.ui.components.ScreenPadding
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.AnujSwitch
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import java.io.File
import com.karan.anuj.core.ui.components.DoodlePicture
import com.caverock.androidsvg.PreserveAspectRatio
import com.caverock.androidsvg.SVG
import androidx.lifecycle.viewModelScope
import androidx.compose.ui.graphics.asImageBitmap
import android.graphics.Canvas
import android.graphics.BitmapFactory
import android.graphics.Bitmap
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import javax.inject.Singleton
import dagger.hilt.android.qualifiers.ApplicationContext
import com.karan.anuj.core.ui.components.DoodleStyle
import android.content.Context
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.karan.anuj.core.ui.components.ChoiceRow
import com.karan.anuj.core.ui.components.IconBadge
import com.karan.anuj.core.ui.components.SectionTitle
import com.karan.anuj.core.ui.components.SwitchRow
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** What the user chose for the page background and the cards, kept on the phone. */
@Singleton
class LookChoice @Inject constructor(@ApplicationContext context: Context) {
    private val prefs = context.getSharedPreferences("look", Context.MODE_PRIVATE)
    val doodles = MutableStateFlow(read("doodles", DoodleStyle.GARDEN))

    /** The pictures the user added, kept in the app's own folder; they never leave the phone. */
    val pictures = MutableStateFlow<List<DoodlePicture>>(emptyList())
    private val folder = File(context.filesDir, "doodles")
    private val resolver = context.contentResolver

    init {
        CoroutineScope(Dispatchers.IO).launch { pictures.value = load() }
    }

    /** Adds the chosen files: an SVG is drawn once to a small picture, any other image is shrunk; nothing else is read from them. */
    suspend fun add(uris: List<Uri>) = withContext(Dispatchers.IO) {
        folder.mkdirs()
        uris.forEach { uri ->
            if ((folder.listFiles()?.size ?: 0) >= MAX_PICTURES) return@forEach
            runCatching { save(uri) }
        }
        pictures.value = load()
    }

    fun clearPictures() {
        folder.deleteRecursively()
        pictures.value = emptyList()
    }

    private fun save(uri: Uri) {
        val name = uri.lastPathSegment.orEmpty()
        val svg = resolver.getType(uri) == "image/svg+xml" || name.endsWith(".svg", ignoreCase = true)
        val bitmap = if (svg) {
            resolver.openInputStream(uri)?.use { stream ->
                val drawing = SVG.getFromInputStream(stream)
                drawing.setDocumentPreserveAspectRatio(PreserveAspectRatio.LETTERBOX)
                val picture = drawing.renderToPicture(PICTURE_SIDE, PICTURE_SIDE)
                Bitmap.createBitmap(PICTURE_SIDE, PICTURE_SIDE, Bitmap.Config.ARGB_8888).also { Canvas(it).drawPicture(picture) }
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val sample = generateSequence(1) { it * 2 }.first { maxOf(bounds.outWidth, bounds.outHeight) / it <= PICTURE_SIDE * 2 }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
        } ?: return
        val file = File(folder, (if (svg) "s_" else "p_") + System.nanoTime() + ".png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun load(): List<DoodlePicture> =
        folder.listFiles().orEmpty().sortedBy { it.name }.mapNotNull { file ->
            BitmapFactory.decodeFile(file.path)?.let { DoodlePicture(it.asImageBitmap(), tint = file.name.startsWith("s_")) }
        }
    val seeThrough = MutableStateFlow(prefs.getFloat("see", 0.3f))
    val strength = MutableStateFlow(prefs.getFloat("strength", 0.5f))

    fun setDoodles(style: DoodleStyle) {
        prefs.edit().putString("doodles", style.name).apply()
        doodles.value = style
    }

    fun setSeeThrough(value: Float) {
        prefs.edit().putFloat("see", value).apply()
        seeThrough.value = value
    }

    fun setStrength(value: Float) {
        prefs.edit().putFloat("strength", value).apply()
        strength.value = value
    }

    private inline fun <reified E : Enum<E>> read(key: String, default: E): E =
        prefs.getString(key, null)?.let { name -> enumValues<E>().firstOrNull { it.name == name } } ?: default
}

@HiltViewModel
class LookViewModel @Inject constructor(private val look: LookChoice) : ViewModel() {
    val doodles = look.doodles
    val seeThrough = look.seeThrough
    val strength = look.strength
    val pictures = look.pictures
    fun addPictures(uris: List<Uri>) { viewModelScope.launch { look.add(uris) } }
    fun clearPictures() = look.clearPictures()
    fun setDoodles(style: DoodleStyle) = look.setDoodles(style)
    fun setSeeThrough(value: Float) = look.setSeeThrough(value)
    fun setStrength(value: Float) = look.setStrength(value)
}

/** Hands the choice of screens to the screens that show it. */
@HiltViewModel
class ScreensViewModel @Inject constructor(private val choice: ScreenChoice) : ViewModel() {
    val shown = choice.shown
    val chosen: Boolean get() = choice.chosen
    fun set(area: Area, on: Boolean) = choice.set(area, on)
    fun preset(preset: Preset) = choice.preset(preset)
    fun useCustom() = choice.useCustom()
}

/**
 * Where the user says what to see: four starting points in a row (Simple,
 * Health, Everything and Custom, the user's own mix, which is remembered),
 * a line saying what the picked one is, then every part with a switch,
 * one card for each group. Used in the first-run walk-through and in
 * Settings, so it is the same in both places.
 */
@Composable
fun ColumnScope.ScreensPicker(viewModel: ScreensViewModel = hiltViewModel()) {
    val shown by viewModel.shown.collectAsStateWithLifecycle()
    val active = Preset.entries.firstOrNull { it.areas() == shown }
    SectionTitle(stringResource(com.karan.anuj.R.string.screens_presets))
    /** Null stands for Custom, the user's own mix. */
    GradientSegments(
        options = Preset.entries + listOf(null),
        selected = active,
        label = { stringResource(it?.label ?: com.karan.anuj.R.string.preset_custom) },
        onSelect = { picked -> if (picked == null) viewModel.useCustom() else viewModel.preset(picked) },
        modifier = Modifier.fillMaxWidth().padding(horizontal = ScreenPadding - 4.dp),
    )
    Text(
        stringResource(active?.detail ?: com.karan.anuj.R.string.preset_custom_detail),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = ScreenPadding, vertical = RowGap / 2),
    )
    AreaGroup.entries.forEach { group ->
        val areas = Area.offered.filter { it.group == group }
        if (areas.isEmpty()) return@forEach
        SectionTitle(stringResource(group.title))
        Column(Modifier.fillMaxWidth().fieldCard()) {
            areas.forEachIndexed { index, area ->
                if (index > 0) HorizontalDivider(modifier = Modifier.padding(start = RowGap), color = MaterialTheme.colorScheme.outlineVariant)
                AreaSwitch(area, area in shown) { viewModel.set(area, it) }
            }
        }
    }
}

/** A part's line inside its group's card: its icon, its name and one plain line, and the switch at the end. */
@Composable
private fun AreaSwitch(area: Area, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RowGap),
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = on, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = RowGap, vertical = RowGap),
    ) {
        IconBadge(area.icon, feature = area.feature)
        Column(Modifier.weight(1f)) {
            Text(stringResource(area.label), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(area.detail), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        AnujSwitch(checked = on)
    }
}

private const val PICTURE_SIDE = 256
private const val MAX_PICTURES = 12
