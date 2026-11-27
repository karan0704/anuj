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

## Asked For On The Evening Of 2026-10-06 (NOT BUILT; phase G in `features.md`)

The developer's feedback after using the builds of that day. Nothing in this section is in the code. His words are quoted so a reading of them can be checked. He wants these done "one by one".

**1. Spacing that shows what belongs together**
* "there is same gap for the subtext main text and there is a same gap between two fields". A row's main line and its small line must sit closer to each other than the row sits to the next row. He named Voice settings, "Things you can say", as the clearest case, and asked for it to be checked "everywhere".
* Read as one set of spacing steps in `core:ui`, used by every row and list: a small gap inside a row (label to value), a larger one between rows, a larger one again between groups. Today rows use 8dp for both.
* The same in a menu sheet: "the list of options have the gap same as between the list and the title". The title needs more room under it than the lines have between them.

**2. A background behind each field**
* "can we add the background for the fields ... so that it can represent a field. It will be easier to distinguish between two fields." Each row, or each group of rows, sits on its own surface (a card), so where one ends is seen and not guessed.

**3. Icons and lines**
* "we need to add icons in many places so it can distinguish we need to add the line also". A leading icon on settings rows and list rows, and dividers between rows or groups.

**4. Nested settings**
* "we need to add the nested settings". Read as: a settings row that has more under it opens those in place or one level down, grouped under it, instead of a long flat screen. To confirm with him which.

**5. Buttons and switches in sheets are too big**
* "the toggle options and the buttons in [the] sheets are very big comparing to the text or the fields". `PrimaryButton`, `SecondaryButton` and the chips in `AnujBottomSheet` need to come down in size next to the text. The 56dp touch target stays; what is drawn can be smaller than what can be touched.

**6. A screen keeps the height of the one before it**
* "every screen should be depend on the previous screen. If the first screen is full height then the second screen should open full height; if the first screen is up to the thumb height ... then [the next] should be the same height". His example: lower the Tasks tab, open Inbox, then Reminders, and each opens already lowered.
* Read as: whether the screen is lowered is one state for the whole app, held next to `LocalThumbCalls` in the app shell, not a state of each screen. Today every `rememberThumbPull` starts at the top. It applies to tabs and to pushed screens (a setting opened from a lowered Settings screen opens lowered).

**7. A guide that shows, not tells**
* "there is much gap between the two lines of the same sentences" in the Guide: the line spacing inside one step is too wide.
* "there should be a steps wise like touch this icon ... there will be the arrow or something like curly arrow which will show the press this icon ... useful and playful". Read as a tour over the real screens: each step dims the screen, points an arrow at the real button, and says one short line. The text Guide can stay as the reference.

**8. A small companion**
* "We need to add some small cartoon here, which is interactive ... Like, hey, how are you? At the task, it is night." A small character that greets by the time of day and comments on the tasks. Already listed as "Growing companion" in phase 9; he wants a first, small version sooner. Every line it says must go through the same limits as a notification if it ever interrupts; on screen it only speaks when looked at.

**9. Learning to change things himself**
* "I don't know anything about the Kotlin. Who will teach me and tell me how to look for this setting and how can we change step by step." Read as a short how-to in the vault, written for someone who has not programmed: where a label is (`strings.xml`), where a colour is (`AnujTheme.kt`), where a default is (`AppSettings.kt`, `ReminderSettings.kt`, `gradle.properties`), how to build and install. Not written yet.

## The First Screen And Where Things Live (agreed with the developer on 2026-10-08)

He asked for the layout to be decided before more is built. This is what was agreed; a new screen is placed by it.

**Bottom bar, in order:** Home, Tasks, Inbox, Reminders.

**Home (the app opens here) is the day at a glance, top to bottom:**
* A greeting for the time of day as the title, the date under it.
* One ring: how much of today's tasks is done, as a percentage, with "x of y done" and the next timed task beside it. Tapping it opens Tasks.
* A grid of tiles, two to a row, one for each tracked thing, in this order: steps, sleep, water, meditation, food, weight, blood pressure, journal. A tile shows the name, what today comes to, a bar where there is a goal (steps), and a one-tap "+" where one amount is the usual one (a glass of water, minutes of meditation). Tapping a tile opens Track.
* A row of ways on: Inbox with its count, Notes, Coming up.
* Home shows and leads; nothing is edited on it except by a tile's "+".

**The menu (three dots on every tab):** Coming up, Notes, Track, Trash, Settings, Screen text, Guide.

**The pattern followed** is the one health and task apps share: one ring for the day's main progress at the top, then small tiles of one figure each that open their own screen. A thing every such app has (a step counter, a sleep log) is built in its well-known form the first time: figure, goal, progress, start and stop, a status line.

**Not on Home yet:** today's reminders, a companion, charts.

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
7. With the keyboard open, are the focused field and its button both visible? **And the cursor's line, wherever it is in a long text, with the keyboard and any pad open?** (Missed on the note screen on 2026-10-15; a text that scrolls inside a shrinking box does not follow the cursor.)
8. Does it still fit at the Extra large text size and in dark theme?
9. Is any corner square? Do nested round shapes have parallel curves (outer radius = inner radius + gap)?
10. Where two parts of the same colour touch or overlap, does the upper one have a shadow?
11. Does the same control look and sit the same as on the other screens (search in the title bar, sort as a bar icon, no field outline while writing)?
12. Back, swipe right and the keyboard: does each go one step back in the expected order (keyboard, then any pad or sheet, then the screen)?

**Run this list on every screen touched, before saying it is done and before the build handover.** He found items 7, 9, 10 and 11 himself on 2026-10-15; each was a correction.

## Corrections From The Developer (each is a rule from then on)
Added as he corrects; the newest last. Read before building any screen.
* **2026-10-15, cursor hidden by the keyboard.** A writing area keeps the cursor's line in view as the keyboard, an editing pad or a sheet opens: one scrolling area, a field that grows with its text, and a bring-into-view on every cursor move and every change of room (`BringIntoViewRequester`, `getCursorRect`). Never a field that scrolls inside itself with `weight(1f)`.
* **2026-10-15, square corners.** Nothing in the app is square. The theme's `Shapes` are soft (12 to 28 dp); a hand-made `Surface` or background is given a shape too.
* **2026-10-15, corners that do not match.** A rounded part holding rounded parts has a corner of the inner corner plus the gap (the arrow pad: 10 dp keys + 8 dp side = 18 dp). Take inner corners and gaps from named constants, never typed twice.
* **2026-10-15, same colour, no edge.** Where two parts of one colour meet or overlap, the upper gets a soft shadow.
* **2026-10-15, a box around text while writing.** Writing screens (a note, a long text) use plain fields (`BasicTextField`) with a grey hint and no outline or focus box, full width less the side margin. Outlined fields stay for short form fields.
* **2026-10-15, a different search on one page.** A list page searches from its title bar (`BarSearch`) like Tasks; a choice of order is a bar icon (`PickOneIcon`), not a line on the page.
* **2026-10-15, missed standard behaviour.** Before building a screen of a kind every phone has (a notes editor, a list, a timer), list what the standard apps do there (autosave, undo, share, keeping the cursor in view, back order, swipe back) and build all of it the first time.
* **2026-10-15, arrow characters off-centre, keys without standard behaviour.** A symbol on a button is a Material icon, never a typed character (`←`, `⌫`), which sits off-centre in the font. Every key of a pad behaves as the same key on a computer keyboard: held keys repeat, up and down keep the column, Start/End mean the whole text unless he says line, a toggle key (All) undoes itself on a second press, copying gives feedback when the phone gives none.
* **2026-10-15, icon and word touching.** Wherever an icon and words sit side by side (a key, a button, a row), there is a gap between them from a named constant; never placed edge to edge.
* **2026-10-15, no touch feedback.** Every tappable thing shows the standard Material press feedback for its kind: a ripple clipped to its own rounded shape (rows, cards, lines, buttons), a round ripple on icon buttons, and on keys a ripple plus a slight shrink while held. Clip before `clickable` so the ripple never shows as a rectangle. Never switch feedback off app-wide.
* **2026-10-15, a key that changed the whole note.** A formatting key (tick box, list, heading) acts on the line the cursor is on, or on the selected lines, never on the whole text, as in every notes app. Check what the standard apps do for each key before building it.
* **2026-10-16, a side menu that stuttered.** Nothing is rebuilt while it is being dragged or animated: never key a screen part on a value that changes mid-gesture (`targetValue`, an offset); reset it after the movement settles.
* **2026-10-16, a side menu almost as wide as the screen.** The side menu (`ModalDrawerSheet`) is three quarters of the screen width, at most 320 dp, so the screen behind it stays in view.
* **2026-10-16, a drawing left out when sharing.** Sharing anything sends all of it: a note goes with its photos and drawings, in every form it is shared in (text, picture, PDF).
* **2026-10-16, slow sheets made the app feel slow.** A sheet closes in about 150 to 200 ms, from a short pull (20 %) or a light flick, and its shade fades with it. Nothing opens as a dialog over a sheet: a calendar or clock opens inside the sheet.
* **2026-10-16, an overwhelming task screen.** A thing's own words (a name, a description) are written in place, never in a sheet. Its few common values are one line of chips; the rest is under More; nothing floats over the page.
* **2026-10-16, dates and times (his choice, overrides "No chips for choosing" for this sheet only).** The When sheet has quick chips for days and parts of the day, a month calendar inside the sheet, and hour and minute wheels; it keeps a draft until OK.

* **2026-10-18, settings that open sheets (learn from Discord).** Every settings page is built from `SettingsParts` (core:ui): a small grey header, the group's rows in one rounded card with thin rules, an optional grey note under the card. A choice shows all its options in place as radio rows (`SettingsRadioRows`), several-of-many as tick rows (`SettingsCheckRows`), on/off as `SettingsSwitch`. Nothing on a settings page opens a sheet or a popup to make a choice. Exceptions, opened from a ">" row (`SettingsLink`): a time, a date, or a rule that holds a number or a date (the carry-over sheet). Built so far on Settings > Tasks, Settings > Notes and Places settings; the other pages move over when asked. Since 2026-11-25 the Settings root (cards under App, Features, Privacy and data), Appearance (theme tiles, colour dots and app icons in place), App lock and History and storage are in these cards too; on those three their remaining choices still open sheets from ">" rows until they are moved in place. Do not add a second card component for settings rows: use these parts, `SettingsRule(underIcon = true)` between rows that start with an `IconBadge`.
* **2026-10-18, a timer that reset when its screen was left.** Anything that runs on its own (a timer, a recording, a sleep) lives outside its screen and is kept in storage: leaving the screen, going home or closing the app never stops, pauses or resets it. While it is on, an ongoing notification shows it with its controls (Pause / Resume, Skip, Stop), and a tap opens its screen.
* **2026-10-19, check every setting, menu and sheet against standard apps (a standing rule).** Before a settings page, menu or sheet is handed over, compare it with how Discord (settings) and Google's own apps (Maps, Clock, Settings) lay out the same thing, and follow them unless a rule here says otherwise. Run this check on every page touched, not only the one asked about.
* **2026-10-19, the guide is a spotlight tour.** Tours use `TourOverlay` and `Modifier.tourTarget(key)` (core:ui Tour.kt): the screen dims, a rounded hole springs to the control with a pulsing ring, a tip card bounces in with step dots, Back | Next and Skip, a small cat hops each step, confetti ends it. A new control a tour must point at gets a `tourTarget`; a tour that cannot point (something outside the app) draws a picture on its card instead. Tours never promise what a screen cannot do.
* **2026-10-19, panels stop at the system bars.** The side menu (`ModalDrawerSheet`) and any panel that runs the height of the screen sits between the status bar and the navigation buttons (or the gesture line when the buttons are off), never under them to the phone's edges: pad it with `WindowInsets.systemBars` (vertical) and give the sheet no insets of its own.
* **2026-10-19, buttons at the end of a sheet or question sit side by side.** Use `ButtonPair` (core:ui Controls.kt): the negative or destructive answer on the left, outlined, words in the outline colour (red when it deletes); the positive answer on the right, filled; both the same width. Never stack two answer buttons one under the other.
* **2026-10-19, a wheel picker shows where it turns.** `WheelPicker` has a rounded border and a light ground round the whole wheel, so it is plain where the finger can scroll it.
* **2026-10-19, every bottom sheet is as tall as the thumb reaches** (changed 2026-11-16). A short sheet is only as tall as its content: a minimum height left empty space under short sheets (the map's spot sheet). A tall sheet stops at the set height and scrolls inside; a long sheet with two heights opens at that height and is pulled up for the rest.
* **2026-11-16, check every size a part is shown at before handing over.** A part used at more than one size (the map: small on Places, full screen, the close-up in a place's sheet) is checked at each, by a screenshot taken over adb, before the build is handed over. The small map shows only the buttons it has room for (full screen, my location, back to the place); the rest live in the full-screen map. Buttons are never squeezed smaller to fit.
* **2026-10-19, a page of things is laid out like the standard app for those things.** Places follows map apps: the map on top with round buttons in its corner (back to where I am, download this area), the main action, then the places in groups with the icons they have on the map; settings behind the gear (rule 5 below). A place's sheet shows it on a small map first. The map shows no maker's logo, only the licence line "© OpenStreetMap contributors · OpenFreeMap".
* **2026-10-23, rules about several things.** When rules apply to several things (apps, places, trackers), each thing gets its own page of rules, opened from a list that shows each one's icon, a one-line summary of its rules and its figure (as Digital Wellbeing's app timers). Never one shared set for all. A picker of apps is a grid of their icons with their names. An app's icon is drawn in its own shape, never clipped to a circle.
* **2026-10-22, design reference: old OnePlus OxygenOS.** Its themes and animations are a model for new screens: clean and centred, one large picture, light type, few words, soft spring animations. Apply it to screens being built or asked about; existing screens are not restyled from it without asking (see the rule on reference pictures).
* **2026-10-22, a line inside a rounded frame is cut by its corner.** Text or a control drawn in a corner of a clipped, rounded frame (the map's licence line) sits inset from both edges by at least half the corner's radius, in a pill of its own, so the rounding never cuts it. The map's licence line is never hidden: OpenStreetMap's licence requires it.

## One Page, One Job (agreed with the developer on 2026-10-08)
The developer found the screens overwhelming: every option was on the page at once. These rules came out of that and apply to every screen, old and new.

1. **A page that lists things only lists them.** Each thing is one `ValueRow`: its name on the left, what it comes to on the right, an arrow. No buttons, fields or switches on a list page.
2. **A thing's controls live on its own page**, opened by tapping its row. All pages of one kind have the same shape, in the same order. For a tracker: week strip, the figure, week bars, add buttons, entries.
3. **At most one filled button on a page**, for the way used most; the others are outlined.
4. **Typing happens in a sheet**, opened by a button. A page does not show a text field waiting to be used.
5. **Settings of a section are behind a gear** in that section's bar, not among its content.
6. **A day is changed in one place:** the `WeekStrip` under the bar. It shows today and the six days before, today last.
7. **Spacing is only `TextGap`, `RowGap`, `GroupGap`, `ScreenPadding` and `ChipSpacing`.** A hand-typed gap is a mistake. So is a scroll that does not use the shared frame or `rememberGlideFling()`.
8. **Before a screen is built or redone, it is sketched and he picks.** He chose rows over tiles, the week strip, and to keep the colours.

Not taken from the pictures he sent: photographs, 3D figures, avatars, banners, and titles fixed at the very top (the thumb rules above stand).

## The Look (agreed with the developer on 2026-10-08, evening)
He sent pictures of a purple task app and a habit app and chose their style with Anuj's own colours.

1. **No chips for choosing.** One of several is `PickOne`, any of several is `PickSeveral`: a line showing what is chosen that opens a popup with a tick on the choice. Give each a `title`, and an `icon` where one helps.
2. **A popup is `AnujPopup`**: centred, rounded, with a shadow, growing slightly as it appears. A sheet is still used for typing and for long forms.
3. **Cards are white with a soft shadow** on a light theme (`fieldCard()`); on a dark theme they are a tint, since a shadow does not show.
4. **A row that names a thing carries its icon** in an `IconBadge`.
5. **Colours come from the chosen palette only.** No colour is typed into a screen.
6. **Movement shows a change, and is short:** the ring fills, bars grow, the picked day slides its colour, a screen fades into the next. The press flash stays off.
7. **Adding starts at the round button in the middle of the bottom bar**, on every tab. A tab does not have a floating add button of its own.

## One Colour Behind A Screen (rule from the developer, 2026-10-08)
He saw the background change colour partway down the Tasks page and the Inbox, and asked for a rule: **no colour may break.**

1. **The page behind a screen is one flat colour**, the theme's background. No gradient, wash or band behind the content.
2. **Anything that paints its own backdrop** (a bar, the space behind a swiped row, a header) uses that same background colour, or is a field with its own outline. It never introduces a third colour by accident.
3. **A line that joins rows (the timeline) is drawn through the gaps between the rows as well as inside them**, so it reads as one line.
4. A small thing under a row (a pill such as "Carried 3 times") keeps a full row's gap before the next field.

## Rules from 2026-11-17 corrections
1. **A card at the top of a page is as wide as the cards under it** (same side margin), and no taller than it needs to be.
2. **Every figure a sheet shows can be explained**: a sheet of numbers (History) carries an "i" (information) button that opens what each number means, in plain words.
3. **A bottom sheet never closes on a tiny drag.** A drag down follows the finger with resistance; let go before 40% of the sheet's height (or a slow flick) and it springs back with a small bounce.
4. **Nothing floats over a bar a page puts at the bottom.** The floating Add button moves up above a selection bar (`LocalAddLift`).
5. **The lines of a dock or popup menu are one width**: the widest name's, names centred.
6. **No figure is cut by the screen edge.** A label over a bar or point is short (the bare number) or kept inside the edge.
7. **Times the phone guesses can always be changed by hand** before they are saved (found sleep), and changing a saved time opens the clock at that time, never at a default.
8. **Feature colours are not pink, orchid, plum or rose for Steps**, and not plain blue for Water: Steps is green, Water is aqua.
9. **Tab buttons are flat**: a soft, faint pill of the main colour behind the chosen tab. No raised gradient bubbles.
10. **A menu that opens over a list stands on a panel of its own** (the dock), so the rows behind never show between its lines.
11. **Chart figures are drawn on top of the chart**, on a small pill of the page colour, never under a line, fill or bar.
12. **Tab icons look raised**: lit from above with a gradient, and the chosen one has a soft glow under it.
13. **A title bar holds at most three or four buttons.** What is used rarely (colour, labels) goes in ⋮. A pad of keys shows one row by default; more rows open from a button.
14. **A long status line under text fades out while typing** and comes back when typing stops.
