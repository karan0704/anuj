package com.karan.anuj.navigation

import com.karan.anuj.core.ui.theme.accentGradient
import com.karan.anuj.feature.task.focus.FocusRun
import com.karan.anuj.core.ui.components.LocalAddLift
import androidx.compose.animation.core.animateDpAsState
import com.karan.anuj.core.ui.components.Hand
import com.karan.anuj.core.ui.components.LocalOneHand
import com.karan.anuj.core.ui.components.AddButtonClearance
import com.karan.anuj.core.ui.components.LocalBottomClearance
import androidx.compose.material3.FabPosition
import com.karan.anuj.core.ui.components.LocalCustomDoodles
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.karan.anuj.core.ui.components.LocalSeeThrough
import com.karan.anuj.core.ui.components.LocalDrawingStrength
import com.karan.anuj.core.ui.components.LocalDoodleStyle
import com.karan.anuj.screens.LookViewModel
import com.karan.anuj.screens.sections
import com.karan.anuj.screens.area
import com.karan.anuj.screens.ScreensViewModel
import com.karan.anuj.screens.LocalScreens
import com.karan.anuj.screens.Area
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.StickyNote2
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.TextSnippet
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.karan.anuj.R
import com.karan.anuj.core.domain.note.NoteId
import com.karan.anuj.core.domain.settings.ThemeMode
import com.karan.anuj.core.domain.task.TaskId
import com.karan.anuj.core.domain.track.Tracker
import com.karan.anuj.core.domain.voice.VoiceSettings
import com.karan.anuj.core.domain.voice.VoiceSettingsUseCase
import com.karan.anuj.core.ui.components.AnujScaffold
import com.karan.anuj.core.ui.components.ChipSpacing
import com.karan.anuj.core.ui.components.ChoiceLineHeight
import com.karan.anuj.core.ui.components.ChoiceRow
import com.karan.anuj.core.ui.components.CompactNavItem
import com.karan.anuj.core.ui.components.CompactNavigationBar
import com.karan.anuj.core.ui.components.LocalBarExtras
import com.karan.anuj.core.ui.components.LocalBarMenu
import com.karan.anuj.core.ui.components.LocalRouteScope
import com.karan.anuj.core.ui.components.LocalSharedScope
import com.karan.anuj.core.ui.components.LocalThumbCalls
import com.karan.anuj.core.ui.components.LocalThumbRest
import com.karan.anuj.core.ui.components.LocalUnlock
import com.karan.anuj.core.ui.components.LocalVoiceInput
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.ScreenPadding
import com.karan.anuj.core.ui.components.SectionTitle
import com.karan.anuj.core.ui.components.SwipeBack
import com.karan.anuj.core.ui.components.ThumbRest
import com.karan.anuj.core.ui.components.Unlocker
import com.karan.anuj.core.ui.components.glideScroll
import com.karan.anuj.core.ui.components.rememberThumbPull
import com.karan.anuj.feature.place.settings.PlacesScreen
import com.karan.anuj.feature.phoneuse.PhoneUseScreen
import androidx.compose.material.icons.filled.PhonelinkLock
import com.karan.anuj.feature.place.task.TaskPlaceField
import com.karan.anuj.feature.reminder.health.ReminderCheckScreen
import com.karan.anuj.feature.reminder.health.StoppedNotice
import com.karan.anuj.feature.reminder.routine.RoutinePlayerScreen
import com.karan.anuj.feature.reminder.routine.RoutinePlayerViewModel
import com.karan.anuj.feature.reminder.settings.NotificationSettingsScreen
import com.karan.anuj.feature.reminder.standing.MakeReminderViewModel
import com.karan.anuj.feature.reminder.standing.StandingRemindersScreen
import com.karan.anuj.feature.reminder.task.TaskReminderField
import com.karan.anuj.feature.screentext.kept.ScreenTextScreen
import com.karan.anuj.feature.task.detail.TaskDetailScreen
import com.karan.anuj.feature.task.detail.TaskDetailViewModel
import com.karan.anuj.feature.task.focus.FocusScreen
import com.karan.anuj.feature.task.focus.FocusViewModel
import com.karan.anuj.feature.task.inbox.InboxScreen
import com.karan.anuj.feature.task.notes.NoteEditorScreen
import com.karan.anuj.feature.task.notes.NoteEditorViewModel
import com.karan.anuj.feature.task.notes.NotesScreen
import com.karan.anuj.feature.task.quickadd.AddSheet
import com.karan.anuj.feature.task.search.TrashScreen
import com.karan.anuj.feature.voice.dictate.DictationButton
import com.karan.anuj.feature.voice.settings.VoiceSettingsScreen
import com.karan.anuj.notes.NoteRequest
import com.karan.anuj.notes.SharedNoteViewModel
import com.karan.anuj.steps.KeepWatching
import com.karan.anuj.ui.agenda.AgendaScreen
import com.karan.anuj.ui.backup.BackupNudge
import com.karan.anuj.ui.dashboard.DashboardLinks
import com.karan.anuj.ui.dashboard.DashboardScreen
import com.karan.anuj.ui.guide.GuideScreen
import com.karan.anuj.ui.guide.TOUR_PLACE_PLACES
import com.karan.anuj.ui.guide.TOUR_PLACE_TRACK
import com.karan.anuj.ui.guide.TOUR_PLACE_TRACKER
import com.karan.anuj.core.ui.components.TourEvents
import com.karan.anuj.core.ui.components.TourLabels
import com.karan.anuj.core.ui.components.TourTargets
import com.karan.anuj.ui.guide.rememberTours
import com.karan.anuj.ui.guide.rememberWelcomeTour
import com.karan.anuj.core.ui.components.LocalTour
import com.karan.anuj.core.ui.components.TourOverlay
import com.karan.anuj.core.ui.components.TourState
import com.karan.anuj.core.ui.components.tourTarget
import com.karan.anuj.ui.history.HistoryScreen
import com.karan.anuj.ui.home.AppMenuButton
import com.karan.anuj.ui.home.HomeLinks
import com.karan.anuj.ui.home.HomeScreen
import com.karan.anuj.ui.home.MenuLinks
import com.karan.anuj.ui.meditate.MeditationScreen
import com.karan.anuj.ui.settings.SettingsScreen
import com.karan.anuj.ui.settings.SettingsSection
import com.karan.anuj.ui.settings.SettingsSectionScreen
import com.karan.anuj.ui.settings.SettingsViewModel
import com.karan.anuj.ui.track.TrackScreen
import com.karan.anuj.ui.track.TrackViewModel
import com.karan.anuj.ui.track.TrackerScreen
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.karan.anuj.core.ui.theme.Feature
import com.karan.anuj.core.ui.theme.FeatureColoured
import com.karan.anuj.core.ui.theme.colour
import com.karan.anuj.core.ui.components.IconBadge

/**
 * A tab in the bottom bar: the day at a glance, and the three places that are used all day. Settings
 * is not one of them; it is opened from the menu of any tab and has a tree of its own.
 */
private enum class TopLevelDestination(
    val route: String,
    @StringRes val label: Int,
    val icon: ImageVector,
) {
    DASHBOARD("dashboard", R.string.nav_home, Icons.Filled.Home),
    HOME("home", R.string.nav_tasks, Icons.AutoMirrored.Filled.List),
    NOTES("notes", R.string.menu_notes, Icons.AutoMirrored.Filled.StickyNote2),
    REMINDERS("reminders", R.string.nav_reminders, Icons.Filled.Notifications),
}

/** Screens that open on top of a tab and are left with the back arrow. */
private object Routes {
    const val TRASH = "trash"
    private const val TASK = "task"
    const val TASK_PATTERN = "$TASK/{${TaskDetailViewModel.TASK_ID_ARG}}"

    fun task(id: TaskId) = "$TASK/${id.value}"

    const val SETTINGS = "settings"
    const val GUIDE = "guide"
    const val SCREEN_TEXT = "screen-text"
    const val INBOX = "inbox"
    private const val NOTE = "note"
    const val NOTE_PATTERN = "$NOTE?${NoteEditorViewModel.NOTE_ID_ARG}={${NoteEditorViewModel.NOTE_ID_ARG}}"

    /** A note's own screen; null opens a new note. */
    fun note(id: NoteId?) = if (id == null) NOTE else "$NOTE?${NoteEditorViewModel.NOTE_ID_ARG}=${id.value}"

    const val TRACK = "track"
    const val TRACKER_ARG = "tracker"
    const val TRACKER_PATTERN = "$TRACK/{$TRACKER_ARG}?${TrackViewModel.DAY_ARG}={${TrackViewModel.DAY_ARG}}"

    fun tracker(tracker: Tracker, day: LocalDate) = "$TRACK/${tracker.key}?${TrackViewModel.DAY_ARG}=${day.toEpochDay()}"

    const val AGENDA = "agenda"
    const val MEDITATION = "meditation"
    const val PHONE_USE = "phone-use"
    const val HISTORY = "settings/history"
    const val NOTIFICATIONS = "settings/notifications"
    const val REGULAR_REMINDERS = "settings/regular-reminders"
    const val REMINDER_CHECK = "settings/reminder-check"
    private const val ROUTINE = "routine"
    const val ROUTINE_PATTERN = "$ROUTINE/{${RoutinePlayerViewModel.TASK_ID_ARG}}"

    fun routine(id: TaskId) = "$ROUTINE/${id.value}"

    private const val FOCUS = "focus"
    const val FOCUS_PATTERN = "$FOCUS/{${FocusViewModel.TASK_ID_ARG}}"

    fun focus(id: TaskId) = "$FOCUS/${id.value}"

    /** Focus with no task, opened from Home to start work at once. */
    val FREE_FOCUS = "$FOCUS/${FocusRun.FREE_FOCUS}"
}

/**
 * The unlocked, set-up app: a bottom tab bar with one screen per tab.
 *
 * @param onForeground called each time the app comes into view, so work
 * that depends on the date (carrying unfinished tasks over) can run
 * @param taskToOpen the id of a task a tapped reminder asked for, or null
 * @param onTaskOpened called once that task's screen has been opened
 * @param focusToOpen the id of a task whose focus screen the focus notification asked for, or null
 * @param onFocusOpened called once that focus screen has been opened
 * @param copyEndsOn the last day of a test copy that is in its last days, so its user is told to take a backup; null otherwise
 * @param noteRequest a note asked for from outside the app (shortcut, tile, a share), or null
 * @param onNoteRequestHandled called once that note's screen has been opened
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun AnujApp(
    lockAvailable: Boolean,
    onAppLockToggled: (Boolean) -> Unit,
    onForeground: () -> Unit,
    taskToOpen: String? = null,
    onTaskOpened: () -> Unit = {},
    focusToOpen: String? = null,
    onFocusOpened: () -> Unit = {},
    copyEndsOn: LocalDate? = null,
    noteRequest: NoteRequest? = null,
    onNoteRequestHandled: () -> Unit = {},
    unlocker: Unlocker? = null,
    routeToOpen: String? = null,
    onRouteOpened: () -> Unit = {},
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()

    /** The guided tour, shared with every screen so each can mark what it points at. */
    val tour = remember { TourState() }
    val tours = rememberTours()
    val welcomeTour = rememberWelcomeTour(tours)
    val currentDestination = backStackEntry?.destination

    /** One host for the whole app, so an "Undo" message looks and sits the same on every screen. */
    val snackbar = remember { SnackbarHostState() }
    val openTask: (TaskId) -> Unit = { navController.navigate(Routes.task(it)) }

    /** Raised by a tap on the tab that is already open; the screen in front comes down to the thumb, or goes back up. */
    var thumbCalls by rememberSaveable { mutableIntStateOf(0) }

    /** Whether screens are resting at the top or at the thumb; shared, so each new screen opens where the last was left. */
    val thumbRest = remember { ThumbRest() }

    /** The name the user gave the assistant in Settings, Voice, which heads the side menu. */
    val menuName by hiltViewModel<MenuNameViewModel>().name.collectAsStateWithLifecycle()
    /** What the user chose to see; every list of screens below is filtered by it. */
    val shown by hiltViewModel<ScreensViewModel>().shown.collectAsStateWithLifecycle()
    val look: LookViewModel = hiltViewModel()
    val doodles by look.doodles.collectAsStateWithLifecycle()
    val seeThrough by look.seeThrough.collectAsStateWithLifecycle()
    val strength by look.strength.collectAsStateWithLifecycle()
    val pictures by look.pictures.collectAsStateWithLifecycle()
    val openTrash = { navController.navigate(Routes.TRASH) }
    val openSettings = { navController.navigate(Routes.SETTINGS) }
    val openGuide = { navController.navigate(Routes.GUIDE) }
    val openScreenText = { navController.navigate(Routes.SCREEN_TEXT) }
    val openInbox = { navController.navigate(Routes.INBOX) }
    val openNote: (NoteId?) -> Unit = { navController.navigate(Routes.note(it)) }
    val openTrack = { navController.navigate(Routes.TRACK) }
    val openAgenda = { navController.navigate(Routes.AGENDA) }
    val openMeditation = { navController.navigate(Routes.MEDITATION) }
    val openPhoneUse = { navController.navigate(Routes.PHONE_USE) }

    /** Meditation has a page of its own, with its three ways to meditate on it; every other tracker shares one page. */
    val openTracker: (Tracker, LocalDate) -> Unit = { tracker, day ->
        if (tracker == Tracker.Meditation) openMeditation() else navController.navigate(Routes.tracker(tracker, day))
    }

    /** Whether the add button of the bottom bar has its sheet open. */
    var adding by rememberSaveable { mutableStateOf(false) }
    val display: SettingsViewModel = hiltViewModel()

    /** Told from the colours in use and not from the setting, so it is right when the setting is to follow the phone. */
    val dark = MaterialTheme.colorScheme.background.luminance() < HALF_BRIGHT
    val themeSwitch: @Composable RowScope.() -> Unit = {
        IconButton(onClick = { display.setThemeMode(if (dark) ThemeMode.LIGHT else ThemeMode.DARK) }) {
            Icon(
                if (dark) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                contentDescription = stringResource(if (dark) R.string.theme_to_light else R.string.theme_to_dark),
            )
        }
    }
    val menuLinks =
        MenuLinks(trash = openTrash, settings = openSettings, guide = openGuide, screenText = openScreenText, inbox = openInbox, track = openTrack, agenda = openAgenda)

    LifecycleStartEffect(Unit) {
        onForeground()
        onStopOrDispose {}
    }

    /** The first time the app opens it offers the tour once, in a message that leaves the screen free to use. */
    val context = LocalContext.current
    val tourOffer = stringResource(R.string.tour_offer)
    val tourStart = stringResource(R.string.tour_offer_start)
    LaunchedEffect(Unit) {
        val memory = context.getSharedPreferences(TOUR_MEMORY, Context.MODE_PRIVATE)
        if (!memory.getBoolean(TOUR_OFFERED, false)) {
            memory.edit().putBoolean(TOUR_OFFERED, true).apply()
            delay(TOUR_OFFER_DELAY_MILLIS)
            val answer = snackbar.showSnackbar(tourOffer, tourStart, withDismissAction = true, duration = SnackbarDuration.Long)
            if (answer == SnackbarResult.ActionPerformed) tour.start(welcomeTour)
        }
    }

    /** Where a tour stop asks to go, turned into this app's routes. */
    val tourPlace: (String) -> Unit = { place ->
        when {
            place.startsWith(TAB_PREFIX) ->
                TopLevelDestination.entries.firstOrNull { TAB_PREFIX + it.name == place }?.let { navController.switchTab(it.route) }
            place == TOUR_PLACE_PLACES -> navController.navigate(SettingsSection.PLACES.route) { launchSingleTop = true }
            place == TOUR_PLACE_TRACK -> navController.navigate(Routes.TRACK) { launchSingleTop = true }
            place.startsWith(TOUR_PLACE_TRACKER) ->
                Tracker.named(place.removePrefix(TOUR_PLACE_TRACKER))?.let { openTracker(it, LocalDate.now()) }
        }
    }

    /** In a test copy's last days, each time it is opened it says when it stops and offers the way to a backup. */
    val endsMessage = copyEndsOn?.let { stringResource(R.string.test_copy_ends_soon, it.format(CopyDayFormat)) }
    val backupLabel = stringResource(R.string.settings_section_backup)
    LaunchedEffect(endsMessage) {
        if (endsMessage != null) {
            val answer = snackbar.showSnackbar(endsMessage, backupLabel, duration = SnackbarDuration.Indefinite, withDismissAction = true)
            if (answer == SnackbarResult.ActionPerformed) navController.navigate(SettingsSection.BACKUP.route)
        }
    }

    /** A screen asked for from the computer (debug builds only, see MainActivity). */
    LaunchedEffect(routeToOpen) {
        val route = routeToOpen ?: return@LaunchedEffect
        runCatching { navController.navigate(route) }
        onRouteOpened()
    }

    /** A note from outside opens over the Notes tab, so back from it lands on the list of notes. */
    val sharedNotes: SharedNoteViewModel = hiltViewModel()
    LaunchedEffect(noteRequest) {
        val request = noteRequest ?: return@LaunchedEffect
        navController.switchTab(TopLevelDestination.NOTES.route)
        when (request) {
            NoteRequest.New -> openNote(null)
            is NoteRequest.Open -> openNote(request.id)
            is NoteRequest.Shared -> openNote(sharedNotes.keep(request))
        }
        onNoteRequestHandled()
    }

    LaunchedEffect(taskToOpen) {
        if (taskToOpen != null) {
            openTask(TaskId(taskToOpen))
            onTaskOpened()
        }
    }

    LaunchedEffect(focusToOpen) {
        if (focusToOpen != null) {
            val route = Routes.focus(TaskId(focusToOpen))
            /** Already on that focus screen: nothing to open, or a second copy would stack on it. */
            if (navController.currentBackStackEntry?.arguments?.getString(FocusViewModel.TASK_ID_ARG) != focusToOpen ||
                navController.currentDestination?.route != Routes.FOCUS_PATTERN
            ) {
                navController.navigate(route) { launchSingleTop = true }
            }
            onFocusOpened()
        }
    }

    /**
     * The bottom bar belongs to the tabs. On a pushed screen (one task,
     * search, trash) it is hidden so the back arrow is the single way out.
     * Until the first destination is known the bar is shown, so it does not
     * pop in a frame late.
     */
    val onTab = currentDestination == null ||
        TopLevelDestination.entries.any { tab -> currentDestination.hierarchy.any { it.route == tab.route } }

    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    /**
     * Counts the times the side menu has come to rest shut. The menu is made
     * afresh on each count, out of sight, never while it slides: rebuilding
     * it mid-swipe made the swipe stutter.
     */
    var menuClosings by remember { mutableIntStateOf(0) }
    LaunchedEffect(drawer.currentValue) { if (drawer.currentValue == DrawerValue.Closed) menuClosings++ }

    /** Closes the side menu and then goes where the tapped line leads. */
    val leave: (() -> Unit) -> Unit = { go ->
        scope.launch { drawer.close() }
        go()
    }

    /**
     * The side menu slides in over the app from the left. On a tab it is
     * opened by the three-line button or by swiping right; a row that takes
     * swipes of its own (a task swiped to finish it) gets the swipe first.
     * On a pushed screen a swipe from the edge goes back instead, so there
     * the menu only closes by a swipe.
     */
    CompositionLocalProvider(LocalTour provides tour, LocalScreens provides shown, LocalDoodleStyle provides doodles, LocalSeeThrough provides seeThrough, LocalDrawingStrength provides strength, LocalCustomDoodles provides pictures) {
    Box(modifier = Modifier.fillMaxSize()) {
    ModalNavigationDrawer(
        drawerState = drawer,
        gesturesEnabled = onTab || drawer.isOpen,
        drawerContent = {
            /** The menu lies outside the shell's providers, so it is handed the one resting place itself. */
            CompositionLocalProvider(LocalThumbRest provides thumbRest) {
                SideMenu(
                    name = menuName,
                    closings = menuClosings,
                    places = buildList {
                        if (Area.AGENDA in shown) add(SideLine(Icons.Filled.Event, R.string.agenda_title, Feature.AGENDA, openAgenda))
                        if (Area.INBOX in shown) add(SideLine(Icons.Filled.Inbox, R.string.nav_inbox, Feature.INBOX, openInbox))
                        if (Tracker.all.any { it.area() in shown }) add(SideLine(Icons.Filled.Insights, R.string.track_title, Feature.TRACK, openTrack))
                        if (Area.MEDITATION in shown) add(SideLine(Icons.Filled.SelfImprovement, R.string.track_meditation, Feature.MEDITATION, openMeditation))
                        if (Area.PHONE_USE in shown) add(SideLine(Icons.Filled.PhonelinkLock, R.string.menu_phone_use, Feature.PHONE_USE, openPhoneUse))
                        if (Area.SCREEN_TEXT in shown) add(SideLine(Icons.Filled.TextSnippet, R.string.menu_screen_text, Feature.SCREEN_TEXT, openScreenText))
                        add(SideLine(Icons.Filled.Delete, R.string.home_menu_trash, Feature.TRASH, openTrash))
                    },
                    settings = shown.sections().map { section -> SideLine(section.icon, section.title, section.feature) {
                        navController.navigate(section.route)
                    } } +
                        SideLine(Icons.AutoMirrored.Filled.HelpOutline, R.string.guide_title, Feature.AGENDA, openGuide),
                    onPick = { line -> leave(line.go) },
                )
            }
        },
    ) {
        /**
         * The tabs the user has, and where the add button goes. With an even
         * number it sits in the middle of the bar between two pairs; with an
         * odd number the bar would look lopsided, so the button floats over
         * the page at the corner of the hand in use, and lists scroll up
         * past it, as in a clock's alarm list.
         */
        val tabs = TopLevelDestination.entries.filter { it != TopLevelDestination.REMINDERS || Area.REMINDERS in shown }
        val addFloats = tabs.size % 2 == 1
        val addLift = remember { mutableStateOf(0.dp) }
        val openAdd = {
            adding = true
            tour.report(TourEvents.ADD_OPENED)
        }
        AnujScaffold(
            snackbarHost = { SnackbarHost(snackbar) },
            floatingActionButton = {
                if (onTab && addFloats) {
                    val raised by animateDpAsState(addLift.value, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow), label = "add lift")
                    Box(Modifier.offset(y = -raised)) { AddInBar(onClick = openAdd) }
                }
            },
            floatingActionButtonPosition = if (LocalOneHand.current.hand == Hand.LEFT) FabPosition.Start else FabPosition.End,
            bottomBar = {
                if (onTab) {
                    CompactNavigationBar {
                        tabs.forEachIndexed { index, destination ->
                            /** The add button sits in the middle of the bar, between the two pairs of tabs, where either thumb reaches it. */
                            if (!addFloats && index == tabs.size / 2) {
                                AddInBar(onClick = {
                                    adding = true
                                    tour.report(TourEvents.ADD_OPENED)
                                })
                            }
                            val open = currentDestination?.hierarchy?.any { it.route == destination.route } == true
                            CompactNavItem(
                                modifier = Modifier.tourTarget(TAB_PREFIX + destination.name),
                                selected = open,
                                onClick = { if (open) thumbCalls++ else navController.switchTab(destination.route) },
                                icon = { Icon(destination.icon, contentDescription = null) },
                                label = { Text(stringResource(destination.label)) },
                            )
                        }
                    }
                }
            },
        ) {
            /**
             * Every text field in the app gets its microphone from here. The
             * fields live in other features, which must not depend on the
             * voice feature, so the button is handed down instead.
             */
            CompositionLocalProvider(
                LocalVoiceInput provides { onText -> if (Area.VOICE in shown) DictationButton(onText = onText) },
                LocalThumbCalls provides thumbCalls,
                LocalThumbRest provides thumbRest,
                LocalBarExtras provides themeSwitch,
                LocalBarMenu provides { scope.launch { drawer.open() } },
                LocalBottomClearance provides if (onTab && addFloats) AddButtonClearance else 0.dp,
                LocalAddLift provides addLift,
                LocalUnlock provides unlocker,
            ) {
                /** A pushed screen can be left by a swipe from the left edge; a tab has nowhere to go back to. */
                SwipeBack(enabled = !onTab, onBack = { navController.popBackStack() }) {
                    /** Around every screen, so a task's row can grow into the task's own screen. */
                    SharedTransitionLayout {
                    CompositionLocalProvider(LocalSharedScope provides this) {
                    NavHost(
                        navController = navController,
                        startDestination = TopLevelDestination.DASHBOARD.route,
                        /** One screen fades into the next. The stock change slides the whole screen, which is a lot of movement for every tap. */
                        enterTransition = { fadeIn(tween(SCREEN_CHANGE_MILLIS)) },
                        exitTransition = { fadeOut(tween(SCREEN_CHANGE_MILLIS)) },
                        popEnterTransition = { fadeIn(tween(SCREEN_CHANGE_MILLIS)) },
                        popExitTransition = { fadeOut(tween(SCREEN_CHANGE_MILLIS)) },
                    ) {
                        composable(TopLevelDestination.DASHBOARD.route) {
                            DashboardScreen(
                                links = DashboardLinks(
                                    tasks = { navController.switchTab(TopLevelDestination.HOME.route) },
                                    tracker = openTracker,
                                    track = openTrack,
                                    inbox = openInbox,
                                    notes = { navController.switchTab(TopLevelDestination.NOTES.route) },
                                    agenda = openAgenda,
                                    focus = { navController.navigate(Routes.FREE_FOCUS) },
                                ),
                                actions = { AppMenuButton(menuLinks) },
                            )
                        }
                        composable(TopLevelDestination.HOME.route) {
                            CompositionLocalProvider(LocalRouteScope provides this) {
                            HomeScreen(
                                snackbar = snackbar,
                                onOpenTask = openTask,
                                onOpenReminders = { navController.switchTab(TopLevelDestination.REMINDERS.route) },
                                links = HomeLinks(
                                    trash = openTrash,
                                    settings = openSettings,
                                    guide = openGuide,
                                    screenText = openScreenText,
                                    inbox = openInbox,
                                    track = openTrack,
                                    agenda = openAgenda,
                                ),
                            )
                            }
                        }
                        composable(TopLevelDestination.NOTES.route) {
                            NotesScreen(snackbar = snackbar, onOpen = openNote, actions = { AppMenuButton(menuLinks) })
                        }
                        composable(TopLevelDestination.REMINDERS.route) {
                            StandingRemindersScreen(
                                snackbar = snackbar,
                                actions = { AppMenuButton(menuLinks) },
                            )
                        }

                        composable(Routes.GUIDE) {
                            GuideScreen(onBack = navController::popBackStack, onTour = { key -> tours[key]?.let(tour::start) })
                        }
                        composable(Routes.PHONE_USE) {
                            FeatureColoured(Feature.PHONE_USE) { PhoneUseScreen(onBack = navController::popBackStack) }
                        }
                        composable(Routes.MEDITATION) {
                            FeatureColoured(Feature.MEDITATION) { MeditationScreen(onBack = navController::popBackStack) }
                        }
                        composable(Routes.AGENDA) {
                            FeatureColoured(Feature.AGENDA) { AgendaScreen(onBack = navController::popBackStack, onOpenTask = openTask) }
                        }
                        composable(Routes.TRACK) {
                            TrackScreen(onBack = navController::popBackStack, onOpen = openTracker)
                        }
                        composable(
                            route = Routes.TRACKER_PATTERN,
                            arguments = listOf(
                                navArgument(Routes.TRACKER_ARG) { type = NavType.StringType },
                                navArgument(TrackViewModel.DAY_ARG) {
                                    type = NavType.LongType
                                    defaultValue = TrackViewModel.NO_DAY
                                },
                            ),
                        ) { entry ->
                            TrackerScreen(
                                trackerKey = entry.arguments?.getString(Routes.TRACKER_ARG).orEmpty(),
                                onBack = navController::popBackStack,
                                onOpenMeditation = openMeditation,
                            )
                        }
                        composable(Routes.INBOX) {
                            val reminderMaker: MakeReminderViewModel = hiltViewModel()
                            FeatureColoured(Feature.INBOX) {
                            InboxScreen(
                                snackbar = snackbar,
                                onOpenTask = openTask,
                                onRemind = { title ->
                                    reminderMaker.make(title)
                                    navController.switchTab(TopLevelDestination.REMINDERS.route)
                                },
                                onBack = navController::popBackStack,
                            )
                            }
                        }
                        composable(
                            route = Routes.NOTE_PATTERN,
                            arguments = listOf(
                                navArgument(NoteEditorViewModel.NOTE_ID_ARG) {
                                    type = NavType.StringType
                                    defaultValue = ""
                                },
                            ),
                        ) {
                            NoteEditorScreen(
                                snackbar = snackbar,
                                onClose = { navController.popBackStack() },
                                /** The copy takes the place of the note it was made from, so back still leads to the list. */
                                onOpenCopy = { copy ->
                                    navController.popBackStack()
                                    openNote(copy)
                                },
                            )
                        }
                        composable(Routes.SCREEN_TEXT) {
                            FeatureColoured(Feature.SCREEN_TEXT) { ScreenTextScreen(onBack = navController::popBackStack) }
                        }
                        composable(Routes.SETTINGS) {
                            SettingsScreen(onBack = navController::popBackStack, onOpen = { navController.navigate(it.route) })
                        }
                        SettingsSection.entries.filter { it != SettingsSection.VOICE && it != SettingsSection.PLACES }.forEach { section ->
                            composable(section.route) {
                                FeatureColoured(section.feature) {
                                SettingsSectionScreen(
                                    section = section,
                                    onBack = navController::popBackStack,
                                    lockAvailable = lockAvailable,
                                    onAppLockToggled = onAppLockToggled,
                                    onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                                    onOpenRegularReminders = { navController.navigate(Routes.REGULAR_REMINDERS) },
                                    onOpenReminderCheck = { navController.navigate(Routes.REMINDER_CHECK) },
                                    onOpenHistory = { navController.navigate(Routes.HISTORY) },
                                )
                                }
                            }
                        }
                        composable(Routes.HISTORY) {
                            HistoryScreen(onBack = navController::popBackStack)
                        }
                        composable(SettingsSection.PLACES.route) {
                            FeatureColoured(Feature.PLACES) {
                            PlacesScreen(
                                onBack = navController::popBackStack,
                                onOpenTask = { openTask(TaskId(it)) },
                                onOpenNote = { openNote(NoteId(it)) },
                            )
                            }
                        }
                        composable(SettingsSection.VOICE.route) {
                            FeatureColoured(Feature.VOICE) { VoiceSettingsScreen(onBack = navController::popBackStack) }
                        }

                        composable(
                            route = Routes.TASK_PATTERN,
                            arguments = listOf(navArgument(TaskDetailViewModel.TASK_ID_ARG) { type = NavType.StringType }),
                        ) {
                            /**
                             * The reminder row and the step-by-step player come from the
                             * reminder feature, and the place row from the place feature.
                             * They are handed to the task screen here, the one place
                             * that knows all three.
                             */
                            CompositionLocalProvider(LocalRouteScope provides this) {
                            TaskDetailScreen(
                                snackbar = snackbar,
                                onBack = navController::popBackStack,
                                onOpenTask = openTask,
                                onPlaySteps = { navController.navigate(Routes.routine(it)) },
                                extraFields = { task ->
                                    TaskReminderField(taskId = task.id, hasDay = task.dueDate != null)
                                    TaskPlaceField(taskId = task.id)
                                },
                                onFocus = { navController.navigate(Routes.focus(it)) },
                            )
                            }
                        }
                        composable(
                            route = Routes.FOCUS_PATTERN,
                            arguments = listOf(navArgument(FocusViewModel.TASK_ID_ARG) { type = NavType.StringType }),
                        ) {
                            FeatureColoured(Feature.FOCUS) { FocusScreen(onBack = navController::popBackStack) }
                        }
                        composable(
                            route = Routes.ROUTINE_PATTERN,
                            arguments = listOf(navArgument(RoutinePlayerViewModel.TASK_ID_ARG) { type = NavType.StringType }),
                        ) {
                            RoutinePlayerScreen(onBack = navController::popBackStack)
                        }
                        composable(Routes.NOTIFICATIONS) {
                            NotificationSettingsScreen(onBack = navController::popBackStack)
                        }
                        composable(Routes.REGULAR_REMINDERS) {
                            StandingRemindersScreen(snackbar = snackbar, onBack = navController::popBackStack)
                        }
                        composable(Routes.REMINDER_CHECK) {
                            ReminderCheckScreen(onBack = navController::popBackStack)
                        }
                        composable(Routes.TRASH) {
                            FeatureColoured(Feature.TRASH) { TrashScreen(onBack = navController::popBackStack) }
                        }
                    }
                    }
                    }
                }
            }
            if (adding) {
                AddSheet(
                    defaultDate = remember { LocalDate.now() },
                    onDismiss = { adding = false },
                    onAddReminder = if (Area.REMINDERS in shown) {
                        { navController.switchTab(TopLevelDestination.REMINDERS.route) }
                    } else {
                        null
                    },
                    more = { close ->
                        ChoiceRow(
                            title = stringResource(R.string.add_note),
                            detail = stringResource(R.string.add_note_detail),
                            leading = { IconBadge(Icons.AutoMirrored.Filled.StickyNote2, feature = Feature.NOTES) },
                            onClick = {
                                close()
                                openNote(null)
                                tour.report(TourEvents.NOTE_OPENED)
                            },
                            modifier = Modifier.tourTarget(TourTargets.ADD_NOTE),
                        )
                        ChoiceRow(
                            title = stringResource(R.string.add_track),
                            detail = stringResource(R.string.add_track_detail),
                            leading = { IconBadge(Icons.Filled.Insights, feature = Feature.TRACK) },
                            onClick = {
                                close()
                                openTrack()
                            },
                        )
                    },
                )
            }
            StoppedNotice(onOpenCheck = { navController.navigate(Routes.REMINDER_CHECK) })
            KeepWatching()
            BackupNudge(snackbar = snackbar, onOpenBackup = { navController.navigate(SettingsSection.BACKUP.route) })
        }
    }

    /** The tour lies over everything, the bars and the side menu too; back ends it. */
    BackHandler(enabled = tour.tour != null) { tour.stop() }
    TourOverlay(
        state = tour,
        labels = TourLabels(
            next = stringResource(R.string.tour_next),
            done = stringResource(R.string.tour_done),
            back = stringResource(R.string.tour_back),
            notNow = stringResource(R.string.tour_not_now),
            skip = stringResource(R.string.tour_skip),
            tapIt = stringResource(R.string.tour_tap_it),
            stepOf = { at, of -> context.getString(R.string.tour_step_of, at, of) },
        ),
        onPlace = tourPlace,
    )
    }
    }
}

private const val TOUR_MEMORY = "tour"
private const val TOUR_OFFERED = "offered"
private const val TOUR_OFFER_DELAY_MILLIS = 1_500L
private const val TAB_PREFIX = "tab."

private const val SCREEN_CHANGE_MILLIS = 180
private val CopyDayFormat = DateTimeFormatter.ofPattern("d MMMM", Locale.ENGLISH)

/** One line of the side menu: its icon, its words, and where it leads. */
private class SideLine(val icon: ImageVector, @StringRes val label: Int, val feature: Feature, val go: () -> Unit)

/**
 * What the side menu holds: the places that are not tabs, then the
 * branches of Settings, each with its icon. It is the whole map of the
 * app in one list, for getting anywhere in two taps from any tab.
 */
@Composable
private fun SideMenu(name: String, closings: Int, places: List<SideLine>, settings: List<SideLine>, onPick: (SideLine) -> Unit) {
    /** Three quarters of the screen at most, so the screen it came over stays in view beside it. */
    val width = (LocalConfiguration.current.screenWidthDp.dp * SIDE_MENU_SHARE).coerceAtMost(SideMenuMostWidth)
    /**
     * The sheet stops at the status bar above and at the navigation buttons
     * (or the gesture line) below, instead of running under them to the
     * phone's edges; the bars keep their own background.
     */
    ModalDrawerSheet(
        modifier = Modifier
            .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Vertical))
            .width(width),
        windowInsets = WindowInsets(0),
    ) {
        /** Made afresh after each closing, so the menu opens at the height the screens were last left at. */
        key(closings) {
            val pull = rememberThumbPull()
            Box(modifier = Modifier.fillMaxSize().clipToBounds().nestedScroll(pull.connection)) {
                Column(
                    modifier = Modifier
                        .offset { IntOffset(0, pull.offsetPx.roundToInt()) }
                        .glideScroll()
                        .padding(vertical = RowGap),
                ) {
                    Text(name, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = ScreenPadding, vertical = RowGap))
                    places.forEach { line -> SideMenuLine(line, onPick) }
                    HorizontalDivider(modifier = Modifier.padding(start = ScreenPadding, end = ScreenPadding, top = RowGap))
                    SectionTitle(stringResource(R.string.settings_title))
                    settings.forEach { line -> SideMenuLine(line, onPick) }
                }
            }
        }
    }
}

/**
 * One line of the side menu: an icon and a name. It is as tall as a choice
 * in a list and no taller, so the whole menu is taken in at one look and
 * does not need scrolling to reach its end.
 */
@Composable
private fun SideMenuLine(line: SideLine, onPick: (SideLine) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RowGap),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = RowGap)
            .clip(RoundedCornerShape(SideLineCorner))
            .clickable(role = Role.Button) { onPick(line) }
            .heightIn(min = ChoiceLineHeight)
            .padding(horizontal = RowGap),
    ) {
        Icon(line.icon, contentDescription = null, tint = line.feature.colour())
        Text(stringResource(line.label), style = MaterialTheme.typography.labelLarge)
    }
}

private val SideLineCorner = 12.dp
private const val SIDE_MENU_SHARE = 0.75f
private val SideMenuMostWidth = 320.dp
private const val HALF_BRIGHT = 0.5f
private val AddInBarSize = 44.dp

/**
 * The add button of the whole app: a filled round button in the middle of
 * the bottom bar. It opens the one sheet that asks what is being added,
 * so adding starts in the same place on every tab.
 */
@Composable
private fun AddInBar(onClick: () -> Unit) {
    val press = remember { MutableInteractionSource() }
    val pressed by press.collectIsPressedAsState()
    val squish by animateFloatAsState(
        if (pressed) 0.86f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
        label = "add squish",
    )
    val primary = MaterialTheme.colorScheme.primary
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .tourTarget(TourTargets.ADD)
            .padding(horizontal = ChipSpacing)
            .size(AddInBarSize)
            .graphicsLayer {
                scaleX = squish
                scaleY = squish
            }
            .shadow(6.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.25f), spotColor = Color.Black.copy(alpha = 0.35f))
            .clip(CircleShape)
            .background(accentGradient())
            .clickable(interactionSource = press, indication = null, role = Role.Button, onClick = onClick),
    ) {
        Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.add_open), tint = MaterialTheme.colorScheme.onPrimary)
    }
}

/**
 * Switching tabs keeps one copy of each tab and restores where the user was
 * in it, so the back button leaves the app from Home instead of walking
 * back through every tab tapped.
 */
private fun NavHostController.switchTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** Hands the side menu the assistant's name, so a rename in Settings shows there at once. */
@HiltViewModel
class MenuNameViewModel @Inject constructor(voice: VoiceSettingsUseCase) : ViewModel() {
    val name: StateFlow<String> = voice.observe()
        .map { it.wakeName }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_SHARING_AFTER_MS), VoiceSettings.DEFAULT_WAKE_NAME)

    private companion object {
        const val STOP_SHARING_AFTER_MS = 5_000L
    }
}
