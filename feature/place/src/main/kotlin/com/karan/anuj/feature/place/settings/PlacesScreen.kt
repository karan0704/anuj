package com.karan.anuj.feature.place.settings

import androidx.compose.foundation.layout.Row
import kotlinx.coroutines.delay
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.platform.LocalFocusManager
import com.karan.anuj.core.domain.place.DistanceUnit
import java.util.Locale
import kotlin.math.roundToInt
import com.karan.anuj.core.domain.place.Geo
import com.karan.anuj.core.ui.components.IconBadge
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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.karan.anuj.core.domain.place.PlaceTies
import com.karan.anuj.core.domain.place.TiedHere
import org.maplibre.android.geometry.LatLng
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
    private val ties: PlaceTies,
) : ViewModel() {

    /** How many open tasks and notes are tied to each place, for the counts on the map's badges. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val counts: StateFlow<Map<PlaceId, Int>> = actions.observe().mapLatest { ties.counts(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    private val _tied = MutableStateFlow<List<TiedHere>>(emptyList())

    /** What is tied to the place whose sheet is open. */
    val tied: StateFlow<List<TiedHere>> = _tied.asStateFlow()

    fun loadTied(id: PlaceId) {
        _tied.value = emptyList()
        viewModelScope.launch { _tied.value = ties.of(id) }
    }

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
     * While the screen is open the blue dot follows the phone, as in map
     * apps: the position the phone already knows at once, then a fresh one
     * about every second. Nothing happens until location is allowed, and
     * the readings stop when the screen is left.
     */
    private fun follow() {
        if (!runner.permitted || following?.isActive == true) return
        following = viewModelScope.launch {
            location.lastKnown()?.let { known -> if (_here.value == null) _here.value = known }
            location.updates(FOLLOW_MILLIS).collect { _here.value = it }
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

    fun saveAt(spot: LatLng, name: String, isHome: Boolean) {
        runner.launch {
            actions.saveAt(spot.latitude, spot.longitude, name, isHome)
            phone.update { it.copy(message = PlaceMessage.SAVED) }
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
private enum class PlacesSheet { NONE, SAVE_HERE, SAVE_AT, EDIT, TRY }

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
fun PlacesScreen(
    onBack: () -> Unit,
    onOpenTask: (String) -> Unit = {},
    onOpenNote: (String) -> Unit = {},
    viewModel: PlacesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val counts by viewModel.counts.collectAsStateWithLifecycle()
    val tied by viewModel.tied.collectAsStateWithLifecycle()
    var fullMap by rememberSaveable { mutableStateOf(false) }

    /** The dropped pin: a spot held down on the map or found by a search, kept as numbers so it survives rotation. */
    var pickedLat by rememberSaveable { mutableStateOf<Double?>(null) }
    var pickedLon by rememberSaveable { mutableStateOf<Double?>(null) }
    var pickedName by rememberSaveable { mutableStateOf("") }
    val picked = pickedLat?.let { lat -> pickedLon?.let { lon -> LatLng(lat, lon) } }
    var sheet by rememberSaveable { mutableStateOf(PlacesSheet.NONE) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    /** A shop, park or other named spot of the map that was tapped, shown in its own sheet. */
    var spot by remember { mutableStateOf<MapPoi?>(null) }
    val close = {
        if (sheet == PlacesSheet.SAVE_AT) {
            pickedLat = null
            pickedLon = null
        }
        sheet = PlacesSheet.NONE
        editingId = null
    }
    val open = { id: PlaceId ->
        editingId = id.value
        sheet = PlacesSheet.EDIT
        viewModel.loadTied(id)
    }
    val pick = { spot: LatLng, name: String ->
        pickedLat = spot.latitude
        pickedLon = spot.longitude
        pickedName = name
        sheet = PlacesSheet.SAVE_AT
    }
    val settings = state.settings
    val on = settings.enabled && state.allowed
    val miles = usesMiles(settings.distanceUnit)
    val tappedSpot = spot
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
    BackHandler(enabled = fullMap && !showSettings) { fullMap = false }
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

    val downloadArea: (() -> Unit)? = if (mapStore == null || !look.savesAreas) null else {
        {
            val map = shownMap
            if (map != null && download !is AreaDownload.Going) {
                download = AreaDownload.Going(0f)
                mapStore.download(map.projection.visibleRegion.latLngBounds, map.cameraPosition.zoom, dark) { download = it }
            }
        }
    }
    val downloadText = download?.let { now ->
        val going = now as? AreaDownload.Going
        stringResource(
            when (now) {
                is AreaDownload.Going -> if (going?.waiting == true) R.string.map_downloading_waiting else R.string.map_downloading
                AreaDownload.Finished -> R.string.map_downloaded
                AreaDownload.Updated -> R.string.map_updated
                AreaDownload.NotAllowed -> R.string.map_not_allowed
                AreaDownload.TooBig -> R.string.map_too_big
                AreaDownload.OverLimit -> R.string.map_over_limit
                is AreaDownload.Failed -> R.string.map_failed
            },
            ((going?.done ?: 0f) * PERCENT).toInt(),
        )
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
    } else if (fullMap && mapStore != null) {
        FullMap(
            store = mapStore,
            status = downloadText,
            map = { inset ->
                PlaceMap(
                    places = state.places,
                    here = here,
                    radiusMeters = settings.radiusMeters,
                    look = look,
                    onMap = { shownMap = it },
                    onPlace = open,
                    onDownload = downloadArea,
                    counts = counts,
                    picked = picked,
                    onLongPress = { pick(it, "") },
                    onPoi = { spot = it },
                    onLook = { chosen ->
                        look = chosen
                        mapStore.setLook(chosen)
                    },
                    fullScreen = true,
                    onFullScreen = { fullMap = false },
                    controlsInset = inset,
                )
            },
            near = { shownMap?.cameraPosition?.target },
            places = state.places,
            onFound = { found -> pick(LatLng(found.latitude, found.longitude), found.name) },
            onSaved = open,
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
                    onDownload = downloadArea,
                    counts = counts,
                    picked = picked,
                    onLongPress = { pick(it, "") },
                    onPoi = { spot = it },
                    onLook = { chosen ->
                        look = chosen
                        mapStore.setLook(chosen)
                    },
                    onFullScreen = { fullMap = true },
                )
                downloadText?.let { line ->
                    Text(
                        line,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = ScreenPadding, vertical = TextGap),
                    )
                }
            }

            /** "Save where I am now" is the first line of the saved places, as a list app puts "Add" at the top of its list; while places are off, the switch stands there. */
            PlaceList(
                title = R.string.places_group_saved,
                places = state.places.filter { it.kind == PlaceKind.SAVED },
                here = here,
                miles = miles,
                onOpen = open,
                modifier = Modifier.padding(top = RowGap),
                first = {
                    Box(Modifier.tourTarget("places.save")) {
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
                },
            )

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
            PlaceList(R.string.places_group_visited, state.places.filter { it.kind == PlaceKind.VISITED }, here = here, miles = miles, onOpen = open)
            PlaceList(R.string.places_group_ignored, state.places.filter { it.kind == PlaceKind.IGNORED }, here = here, miles = miles, onOpen = open)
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

    if (tappedSpot != null && mapStore != null) {
        SpotSheet(
            spot = tappedSpot,
            store = mapStore,
            onSave = {
                spot = null
                pick(LatLng(tappedSpot.latitude, tappedSpot.longitude), tappedSpot.name)
            },
            onDismiss = { spot = null },
        )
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
        PlacesSheet.SAVE_AT -> picked?.let { at ->
            PlaceSheet(
                title = stringResource(R.string.map_save_spot),
                place = null,
                noHomeYet = state.places.none { it.isHome },
                onSave = { name, home, _ -> viewModel.saveAt(at, name, home) },
                startName = pickedName,
                onRemove = null,
                onDismiss = close,
            )
        }
        PlacesSheet.EDIT -> state.places.firstOrNull { it.id.value == editingId }?.let { place ->
            PlaceSheet(
                tied = tied,
                onOpenTied = { thing ->
                    close()
                    if (thing.isNote) onOpenNote(thing.id) else onOpenTask(thing.id)
                },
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
private fun NumberGroup(@StringRes title: Int, choices: List<Int>, selected: Int, label: @Composable (Int) -> String, onSelect: (Int) -> Unit) {
    SettingsGroup(stringResource(title)) {
        SettingsRadioRows(
            options = (choices + selected).distinct().sorted(),
            selected = selected,
            label = label,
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

/**
 * A group of places of one kind, each a row with the icon it has on the
 * map; nothing at all for an empty group.
 *
 * @param first a line drawn above the places (the group is shown for it even with no places)
 */
@Composable
private fun PlaceList(
    @StringRes title: Int,
    places: List<Place>,
    here: LocationFix?,
    miles: Boolean,
    onOpen: (PlaceId) -> Unit,
    modifier: Modifier = Modifier,
    first: (@Composable () -> Unit)? = null,
) {
    if (places.isEmpty() && first == null) return
    SettingsGroup(stringResource(title), modifier = modifier) {
        first?.invoke()
        places.forEachIndexed { index, place ->
            if (index > 0 || first != null) SettingsRule()
            SettingsLink(
                label = place.name.ifBlank { stringResource(R.string.place_unnamed) },
                value = if (place.isHome) stringResource(R.string.place_is_home) else null,
                onClick = { onOpen(place.id) },
                detail = here?.let { awayFrom(it, place, miles) },
                leading = { IconBadge(place.icon()) },
            )
        }
    }
}

/**
 * How far a place is from the phone, in a few words: "You are here", "350 m
 * away", "1.2 km away", or with miles "500 ft away", "1.2 mi away".
 */
@Composable
private fun awayFrom(here: LocationFix, place: Place, miles: Boolean): String {
    val metres = Geo.metersBetween(here, place)
    if (metres <= place.radiusMeters.coerceAtLeast(MIN_HERE_METRES)) return stringResource(R.string.place_you_are_here)
    if (miles) {
        val mi = metres / METRES_PER_MILE
        return when {
            mi < FEET_UNTIL_MILES -> stringResource(R.string.place_feet_away, (metres * FEET_PER_METRE / ROUND_FEET).roundToInt() * ROUND_FEET)
            mi < WHOLE_FROM -> stringResource(R.string.place_miles_away, String.format(Locale.getDefault(), "%.1f", mi))
            else -> stringResource(R.string.place_miles_away, String.format(Locale.getDefault(), "%d", mi.roundToInt()))
        }
    }
    return when {
        metres < METRES_PER_KM -> stringResource(R.string.place_metres_away, (metres / ROUND_METRES).roundToInt() * ROUND_METRES)
        metres < WHOLE_KM_FROM -> stringResource(R.string.place_km_away, String.format(Locale.getDefault(), "%.1f", metres / METRES_PER_KM))
        /** From 10 km a tenth says nothing: "128 km away", not "128.0 km away". */
        else -> stringResource(R.string.place_km_away, String.format(Locale.getDefault(), "%d", (metres / METRES_PER_KM).roundToInt()))
    }
}

private const val MIN_HERE_METRES = 50
private const val METRES_PER_KM = 1_000.0
private const val WHOLE_KM_FROM = 10_000.0
private const val METRES_PER_MILE = 1_609.344
private const val FEET_PER_METRE = 3.28084

/** Under a tenth of a mile, distances are given in feet, as Google Maps gives them. */
private const val FEET_UNTIL_MILES = 0.1
private const val ROUND_FEET = 10

/** From ten miles a tenth says nothing, as with kilometres. */
private const val WHOLE_FROM = 10.0

/** Where the phone's region writes road distances in miles; everywhere else uses kilometres. */
private val MILES_REGIONS = setOf("US", "GB", "LR", "MM")

/** Whether distances are written in miles: as chosen, or by the phone's region when left to it. */
internal fun usesMiles(unit: DistanceUnit): Boolean = when (unit) {
    DistanceUnit.MILES -> true
    DistanceUnit.KILOMETRES -> false
    DistanceUnit.AUTOMATIC -> Locale.getDefault().country in MILES_REGIONS
}

/** The size of a place in the chosen unit: "100 metres around it", or "330 feet around it". */
@Composable
private fun sizeLabel(metres: Int, miles: Boolean): String =
    if (miles) {
        stringResource(R.string.places_feet, (metres * FEET_PER_METRE / ROUND_FEET).roundToInt() * ROUND_FEET)
    } else {
        stringResource(R.string.places_metres, metres)
    }
private const val ROUND_METRES = 10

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
    tied: List<TiedHere> = emptyList(),
    onOpenTied: (TiedHere) -> Unit = {},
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
        if (place != null && tied.isNotEmpty()) TiedList(tied, isHome = place.isHome, onOpen = onOpenTied)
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

        /** As Google Maps has it: by the phone's region, kilometres, or miles. */
        SettingsGroup(stringResource(R.string.places_units)) {
            SettingsRadioRows(
                options = DistanceUnit.entries,
                selected = settings.distanceUnit,
                label = {
                    stringResource(
                        when (it) {
                            DistanceUnit.AUTOMATIC -> R.string.places_units_automatic
                            DistanceUnit.KILOMETRES -> R.string.places_units_km
                            DistanceUnit.MILES -> R.string.places_units_miles
                        },
                    )
                },
                detail = {
                    if (it == DistanceUnit.AUTOMATIC) {
                        stringResource(if (usesMiles(DistanceUnit.AUTOMATIC)) R.string.places_units_now_miles else R.string.places_units_now_km)
                    } else {
                        null
                    }
                },
                onSelect = { unit -> onUpdate { it.copy(distanceUnit = unit) } },
            )
        }
        NumberGroup(R.string.places_radius, PlaceSettings.RADIUS_CHOICES, settings.radiusMeters, { sizeLabel(it, usesMiles(settings.distanceUnit)) }) { value ->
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
        NumberGroup(R.string.places_notice_minutes, PlaceSettings.NOTICE_MINUTES_CHOICES, settings.noticeAfterMinutes, { stringResource(R.string.places_minutes, it) }) { value ->
            onUpdate { it.copy(noticeAfterMinutes = value) }
        }
        NumberGroup(R.string.places_notice_visits, PlaceSettings.NOTICE_VISITS_CHOICES, settings.noticeAfterVisits, { stringResource(R.string.places_visits, it) }) { value ->
            onUpdate { it.copy(noticeAfterVisits = value) }
        }
        NumberGroup(R.string.places_settle, PlaceSettings.SETTLE_MINUTES_CHOICES, settings.settleMinutes, { stringResource(R.string.places_minutes, it) }) { value ->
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
    var online by remember { mutableStateOf(store.online()) }
    LaunchedEffect(Unit) { store.areas { areas = it } }

    SettingsGroup(title = null, note = stringResource(R.string.map_online_note)) {
        SettingsSwitch(
            label = stringResource(R.string.map_online),
            checked = online,
            onChange = { on ->
                online = on
                store.setOnline(on)
            },
            detail = stringResource(R.string.map_online_detail),
        )
    }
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

    var areaLimit by remember { mutableStateOf(store.areaLimitMegabytes()) }
    SettingsGroup(stringResource(R.string.map_area_limit), note = stringResource(R.string.map_area_limit_note)) {
        SettingsRadioRows(
            options = (PlaceMapStore.AREA_LIMIT_CHOICES + areaLimit).distinct().sorted(),
            selected = areaLimit,
            label = { if (it == PlaceMapStore.NO_LIMIT) stringResource(R.string.map_no_limit) else stringResource(R.string.map_megabytes, it) },
            onSelect = { value ->
                areaLimit = value
                store.setAreaLimitMegabytes(value)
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

/**
 * What is tied to a place, in its sheet: tasks and notes brought up on
 * arriving, and those on leaving (for home, the leaving list). A tap opens
 * the task or note.
 */
@Composable
private fun TiedList(tied: List<TiedHere>, isHome: Boolean, onOpen: (TiedHere) -> Unit) {
    PlaceMoment.entries.forEach { moment ->
        val these = tied.filter { it.moment == moment }
        if (these.isEmpty()) return@forEach
        val title = when {
            moment == PlaceMoment.ARRIVE -> R.string.place_tied_arrive
            isHome -> R.string.place_tied_leaving_list
            else -> R.string.place_tied_leave
        }
        SettingsGroup(stringResource(title), modifier = Modifier.padding(top = RowGap)) {
            these.forEachIndexed { index, thing ->
                if (index > 0) SettingsRule()
                SettingsLink(
                    label = thing.name.ifBlank { stringResource(R.string.place_tied_untitled) },
                    value = null,
                    onClick = { onOpen(thing) },
                    icon = if (thing.isNote) Icons.Filled.Description else Icons.Filled.TaskAlt,
                )
            }
        }
    }
}

/**
 * The map on the whole screen, as a maps app shows it. The search bar sits
 * at the bottom, in reach of the thumb (as Apple Maps has it), with the
 * results growing up from it; the corner buttons sit just above it.
 * Searching sends the words to OpenStreetMap's search only when the search
 * key or button is pressed. Back, or the corner button, closes it.
 *
 * @param map the map, given how far up its corner buttons must sit
 * @param near the part of the map in view, so places there come first
 * @param status the area download's line, while there is one
 */
@Composable
private fun FullMap(
    store: PlaceMapStore,
    status: String?,
    map: @Composable (controlsInset: Dp) -> Unit,
    near: () -> LatLng?,
    places: List<Place>,
    onFound: (FoundPlace) -> Unit,
    onSaved: (PlaceId) -> Unit,
) {
    val search = remember { PlaceSearch(store) }
    val density = LocalDensity.current
    val focus = LocalFocusManager.current
    var words by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<Result<List<FoundPlace>>?>(null) }
    var searching by remember { mutableStateOf(false) }
    var barHeight by remember { mutableStateOf(0.dp) }

    /** Each press of the search key (or a spoken search) asks at once, with no pause. */
    var asked by remember { mutableIntStateOf(0) }
    val askedSeen = remember { intArrayOf(0) }
    val run: () -> Unit = { asked++ }

    /**
     * Results come while typing, as in map apps: after a short pause, from
     * three letters on; a new letter drops the search on its way. The search
     * key searches at once, whatever the length.
     */
    LaunchedEffect(words, asked) {
        val now = asked != askedSeen[0]
        askedSeen[0] = asked
        val typed = words.trim()
        if (typed.isEmpty() || (!now && typed.length < FIRST_LETTERS)) {
            results = null
            return@LaunchedEffect
        }
        if (!now) delay(TYPING_PAUSE_MILLIS)
        searching = true
        try {
            results = search.find(typed, near())
        } finally {
            searching = false
        }
    }

    /** Saved places whose name holds the words come first, at once and without the internet, as Google Maps lists yours first. */
    val saved = remember(words, places) {
        val typed = words.trim()
        if (typed.isEmpty()) {
            emptyList()
        } else {
            places.filter { it.kind != PlaceKind.SEEN && !it.stamps.isDeleted && it.name.contains(typed, ignoreCase = true) }.take(MOST_SAVED_SHOWN)
        }
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        map(barHeight)
        Column(
            verticalArrangement = Arrangement.spacedBy(RowGap),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .onSizeChanged { barHeight = with(density) { it.height.toDp() } }
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .padding(horizontal = ScreenPadding, vertical = RowGap),
        ) {
            val found = results
            if (saved.isNotEmpty() || found != null) {
                Surface(
                    shape = RoundedCornerShape(SearchCorner),
                    tonalElevation = 3.dp,
                    shadowElevation = 3.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.heightIn(max = ResultsHeight).verticalScroll(rememberScrollState())) {
                        saved.forEachIndexed { index, place ->
                            if (index > 0) HorizontalDivider()
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(RowGap),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        focus.clearFocus()
                                        onSaved(place.id)
                                    }
                                    .padding(horizontal = ScreenPadding, vertical = RowGap),
                            ) {
                                IconBadge(place.icon())
                                Column {
                                    Text(place.name.ifBlank { stringResource(R.string.place_unnamed) }, style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        stringResource(R.string.map_search_saved),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        val list = found?.getOrNull()
                        if (saved.isNotEmpty() && found != null) HorizontalDivider()
                        when {
                            found == null -> Unit
                            list == null -> SearchNote(stringResource(if (store.online()) R.string.map_search_failed else R.string.map_search_offline))
                            list.isEmpty() && saved.isEmpty() -> SearchNote(stringResource(R.string.map_search_nothing))
                            else -> list.forEachIndexed { index, place ->
                                if (index > 0) HorizontalDivider()
                                Column(
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            results = null
                                            focus.clearFocus()
                                            onFound(place)
                                        }
                                        .padding(horizontal = ScreenPadding, vertical = RowGap),
                                ) {
                                    Text(place.name, style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        place.detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            status?.let { line ->
                Text(
                    line,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = STATUS_BACKING), RoundedCornerShape(SearchCorner))
                        .padding(horizontal = RowGap, vertical = TextGap),
                )
            }
            Surface(shape = RoundedCornerShape(SearchCorner), tonalElevation = 3.dp, shadowElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = words,
                    onValueChange = { words = it },
                    placeholder = { Text(stringResource(if (searching) R.string.map_searching else R.string.map_search_hint)) },
                    leadingIcon = {
                        IconButton(onClick = run) { Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.map_search)) }
                    },
                    trailingIcon = {
                        if (words.isNotEmpty()) {
                            IconButton(onClick = {
                                words = ""
                                results = null
                            }) { Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.map_search_clear)) }
                        } else {
                            LocalVoiceInput.current { spoken ->
                                words = spoken
                                run()
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(SearchCorner),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { run() }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** Typing starts a search from this many letters; fewer find too much to be useful. */
private const val FIRST_LETTERS = 3

/** The pause in typing before a search goes, so not every letter is sent. */
private const val TYPING_PAUSE_MILLIS = 400L
private const val MOST_SAVED_SHOWN = 3

@Composable
private fun SearchNote(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(ScreenPadding),
    )
}

private val SearchCorner = 28.dp
private val ResultsHeight = 280.dp
private const val STATUS_BACKING = 0.85f

@StringRes
internal fun MapLook.label(): Int = when (this) {
    MapLook.BRIGHT -> R.string.map_look_bright
    MapLook.LIBERTY -> R.string.map_look_liberty
    MapLook.POSITRON -> R.string.map_look_positron
    MapLook.OSM -> R.string.map_look_osm
}

@StringRes
internal fun MapLook.detail(): Int = when (this) {
    MapLook.BRIGHT -> R.string.map_look_bright_detail
    MapLook.LIBERTY -> R.string.map_look_liberty_detail
    MapLook.POSITRON -> R.string.map_look_positron_detail
    MapLook.OSM -> R.string.map_look_osm_detail
}

private const val HALF_BRIGHT = 0.5f
private const val PERCENT = 100
private const val BYTES_PER_MB = 1024L * 1024

/** How often the blue dot is read again while Places is open: about once a second, as in map apps. */
private const val FOLLOW_MILLIS = 1_000L
