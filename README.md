<div align="center">
  <img src="assets/tolist-mark.png" alt="tolist logo" width="120" />
  <h1>tolist: Offline To-do List and Daily Planner</h1>
  <p><b>Plan tasks, habits, focus sessions and reminders in one calm list,<br/>
  with a month calendar, home screen widgets and a natural language quick capture.</b></p>

  <a href="https://github.com/nekonaru/tolist/releases"><img src="https://img.shields.io/github/v/release/nekonaru/tolist?style=flat-square&color=blue" alt="Release" /></a>
  <a href="https://github.com/nekonaru/tolist/actions/workflows/ci.yml"><img src="https://github.com/nekonaru/tolist/actions/workflows/ci.yml/badge.svg" alt="CI" /></a>
  <img src="https://img.shields.io/badge/Kotlin-2.0-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Platform-Android-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Platform" />
  <img src="https://img.shields.io/badge/License-MIT-green?style=flat-square" alt="License" />
  <img src="https://img.shields.io/badge/Status-Active-brightgreen?style=flat-square" alt="Status" />
</div>

<br />

**English** | [Bahasa Indonesia](README.id.md)

> [!NOTE]
> tolist works fully offline. It has no internet permission, no account, no ads and no paid tiers, and every task, habit, note and reminder stays on your device.

---

## Table of Contents

- [About](#about)
- [Screenshots](#screenshots)
- [Features](#features)
- [Requirements](#requirements)
- [Installation](#installation)
- [Usage](#usage)
- [Display Language](#display-language)
- [Project Structure](#project-structure)
- [Development](#development)
- [Testing](#testing)
- [Security](#security)
- [Continuous Integration](#continuous-integration)
- [FAQ](#faq)
- [Author](#author)
- [License](#license)

---

## About

**tolist** is a native Android to-do list for people who want one place for tasks, habits, focus time and notes without an account or a subscription. Add a task with a full editor (subtasks, category, priority, deadline, repeat rule, reminder, photo or audio attachment), or type it naturally in Smart create and let it read the date, time, category and priority for you. The month calendar shows every occurrence of repeating tasks, home screen widgets keep the day visible, and reminders arrive even after a reboot. Everything is stored locally and all features are unlocked from the first launch.

> _"Your day, planned in one calm list, fully offline."_

---

## Screenshots

| Today | Calendar |
|-------|----------|
| ![Today list](assets/screenshots/today.png) | ![Month calendar](assets/screenshots/calendar.png) |

| Habits | Focus |
|--------|-------|
| ![Habit tracker](assets/screenshots/habits.png) | ![Focus timer](assets/screenshots/focus.png) |

| More | |
|------|---|
| ![More destinations](assets/screenshots/more.png) | |

---

## Features

### Tasks

| Feature | Description |
|---------|-------------|
| **Quick add sheet** | Type naturally from the Today screen, see the parsed chips, add in one tap or continue in the full editor |
| **Full task editor** | Title, notes, category, priority, star, date, time, deadline, repeat rule, multiple reminders, and multiple photo, audio or video attachments |
| **Photo crop and gallery** | Crop a picked photo with free, 1:1, 4:3 or 16:9 presets, and browse every photo, audio or video attachment in the Gallery |
| **Subtasks** | Add, check off and remove subtasks inside a task |
| **Custom repeat** | Daily, weekly, monthly, yearly, or any set of weekdays, with an interval such as every 2 weeks |
| **Completion history** | Every finished occurrence of a repeating task is kept, with its dates in the editor and a streak in the Today review |
| **Deadlines** | Overdue deadlines are highlighted in red |
| **Multi-select** | Long press to select many tasks, then complete or delete them in bulk |
| **Search** | Real-time search over titles, notes and subtask titles |
| **Swipe actions** | Swipe right to complete a task, left to delete it with confirmation |
| **Reorder mode** | Turn on Reorder on Today for a flat, draggable list of the day. The order is saved and applies inside each time slot |
| **Undo delete** | Deleting a task or a selection shows Undo in a snackbar, which restores it with its subtasks and attachments |
| **Context sheet** | Long press for star, duplicate, share, move to tomorrow, move one place up or down, select, open or delete |
| **Share and duplicate** | Send a task as text, or copy it with its subtasks and attachments |
| **Trash** | Deleted tasks wait 30 days in More, where you can restore them or delete them forever |
| **Share into tolist** | Share text or a link from another app and it opens in quick add, ready to save as a task |

### Views

| Feature | Description |
|---------|-------------|
| **Today** | A header that collapses as you scroll, open and finished counts, sections by time of day, and a foldable Completed shelf |
| **Segments** | Today, Upcoming, Completed, Starred, and one tab per category |
| **Month calendar** | Per-day dots for every task and occurrence, tap a day to see its list, with a week strip for the selected week |
| **Today review** | Done, to do and overdue counts, completed this week and repeat streaks, with one tap to move unfinished tasks to tomorrow |
| **Global search** | One field from More that searches tasks (including subtask titles), notes and templates, with results grouped by type |
| **Weekly statistics** | Seven days of completed tasks, focus minutes, habit consistency and the current streak, with a bar chart per day and the change against the week before |

### Smart Create

| Feature | Description |
|---------|-------------|
| **Natural language input** | Type "Dentist tomorrow 9 am @Health #urgent" and get a parsed preview |
| **English and Indonesian** | Understands words like "besok", "jam 7 malam", "lusa", "setiap senin rabu jumat" |
| **Nothing hidden** | The preview shows every parsed field, then the normal editor opens for a final check |
| **Smart scan** | Photograph or pick an image, read its text on-device with ML Kit, edit it, then send it to Smart create |
| **Parser settings** | Choose which parts Smart create reads: dates, times, categories, priority or repeat words |

### Habits

| Feature | Description |
|---------|-------------|
| **Day grid** | Check off each day of the current week |
| **Streaks** | Consecutive day count with a grace day for yesterday |
| **Weekly target** | Progress bar against a days-per-week goal |
| **Color per habit** | Pick a color for each habit |
| **Heatmap** | The last 20 weeks shaded by how many habits you completed each day |
| **Habit detail** | Tap a habit for its year heatmap, total completions, current and best streak |
| **Streak milestones** | A short animated badge when a streak reaches 7, 30 or 100 days |

### Focus

| Feature | Description |
|---------|-------------|
| **Focus timer** | 5 to 90 minute presets, a task or free label, pause and resume |
| **Ambient tone** | Optional gentle looping tone during the session |
| **Real records** | Every finished session is saved with its label, plan and elapsed time, including when the app is closed |
| **Records list** | Review and delete past sessions |
| **Keep screen on** | The display stays awake while a session runs |
| **Immersive session** | The system bars hide and a soft breathing gradient sits behind the timer while a session runs, and both return when it is paused, finished or left |

### Notes, Templates and Perfect Day

| Feature | Description |
|---------|-------------|
| **Notes** | Colored notes with pin, separate from tasks, with a tappable checklist preview for lines written as `- [ ] item` |
| **Templates** | Save a task shape once, create a real task from it in one tap |
| **Perfect Day** | Morning and evening routine checklists per day, editable, shareable as text |

### Widgets and Shortcuts

| Feature | Description |
|---------|-------------|
| **Today widget** | Today's tasks, a date header, and a button that opens the task editor |
| **Quick capture widget** | One tap opens a new task |
| **Task count widget** | Open tasks for today plus an overdue count |
| **Week widget** | This week at a glance, with the task count per day |
| **Month widget** | A full month grid with a dot on every day that has a task |
| **Daily inspiration widget** | A short line that changes every day, with today's date |
| **Next up widget** | The next five upcoming tasks with their date and time |
| **Widget appearance** | Pick an accent color and a light or dark background for each widget when you add it, and change it later from the widget's edit option |
| **Launcher shortcuts** | New task and open Today, from a long press on the icon, and a one-tap pin to the home screen |

### Reminders

| Feature | Description |
|---------|-------------|
| **Exact alarms when allowed** | Uses exact alarms when the system permits, and a graceful fallback otherwise |
| **Multiple reminders** | A task can hold several reminders (at its time, 10 or 30 minutes, 1 hour or 1 day before), each with its own alarm that is cancelled together with the task |
| **Snooze and complete** | Act on a reminder straight from its notification, with the configured snooze as the quick action |
| **Snooze presets** | Snooze for 10 minutes, 1 hour or tomorrow at 09:00, next to the default duration from settings |
| **Survives reboot** | Alarms are rescheduled after boot, time change or app update, and reminders missed while the device was off are delivered late |
| **Your sounds** | Pick the alarm and notification ringtone, including silence, record your own alarm sound, and set the snooze duration |
| **Calendar sync (optional)** | Tasks can also be written to the device calendar you choose, untimed ones as all-day events, with an optional calendar alert, off by default |

### Privacy, Look and Language

| Feature | Description |
|---------|-------------|
| **Fully offline** | No internet permission at all |
| **No account** | No login, no ads, no billing. Every feature and theme is free |
| **PIN lock** | Optional 4 to 6 digit lock, hashed with PBKDF2, with attempt backoff, a confirmed reset path, hidden previews while locked, and optional fingerprint or face unlock when the device supports it |
| **Backup and restore** | Export your tasks, habits, notes and attachments as one ZIP file (JSON plus attachments) or as an encrypted .tlst file protected by a passphrase, import either with full validation. Settings and the PIN stay out of a backup |
| **8 themes, Material You or custom** | Ocean, Forest, Sunset, Sakura, Grape, Teal, Coffee and Mono, each in light and dark, or follow the system, plus Material You wallpaper colors on Android 12+, a custom accent color, a fully custom theme you design yourself, and an AMOLED pure-black mode |
| **Expressive redesign** | A floating pill bottom bar, rounder cards, chips and sheets, a richer gradient Today header with a summary pill and a thicker progress ring, priority and subtask pills on task rows, bold screen headers, and stiffer spring motion that still respects reduced motion |
| **Redesign follow-up fixes** | Task metadata wraps to two lines, the hero summary pill uses the tested primary and onPrimary colors, bottom bar tab cells are at least 48dp, and priority labels keep their original contrast |
| **English and Indonesian UI** | Switch language inside the app, English is the source language |
| **Onboarding** | Three short intro pages on first launch, shown once |
| **Contrast tested** | Every skin is measured against WCAG AA in unit tests |
| **Accessibility labels** | Icon-only actions are labelled for TalkBack |
| **Settings search** | Type a word to filter settings sections, rows and the FAQ |
| **Large text** | Layouts stay readable at 200% font scale |
| **Reduced motion** | Decorative animations stop when the system removes animations |
| **Predictive back** | Screens follow the back gesture and close on release, or spring back on cancel without losing input |

---

## Requirements

| Dependency | Minimum Version | Notes |
|------------|-----------------|-------|
| **Android device or emulator** | Android 8.0 (API 26) | Required to run the app |
| **JDK** | 17 | Required only to build from source |
| **Android SDK** | API 36 (compile), build-tools 36.0.0 | Required only to build from source |

> [!TIP]
> If you only want to use the app, you do not need JDK or the Android SDK. Download the APK from the [Releases](https://github.com/nekonaru/tolist/releases) page instead.

### Never used a terminal? Start here

<details>
<summary><b>How to open a terminal on Windows</b></summary>

1. Press the **Windows** key, type `PowerShell`, then press **Enter**
2. A blue window opens. That is where you type commands
3. Every `gradlew` or `git` command in this guide is typed in that window, followed by **Enter**

</details>

---

## Installation

### Option A: Download the APK (easiest)

1. Open the [Releases](https://github.com/nekonaru/tolist/releases) page
2. Download `tolist-vX.Y.Z.apk`
3. Open it on your phone and allow installs from unknown sources if asked
4. Open tolist and allow notifications when asked, so reminders can reach you

> [!IMPORTANT]
> Grant notification permission and, if the system offers it, exact alarm permission. Without them reminders can be delayed by the system.

### Option B: Build from source (for development / to read or change the code)

#### 1. Get the project code

<details>
<summary><b>I have Git installed</b></summary>

```bash
git clone https://github.com/nekonaru/tolist.git
cd tolist
```

</details>

<details>
<summary><b>I don't have Git</b></summary>

1. Open the repository page on GitHub
2. Click the green **`Code`** button, choose **`Download ZIP`**
3. Extract the ZIP to a folder of your choice
4. In the terminal, go into the extracted folder, for example:

```bash
cd Downloads/tolist-main
```

</details>

#### 2. Install dependencies and verify

```bash
./gradlew testDebugUnitTest lintDebug
```

> [!IMPORTANT]
> Tests must pass and `lintDebug` must be clean before you build.

#### 3. Build the APK

```bash
./gradlew assembleDebug
```

The result is at `app/build/outputs/apk/debug/app-debug.apk`.

---

## Usage

### First launch

1. Allow notifications when asked, so reminders can appear
2. The Today screen opens with six starter categories already created
3. Tap **Add task** to write your first task, or **Smart create** to type it naturally

> [!NOTE]
> Everything is saved the moment you tap Save. There is no sync step and no account.

### Everyday use

- Tap the circle on a task to complete it. Repeating tasks move to their next occurrence
- Long press a task for multi-select, then complete or delete many at once
- Turn on Reorder on Today to drag tasks into a new order, or use Move up and Move down in the context sheet
- After a delete, tap Undo in the snackbar to bring the task back with its subtasks and attachments
- Tap a task to edit it, add subtasks, or start a focus session for it
- Switch segments to see Upcoming, Completed, Starred or a single category
- Open **Calendar** to see a month at a glance, or swipe the week strip to move a week at a time
- Open **More** for search, notes, templates, Perfect Day, categories, themes and settings
- Add the **Today** widget from your launcher's widget picker

---

## Display Language

The app UI is available in **English** and **Bahasa Indonesia**.

1. Open **More**, then **Settings**
2. Under **Language**, pick **System**, **English** or **Bahasa Indonesia**
3. The app restarts itself in the chosen language and remembers it

**System** follows the device language. English is the source language. Widgets and system notifications follow the same choice, and their dates use its locale.

---

## Project Structure

```
tolist/
├── app/
│   ├── schemas/                      # exported Room schema for migrations
│   └── src/
│       ├── main/
│       │   ├── java/com/tolist/app/
│       │   │   ├── MainActivity.kt   # entry activity, pending intents, seeding
│       │   │   ├── data/             # Room entities, DAOs, database, preferences, repository, calendar sync
│       │   │   ├── domain/           # repeat logic, habit math, smart parser
│       │   │   ├── reminder/         # alarms, channels, notifications, receivers
│       │   │   ├── ui/               # Compose theme, shared components, all screens
│       │   │   └── widget/           # home screen widgets
│       │   └── res/                  # strings (English, Indonesian), layouts, icons
│       └── test/java/com/tolist/app/ # repeat, parser and habit unit tests
├── assets/
│   ├── tolist-mark.png               # README header logo
│   └── screenshots/                  # README screenshots
├── scripts/make_release_notes.py      # builds the bilingual release body from the changelogs
├── gradle/libs.versions.toml          # pinned dependency versions
├── .github/workflows/ci.yml           # tests, lint, debug and release APK
├── .github/workflows/release.yml      # tagged release with the APK attached
├── CHANGELOG.md                      # English release history
├── CHANGELOG.id.md                   # Indonesian release history
├── README.md                         # main documentation (English)
└── README.id.md                      # documentation (Bahasa Indonesia)
```

---

## Development

### Adding a new user-facing string

1. Add the key to `app/src/main/res/values/strings.xml` (English)
2. Add the same key to `app/src/main/res/values-in/strings.xml` (Indonesian)
3. Use it with `stringResource(R.string.your_key)`

> [!WARNING]
> Files under `app/build/` are generated. Do not edit them by hand, change the source files instead.

### Changing the database

1. Edit the entities in `app/src/main/java/com/tolist/app/data/Entities.kt`
2. Bump the version in `data/Database.kt` and add a migration
3. Run the build so `app/schemas/` exports the new schema and commit it

---

## Testing

Run the full verification before every push, both must be clean:

```bash
./gradlew testDebugUnitTest lintDebug
```

| Check | Requirement |
|-------|-------------|
| `testDebugUnitTest` | Must pass the full suite |
| `lintDebug` | Must report zero errors |

Lint runs with the standard Android lint rules from AGP.

---

## Security

tolist has no internet permission, so the app itself never uploads anything. Calendar sync is optional and writes to the calendar you pick: if that calendar belongs to a synced account, your calendar app may upload it. Backups are disabled at the OS level, an exported backup can be encrypted with a passphrase (AES-256-GCM, PBKDF2 key), the optional PIN is stored only as a salted PBKDF2 hash, and any file imported as a backup is validated in full before the database is touched. The release APK is minified and signed with a release key kept outside the repository. Dependencies are AndroidX only, with no analytics or ad SDKs.

> [!NOTE]
> Found a vulnerability? Please report it privately through the process described in [`SECURITY.md`](SECURITY.md), not in a public issue.

---

## Continuous Integration

| Workflow | Purpose |
|----------|---------|
| `ci.yml` | Runs unit tests and lint, then builds the debug and release APK on every push and pull request |
| `release.yml` | Builds the signed release APK on a `v*` tag and publishes the GitHub release with bilingual notes |

---

## FAQ

<details>
<summary><b>Why did a reminder arrive late?</b></summary>

Exact alarms need a system permission, and aggressive battery savers can delay work. Turn on exact alarm permission in Settings, then exempt tolist from battery optimization.

</details>

<details>
<summary><b>Where does my data live?</b></summary>

On this device only, in a local database. Nothing is uploaded. Export a backup file from Settings to keep a copy or move to another device.

</details>

<details>
<summary><b>Is everything really free?</b></summary>

Yes. There are no ads, no accounts and no paid tiers. Every theme, widget and reminder type is unlocked.

</details>

<details>
<summary><b>How do I use Smart create?</b></summary>

Type a task the way you would say it, like "Dentist tomorrow 9 am @Health". tolist reads the date, time, category and priority, then opens the normal editor for a final check.

</details>

<details>
<summary><b>What happens to a repeating task when I complete it?</b></summary>

It moves to its next occurrence, never earlier than today, so completing yesterday's daily task keeps today's. Subtasks are reset, a new reminder is scheduled, and the finished occurrence stays in the task's completion history. Undo in the snackbar puts the task back exactly as it was.

</details>

---

## Author

<div align="center">

| [![Nicolas Dwi Dharma](https://github.com/nekonaru.png?size=100)](https://github.com/nekonaru) |
|:---:|
| **Nicolas Dwi Dharma** |
| [github.com/nekonaru](https://github.com/nekonaru) |

</div>

---

## License

Distributed under the **MIT License**. See [`LICENSE`](LICENSE) for more information.
