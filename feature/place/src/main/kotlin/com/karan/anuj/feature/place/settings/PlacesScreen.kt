package com.karan.anuj.feature.place.settings

import com.karan.anuj.core.ui.components.TourTargets
import com.karan.anuj.core.ui.components.TourEvents
import com.karan.anuj.core.ui.components.LocalTour
import android.Manifest
import android.content.Context
import android.text.format.DateUtils
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.karan.anuj.core.domain.place.LocationFix
import com.karan.anuj.core.domain.place.LocationSource
import com.karan.anuj.core.domain.place.Place
import com.karan.anuj.core.domain.place.PlaceActions
import com.karan.anuj.core.domain.place.PlaceId
import com.karan.anuj.core.domain.place.PlaceKind
import com.karan.anuj.core.domain.place.PlaceMoment
import com.karan.anuj.core.domain.place.PlaceSettings
import com.karan.anuj.core.domain.place.TrackPlacesUseCase
import com.karan.anuj.core.ui.components.AnujBottomSheet
import com.karan.anuj.core.ui.components.ButtonPair
import com.karan.anuj.core.ui.components.FieldCardInset
import com.karan.anuj.core.ui.components.GroupGap
import com.karan.anuj.core.ui.components.LocalVoiceInput
import com.karan.anuj.core.ui.components.OneHandColumn
import com.karan.anuj.core.ui.components.PickOne
import com.karan.anuj.core.ui.components.PrimaryButton
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.ScreenPadding
import com.karan.anuj.core.ui.components.SettingsGroup
import com.karan.anuj.core.ui.components.SettingsLink
import com.karan.anuj.core.ui.components.SettingsRadioRows
import com.karan.anuj.core.ui.components.SettingsRule
import com.karan.anuj.core.ui.components.SettingsSwitch
import com.karan.anuj.core.ui.components.SwitchRow
import com.karan.anuj.core.ui.components.TextGap
import com.karan.anuj.core.ui.components.tourTarget
import com.karan.anuj.feature.place.R
import com.karan.anuj.feature.place.platform.PlaceRunner
import dagger.hilt.android.lifecycle.HiltViewModel
import org.maplibre.android.maps.MapLibreMap
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the last "where am I" or "save here" came back with. */
enum class PlaceMessage(@StringRes val text: Int) {
    CHECKING(R.string.places_checking),
    CHECKED(R.string.places_checked),
    NO_POSITION(R.string.places_no_position),
    SAVED(R.string.places_saved_here),
}

/**
 * @property allowed location has been allowed at all
 * @property allowedClosed it has also been allowed while the app is closed
 * @property tried what the last "Try a place" brought up; null until one has been run, empty when nothing was tied
 */
data class PlacesUiState(
    val settings: PlaceSettings = PlaceSettings(),
    val places: List<Place> = emptyList(),
    val allowed: Boolean = false,
    val allowedClosed: Boolean = false,
    val message: PlaceMessage? = null,
    val tried: List<String>? = null,
)

@HiltViewModel
class PlacesViewModel @Inject constructor(
    private val actions: PlaceActions,
    private val track: TrackPlacesUseCase,
    private val runner: PlaceRunner,
    private val location: LocationSource,
) : ViewModel() {

    private val _here = MutableStateFlow<LocationFix?>(null)

    /** Where the phone is, for the map's blue dot; kept fresh while the screen is open. */
    val here: StateFlow<LocationFix?> = _here.asStateFlow()

    private var following: Job? = null

    private data class Phone(val allowed: Boolean, val allowedClosed: Boolean, val message: PlaceMessage? = null)

    private val phone = MutableStateFlow(Phone(runner.permitted, runner.permittedInBackground))
    private val tried = MutableStateFlow<List<String>?>(null)

    val state: StateFlow<PlacesUiState> =
        combine(actions.observeSettings(), actions.observe(), phone, tried) { settings, places, now, lastTry ->
            PlacesUiState(settings, places, now.allowed, now.allowedClosed, now.message, lastTry)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlacesUiState())

    /** Permissions are changed outside the app, so they are read again each time the screen comes back. */
    fun refreshPermissions() {
        phone.update { it.copy(allowed = runner.permitted, allowedClosed = runner.permittedInBackground) }
        runner.launch { runner.refreshSchedule() }
        follow()
    }

    /**
     * While the screen is open the blue dot follows the phone: the position
     * the phone already knows at once, then a fresh one every 15 seconds.
     * Nothing happens until location is allowed.
     */
    private fun follow() {
        if (!runner.permitted || following?.isActive == true) return
        following = viewModelScope.launch {
            location.lastKnown()?.let { known -> if (_here.value == null) _here.value = known }
            while (true) {
                location.current()?.let { _here.value = it }
                delay(FOLLOW_MILLIS)
            }
        }
    }

    /** The screen went away: no more readings until it is back. */
    fun stopFollowing() {
        following?.cancel()
        following = null
    }

    fun update(change: (PlaceSettings) -> PlaceSettings) {
        runner.launch {
            actions.updateSettings(change)
            runner.refreshSchedule()
        }
    }

    fun checkNow() {
        phone.update { it.copy(message = PlaceMessage.CHECKING) }
        runner.launch {
            val found = runner.check()
            phone.update { it.copy(message = if (found) PlaceMessage.CHECKED else PlaceMessage.NO_POSITION) }
        }
    }

    fun saveHere(name: String, isHome: Boolean) {
        phone.update { it.copy(message = PlaceMessage.CHECKING) }
        runner.launch {
            val saved = actions.saveHere(name, isHome)
            phone.update { it.copy(message = if (saved != null) PlaceMessage.SAVED else PlaceMessage.NO_POSITION) }
        }
    }

    fun edit(id: PlaceId, change: (Place) -> Place) {
        runner.launch { actions.edit(id, change) }
    }

    fun tryOut(id: PlaceId, moment: PlaceMoment) {
        runner.launch { tried.value = track.tryOut(id, moment) }
    }

    fun forgetTry() {
        tried.value = null
    }

    fun remove(id: PlaceId) {
        runner.launch { actions.remove(id) }
    }
}

/**
 * Which sheet is open. A place's id is kept as text so the choice survives
 * rotation. Only typing (a place's name) and acting out a place open a
 * sheet; every choice is shown in place on the page.
 */
private enum class PlacesSheet { NONE, SAVE_HERE, EDIT, TRY }

@StringRes
private fun PlaceKind.label(): Int = when (this) {
    PlaceKind.SAVED -> R.string.place_kind_saved
    PlaceKind.VISITED -> R.string.place_kind_visited
    PlaceKind.IGNORED -> R.string.place_kind_ignored
    PlaceKind.NOTICED, PlaceKind.SEEN -> R.string.place_kind_noticed
}

@StringRes
private fun PlaceKind.shortLabel(): Int = when (this) {
    PlaceKind.SAVED -> R.string.place_kind_saved_short
    PlaceKind.VISITED -> R.string.place_kind_visited_short
    else -> R.string.place_kind_ignored
}

/** The same icon a place has on the map. */
private fun Place.icon(): ImageVector = when {
    isHome -> Icons.Filled.Home
    kind == PlaceKind.SAVED -> Icons.Filled.Place
    kind == PlaceKind.VISITED -> Icons.Filled.History
    kind == PlaceKind.IGNORED -> Icons.Filled.Block
    else -> Icons.AutoMirrored.Filled.HelpOutline
}

/**
 * Places, laid out as map apps lay out saved places: the map on top with
 * its two round buttons (back to where the phone is, save the area in view),
 * "Save where I am now", then the places themselves in groups, each with
 * the icon it has on the map. Everything that sets how places work is on
 * its own page behind the gear in the bar (`PlacesSettings`).
 *
 * Nothing is read until "Notice places" is on; while it is off, its switch
 * stands where "Save where I am now" would be.
 */
@Composable
fun PlacesScreen(onBack: () -> Unit, viewModel: PlacesViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var sheet by rememberSaveable { mutableStateOf(PlacesSheet.NONE) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    val close = {
        sheet = PlacesSheet.NONE
        editingId = null
    }
    val open = { id: PlaceId ->
        editingId = id.value
        sheet = PlacesSheet.EDIT
    }
    val settings = state.settings
    val on = settings.enabled && state.allowed
    val here by viewModel.here.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val mapStore = remember { PlaceMapStore.getOrNull(context) }
    var look by remember { mutableStateOf(mapStore?.look() ?: PlaceMapStore.DEFAULT_LOOK) }
    var shownMap by remember { mutableStateOf<MapLibreMap?>(null) }
    var download by remember { mutableStateOf<AreaDownload?>(null) }
    val dark = MaterialTheme.colorScheme.surface.luminance() < HALF_BRIGHT
    val tour = LocalTour.current

    LifecycleResumeEffect(Unit) {
        viewModel.refreshPermissions()
        onPauseOrDispose { viewModel.stopFollowing() }
    }
    BackHandler(enabled = showSettings) { showSettings = false }
    val askLocation =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
            viewModel.refreshPermissions()
            if (granted.values.any { it }) viewModel.update { it.copy(enabled = true) }
        }
    val askClosed = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.refreshPermissions()
    }
    val switchOn = { wanted: Boolean ->
        when {
            !wanted -> viewModel.update { it.copy(enabled = false) }
            state.allowed -> viewModel.update { it.copy(enabled = true) }
            else -> askLocation.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }
    }

    if (showSettings) {
        PlacesSettings(
            state = state,
            store = mapStore,
            look = look,
            onLook = { chosen ->
                look = chosen
                mapStore?.setLook(chosen)
            },
            onSwitch = switchOn,
            onAllowClosed = { askClosed.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION) },
            onCheck = viewModel::checkNow,
            onUpdate = viewModel::update,
            onTry = {
                viewModel.forgetTry()
                sheet = PlacesSheet.TRY
            },
            onBack = { showSettings = false },
        )
    } else {
        OneHandColumn(
            title = stringResource(R.string.places_title),
            onBack = onBack,
            actions = {
                IconButton(onClick = { showSettings = true }, modifier = Modifier.tourTarget("places.gear")) {
                    Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.places_settings_title))
                }
            },
        ) {
            if (mapStore != null) {
                PlaceMap(
                    places = state.places,
                    here = here,
                    radiusMeters = settings.radiusMeters,
                    look = look,
                    modifier = Modifier.tourTarget("places.map"),
                    onMap = { shownMap = it },
                    onPlace = open,
                    onDownload = if (!look.savesAreas) null else {
                        {
                        val map = shownMap
                        if (map != null && download !is AreaDownload.Going) {
                            download = AreaDownload.Going(0f)
                            mapStore.download(map.projection.visibleRegion.latLngBounds, map.cameraPosition.zoom, dark) { download = it }
                        }
                        }
                    },
                )
                download?.let { now ->
                    val going = now as? AreaDownload.Going
                    Text(
                        stringResource(
                            when (now) {
                                is AreaDownload.Going -> if (going?.waiting == true) R.string.map_downloading_waiting else R.string.map_downloading
                                AreaDownload.Finished -> R.string.map_downloaded
                                AreaDownload.Updated -> R.string.map_updated
                                AreaDownload.NotAllowed -> R.string.map_not_allowed
                                AreaDownload.TooBig -> R.string.map_too_big
                                is AreaDownload.Failed -> R.string.map_failed
                            },
                            ((going?.done ?: 0f) * PERCENT).toInt(),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = ScreenPadding, vertical = TextGap),
                    )
                }
            }

            SettingsGroup(title = null, modifier = Modifier.padding(top = RowGap).tourTarget("places.save")) {
                if (on) {
                    SettingsLink(
                        label = stringResource(R.string.places_save_here),
                        value = null,
                        onClick = {
                            sheet = PlacesSheet.SAVE_HERE
                            tour?.report(TourEvents.PLACE_SHEET)
                        },
                        detail = state.message?.let { stringResource(it.text) },
                        icon = Icons.Filled.AddLocationAlt,
                    )
                } else {
                    SettingsSwitch(
                        label = stringResource(R.string.places_enable),
                        detail = stringResource(R.string.places_enable_detail),
                        checked = false,
                        onChange = switchOn,
                    )
                }
            }

            PlaceList(R.string.places_group_saved, state.places.filter { it.kind == PlaceKind.SAVED }, onOpen = open)

            /** One short row per new spot, newest first; a tap opens the sheet that names it and says what it is. */
            val noticed = state.places.filter { it.kind == PlaceKind.NOTICED }.sortedByDescending { it.stamps.createdAt }
            if (noticed.isNotEmpty()) {
                SettingsGroup(stringResource(R.string.places_group_noticed), note = stringResource(R.string.places_noticed_note)) {
                    noticed.forEachIndexed { index, place ->
                        if (index > 0) SettingsRule()
                        SettingsLink(
                            label = place.name.ifBlank { stringResource(R.string.place_noticed_row) },
                            value = null,
                            onClick = { open(place.id) },
                            detail = stringResource(R.string.place_noticed_since, shortWhen(context, place.stamps.createdAt)),
                            icon = place.icon(),
                        )
                    }
                }
            }
            PlaceList(R.string.places_group_visited, state.places.filter { it.kind == PlaceKind.VISITED }, onOpen = open)
            PlaceList(R.string.places_group_ignored, state.places.filter { it.kind == PlaceKind.IGNORED }, onOpen = open)
            if (state.places.none { it.kind != PlaceKind.SEEN }) {
                Text(
                    stringResource(R.string.places_none_yet),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = ScreenPadding, vertical = RowGap),
                )
            }
            Spacer(Modifier.height(GroupGap))
        }
    }

    when (sheet) {
        PlacesSheet.NONE -> Unit
        PlacesSheet.SAVE_HERE -> PlaceSheet(
            title = stringResource(R.string.places_save_here),
            place = null,
            noHomeYet = state.places.none { it.isHome },
            onSave = { name, home, _ ->
                viewModel.saveHere(name, home)
                tour?.report(TourEvents.PLACE_SAVED)
            },
            startName = tour?.practice.orEmpty(),
            onRemove = null,
            onDismiss = close,
        )
        PlacesSheet.EDIT -> state.places.firstOrNull { it.id.value == editingId }?.let { place ->
            PlaceSheet(
                closeUp = if (mapStore != null) {
                    {
                        PlaceMap(
                            places = state.places,
                            here = here,
                            radiusMeters = settings.radiusMeters,
                            look = look,
                            focus = place,
                            height = PlaceCloseUpHeight,
                            modifier = Modifier.padding(bottom = RowGap),
                        )
                    }
                } else {
                    null
                },
                title = if (place.kind == PlaceKind.NOTICED) {
                    stringResource(R.string.place_noticed_title)
                } else {
                    place.name.ifBlank { stringResource(R.string.place_unnamed) }
                },
                place = place,
                noHomeYet = false,
                onSave = { name, home, kind -> viewModel.edit(place.id) { it.copy(name = name, isHome = home, kind = kind) } },
                onRemove = { viewModel.remove(place.id) },
                onDismiss = close,
            )
        }
        PlacesSheet.TRY -> TrySheet(
            places = state.places.filter { it.kind == PlaceKind.SAVED },
            tried = state.tried,
            onTry = viewModel::tryOut,
            onDismiss = close,
        )
    }
}

/**
 * A number the rules use, every choice shown as a radio row under its
 * title. A number saved by another version of the app is added so it still
 * shows as chosen.
 */
@Composable
private fun NumberGroup(@StringRes title: Int, choices: List<Int>, selected: Int, @StringRes unit: Int, onSelect: (Int) -> Unit) {
    SettingsGroup(stringResource(title)) {
        SettingsRadioRows(
            options = (choices + selected).distinct().sorted(),
            selected = selected,
            label = { stringResource(unit, it) },
            onSelect = onSelect,
        )
    }
}

/**
 * Acts out arriving at or leaving a saved place, to check that a task tied
 * to it comes up. It says what was brought up, or how to tie a task when
 * nothing was.
 *
 * @param tried what the last run brought up; null before the first run
 */
@Composable
private fun TrySheet(
    places: List<Place>,
    tried: List<String>?,
    onTry: (PlaceId, PlaceMoment) -> Unit,
    onDismiss: () -> Unit,
) {
    var placeId by rememberSaveable { mutableStateOf(places.firstOrNull()?.id?.value) }
    var moment by rememberSaveable { mutableStateOf(PlaceMoment.ARRIVE) }
    val chosen = places.firstOrNull { it.id.value == placeId }

    AnujBottomSheet(onDismiss = onDismiss, title = stringResource(R.string.places_try)) {
        if (places.isEmpty()) {
            Text(stringResource(R.string.places_try_no_place), style = MaterialTheme.typography.bodyLarge)
            return@AnujBottomSheet
        }
        Text(
            stringResource(R.string.places_try_how),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(RowGap))
        PickOne(
            options = places,
            selected = chosen,
            label = { it?.name?.ifBlank { stringResource(R.string.place_unnamed) }.orEmpty() },
            onSelect = { placeId = it?.id?.value },
        )
        Spacer(Modifier.height(RowGap))
        PickOne(
            options = PlaceMoment.entries,
            selected = moment,
            label = { stringResource(if (it == PlaceMoment.ARRIVE) R.string.places_try_arrive else R.string.places_try_leave) },
            onSelect = { moment = it },
        )
        Spacer(Modifier.height(RowGap))
        PrimaryButton(text = stringResource(R.string.places_try_run), icon = Icons.Filled.PlayArrow, onClick = { chosen?.let { onTry(it.id, moment) } })
        if (tried != null) {
            Spacer(Modifier.height(RowGap))
            if (tried.isEmpty()) {
                Text(stringResource(R.string.places_try_nothing), style = MaterialTheme.typography.bodyLarge)
            } else {
                Text(stringResource(R.string.places_try_sent), style = MaterialTheme.typography.bodyLarge)
                tried.forEach { line -> Text(line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary) }
            }
        }
    }
}

/** A group of places of one kind, each a row with the icon it has on the map; nothing at all for an empty group. */
@Composable
private fun PlaceList(@StringRes title: Int, places: List<Place>, onOpen: (PlaceId) -> Unit) {
    if (places.isEmpty()) return
    SettingsGroup(stringResource(title)) {
        places.forEachIndexed { index, place ->
            if (index > 0) SettingsRule()
            SettingsLink(
                label = place.name.ifBlank { stringResource(R.string.place_unnamed) },
                value = if (place.isHome) stringResource(R.string.place_is_home) else null,
                onClick = { onOpen(place.id) },
                icon = place.icon(),
            )
        }
    }
}

/** A date and time short enough for one grey line, such as "17 Oct, 3:20 pm". */
private fun shortWhen(context: Context, millis: Long): String =
    DateUtils.formatDateTime(context, millis, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH or DateUtils.FORMAT_SHOW_TIME)

/**
 * Naming a place, new or existing. Saving a noticed spot from here turns it
 * into a saved place.
 *
 * @param place null when the place is being made from where the phone is now
 * @param onRemove null hides "Remove"
 * @param closeUp the place on a small map, shown at the top; null leaves it out
 * @param startName the name a new place starts with (a tour's practice place)
 */
@Composable
private fun PlaceSheet(
    closeUp: (@Composable () -> Unit)? = null,
    title: String,
    place: Place?,
    noHomeYet: Boolean,
    onSave: (name: String, isHome: Boolean, kind: PlaceKind) -> Unit,
    onRemove: (() -> Unit)?,
    onDismiss: () -> Unit,
    startName: String = "",
) {
    var name by rememberSaveable { mutableStateOf(place?.name ?: startName) }
    var home by rememberSaveable { mutableStateOf(place?.isHome ?: noHomeYet) }
    var kind by rememberSaveable { mutableStateOf(place?.kind?.takeIf { it != PlaceKind.NOTICED } ?: PlaceKind.SAVED) }

    AnujBottomSheet(onDismiss = onDismiss, title = title) {
        closeUp?.invoke()
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            placeholder = { Text(stringResource(R.string.place_name_hint)) },
            trailingIcon = { LocalVoiceInput.current { spoken -> name = spoken } },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            modifier = Modifier.fillMaxWidth(),
        )
        if (place != null) {
            Spacer(Modifier.height(RowGap))
            /** Three answers, so a row of segmented buttons, as standard apps show a choice of so few. */
            val kinds = listOf(PlaceKind.SAVED, PlaceKind.VISITED, PlaceKind.IGNORED)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                kinds.forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = kind == option,
                        onClick = { kind = option },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = kinds.size),
                    ) { Text(stringResource(option.shortLabel()), maxLines = 1) }
                }
            }
        }
        if (kind == PlaceKind.SAVED) {
            SwitchRow(
                label = stringResource(R.string.place_home),
                detail = stringResource(R.string.place_home_detail),
                checked = home,
                onChange = { home = it },
                modifier = Modifier.padding(top = TextGap),
            )
        }
        Spacer(Modifier.height(RowGap))
        ButtonPair(
            modifier = Modifier.tourTarget(TourTargets.PLACE_SAVE),
            negative = stringResource(if (onRemove != null) R.string.place_remove_short else R.string.map_cancel),
            onNegative = {
                onRemove?.invoke()
                onDismiss()
            },
            positive = stringResource(R.string.place_save),
            onPositive = {
                onSave(name, home && kind == PlaceKind.SAVED, kind)
                onDismiss()
            },
            negativeIcon = if (onRemove != null) Icons.Filled.Delete else null,
            positiveIcon = Icons.Filled.Check,
            negativeIsDanger = onRemove != null,
        )
    }
}

/**
 * Places settings, behind the gear on Places, laid out like every settings
 * page (`SettingsParts`): the switch and what the phone has been allowed,
 * the map (its look, the areas kept for offline use, how much is kept from
 * browsing), the numbers the rules use, and "Try a place".
 *
 * @param store null where the map cannot run; the map groups are then left out
 */
@Composable
private fun PlacesSettings(
    state: PlacesUiState,
    store: PlaceMapStore?,
    look: MapLook,
    onLook: (MapLook) -> Unit,
    onSwitch: (Boolean) -> Unit,
    onAllowClosed: () -> Unit,
    onCheck: () -> Unit,
    onUpdate: ((PlaceSettings) -> PlaceSettings) -> Unit,
    onTry: () -> Unit,
    onBack: () -> Unit,
) {
    val settings = state.settings
    val on = settings.enabled && state.allowed
    OneHandColumn(title = stringResource(R.string.places_settings_title), onBack = onBack) {
        SettingsGroup(title = null) {
            SettingsSwitch(
                label = stringResource(R.string.places_enable),
                detail = stringResource(R.string.places_enable_detail),
                checked = on,
                onChange = onSwitch,
            )
            if (on) {
                if (!state.allowedClosed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    SettingsRule()
                    SettingsLink(
                        label = stringResource(R.string.places_closed),
                        value = null,
                        onClick = onAllowClosed,
                        detail = stringResource(R.string.places_closed_detail),
                    )
                }
                SettingsRule()
                SettingsLink(
                    label = stringResource(R.string.places_check),
                    value = null,
                    onClick = onCheck,
                    detail = stringResource(state.message?.text ?: R.string.places_check_detail),
                    icon = Icons.Filled.MyLocation,
                )
            }
        }

        if (store != null) MapSettings(store, look, onLook)

        NumberGroup(R.string.places_radius, PlaceSettings.RADIUS_CHOICES, settings.radiusMeters, R.string.places_metres) { value ->
            onUpdate { it.copy(radiusMeters = value) }
        }
        SettingsGroup(stringResource(R.string.places_rules)) {
            SettingsSwitch(
                label = stringResource(R.string.places_ask),
                detail = stringResource(R.string.places_ask_detail),
                checked = settings.askAboutNewPlaces,
                onChange = { wanted -> onUpdate { it.copy(askAboutNewPlaces = wanted) } },
            )
        }
        NumberGroup(R.string.places_notice_minutes, PlaceSettings.NOTICE_MINUTES_CHOICES, settings.noticeAfterMinutes, R.string.places_minutes) { value ->
            onUpdate { it.copy(noticeAfterMinutes = value) }
        }
        NumberGroup(R.string.places_notice_visits, PlaceSettings.NOTICE_VISITS_CHOICES, settings.noticeAfterVisits, R.string.places_visits) { value ->
            onUpdate { it.copy(noticeAfterVisits = value) }
        }
        NumberGroup(R.string.places_settle, PlaceSettings.SETTLE_MINUTES_CHOICES, settings.settleMinutes, R.string.places_minutes) { value ->
            onUpdate { it.copy(settleMinutes = value) }
        }
        SettingsGroup(stringResource(R.string.places_group_test)) {
            SettingsLink(
                label = stringResource(R.string.places_try),
                value = null,
                onClick = onTry,
                detail = stringResource(R.string.places_try_detail),
                icon = Icons.Filled.PlayArrow,
            )
        }
        Spacer(Modifier.height(GroupGap))
    }
}

/**
 * The map's settings: its look, the areas kept for use with no internet
 * (each removed only after a question), and how much is kept from browsing.
 */
@Composable
private fun MapSettings(store: PlaceMapStore, look: MapLook, onLook: (MapLook) -> Unit) {
    var areas by remember { mutableStateOf<List<SavedArea>>(emptyList()) }
    var removing by remember { mutableStateOf<SavedArea?>(null) }
    var keptMegabytes by remember { mutableStateOf(store.keptMegabytes()) }
    LaunchedEffect(Unit) { store.areas { areas = it } }

    SettingsGroup(stringResource(R.string.map_look), note = stringResource(R.string.map_look_note)) {
        SettingsRadioRows(
            options = MapLook.entries,
            selected = look,
            label = { stringResource(it.label()) },
            detail = { stringResource(it.detail()) },
            onSelect = onLook,
        )
    }
    SettingsGroup(stringResource(R.string.map_saved_areas), note = stringResource(R.string.map_internet_note)) {
        if (areas.isEmpty()) {
            Text(
                stringResource(R.string.map_no_areas),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = ScreenPadding - FieldCardInset, vertical = RowGap),
            )
        }
        areas.forEachIndexed { index, area ->
            if (index > 0) SettingsRule()
            SettingsLink(
                label = area.name.ifBlank { stringResource(R.string.map_area) },
                value = stringResource(R.string.map_megabytes, (area.bytes / BYTES_PER_MB).toInt()),
                onClick = { removing = area },
                detail = stringResource(if (area.complete) R.string.map_area_remove_hint else R.string.map_area_partial),
                icon = Icons.Filled.Map,
            )
        }
    }
    SettingsGroup(stringResource(R.string.map_space), note = stringResource(R.string.map_space_note)) {
        SettingsRadioRows(
            options = (PlaceMapStore.KEPT_CHOICES + keptMegabytes).distinct().sorted(),
            selected = keptMegabytes,
            label = { stringResource(R.string.map_megabytes, it) },
            onSelect = { value ->
                keptMegabytes = value
                store.setKeptMegabytes(value)
            },
        )
    }

    removing?.let { area ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text(stringResource(R.string.map_remove_title)) },
            text = { Text(stringResource(R.string.map_remove_body, area.name.ifBlank { stringResource(R.string.map_area) })) },
            confirmButton = {
                TextButton(
                    onClick = {
                        store.remove(area.ids) { store.areas { areas = it } }
                        removing = null
                    },
                ) { Text(stringResource(R.string.map_remove), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { removing = null }) { Text(stringResource(R.string.map_cancel)) } },
        )
    }
}

@StringRes
private fun MapLook.label(): Int = when (this) {
    MapLook.BRIGHT -> R.string.map_look_bright
    MapLook.LIBERTY -> R.string.map_look_liberty
    MapLook.POSITRON -> R.string.map_look_positron
    MapLook.OSM -> R.string.map_look_osm
}

@StringRes
private fun MapLook.detail(): Int = when (this) {
    MapLook.BRIGHT -> R.string.map_look_bright_detail
    MapLook.LIBERTY -> R.string.map_look_liberty_detail
    MapLook.POSITRON -> R.string.map_look_positron_detail
    MapLook.OSM -> R.string.map_look_osm_detail
}

private const val HALF_BRIGHT = 0.5f
private const val PERCENT = 100
private const val BYTES_PER_MB = 1024L * 1024

/** How often the blue dot is read again while Places is open. */
private const val FOLLOW_MILLIS = 15_000L
