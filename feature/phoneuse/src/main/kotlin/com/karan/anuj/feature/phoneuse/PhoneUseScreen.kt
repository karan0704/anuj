package com.karan.anuj.feature.phoneuse

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhonelinkLock
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.karan.anuj.core.domain.phoneuse.AppBlockUseCase
import com.karan.anuj.core.domain.phoneuse.AppRules
import com.karan.anuj.core.domain.phoneuse.AppToday
import com.karan.anuj.core.domain.phoneuse.BlockPolicy
import com.karan.anuj.core.domain.phoneuse.BlockSettings
import com.karan.anuj.core.domain.phoneuse.BlockWindow
import com.karan.anuj.core.domain.phoneuse.FocusStatus
import com.karan.anuj.core.ui.components.AnujBottomSheet
import com.karan.anuj.core.ui.components.ButtonPair
import com.karan.anuj.core.ui.components.ClockDialog
import com.karan.anuj.core.ui.components.GroupGap
import com.karan.anuj.core.ui.components.OneHandColumn
import com.karan.anuj.core.ui.components.RowGap
import com.karan.anuj.core.ui.components.ScreenPadding
import com.karan.anuj.core.ui.components.SettingsGroup
import com.karan.anuj.core.ui.components.SettingsLink
import com.karan.anuj.core.ui.components.SettingsRadioRows
import com.karan.anuj.core.ui.components.SettingsRule
import com.karan.anuj.core.ui.components.SettingsSwitch
import com.karan.anuj.core.ui.components.TextGap
import com.karan.anuj.feature.phoneuse.guard.AppGuardService
import com.karan.anuj.feature.phoneuse.guard.GuardMemory
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** An app that can be held back: one that shows on the home screen. */
data class ChoosableApp(val packageName: String, val label: String, val icon: ImageBitmap?)

/**
 * @property guardOn the phone-use guard is switched on in the phone's accessibility settings
 * @property locked the apps locked now; their rules cannot be changed until the lock ends
 * @property today each held-back app's use today
 */
data class PhoneUseState(
    val settings: BlockSettings = BlockSettings(),
    val guardOn: Boolean = false,
    val locked: Set<String> = emptySet(),
    val today: Map<String, AppToday> = emptyMap(),
)

@HiltViewModel
class PhoneUseViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val block: AppBlockUseCase,
    private val memory: GuardMemory,
    private val focus: FocusStatus,
) : ViewModel() {
    private val refreshed = MutableStateFlow(0L)

    val state: StateFlow<PhoneUseState> = combine(block.observe(), refreshed) { settings, _ ->
        val now = System.currentTimeMillis()
        val today = memory.all(settings.apps, now)
        PhoneUseState(settings, guardOn(), BlockPolicy.lockedApps(settings, today, now, ZoneId.systemDefault(), focus.focusing()), today)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PhoneUseState())

    /** Every app that shows on the home screen, by name; never Anuj itself, the phone's Settings or the phone app, so none of them can be locked. */
    val apps: List<ChoosableApp> by lazy {
        val manager = context.packageManager
        manager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.activityInfo.packageName }
            .distinct()
            .filter { it != context.packageName && it !in NEVER_LOCKED }
            .map { name ->
                val info = manager.getApplicationInfo(name, 0)
                ChoosableApp(name, manager.getApplicationLabel(info).toString(), runCatching { manager.getApplicationIcon(name).toBitmap(ICON_PX, ICON_PX).asImageBitmap() }.getOrNull())
            }
            .sortedBy { it.label.lowercase() }
    }

    fun app(packageName: String): ChoosableApp? = apps.firstOrNull { it.packageName == packageName }

    /** Settings and permissions change outside the app, so they are read again when the page comes back. */
    fun refresh() {
        refreshed.value = System.currentTimeMillis()
    }

    /** Eye rest and the nudge: about the whole phone, never locked. */
    fun changeCare(update: (BlockSettings) -> BlockSettings) {
        viewModelScope.launch { block.update(update) }
    }

    /** One app's rules, unless that app is locked now: then a change would be a way in, and the blocker is strict. */
    fun changeApp(app: String, update: (AppRules) -> AppRules) {
        if (app in state.value.locked) return
        viewModelScope.launch { block.update { it.withRules(app, update) } }
    }

    fun add(app: String) {
        viewModelScope.launch { block.update { if (app in it.rules) it else it.withRules(app) { rules -> rules } } }
    }

    fun remove(app: String) {
        if (app in state.value.locked) return
        viewModelScope.launch { block.update { it.copy(rules = it.rules - app) } }
    }

    private fun guardOn(): Boolean {
        val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
        val mine = ComponentName(context, AppGuardService::class.java)
        return enabled.split(":").any { ComponentName.unflattenFromString(it) == mine }
    }

    private companion object {
        val NEVER_LOCKED = setOf("com.android.settings", "com.android.dialer", "com.google.android.dialer", "com.android.contacts")
        const val ICON_PX = 144
    }
}

/**
 * Phone use, laid out as Digital Wellbeing lays out app timers: the apps
 * being held back, each with its icon, its rules in one line and today's
 * use, and "Add an app"; a tap opens that app's own page of rules. Every
 * app not on the list stays free. Under them, the eye rest and the drink,
 * eat or stand nudge, which are about the whole phone.
 */
@Composable
fun PhoneUseScreen(onBack: () -> Unit, viewModel: PhoneUseViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings = state.settings
    val context = LocalContext.current
    var adding by rememberSaveable { mutableStateOf(false) }
    var openApp by rememberSaveable { mutableStateOf<String?>(null) }
    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose {}
    }
    BackHandler(enabled = openApp != null) { openApp = null }
    val open = { intent: Intent -> runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }

    val shown = openApp
    if (shown != null) {
        AppRulesPage(
            app = viewModel.app(shown),
            packageName = shown,
            rules = settings.rules[shown] ?: AppRules(),
            usedMillis = state.today[shown]?.usedMillis ?: 0L,
            locked = shown in state.locked,
            onChange = { update -> viewModel.changeApp(shown, update) },
            onRemove = {
                viewModel.remove(shown)
                openApp = null
            },
            onBack = { openApp = null },
        )
    } else {
        OneHandColumn(title = stringResource(R.string.phone_use_title), onBack = onBack) {
            Text(
                stringResource(R.string.phone_use_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = ScreenPadding, vertical = RowGap),
            )
            SettingsGroup(title = null, note = stringResource(R.string.guard_note)) {
                SettingsLink(
                    label = stringResource(if (state.guardOn) R.string.guard_on else R.string.guard_off),
                    value = null,
                    onClick = { open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                    detail = stringResource(if (state.guardOn) R.string.guard_on_detail else R.string.guard_off_detail),
                    icon = if (state.guardOn) Icons.Filled.Check else Icons.Filled.PhonelinkLock,
                )
                SettingsRule()
                SettingsLink(
                    label = stringResource(R.string.guard_popups),
                    value = null,
                    onClick = { open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))) },
                    detail = stringResource(R.string.guard_popups_detail),
                    icon = Icons.Filled.Settings,
                )
            }

            SettingsGroup(stringResource(R.string.block_apps)) {
                val held = settings.rules.keys.map { it to viewModel.app(it) }.sortedBy { (name, app) -> app?.label?.lowercase() ?: name }
                held.forEachIndexed { index, (name, app) ->
                    if (index > 0) SettingsRule()
                    SettingsLink(
                        label = app?.label ?: name,
                        value = stringResource(R.string.block_used_today, ((state.today[name]?.usedMillis ?: 0L) / MILLIS_PER_MINUTE).toInt()),
                        onClick = { openApp = name },
                        detail = if (name in state.locked) stringResource(R.string.block_locked_now) else summaryOf(context, settings.rules.getValue(name)),
                        leading = { AppIcon(app?.icon, RowIconSize) },
                    )
                }
                if (held.isNotEmpty()) SettingsRule()
                SettingsLink(label = stringResource(R.string.block_add_app), value = null, onClick = { adding = true }, icon = Icons.Filled.Add)
            }

            SettingsGroup(stringResource(R.string.rest_group), note = stringResource(R.string.rest_group_note)) {
                SettingsRadioRows(
                    options = BlockSettings.EYE_REST_EVERY_CHOICES,
                    selected = settings.eyeRestEveryMinutes,
                    label = { if (it == 0) stringResource(R.string.care_off) else stringResource(R.string.rest_every, it) },
                    onSelect = { value -> viewModel.changeCare { it.copy(eyeRestEveryMinutes = value) } },
                )
            }
            if (settings.eyeRestEveryMinutes > 0) {
                SettingsGroup(stringResource(R.string.rest_length)) {
                    SettingsRadioRows(
                        options = BlockSettings.EYE_REST_CHOICES,
                        selected = settings.eyeRestMinutes,
                        label = { stringResource(R.string.block_minutes, it) },
                        onSelect = { value -> viewModel.changeCare { it.copy(eyeRestMinutes = value) } },
                    )
                }
            }
            SettingsGroup(stringResource(R.string.care_group), note = stringResource(R.string.care_group_note)) {
                SettingsRadioRows(
                    options = BlockSettings.HYPERFOCUS_CHOICES,
                    selected = settings.hyperfocusMinutes,
                    label = { if (it == 0) stringResource(R.string.care_off) else stringResource(R.string.care_after, it) },
                    onSelect = { value -> viewModel.changeCare { it.copy(hyperfocusMinutes = value) } },
                )
            }
            Spacer(Modifier.height(GroupGap))
        }
    }

    if (adding) {
        AppGridSheet(
            apps = viewModel.apps,
            held = settings.apps,
            onPick = { app ->
                viewModel.add(app.packageName)
                adding = false
                openApp = app.packageName
            },
            onDismiss = { adding = false },
        )
    }
}

/**
 * One app's own page of rules: its icon, name and today's use on top, then
 * each rule in its group, and "Stop holding back this app" at the end.
 * While the app is locked nothing here can change, and the page says so.
 */
@Composable
private fun AppRulesPage(
    app: ChoosableApp?,
    packageName: String,
    rules: AppRules,
    usedMillis: Long,
    locked: Boolean,
    onChange: ((AppRules) -> AppRules) -> Unit,
    onRemove: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var editing by rememberSaveable { mutableStateOf<Int?>(null) }
    val label = app?.label ?: packageName
    OneHandColumn(title = label, onBack = onBack) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RowGap),
            modifier = Modifier.fillMaxWidth().padding(horizontal = ScreenPadding, vertical = RowGap),
        ) {
            AppIcon(app?.icon, HeaderIconSize)
            Column(verticalArrangement = Arrangement.spacedBy(TextGap)) {
                Text(label, style = MaterialTheme.typography.titleLarge)
                Text(
                    stringResource(R.string.block_used_today, (usedMillis / MILLIS_PER_MINUTE).toInt()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            stringResource(if (locked) R.string.block_locked_note else R.string.block_app_intro, label),
            style = MaterialTheme.typography.bodyMedium,
            color = if (locked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = ScreenPadding, vertical = RowGap),
        )

        SettingsGroup(stringResource(R.string.block_limit), note = stringResource(R.string.block_limit_note)) {
            SettingsRadioRows(
                options = (AppRules.LIMIT_CHOICES + rules.dailyLimitMinutes).distinct().sorted(),
                selected = rules.dailyLimitMinutes,
                label = { if (it == 0) stringResource(R.string.block_no_limit) else stringResource(R.string.block_minutes_a_day, it) },
                onSelect = { value -> onChange { it.copy(dailyLimitMinutes = value) } },
            )
        }

        SettingsGroup(stringResource(R.string.block_times), note = stringResource(R.string.block_times_note)) {
            rules.windows.forEachIndexed { index, window ->
                if (index > 0) SettingsRule()
                SettingsLink(label = timesOf(context, window), value = null, onClick = { editing = index }, detail = daysOf(window.days), icon = Icons.Filled.Schedule)
            }
            if (rules.windows.isNotEmpty()) SettingsRule()
            SettingsLink(label = stringResource(R.string.block_add_time), value = null, onClick = { editing = NEW_WINDOW }, icon = Icons.Filled.Add)
        }

        SettingsGroup(stringResource(R.string.block_pause), note = stringResource(R.string.block_pause_note)) {
            SettingsRadioRows(
                options = AppRules.PAUSE_CHOICES,
                selected = rules.pauseSeconds,
                label = { if (it == 0) stringResource(R.string.block_no_pause) else stringResource(R.string.block_seconds, it) },
                onSelect = { value -> onChange { it.copy(pauseSeconds = value) } },
            )
        }

        SettingsGroup(stringResource(R.string.block_each_open)) {
            SettingsSwitch(
                label = stringResource(R.string.block_ask),
                detail = stringResource(R.string.block_ask_detail),
                checked = rules.askEachOpen,
                onChange = { wanted -> onChange { it.copy(askEachOpen = wanted) } },
            )
        }
        if (rules.askEachOpen) {
            SettingsGroup(stringResource(R.string.block_cooldown)) {
                SettingsRadioRows(
                    options = (AppRules.COOLDOWN_CHOICES + rules.cooldownMinutes).distinct().sorted(),
                    selected = rules.cooldownMinutes,
                    label = { stringResource(R.string.block_minutes, it) },
                    onSelect = { value -> onChange { it.copy(cooldownMinutes = value) } },
                )
            }
        }

        SettingsGroup(stringResource(R.string.block_focus)) {
            SettingsSwitch(
                label = stringResource(R.string.block_focus_switch),
                detail = stringResource(R.string.block_focus_detail),
                checked = rules.duringFocus,
                onChange = { wanted -> onChange { it.copy(duringFocus = wanted) } },
            )
        }

        if (!locked) {
            SettingsGroup(title = null) {
                SettingsLink(label = stringResource(R.string.block_stop_app, label), value = null, onClick = onRemove, icon = Icons.Filled.Delete)
            }
        }
        Spacer(Modifier.height(GroupGap))
    }

    editing?.let { index ->
        val existing = rules.windows.getOrNull(index)
        WindowSheet(
            start = existing ?: BlockWindow(),
            isNew = existing == null,
            onSave = { window ->
                onChange { it.copy(windows = if (existing == null) it.windows + window else it.windows.toMutableList().also { list -> list[index] = window }) }
            },
            onRemove = { onChange { it.copy(windows = it.windows.filterIndexed { i, _ -> i != index }) } },
            onDismiss = { editing = null },
        )
    }
}

/**
 * Adding an app: a search box and every app as a grid of icons with their
 * names, four to a row, as a phone's app drawer shows them. An app already
 * held back carries a tick; tapping it opens its page.
 */
@Composable
private fun AppGridSheet(apps: List<ChoosableApp>, held: Set<String>, onPick: (ChoosableApp) -> Unit, onDismiss: () -> Unit) {
    var words by rememberSaveable { mutableStateOf("") }
    val shown = apps.filter { words.isBlank() || it.label.contains(words.trim(), ignoreCase = true) }
    AnujBottomSheet(onDismiss = onDismiss, title = stringResource(R.string.block_add_app)) {
        OutlinedTextField(
            value = words,
            onValueChange = { words = it },
            placeholder = { Text(stringResource(R.string.block_search_apps)) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(RowGap))
        shown.chunked(GRID_COLUMNS).forEach { row ->
            Row(modifier = Modifier.fillMaxWidth()) {
                row.forEach { app ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(RowGap))
                            .clickable { onPick(app) }
                            .padding(vertical = RowGap, horizontal = TextGap),
                    ) {
                        Box(contentAlignment = Alignment.BottomEnd) {
                            AppIcon(app.icon, GridIconSize)
                            if (app.packageName in held) {
                                Icon(
                                    Icons.Filled.CheckCircle,
                                    contentDescription = stringResource(R.string.block_already),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp).background(MaterialTheme.colorScheme.surface, CircleShape),
                                )
                            }
                        }
                        Spacer(Modifier.height(TextGap))
                        Text(
                            app.label,
                            style = MaterialTheme.typography.labelMedium,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                repeat(GRID_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** An app's icon in its own shape, as the launcher draws it; a plain round mark when it has none. */
@Composable
private fun AppIcon(icon: ImageBitmap?, size: Dp) {
    if (icon != null) {
        Image(icon, contentDescription = null, modifier = Modifier.size(size))
    } else {
        Box(Modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant))
    }
}

/** An app's rules in one grey line, such as "30 min a day · 10:00 pm – 7:00 am · Asks how long". */
@Composable
private fun summaryOf(context: Context, rules: AppRules): String {
    if (rules.none) return stringResource(R.string.block_no_rules)
    return buildList {
        if (rules.dailyLimitMinutes > 0) add(stringResource(R.string.block_minutes_a_day, rules.dailyLimitMinutes))
        when (rules.windows.size) {
            0 -> Unit
            1 -> add(timesOf(context, rules.windows.first()))
            else -> add(stringResource(R.string.block_set_times_count, rules.windows.size))
        }
        if (rules.pauseSeconds > 0) add(stringResource(R.string.block_pause_short, rules.pauseSeconds))
        if (rules.askEachOpen) add(stringResource(R.string.block_ask_short))
        if (rules.duringFocus) add(stringResource(R.string.block_focus_short))
    }.joinToString(" · ")
}

/**
 * One set time: its days as a row of round letters (as a phone's Clock app
 * sets an alarm's days), from and until on the clock, and the answers side
 * by side.
 */
@Composable
private fun WindowSheet(start: BlockWindow, isNew: Boolean, onSave: (BlockWindow) -> Unit, onRemove: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var days by remember { mutableStateOf(start.days) }
    var from by remember { mutableStateOf(start.from) }
    var until by remember { mutableStateOf(start.until) }
    var picking by remember { mutableStateOf<Boolean?>(null) }
    AnujBottomSheet(onDismiss = onDismiss, title = stringResource(if (isNew) R.string.block_add_time else R.string.block_edit_time)) {
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth().padding(vertical = RowGap)) {
            WEEK.forEach { day ->
                val on = day in days
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(DaySize)
                        .clip(CircleShape)
                        .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { days = if (on) days - day else days + day },
                ) {
                    Text(
                        day.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                        color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        SettingsGroup(title = null) {
            SettingsLink(stringResource(R.string.block_from), clockOf(context, from), onClick = { picking = true }, icon = Icons.Filled.Lock)
            SettingsRule()
            SettingsLink(stringResource(R.string.block_until), clockOf(context, until), onClick = { picking = false }, icon = Icons.Filled.Schedule)
        }
        Spacer(Modifier.height(RowGap))
        ButtonPair(
            negative = stringResource(if (isNew) R.string.block_cancel else R.string.block_remove),
            onNegative = {
                if (!isNew) onRemove()
                onDismiss()
            },
            positive = stringResource(R.string.block_save),
            onPositive = {
                onSave(BlockWindow(days, from, until))
                onDismiss()
            },
            negativeIcon = if (isNew) null else Icons.Filled.Delete,
            positiveIcon = Icons.Filled.Check,
            negativeIsDanger = !isNew,
            positiveEnabled = days.isNotEmpty() && from != until,
        )
    }
    picking?.let { isFrom ->
        ClockDialog(
            initial = if (isFrom) from else until,
            okLabel = stringResource(R.string.block_save),
            cancelLabel = stringResource(R.string.block_cancel),
            onPicked = { if (isFrom) from = it else until = it },
            onDismiss = { picking = null },
        )
    }
}

/** A clock time as the phone shows times: "10:00 pm", or "22:00" with the 24-hour clock. */
private fun clockOf(context: Context, time: LocalTime): String =
    DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "H:mm" else "h:mm a", Locale.getDefault()).format(time)

private fun timesOf(context: Context, window: BlockWindow): String = "${clockOf(context, window.from)} – ${clockOf(context, window.until)}"

@Composable
private fun daysOf(days: Set<DayOfWeek>): String = when (days) {
    WEEK.toSet() -> stringResource(R.string.block_every_day)
    WORKDAYS -> stringResource(R.string.block_weekdays)
    else -> WEEK.filter { it in days }.joinToString(", ") { it.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }
}

private val WEEK = listOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
private val WORKDAYS = WEEK.take(5).toSet()
private val DaySize = 40.dp
private val RowIconSize = 32.dp
private val HeaderIconSize = 56.dp
private val GridIconSize = 48.dp
private const val GRID_COLUMNS = 4
private const val NEW_WINDOW = -1
private const val MILLIS_PER_MINUTE = 60_000L
