# Trigger: building or changing any screen, notification or voice command

## Goal
The app must be handy: usable one-handed, by taps and by voice, with the user writing as little as possible. The user has ADHD — every extra field, screen or decision is a chance to abandon the action.

## Minimal Typing
* **Typing is never required.** The only free-text a task needs is its name, and that can be dictated. Every other field is chosen, not written.
* **Microphone on every text field** — name, description, note, journal entry. Speaking fills the field; the recording is kept.
* **Pick, don't type**:
  - Dates: chips `Today` `Tomorrow` `Next week` `Next month`, then a calendar picker.
  - Times: chips `Morning` `Afternoon` `Evening` `Night` (user-set clock times), then a dial.
  - Repetition: presets `Daily` `Weekdays` `Weekly` `Monthly` `Yearly`, then custom.
  - Days off: tap the weekday letters.
  - Numbers (weight, BP, temperature, hours): stepper or dial pre-filled with the last value.
  - Counters (water): a single `+1` button.
  - Scales (energy, mood): five tappable faces/icons.
* **Smart defaults**: a new task is due today with the app-default carry-over rule and the last-used reminder style. Saving with nothing but a name must work.
* **Reuse over re-entry**: templates, recent tasks, "duplicate", and routines so the same thing is never entered twice.

## Tap Budget
* Add a task, mark a task done, or log a tracker entry: **two taps or fewer** from the home screen.
* Anything else: three taps or fewer, or it needs a shortcut.
* Notifications carry their own actions — `Done`, `Snooze`, `Carry over` — so the app need not be opened.
* Home-screen widget and quick-settings tile for capture without opening the app.

## Tap + Voice Parity
* Every action reachable by tap must have a voice command, and every voice command must have a tap path. A feature with only one of the two is incomplete.
* Voice replies are short and spoken aloud; the screen shows the same result.
* A misheard command must be undoable by one tap or by saying "undo".

## One-Hand Layout
* Primary actions in the bottom half of the screen; nothing essential in the top corners.
* Touch targets at least 56dp.
* Bottom sheets instead of full-screen forms; optional fields collapsed under "More" (`MoreRow`), whose line says what is already set there.
* A screen opens with few controls. Chips and buttons that are not needed every time go into a sheet or under "More".
* A task, a routine and a reminder must be told apart at a glance: the add button asks which is being added, and a routine carries the repeat mark and the word "Routine" in every list.
* Swipe right = done, swipe left = snooze / carry over.
* Undo snackbar instead of "Are you sure?" dialogs, except for irreversible actions.

## Thumb-First Screens (the rule since 2026-10-06)

This replaces the request of 2026-10-04 ("a list starts from the bottom", "no title stays fixed"). The developer corrected it after using that build; the rule below is his final wording, put in order.

**The rule**
1. **A screen opens from the top.** The bar with the title is at the top and the rows follow it. Nothing starts lowered.
2. **A screen can be pulled down to the thumb.** Dragging down when the screen is at its start lowers the whole screen, bar first, until the bar is at the height chosen in Settings, Display ("How far a screen comes down"), and no further. It stays there until it is dragged back up.
3. **The title never leaves the screen.** Scrolling up, the bar stops at the top and stays while the rows pass under it.
4. **The last row never rises above the bottom edge.** There is no empty space to pull up after it. A screen whose rows all fit does not move up at all; it can still be pulled down.
5. **The add button floats** in the thumb's corner (as in Google's Clock). A list under it ends with `AddButtonClearance`, so its last row rests a little above the button.
6. **A scroll mark on every scrolling screen**, thin, on the side of the chosen hand, moving with the finger.
7. **A tap on the tab that is already open brings its screen down to the thumb**, and a second one sends it back up, so the screen can be lowered without a drag (`LocalThumbCalls`, raised by `AnujApp`). Tapping a tab twice therefore opens it and lowers it.
8. **An empty screen is still a list.** Its "nothing here" message is a row of the same frame, so it comes down to the thumb like any other; a screen never swaps its frame for a fixed header when it is empty.
9. **Any text box can be typed in.** With the keyboard open a pulled-down screen goes back to the top, so the box in use is never pushed under the keyboard.

**Where it lives**
* `core/ui/components/OneHand.kt`: `OneHandList` (a list), `OneHandColumn` (a fixed set of rows), `ThumbBar` (the bar), `ThumbPull` (the pull-down). Every full screen uses one of the two frames; a screen never builds its own header, scroll or pull-down.
* The bar is the only header: title at `ScreenPadding` in line with the rows, back arrow on a pushed screen, the screen's buttons on the side of the chosen hand, every button a 56dp target.
* A sheet's scrolling content takes `Modifier.withinThumbReach()`, which keeps the sheet below the thumb line so its first field opens within reach. **Assumption pending confirmation**: the developer asked that the name box of the reminder editor "get scrolled till the height I have set"; a sheet cannot be dragged down without closing, so it is held below that height instead.
* `ScreenHeader` remains only for the routine player, which is not a list.

**Navigation and controls (phase B, built 2026-10-06)**
* **One Tasks tab**, the screen the app opens on (`TasksScreen` in `feature/task/today`): the clock, tasks left over that need a decision, Today, Later (every other task as a tree, from `LaterTasks` in `feature/task/tree`), done today. A task is shown once: one that is due today is left out of Later and takes its steps with it, and its arrow opens those steps in place.
* **Bottom bar: Tasks, Inbox, Reminders.** "Ask" is not in the bar; the assistant's code and the voice settings are untouched.
* **Choosing a tab** makes its icon spring up and its pill fade in. A tap shows no flash of its own.
* **A menu is a bottom sheet with an icon on every line** (`ChoiceRow` with `leading`), never a dropdown at the top. Every tab's menu ends with the app's own lines, Trash and Settings (`AppMenuLines` in `app/ui/home`); a feature's screen takes them as a slot and never knows the routes.
* **A swipe acts only past a set share of the screen's width** (Settings, Display, "How far to swipe a row": a third, half, most of the way; half unless changed). A flick alone does nothing.
* **One value out of an ordered few is picked on a strip of dots** (`DotStrip` in `core/ui/components/DotStrip.kt`), at most six to a line. Chips stay for unordered choices and for lists where several can be on. A colour set is picked from dots in its own colour (`ColourDots`). So far the strip is used for text size, how far a screen comes down, swipe distance and how far a flick carries a list; ordered chips in other settings (minutes, counts, sizes) are still chips and move over when their screen is next touched.
* **Today's regular reminders are rows on the Tasks tab**, under today's tasks, drawn by the reminder feature and handed over by the app (`rememberTodaysReminders`). One that is waiting for an answer can be ticked.
* **The Guide** (`app/ui/guide/GuideScreen.kt`, the last line of every menu) explains tasks, reminders, the inbox and places in short numbered steps. Each step names what to tap in the words the screens use: when a label or a path changes, the step in `strings.xml` (`guide_*`) changes with it.
* **A flick carries every list equally far**, by one rule (`rememberGlide`), and the lowered screen coasts by the same rule. How far is a setting (Settings, Display, "How far a flick carries a list").

**Asked for and set aside by the developer on 2026-10-06** (not to be built until he asks again): a round-arrow icon in place of the word "Restore" in the trash; stronger, more distinct colours across the eight sets.

## Layout That Stays Aligned (the Instagram / Discord feel)
* **Every full screen sits in `AnujScaffold`** (`core/ui/components/AnujScaffold.kt`). It draws edge to edge, keeps content clear of the status and navigation bars, and lifts content above the keyboard. Do not use a bare `Scaffold` or hand-rolled inset padding in a feature.
* **Keyboard never covers the focused field or its action button.** The bottom tab bar stays under the keyboard; it does not ride up with it. This is the Compose equivalent of React Native's `KeyboardAvoidingView`.
* **Short input and choices open in `AnujBottomSheet`** (`core/ui/components/AnujBottomSheet.kt`), the equivalent of an RBSheet: opens fully in one motion, closes on swipe down or tap outside, content moves up with the keyboard.
* **Shared controls, not one-off ones**: `PrimaryButton`, `SecondaryButton`, `ChoiceChips` (one of many), `ToggleChips` (any of many) and `MinTouchTarget` from `core/ui/components/Controls.kt`, so spacing and sizes match on every screen. A chip row is never laid out by hand: the shared ones leave the gap between wrapped rows, and a hand-made one without it shows the rows touching.
* **Consistent spacing**: 24dp screen side padding, 16dp between groups, 8dp between related items.
* **Bottom tab bar for the areas used all day** (Tasks, Inbox, Reminders); a new area adds one entry to `TopLevelDestination` in `app/.../navigation/AnujApp.kt`. The bar is hidden on pushed screens (one task, search, trash, settings), where the back arrow is the single way out. Settings is not a tab: it opens from the menu of any tab and is a tree, one row per branch (`SettingsSection`) and one screen per branch.
* **Screen titles come from the frame** (`OneHandList` or `OneHandColumn`, which draw `ThumbBar`), group labels `SectionTitle`, tap-to-change values `FieldRow`, on/off values `SwitchRow`, numbers `Stepper`, times `ClockDialog` (all in `core/ui/components`). A feature's settings are a composable of `FieldRow`s that a Settings branch screen hosts — see `TaskSettingsRows` and `ReminderSettingsRows`. A feature with a full settings screen of its own (Places, Voice) is opened straight from its row in the Settings root.
* **One "Undo" host**: `AnujApp` owns the single `SnackbarHostState` and passes it to screens; a screen never creates its own.
* **Swipe needs a twin**: anything a swipe does must also be a named screen-reader action on the row and reachable by a tap. `SwipeActions` in `feature/task/common/TaskRow.kt` does this; use it rather than a bare `SwipeToDismissBox`.
* **All user-visible text comes from `strings.xml`**, never a literal in a Composable.
* **A heading only where there is something under it.** A section with nothing in it shows its "add" control and no heading; the control's own label says what it adds.
* **A list of choices is edited with chips, not typed.** The user switches candidates on and off (snooze lengths, time estimates, reminder times); the last one cannot be switched off.
* **A screen one feature draws inside another feature's screen is passed in as a slot** by `AnujApp`, the one place that knows both — see `extraFields` on `TaskDetailScreen`, which is where the reminder row comes from.

## Calm, Clear Screens
* One primary action per screen. Focus mode shows exactly one task.
* Icon and colour on every task and tracker; text is secondary.
* Simple mode: larger buttons, fewer options, everything read aloud.
* No screen may introduce a notification outside the category system (see Never Overwhelm in AGENTS.md).

## Checklist Before Calling A Screen Done
1. Can the whole flow be completed without the keyboard?
2. Can it be completed by voice alone?
3. Is the tap count within budget?
4. Does it work one-handed with the thumb?
5. Does every field have a sensible default?
6. Is there an undo?
7. With the keyboard open, are the focused field and its button both visible?
8. Does it still fit at the Extra large text size and in dark theme?
