# Changelog

All notable changes to tolist are documented here. Newest first.

## v2.38.1

Follow-up fixes for the v2.38.0 visual redesign, to keep touch targets at the 48dp guideline and text contrast at WCAG AA.

### Improvements

- **Task metadata wraps.** Task rows now keep their time, category, reminder and repeat metadata on two lines instead of cutting it off.
- **Hero summary pill contrast.** The summary pill under the date uses the tested primary and onPrimary colors, so its text meets WCAG AA.
- **Touch target sizes.** Bottom bar tab cells are at least 48dp tall.

### Bug fixes

- **Priority label contrast.** Priority labels keep their original contrast with their color word.

## v2.38.0

The whole app gets a fresh expressive look: a floating pill bottom bar, rounder cards and chips, a richer Today hero, and snappier springs, with every feature and your data unchanged.

### Improvements

- **Floating pill navigation.** The bottom bar is now a floating rounded pill with a soft shadow and border, the selected tab sits in an animated pill indicator with a bold label, and TalkBack reads the tabs as tabs.
- **Rounder surfaces everywhere.** Cards, sheets, dialogs and the More menu use larger corner radii and the new surface container tones, so light and dark skins gain depth without new colors.
- **Richer Today hero.** The gradient header gains a diagonal blend, a quiet outlined ring and a dot field in one corner, a summary pill under the date, and a thicker progress ring.
- **Friendlier task rows.** Task cards are rounder with a soft border, a taller category accent, priority as a tinted pill, the subtask count as a pill, and a tinted disc behind a starred task.
- **Clearer headers and chips.** Screen headers use a bold headline with the back action in a filled circle, filter chips are taller with a check on the selected one, section counts sit in pills, and the back button, search field and empty states match the new shapes.
- **Extended Add button.** Today now uses one extended Add button with its label, and the context sheet actions sit beside tinted icon tiles.
- **Snappier motion.** Press, chip, navigation and list placement springs are a little stiffer, so interactions settle faster while reduced motion settings are still respected.

## v2.37.0

A task can now hold several reminders, each with its own alarm, and a reminder can be snoozed for 10 minutes, 1 hour or tomorrow morning.

### New features

- **Multiple reminders.** The reminder chips in the task editor now toggle: a task keeps as many as you pick (at its time, 10 or 30 minutes, 1 hour or 1 day before), and each one schedules its own alarm. The database moves to schema 6 with a tested 5 to 6 migration that carries the old single reminder into the new table, and completing or deleting a task cancels them together.
- **Snooze presets.** A reminder notification keeps the configured snooze duration as its quick action and offers 10 minutes, 1 hour and tomorrow at 09:00 one tap away. A snooze replaces the task's other alarms, so nothing rings twice while it waits.

### Improvements

- **Backups keep every reminder.** An exported backup carries the reminder rows (still format version 1), an import validates them against their task, and an older backup's single reminder is restored into the new table.

## v2.36.0

More now opens a Statistics screen: the last seven days of completed tasks, focus minutes and habit consistency at a glance, compared with the week before.

### New features

- **Weekly statistics.** The new Statistics entry in More shows a summary card with completed tasks and focus minutes plus their change against the previous week, a seven day bar chart of tasks per day, each habit's consistency dots with the overall habit rate, and the best current habit streak. The screen reads only the two week window it needs through narrow database queries, and an empty state appears until there is something to show.

## v2.35.0

Deleted tasks now wait in a Trash for 30 days, and text shared from another app opens as a quick add draft.

### New features

- **Trash.** Deleting a task no longer removes it at once: it moves to the Trash in More, which shows its delete date and offers Restore or Delete forever, and rows older than 30 days are purged automatically when the app starts. Undo still brings a task back, and attachment files stay on disk until the row is really gone.
- **Share into tolist.** Sharing text or a link from another app, for example a browser's Share action, opens tolist with the text already typed in the quick add sheet, ready to save as a task.

### Improvements

- **Backups include the Trash.** An exported backup holds trashed tasks too, and importing it restores them into the Trash, so a restore never loses a task that could still be recovered.

## v2.34.0

The Today screen gets a redesigned header and list: the hero collapses as you scroll, rows are compact and grouped by time of day, one Add button replaces the two bottom buttons, and Material You joins the theme choices.

### New features

- **Material You colors.** Themes has a Material You option next to the eight skins: on Android 12 and later the app follows the colors from your wallpaper in light and dark. Picking a skin or a custom theme turns it off again.

### Improvements

- **Collapsing Today header.** The hero starts as the greeting block and folds into one compact row with the date, the tasks left and the progress ring as you scroll, while the gradient mesh stays behind both. A pull down at the top unfolds it again, and a fling settles to the nearer state.
- **Compact task rows.** A Today row is 72 to 88 dp tall: the check, the title with its time, category, reminder, repeat and priority, and the star share one line. Swipe, the long press sheet and the inline subtasks are unchanged.
- **Time-of-day sections.** The Today list is grouped under Overdue, Morning, Afternoon, Evening, Night and No time, and Completed sits in a shelf you can fold. The filter chips and the time or priority toggle stay as they were.
- **One Add button.** The two bottom buttons are now a single Add FAB, and the quick add sheet, which parses what you type as you type, is the only smart input on Today.
- **Reorder mode.** The drag handle appears only when Reorder is on. That mode shows the day as one flat list, so a drag crosses sections instead of stopping at an edge.
- **Design tokens.** Spacing, radii and motion durations come from one shared token object in the changed Today files.
- **Plurals and locale.** The remaining Today, widget and category counts use plurals, and widget and notification dates keep using the app language's locale.
- **Bigger touch targets.** Task checks, stars, drag handles and subtask rows are 48 dp, and TalkBack gets complete, star, delete, move up and move down as custom actions on a row.
- **Priority with words.** Priority is always written next to its color, never color alone.

## v2.33.0

Unsaved editor drafts survive a process death, and the Today screen asks the database for each list instead of filtering the whole task table.

### Improvements

- **Today lists from the database.** The Today screen no longer filters and sorts every task in memory: today, overdue, upcoming, completed, starred, category and search are each one query, and only the small result is sorted for the time or priority toggle.
- **Completed paging.** The Completed segment loads 100 tasks at a time with a Load more button, so a long history is not loaded at once.

### Bug fixes

- **Editor draft lost after process death.** An unsaved edit in the task editor now comes back after Android kills the app in the background: the fields, subtasks and staged attachment paths are written to the saved state as they change and restored on reopen, then cleared by a save or a discard.

## v2.32.0

The task editor's logic now lives in a ViewModel, with unit tests for it.

### Improvements

- **Testable task editor.** Loading a task, the field and dialog state, validation, save, delete, duplicate, share and the subtask and attachment drafts moved out of the editor composables into an Editor ViewModel, so the screen only draws state and sends events, and the editor logic is covered by JVM unit tests.

## v2.31.0

The repository is split by domain, with the old class kept as a thin facade.

### Improvements

- **Smaller repository classes.** The one large repository is now a set of domain repositories (tasks, habits, notes, focus, backup, routine and maintenance) over one shared core, and ToListRepository delegates to them, so call sites and behavior stay the same.

## v2.30.0

The Today screen's logic now lives in a ViewModel, with unit tests for it.

### Improvements

- **Testable Today screen.** Filtering, sorting, search, selection, quick add and the context actions moved out of the composables into a Today ViewModel, so the screen only draws state and sends events, and its list logic is covered by JVM unit tests.

## v2.29.0

Hardening for the lock and backup flows, a clearer security policy, and support for Android 16 (target SDK 36).

### New features

- **Device credentials in the forgot-PIN dialog.** Forgetting the PIN now offers fingerprint, face or the device PIN to open the app without deleting anything, and only the app PIN is removed.
- **Calendar choice.** Calendar sync can write to the calendar you pick instead of always the first writable one.

### Improvements

- **Forgot PIN guarded.** Wiping everything now needs the word DELETE typed and a 10 second countdown, so one accidental tap can no longer erase all data.
- **Encrypted export first.** With a PIN set, exporting asks for the PIN again, the encrypted path is the default, and a plain export needs a second tap. A backup passphrase must be at least 8 characters, with a strength hint.
- **Notification Done needs an unlock.** On Android 12 and later with a PIN set, the Done action on a reminder requires the device to be unlocked first.
- **Calendar data warning.** Settings states that task titles, notes and times are written to the chosen calendar and may reach a synced account's cloud.
- **Target SDK 36.** The app now targets Android 16 (API 36) and still runs on Android 8.0 (API 26), built with compile SDK 36.
- **Security policy.** SECURITY.md now states plainly what the PIN protects, what the Android sandbox protects, and what neither can protect against.

## v2.28.0

Reliable completions and reminders: an old notification can no longer finish the next occurrence, every completion can be undone, and a weekly habit's streak counts weeks.

### New features

- **Undo a completion.** Completing a task, including a repeating one that moves to its next date and a bulk selection, shows Undo in the snackbar, which restores its date, completed state, subtasks and completion history.
- **Stop the focus end sound.** A finished focus session can be silenced with Stop sound, and the tone stops by itself after 30 seconds or when the screen closes.

### Improvements

- **In-app language everywhere.** Notifications, widgets and the first-run seed text follow the language chosen in the app instead of only the device language, and notification dates are formatted in that locale instead of ISO.
- **Move a repeating task on purpose.** Move to tomorrow now asks whether to move only this occurrence or the whole series, and the whole series re-anchors its monthly or yearly schedule.
- **Exact alarms after permission.** When exact alarm permission is granted, reminders are rescheduled right away instead of waiting for the next reboot.
- **Today's occurrence is kept.** Completing an overdue daily task no longer skips today and jumps to tomorrow.
- **Weekly habit streaks.** A habit with a weekly target below seven counts consecutive weeks that reached the target, and the week in progress never breaks the streak.

### Bug fixes

- **Stale reminder completed the next occurrence.** The notification of a finished repeating task is removed on completion, and a Done action from an old notification is ignored when its date no longer matches the task.
- **Double note save.** The note editor ignores a second tap on Save while the first one runs.
- **Stale task editor.** Save stays disabled until the task is loaded, a save is refused when the row changed in the meantime with a Reload option, and a task deleted elsewhere is reported instead of being recreated.
- **Silent reminder loss.** A reminder whose time already passed now shows a warning in the editor instead of disappearing without a word.
- **Focus end sound overlap.** A manual finish is quiet, and an automatic one cancels the end alarm first so the screen tone and the notification never play together.

## v2.27.0

Backups that always restore, encrypted restores that stay small in memory, and attachments that report what went wrong.

### New features

- **Chunked encrypted backups.** A new export writes the TLST2 format: 1 MiB AES-256-GCM chunks with a counter nonce and an authenticated final chunk. A restore holds one chunk in memory instead of the whole file, so a large encrypted backup no longer risks running out of memory. Backups in the old TLST1 format still import.

### Improvements

- **One set of backup limits.** Export and import share the same limits (250 MB in total, 50 MB per attachment, 10 MB of JSON). An export that could not be restored is refused before it is written, with a message that names the limits instead of sharing a broken file.
- **Smaller, verified backups.** The JSON is written without indentation, attachments are streamed with a fixed buffer, and every export is read back and checked before it is shared.
- **Photo orientation.** Photos are decoded upright from their EXIF orientation, in thumbnails, the gallery and the editor.
- **Sharper crops.** The crop editor keeps up to 2048 px instead of 1200, and the original file is removed once the cropped file is saved.

### Bug fixes

- **Silent attachment failures.** A picked photo, audio or video that is too large or cannot be read now shows a message, and a small progress indicator runs while it is copied. A partial file is never left behind.

## v2.26.0

Work in progress survives: a focus timer, a draft and a delete-undo now outlive a tab change, a lock and process death.

### New features

- **A focus timer that keeps running.** The active session is saved (start time, end time, remaining time, pause, label, task and planned minutes) and restored after a tab switch, a PIN lock or process death, instead of living only in the screen.
- **A lock overlay.** The lock screen now covers the app instead of replacing it, so an open editor keeps its draft and a running timer keeps its state while the app is locked. The covered content is not drawn, focused or read by TalkBack.
- **Per-tab state.** Each bottom tab keeps its scroll position, filters and chips when you switch away and back.

### Improvements

- **Faster saves.** A widget refresh no longer holds a save for half a second: it runs in the background on an app-wide scope and merges a burst of changes into one update.
- **Draft protection.** The note and template editors keep their draft across a lock or process death and ask before throwing it away, and a shortcut or notification that would replace an open draft now asks first.

### Bug fixes

- **Actions cancelled by a closing sheet.** Completing, starring, moving or duplicating a task from its sheet ran in the sheet's scope, so dismissing the sheet could cancel the write halfway. It now runs on an app-wide scope, and the alarm and calendar entry that belong to a saved task are written even if the caller is cancelled.
- **Widget refresh stuck after cancellation.** A cancelled refresh could leave the refresh gate marked as running and block every later update. The gate now releases on cancellation and runs the queued pass.
- **Undo lost on tab change.** The delete-undo snackbar ran in the screen scope, so leaving the tab committed the deletion and discarded its attachment files. It now runs on the app scope and survives the tab change.

## v2.25.1

Smarter parsing for hours, weekly repeats and text that must stay as typed.

### New features

- **More date phrases.** Smart create reads "3 hari lagi" and "in 2 weeks", a date without a year such as "25 desember" (the nearest upcoming one), and "<hari> depan" such as "jumat depan".
- **Repeat intervals from words.** "setiap 3 hari" and "every 2 weeks" now set the repeat interval instead of only the unit.

### Bug fixes

- **Hour suffixes.** "jam 10 siang" is 10:00 instead of 22:00, "jam 1 malam" is 01:00 instead of 13:00, and "jam 12 malam" is midnight. Afternoon and evening hours still shift correctly.
- **"Setiap minggu".** It now means a weekly repeat, while "setiap hari minggu" still means every Sunday.
- **Email addresses.** The @ in "budi@example.com" is no longer read as a category.
- **Numbers in titles.** "upgrade versi 2.10" and "beli gula 1.50 kg" keep their numbers, because a dotted number is only a time after jam, pukul or at, or before pagi, siang, sore, malam, am or pm.
- **Hashtags in titles.** Only a recognized priority tag is removed, so "bayar invoice #12" keeps "#12".

## v2.25.0

Optional passphrase encryption for backups, so a backup file can leave the device without exposing its contents.

### New features

- **Encrypted backup.** Export now offers a passphrase with confirmation and saves the backup as an encrypted .tlst file, while plain ZIP export stays one tap away.
- **Encrypted import.** Picking an encrypted file asks for its passphrase, decrypts it to a temp file, and then runs the same full validation as a plain backup. A wrong passphrase shows a clear error and changes nothing.
- **Encryption details.** AES-256-GCM with a key derived from the passphrase by PBKDF2-HMAC-SHA256 at 600,000 iterations, a random salt and a random IV for every export. The passphrase is never stored.

### Improvements

- **Backup text.** The backup section now explains that an encrypted backup needs its passphrase and cannot be recovered without it, in English and Indonesian.

## v2.24.0

Completion history for repeating tasks, kept across repeats and shown in the editor and the Today review.

### New features

- **Completion history.** Completing a task, including a repeating one that moves to its next date or a bulk selection, now saves the occurrence date and the moment it was checked off to a new history table, and reopening a task removes the latest entry again.
- **History in the editor.** A task with history shows its last ten occurrences with their dates and the total count, and a repeating task sums it up as how many times it was done.
- **Streaks and the weekly count.** The Today review shows how many tasks were completed this week and the current streak of each repeating task, estimated from the saved dates.
- **History in backups.** Completion history is part of the JSON backup and is validated on import, so a restore keeps it and a completion that points at a missing task rejects the file.

### Improvements

- **Database upgrade.** The database moves to schema 4 with a tested 3 to 4 migration that adds the history table and its indexes.

## v2.23.0

Fingerprint or face unlock on the lock screen, with the PIN always there as the fallback.

### New features

- **Biometric unlock.** When a PIN is set and the device has an enrolled fingerprint or face, the lock screen offers biometric unlock, tries it once when it appears, and keeps the PIN field usable after a cancel or a failure.
- **Biometric toggle.** A switch in Settings, App lock, on by default, turns the biometric offer off while the PIN stays.

### Improvements

- **Lockout handling.** After too many biometric attempts the lock screen says that biometrics is locked or turned off and points to the PIN, and the biometric offer is hidden while the PIN backoff is running.

## v2.22.0

Widgets that keep up with the day, a Today screen that never shows yesterday, and PIN dialogs that share the lock screen's backoff.

### New features

- **Calendar reminders.** The device calendar alert is now its own switch, off by default, because tolist already sends its own reminder.

### Improvements

- **One widget refresh per burst.** A save, a completion and a calendar write that happen together now produce one widget update instead of several, each reading the task table once.
- **Lifecycle aware screens.** The main screens collect their data only while visible, and the widget, completed-task, reminder and restore paths use narrower queries instead of the whole task table.
- **Repeat reminder help.** When a task repeats, the editor explains that the reminder fires once per occurrence and is scheduled again when the task is completed.
- **Backup text.** The export row now says that settings and the PIN are not part of a backup.

### Bug fixes

- **Widgets after midnight.** Every widget reloads just after midnight through its own inexact alarm, which re-arms itself, instead of waiting for a date broadcast that modern Android no longer delivers to the app.
- **Stale Today date.** The Today screen, its header and its counts follow the real date at midnight and when the app resumes.
- **Week and month widget counts.** They count open tasks only, like the count widget, instead of including completed ones.
- **Calendar events.** A task without a time becomes an all-day event instead of a 09:00 to 10:00 event, and the device calendar alert is only added when you turn it on.
- **PIN dialog backoff.** Changing or removing a PIN now registers wrong attempts and waits through the same lock as the lock screen.
- **Focus notification privacy.** With a PIN set, the focus notification hides its session label behind generic text.

## v2.21.2

Data stability: the database upgrades to schema 3 with a checked migration, repeat schedules stop drifting, and the editor keeps its draft.

### Bug fixes

- **Monthly and yearly repeats.** A task that repeats on the 31st now lands on the 31st again after a short month instead of staying on the 28th, and a yearly task on Feb 29 keeps its leap day.
- **Duplicate focus sessions.** One focus run is recorded once, even when the timer screen and the alarm both report it, and old duplicates are merged during the database upgrade.
- **Calendar and widget drift.** Moving a task to another day updates its device calendar event, and starring a task refreshes the home screen widgets.
- **Backup restore.** A task whose category is missing from the backup is restored into the default category instead of rejecting the whole file, and old backup files are cleared from the cache.
- **Double save.** The editor ignores a second tap on Save while the first save is still running.
- **Unsaved edits.** Leaving the editor with changes now asks before discarding them.

### Improvements

- **State survival.** The open tab, the editor and its draft, and the unlock state survive a configuration change or a system recreation, so theme, font and language changes no longer close the editor.
- **Import confirmation.** Importing a backup now asks first and suggests exporting the current data.
- **Faster queries.** New database indexes speed up completed task lists and focus session lookups.

## v2.21.1

Six audit fixes: repeating tasks always move forward, duplicates keep their own attachment files, and the PIN lock no longer leaks or stalls the app.

### Bug fixes

- **Repeating tasks.** Completing a future or long overdue repeating task now always moves it to its next date after today instead of leaving it on the same day or marking it done for good, and custom weekdays are respected.
- **Duplicated attachments.** Duplicating a task copies its photo, audio and video files to new names, so deleting one task never deletes the other's file, and a backup with two rows that share a file name exports it once instead of failing.
- **Widget privacy.** While a PIN is set, every widget body and count is masked, including Next up, and widgets refresh as soon as the PIN is set or removed.
- **Forgot PIN.** The app only opens after all data and the PIN are actually gone, with a progress dialog while it works.
- **Lock screen timing.** The lock screen no longer appears late: the splash waits for settings, and screenshots are blocked from the first frame through a synchronous PIN mirror.
- **Clearing data.** Delete all data now also clears routine flags, snoozes, reminder markers and the widget cache, and a restored backup drops stale routine flags.

### Improvements

- **PIN checks off the main thread.** Hashing and checking a PIN now runs on a background dispatcher with a progress indicator, so the lock screen and the PIN dialogs stay responsive.

## v2.21.0

Motion and micro-detail polish: dialogs and screens move with one rhythm, and small actions answer back.

### Improvements

- **Dialog motion.** Every dialog (confirmations, pickers, editors, the photo viewer, video and crop) enters with the shared scale and fade and leaves with the shorter exit, so a dismissal never snaps.
- **Sheet motion.** Quick add and the task context sheet fade and lift their content as the sheet settles.
- **More screens.** Opening a More destination slides and fades the new screen in the direction you moved, and back reverses it.
- **Editor sections.** The repeat interval and custom weekday rows expand and collapse instead of appearing at once.
- **Micro-interactions.** A selected chip settles slightly forward, the star pops when toggled, habit day cells press in, and the focus play and pause control swaps with a scale and fade.
- **Onboarding.** Pages slide and fade in one direction as you move through the intro, and the splash mark leads its wordmark.
- **Haptics.** Chips, stars, onboarding and the focus controls now give the same light tick as the tab bar, next to the existing check and swipe ticks.
- **Widget previews.** Each widget's picker entry shows its real layout on Android 12 and later instead of only the app icon.
- **Reduced motion.** Every new transition follows the system animation scale, so Remove animations still cuts it to an instant change.

## v2.20.1

Three small fixes: a reminder that no longer disappears, a way to clear finished tasks, and one more screenshot.

### Bug fixes

- **Quick add reminder.** A reminder parsed from typed text whose trigger time is already in the past now shows a warning in the sheet and is not saved, so the task is added without a silently dropped alarm.

### Improvements

- **Clear completed.** The Completed segment has a Delete completed tasks action with a confirmation, and its own empty state.
- **README.** The More screen joins the screenshot gallery.

## v2.20.0

The polish from the Today screen now reaches habits, focus, calendar, settings and themes.

### Improvements

- **Habits.** Each habit card has a header with its color, streak and weekly count, an animated progress bar, and a week row where every day is a full tap target with an animated check. The heatmap follows the theme color with a today outline, and the empty state is the only add action.
- **Habit detail.** Stats sit between dividers, the week card reuses the same progress and day row, and the year heatmap matches the main one.
- **Focus.** The timer ring has a thinner track, a gradient arc with a moving tip, tabular digits that do not jitter, and the session label inside. Picking a task, duration and sound folds away while a session runs; controls become one primary action with finish and cancel below; records are grouped by day with their duration and a delete button.
- **Calendar.** The month title is centered between icon buttons, weekday labels line up over their columns, a day keeps its number in one circle with task dots below, and the week strip is a tonal selector where today is outlined. The selected day shows a count, a quiet empty state, and a list with room to breathe.
- **More.** The ten destinations are one grouped list with tonal icons, dividers and chevrons instead of ten separate cards.
- **Settings.** Rows share one 56dp rhythm, the search field is a pill, feedback shows as a tonal banner, FAQ answers expand with a turning chevron, and Done sits on a pinned bar.
- **Themes.** Every theme is a mini screen preview in the current light or dark mode, the selected one is marked in the same row so cards never jump, and accent swatches get a 44dp target with a check.


## v2.19.0

A quieter, more consistent interface: aligned spacing, calmer completed tasks and one motion rhythm across the app.

### Improvements

- **Today screen.** The filter chips scroll edge to edge so the next chip hints at more, the overdue heading lines up with the cards, and the list ends with breathing room above the add buttons.
- **Task cards.** A completed task recedes with a quieter surface and no elevation, the star has a 44dp tap area, and the subtask chevron turns instead of swapping icons.
- **Subtask motion.** Expanding or collapsing subtasks animates its height and fade with the shared motion specs.
- **Editor.** Every section uses one spacing rhythm, and the Save bar is a real surface with a divider, so it reads as pinned to the bottom.
- **Motion language.** One set of enter, exit, colour and list placement specs now feeds the quick add preview, subtask expansion, chips, checks and list reordering.
- **Check mark.** The completion circle draws the app's own check icon instead of a text glyph, and reports its checked state to TalkBack.

## v2.18.1

JVM tests for the riskiest data paths: the database migration, a full backup roundtrip and the PIN hash formats.

### Improvements

- **Test coverage.** Robolectric unit tests now run the real 1 to 2 Room migration against the exported schemas (a legacy task attachment is copied into the attachments table, and a task without one adds no row), a full backup roundtrip (tasks, subtasks, a category, a habit and its log, a note, an attachment row and a template are exported, wiped and imported again), and PIN hashing (a PBKDF2 hash accepts its own PIN and rejects a wrong one, and a legacy SHA-256 hash still unlocks).

## v2.18.0

Smaller UI source files, one shared repository instance, and clearer TalkBack labels.

### Improvements

- **Split UI files.** The task, calendar, smart create, habit, focus, perfect day, note, template, category, more and theme screens now live in their own files instead of a few very large ones. No screen behaves differently.
- **One repository instance.** The activity, reminder receivers and widgets now get ToListRepository from a single provider instead of building it in six places.
- **TalkBack labels.** The count widget now announces how many tasks are left and how many are overdue. Every icon inside a button was checked: icon-only buttons have a label, and icons next to text stay decorative. Habit day cells and calendar day cells were already labeled and keep their labels.

## v2.17.1

Calendar sync that cannot crash on a provider failure, and a release build that no longer needs a keystore to compile.

### Bug fixes

- **Calendar sync stays safe.** tolist only writes to a calendar that allows edits, never to a read-only one, and a failure from the calendar provider is caught instead of closing the app.
- **No duplicate calendar events.** An existing event is updated in place, so stopping the app between saving a new event and deleting the old one no longer leaves a duplicate.
- **Widget setup from an invalid id.** The widget setup screen now declares the configure intent filter, and an invalid widget id just cancels instead of showing a broken screen.

### Improvements

- **Release build without secrets.** The release variant is signed only when a keystore is configured, so a fresh checkout or a fork pull request still builds.
- **Leaner R8 rules.** An overly broad ProGuard keep rule for Room was removed; Room's own consumer rules cover what it needs.
- **One settings collector.** The main screen now reads settings once, lifecycle aware, for both the secure window flag and the status bar style.

## v2.17.0

A restore that either applies completely or leaves your data untouched, and a lock that stays locked.

### Bug fixes

- **Atomic restore.** A backup is now unpacked into a staging area and fully validated before anything is touched. The database is replaced in one transaction, attachment files are moved in only after it succeeds, and a failed import keeps the old data, its files and its reminders intact.
- **No duplicate reminders.** Every reminder that already showed a notification is remembered per task, so a reboot no longer posts the same missed reminder again and a date change no longer posts anything at all. A late reminder is only delivered after a real boot or app update.
- **Relock with a grace period.** With a PIN set, the app now locks again only after it has been in the background for a minute, so picking a file or opening the camera no longer locks you out. Leaving it for longer, or the process being killed, still locks it.

### Improvements

- **Stronger PIN backoff.** The wait after wrong PIN attempts now runs on the monotonic clock, so changing the device time cannot skip it, it still applies after a reboot, and the cap is one hour instead of five minutes.
- **Modern PIN hash.** A PIN still stored with the old SHA-256 hash is re-hashed with PBKDF2 right after a successful unlock.

## v2.16.0

One search field for tasks, notes and templates, and CI actions moved to their current versions.

### New features

- **Global search.** A Search entry in More opens a single field that finds tasks (including subtask titles), notes (title and body) and templates (title and notes) as you type, from two characters. Results are grouped by type, and tapping one opens its editor.

### Improvements

- **Current CI actions.** The CI and release workflows now use the current major versions of checkout, setup-java, setup-android and upload-artifact, and Dependabot checks Gradle and GitHub Actions dependencies every week.

## v2.15.1

Attachment files left behind by a killed undo or a crashed editor are cleaned up at start.

### Bug fixes

- **Orphaned attachments.** Files in the attachment folder that no task references and that are older than one hour are deleted when the app starts. A pending Undo killed with the process, or a staged file from a crashed editor, no longer stays on disk forever. Files still referenced by a task, and files just staged by the open editor, are kept.

## v2.15.0

Widgets you can style: pick an accent color and a light or dark background when you add one.

### New features

- **Widget appearance.** Adding any tolist widget from the launcher now opens a short setup screen where you pick one of the eight palette accents or the theme default, and a light or dark widget background. The choice is saved for that widget only.
- **Live preview.** The setup screen previews the widget with the chosen accent and background before you save.
- **Reconfigure later.** On Android 12 and later, long press a widget and use its edit option to change the look again.

### Improvements

- **One look everywhere.** Every widget (Today, Quick capture, Count, Week, Month, Next up and Daily inspiration) applies the saved accent to its title and numbers, and adapts its text colors to the chosen background.
- **Clean removal.** Removing a widget deletes its saved appearance.

## v2.14.0

The calendar now keeps your week in view while you plan the month.

### New features

- **Week strip.** The Calendar shows the seven days of the selected week above the day list, each with its day letter, day number and a task dot. Tap a day to open it, and the month follows when the day belongs to another month.
- **Week navigation.** Swipe the strip or use its arrows to move one week at a time.

### Improvements

- **One selection everywhere.** Tapping a day in the month grid moves the strip to that week, and the selected day springs into place with an animated color change.

## v2.13.0

A back gesture that shows where it is going, and keeps your work if you change your mind.

### New features

- **Predictive back.** Swipe back from the screen edge and the screen follows your finger: the task editor, Smart create and every More sub-screen scale, fade and slide with the gesture, then close when you let go. Cancel the gesture and everything springs back, with the text and choices you had entered still there.
- **Home stays home.** With nothing open, back still leaves the app with the system's own predictive animation.

## v2.12.0

Reorder your day by hand, and take back a delete.

### New features

- **Drag to reorder.** Every Today task has a handle: hold it and drag the task up or down, and the new order is saved. Manual order applies while sorting by time and only decides the order inside the same time slot.
- **Undo delete.** Deleting a task from a swipe, the context sheet or a multi-select now shows Undo in a snackbar. It restores the task with the same id, subtasks and attachments, or the whole selected batch.

### Improvements

- **Move up and down.** The context sheet can move a Today task one place up or down, for when dragging is not convenient, including with a screen reader.
- **Clearer delete dialogs.** They now say the delete can be undone instead of the opposite.

## v2.11.0

Settings you can search, and an interface that keeps up with your accessibility settings.

### New features

- **Settings search.** A search field at the top of Settings filters sections and rows as you type, in English or Indonesian, and the FAQ follows the same filter.
- **Large text support.** Today's header ring, task checkmarks, calendar cells, settings rows, the focus timer and the editor now grow or wrap at 200% font scale instead of clipping.
- **Reduced motion.** The breathing empty state and the focus glow stop when the system animator scale is zero, matching the animations Compose already disables.

### Improvements

- **More TalkBack labels.** Back, star, delete and remove actions now announce what they do, and habit and calendar day cells read their date, state and task count.

## v2.10.0

Focus that fills the screen, checklists that tick themselves, and a gallery for every attachment.

### New features

- **Immersive focus.** While a focus session runs, the system bars hide and a soft breathing gradient sits behind the timer. Pausing, finishing or leaving brings everything back.
- **Note checklist preview.** Lines written as `- [ ] item` or `- [x] item` in a note show as a tappable checklist under the editor. Tapping one toggles it in the raw text, which stays editable.
- **Media gallery.** The Gallery now has Photos, Audio and Video tabs. Photos open the viewer, audio plays inline, and video opens the player.

### Improvements

- **Gallery from every attachment.** The Gallery lists all attachments that belong to a task, not only photos.

## v2.9.0

Habits you can inspect, and a calendar that moves with you.

### New features

- **Habit detail.** Tap a habit to open its own screen: a year heatmap, total completions, current and best streak, and this week's target progress.
- **Streak milestones.** Reaching a 7, 30 or 100 day streak after a check-off earns a short animated badge.

### Improvements

- **Direction-aware calendar.** Changing month now slides the title and grid in the direction you moved, and the selected day's list transitions instead of snapping.

## v2.8.0

Subtasks without leaving the list.

### New features

- **Inline subtasks.** Tap the subtask counter on a task card to expand it, check items off, and collapse it again.

## v2.7.0

Navigation that moves in the right direction.

### New features

- **Directional tab transition.** Switching tabs slides and fades the new screen according to whether you moved forward or backward in the bar.

### Improvements

- **Widget deep links.** Tapping the month, week or task count widget opens the Calendar tab directly.

## v2.6.0

Choose how your day is ordered.

### New features

- **Sort toggle.** Switch the Today list between time order and priority order; the choice is remembered.

## v2.5.2

A status bar you can always read.

### Bug fixes

- **Status bar icons.** They now follow the app theme instead of only the system mode, so a forced dark theme no longer leaves dark icons on a dark header, and a forced light theme no longer leaves light icons on a light one.

## v2.5.1

Small accessibility and documentation fixes.

### Improvements

- **Labelled completion button.** The task check circle now exposes a TalkBack label and a checkbox role.
- **README synced.** Both language files now document everything that shipped since v1.4: onboarding, swipe actions, the context sheet, share and duplicate, subtask search, the habit heatmap, keep-screen-on, seven widgets and the contrast tests.

## v2.5.0

Accessibility and colour quality, checked by tests.

### New features

- **Automated contrast test.** Every skin is measured against WCAG AA in unit tests, so a new theme cannot ship with unreadable text.

### Improvements

- **Fixed two themes.** Forest and Sunset had white-on-colour text below 4.5:1, their colours are now darker.
- **Labelled icon actions.** Share, duplicate, star and month arrows now have accessibility labels for TalkBack.

## v2.4.0

See your consistency at a glance and stay in the zone.

### New features

- **Habit heatmap.** The last 20 weeks as a grid of days, shaded by how many habits you completed each day.
- **Screen stays on.** The display no longer sleeps during an active focus session.

## v2.3.0

Every task action in one place.

### New features

- **Task context sheet.** Long press a task to complete it, star it, duplicate it, share it, move it to tomorrow, open it, select several, or delete it.

### Improvements

- **Multi-select from the sheet.** Long press no longer toggles selection by surprise; choose Select when you want it.

## v2.2.0

Gestures and transitions that make the app feel native.

### New features

- **Swipe actions on tasks.** Swipe a task right to complete it, or left to delete it with a confirmation. Both give a haptic tick.
- **Tab transition.** Switching tabs fades the new screen in instead of snapping.

### Improvements

- **Safer swiping.** Swipe actions are disabled while multi-select is active, so selection stays predictable.

## v2.1.0

A sharper identity, drawn from one consistent icon set.

### New features

- **tolist's own icon set.** Every navigation and action icon is now a vector drawn on one 24dp grid with a single stroke style, instead of text symbols.

### Improvements

- **Gradient mesh header.** The Today header layers soft radial glows over the primary gradient, in every theme.
- **Better empty states.** A layered card illustration replaces the plain circle.
- **Consistent actions.** Tab bar, headers, the More menu, task cards and editor actions all speak the same visual language.

## v1.11.0

Share, duplicate, and find tasks faster.

### New features

- **Share a task.** Send a task as plain text (title, notes, date, time, subtasks) to any app.
- **Duplicate a task.** One tap copies a task with its subtasks and attachments.

### Improvements

- **Smarter search.** Search now also matches subtask titles, not only task titles and notes.

## v1.10.0

A first-run introduction so a new user knows what tolist can do.

### New features

- **Onboarding.** Three short pages on first launch: one list for the day, natural typing, and privacy by default, with Skip and Next.

### Improvements

- **Shown once.** The intro is remembered and never appears again, and it waits behind the PIN lock if one is set.

## v1.9.0

One more widget and a faster way to reach Today from the home screen.

### New features

- **Next up widget.** The next five upcoming tasks with their date and time.
- **Pin shortcut.** Add a Today shortcut to the home screen from Settings in one tap.

### Improvements

- **Seven widget types.** Today, quick capture, task count, week, month, daily inspiration and next up.

## v1.8.0

Capture a task in seconds without leaving the list.

### New features

- **Quick add sheet.** The add button opens a focused sheet: type naturally, see what tolist understood (date, time, category, priority, repeat) as chips, then add in one tap or jump to the full editor with everything prefilled.

### Improvements

- **Faster everyday capture.** No screen change while typing, and the parsed preview updates as you type using the same Smart input settings.

## v1.7.0

A final polish pass: smoother lists and calendars, bigger touch targets and a true-black theme.

### New features

- **AMOLED black.** A switch that turns dark mode into a pure black background, easier on OLED screens and battery.

### Improvements

- **Smooth calendar transitions.** Changing month or day fades the grid and the daily list in instead of snapping.
- **Animated list placement.** Tasks glide when the list reorders after a completion or a filter change.
- **Comfortable touch targets.** The completion circle is visually the same size but now has a 44dp tap area.

## v1.6.0

A modern visual and motion refresh across the whole app.

### New features

- **Gradient hero header.** Today opens with a greeting that follows the time of day and an animated day progress ring.
- **Animated bottom navigation.** The selected tab gets a springy pill and a color transition, with a light haptic tick.
- **Focus progress ring.** The focus timer is now a circular gradient ring with an animated sweep and the countdown in the middle.
- **Animated splash.** A short branded splash with the tolist mark scales and fades into the app.

### Improvements

- **One motion language.** Shared spring and tween presets keep every transition consistent, and list checkmarks pop with a spring.
- **Redesigned task cards.** Category color bar, softer corners, press feedback, elevation and animated color changes.
- **Animated chips.** Selected filters fade between states instead of snapping.
- **Living empty states.** The empty illustration breathes gently instead of sitting still.
- **Edge-to-edge done right.** Content now respects system bars on every screen, including the editor and lock screen, and predictive back is enabled.
- **Type and shape scale.** A tuned Material 3 typography and shape scale for a more native feel.

## v1.5.0

Make the app yours with a theme you design yourself.

### New features

- **Custom theme.** Pick a name, a main color and a background color, then use it like any built-in skin. It is saved on the device and survives restarts.

### Improvements

- **Theme studio.** The Themes screen shows your custom theme at the top with a live preview.

## v1.4.0

Video attachments, a daily inspiration widget and control over what Smart create reads.

### New features

- **Video attachments.** Attach a video to a task and play it inside the app.
- **Daily inspiration widget.** A short line that changes every day, in English or Indonesian, with today's date.
- **Smart input settings.** Choose exactly what Smart create reads: dates, times, @categories, #priority or repeat words.

### Improvements

- **Six widget types.** Today, quick capture, task count, week, month and daily inspiration.

## v1.3.0

Text scanning, a month widget, your own recorded alarm sound, and complete backups.

### New features

- **Smart scan.** Photograph or pick an image, read its text on-device, edit it, then send it straight to Smart create.
- **Month widget.** A full month grid with a dot on every day that has a task, and today highlighted.
- **Record your alarm sound.** Record a sound with the microphone and use it as the alarm ringtone.
- **Complete backups.** Backups are now a ZIP file with the JSON data and every attachment file, so a restore brings photos and audio back too.

### Improvements

- **Five widget types.** Today, quick capture, task count, week and month.
- **Safer restore.** ZIP entries are validated, and size limits protect against oversized or malformed files.

## v1.2.0

Richer media handling, a gallery, an end-of-day review and a custom accent color.

### New features

- **Multiple attachments.** A task can now hold several photos and audio clips, stored in a dedicated table with a database migration from v1.
- **Photo crop.** Pick a photo, then crop it with free, 1:1, 4:3 or 16:9 presets before attaching.
- **Gallery.** Every photo attached to a task in one grid, with a full-screen viewer.
- **Today review.** See what is done, still to do and overdue, then move unfinished tasks to tomorrow in one tap.
- **Custom accent color.** Override the theme's main color with any of the eight palette colors.

### Improvements

- **Cleaner storage.** Attachment files are deleted when a task, its attachment, or all data is removed.
- **Attachments in backups.** Backup files now carry attachment metadata, and only files that still exist are restored.

## v1.1.0

Two more widgets and a privacy improvement for the PIN lock.

### New features

- **Task count widget.** Shows the open tasks for today plus an overdue count.
- **Week widget.** Shows this week with the task count per day, repeating tasks included.
- **Hidden previews while locked.** Screenshots and the app switcher preview are blocked, and notifications hide their content, while a PIN is set.

### Improvements

- **Four widget types.** Today, quick capture, task count and week, all refreshed when tasks change.

## v1.0.1

The language can now be switched inside the app, and the project has its own logo.

### New features

- **In-app language.** Pick System, English or Bahasa Indonesia in Settings. The choice is remembered and applied immediately.
- **Original logo.** A checklist mark for the README header.

### Improvements

- **Clearer language docs.** The README now explains that widgets and notifications follow the device language.

## v1.0.0

The first release: a fully offline to-do list with habits, focus sessions, notes, templates and widgets, with every feature free.

### New features

- **Tasks.** Create, edit, star, complete and delete tasks with notes, subtasks, category, priority, date, time, deadline, repeat rules, reminders and photo or audio attachments.
- **Custom repeat.** Daily, weekly, monthly, yearly or any set of weekdays, with an interval.
- **Today and segments.** Today, Upcoming, Completed, Starred and per-category lists, plus search and multi-select bulk actions.
- **Month calendar.** Every occurrence of repeating tasks appears on the day grid.
- **Smart create.** Natural language parsing in English and Indonesian with a preview before saving.
- **Habits.** A weekly day grid, streaks and weekly targets.
- **Focus timer.** Presets, pause and resume, ambient tone, records saved even when the app is closed.
- **Notes, templates and Perfect Day.** Colored pinned notes, reusable task templates, and morning and evening routines.
- **Widgets and shortcuts.** Today and quick capture widgets plus launcher shortcuts.
- **Reminders.** Exact alarms when allowed, snooze and complete actions, reboot rescheduling, missed reminder delivery, custom sounds and snooze duration.
- **Themes.** Eight skins in light and dark, or follow the system.
- **PIN lock.** Optional 4 to 6 digit lock with PBKDF2 hashing, attempt backoff and a confirmed reset path.
- **Backup and restore.** One validated JSON file for all data.
- **Optional calendar sync.** Timed tasks can be written to the device calendar.
- **English and Indonesian UI.**

### Improvements

- **Private by design.** No internet permission, no account, no ads, no analytics, no billing.
- **Local first.** Room database, DataStore settings, and widget and reminder state kept on the device.

### Bug fixes

- Nothing to fix yet, this is the first release.
