# CarpeDiem — Technical Design & Architecture (v1.1)

> **Status:** Locked (v1.1) — Updated 2026-12-02 (Added `REQ-008` Voice Task Input)  
> **Source Specification:** [SPEC.md](./SPEC.md) (Locked v1.1)  
> **Target Platforms:** Android, iOS, Web (`wasmJs`) via Compose Multiplatform  
> **Package Root:** `com.carpediem`

---

## 1. Architecture Overview

CarpeDiem uses a **clean, layered Kotlin Multiplatform (KMP)** architecture where 100% of business rules, state management, serialization, and UI live in `commonMain`, and only OS-level storage and local notification plumbing use `expect`/`actual` bindings.

```mermaid
flowchart TD
    UI["Compose Multiplatform UI (commonMain)<br/>TodayScreen · WeekScreen · TaskEditorSheet"]
    VM["Presentation / State Holder (commonMain)<br/>CarpeDiemStore (StateFlow + UDF Actions)"]
    DOM["Pure Domain Engines (commonMain)<br/>RecurrenceEngine · TodayPlanner · WeekPlanner · TaskValidator"]
    REM["ReminderCoordinator (commonMain)"]
    REPO["TaskRepository (commonMain)<br/>JSON Serialization (kotlinx-serialization)"]

    PS["expect PlatformStorage"]
    RS["expect ReminderScheduler"]

    AND["androidMain<br/>App files + AlarmManager/Notifications"]
    IOS["iosMain<br/>NSUserDefaults + UNUserNotificationCenter"]
    WEB["wasmJsMain<br/>localStorage + Web Notification API & Banner"]

    UI --> VM
    VM --> DOM
    VM --> REPO
    VM --> REM
    REPO --> PS
    REM --> RS
    PS --> AND
    PS --> IOS
    PS --> WEB
    RS --> AND
    RS --> IOS
    RS --> WEB
```

### Design Principles
1. **Spec-Driven Traceability:** Every requirement (`REQ-001`..`REQ-007`) and acceptance criterion (`AC-*`) maps cleanly to dedicated domain classes and `commonTest` suites.
2. **Deterministic Time (`NFR-003`):** Domain logic never reads system clocks directly. All dates and times flow through an injectable `AppClock` returning `kotlinx.datetime.LocalDate` / `LocalTime`.
3. **Platform Honesty (`REQ-006`):** Each platform implements reminders using its native capability without fake promises (e.g., Web shows an in-app banner + browser notification while open and surfaces a clear local-only v1 note).
4. **Thin Platform Shells:** Android (`MainActivity`), iOS (`iosApp` SwiftUI host), and Web (`main.kt` calling `ComposeViewport`) only bootstrap platform dependencies and render `CarpeDiemApp()`.

---

## 2. Tech Stack & Dependency Plan

Grounded in the local macOS toolchain (Android SDK up to API 37, Xcode 26.5, Node 24, JDK 17/21 via Android Studio JBR):

| Concern | Technology | Rationale |
| :--- | :--- | :--- |
| **Language** | Kotlin `2.1.21` / `2.2.x` (K2) | Modern KMP + WasmJs stability |
| **UI Framework** | Compose Multiplatform (Material 3) | Single adaptive UI across Android, iOS, Web |
| **Date & Time** | `org.jetbrains.kotlinx:kotlinx-datetime` | Multiplatform `LocalDate`, `LocalTime`, `DayOfWeek` (`NFR-003`) |
| **Concurrency** | `org.jetbrains.kotlinx:kotlinx-coroutines-core` | `StateFlow`, structured async, `kotlinx-coroutines-test` |
| **Serialization** | `org.jetbrains.kotlinx:kotlinx-serialization-json` | Versioned JSON local persistence across all 3 targets |
| **Android Build** | AGP `8.9.x`, `minSdk = 24`, `compileSdk = 35`, `targetSdk = 35` | Reliable KMP + Compose Multiplatform compatibility |
| **Web Target** | `wasmJs { browser() }` | Modern Compose Multiplatform Web target (WasmGC) |
| **iOS Target** | `iosArm64`, `iosSimulatorArm64` (static `ComposeApp` framework) | Native iOS device & Apple Silicon Simulator builds |
| **Testing** | `kotlin.test` + `kotlinx-coroutines-test` in `commonTest` | Fast, deterministic verification of every AC |

---

## 3. Architecture Decision Records (ADRs)

### ADR-001: Versioned JSON Snapshot + `expect`/`actual` `PlatformStorage` (instead of SQLDelight)
- **Context:** CarpeDiem v1 requires offline-first local persistence across **Android, iOS, and Web (`wasmJs`)** (`REQ-007`). SQLDelight's web driver targets legacy JS (`sql.js` + Web Workers) rather than first-class `wasmJs`, adding heavy build complexity for a personal chore dataset (tens to hundreds of items).
- **Decision:** Keep a clean `TaskRepository` interface in `commonMain` backed by a versioned `CarpeDiemSnapshot(schemaVersion = 1, tasks, completionRecords)` serialized via `kotlinx-serialization-json` and stored through a tiny `expect`/`actual` `PlatformStorage`:
  - **Android:** Atomic file write in `context.filesDir/carpediem_v1.json`.
  - **iOS:** `NSUserDefaults.standardUserDefaults` (or Application Support file) keyed by `carpediem_v1_snapshot`.
  - **Web (`wasmJs`):** `window.localStorage` keyed by `carpediem_v1_snapshot`.
- **Consequences:** Zero driver friction on `wasmJs`, clean `expect`/`actual` learning pattern, trivial `InMemoryPlatformStorage` for `commonTest`, and `TaskRepository` can swap to SQLite/Room KMP or cloud sync in v2 without touching domain or UI code.

### ADR-002: Pure `CarpeDiemStore` UDF State Holder in `commonMain`
- **Context:** Shared UI needs reactive state, deterministic unit testing, and zero Android-only lifecycle coupling.
- **Decision:** Implement a pure Kotlin `CarpeDiemStore` exposing `StateFlow<CarpeDiemUiState>` and explicit intent methods (`saveTask`, `deleteTask`, `toggleComplete`, `skipOccurrence`, `rescheduleTask`, `selectWeek`, `selectDay`, `dismissBanner`, etc.).
- **Consequences:** All UI flows can be tested directly in `commonTest` without Robolectric or emulators.

### ADR-003: Single-Module KMP (`:composeApp`) + Thin `iosApp/`
- **Context:** Keeping the initial project approachable for learning KMP and SDD while maintaining strict package boundaries (`domain`, `data`, `reminders`, `presentation`, `ui`).
- **Decision:** Start with one KMP module (`:composeApp`) plus the native Xcode wrapper (`iosApp/`). Package visibility and architecture rules enforce that `domain/` imports no UI or platform packages.

---

## 4. Project & Package Structure

```text
CarpeDiem/
├── specs/
│   ├── SPEC.md                          # Locked product spec (v1.0)
│   ├── DESIGN.md                        # This technical design document
│   └── TASKS.md                         # Ordered implementation tasks & AC traceability
├── gradle/
│   └── libs.versions.toml               # Centralized version catalog
├── settings.gradle.kts
├── build.gradle.kts
├── composeApp/
│   ├── build.gradle.kts
│   └── src/
│       ├── commonMain/kotlin/com/carpediem/
│       │   ├── domain/
│       │   │   ├── model/
│       │   │   │   ├── Task.kt                  # Task, RecurrenceRule
│       │   │   │   ├── CompletionRecord.kt      # CompletionRecord, CompletionStatus
│       │   │   │   ├── TaskOccurrence.kt        # Computed occurrence & status
│       │   │   │   └── Plans.kt                 # TodayPlan, WeekPlan, DaySchedule
│       │   │   ├── clock/
│       │   │   │   └── AppClock.kt              # Injectable clock + SystemAppClock
│       │   │   ├── engine/
│       │   │   │   ├── TaskValidator.kt         # Title/notes/weekly validation
│       │   │   │   ├── RecurrenceEngine.kt      # Occurrence projection math
│       │   │   │   ├── TodayPlanner.kt          # Overdue rollover, Today, Completed Today
│       │   │   │   └── WeekPlanner.kt           # ISO Monday-start 7-day planner
│       │   ├── data/
│       │   │   ├── PlatformStorage.kt           # Storage interface + expect factory
│       │   │   ├── StorageSnapshot.kt           # @Serializable versioned schema
│       │   │   └── TaskRepository.kt            # CRUD + completion/skip persistence
│       │   ├── reminders/
│       │   │   ├── ReminderScheduler.kt         # Platform interface + expect factory
│       │   │   └── ReminderCoordinator.kt       # Computes & syncs next reminders
│       │   ├── presentation/
│       │   │   ├── CarpeDiemUiState.kt          # Immutable UI state & editor draft
│       │   │   └── CarpeDiemStore.kt            # UDF state holder & actions
│       │   └── ui/
│       │       ├── theme/CarpeDiemTheme.kt      # Calm M3 Light/Dark theme
│       │       ├── components/                  # TaskCard, OverdueCard, ReminderBanner, Chips
│       │       ├── today/TodayScreen.kt         # REQ-002 + REQ-005
│       │       ├── week/WeekScreen.kt           # REQ-003 (compact + expanded split view)
│       │       ├── editor/TaskEditorDialog.kt   # REQ-001 (≤ 3 taps quick capture)
│       │       └── CarpeDiemApp.kt              # Adaptive NavBar / NavRail shell
│       ├── commonTest/kotlin/com/carpediem/
│       │   ├── testutil/Fakes.kt                # FakeClock, InMemoryStorage, FakeReminderScheduler
│       │   ├── domain/
│       │   │   ├── TaskValidatorTest.kt
│       │   │   ├── RecurrenceEngineTest.kt
│       │   │   ├── TodayPlannerTest.kt
│       │   │   └── WeekPlannerTest.kt
│       │   ├── data/TaskRepositoryTest.kt
│       │   ├── reminders/ReminderCoordinatorTest.kt
│       │   └── presentation/CarpeDiemStoreTest.kt
│       ├── androidMain/
│       │   ├── AndroidManifest.xml
│       │   └── kotlin/com/carpediem/
│       │       ├── MainActivity.kt
│       │       ├── data/PlatformStorage.android.kt
│       │       └── reminders/
│       │           ├── ReminderScheduler.android.kt
│       │           └── ReminderBroadcastReceiver.kt
│       ├── iosMain/kotlin/com/carpediem/
│       │   ├── MainViewController.kt
│       │   ├── data/PlatformStorage.ios.kt
│       │   └── reminders/ReminderScheduler.ios.kt
│       └── wasmJsMain/
│           ├── resources/index.html
│           └── kotlin/com/carpediem/
│               ├── Main.kt
│               ├── data/PlatformStorage.wasmJs.kt
│               └── reminders/ReminderScheduler.wasmJs.kt
└── iosApp/
    └── iosApp/
        ├── iOSApp.swift
        └── ContentView.swift
```

---

## 5. Domain Model & Business Rule Algorithms

### 5.1 Core Models

```kotlin
@Serializable
data class Task(
    val id: String,
    val title: String,
    val notes: String = "",
    val scheduledDate: LocalDate,          // Acts as startDate for recurring tasks
    val recurrence: RecurrenceRule = RecurrenceRule.None,
    val reminderTime: LocalTime? = null,
    val createdAtEpochMillis: Long
)

@Serializable
sealed interface RecurrenceRule {
    @Serializable data object None : RecurrenceRule
    @Serializable data object Daily : RecurrenceRule
    @Serializable data class Weekly(val daysOfWeek: Set<DayOfWeek>) : RecurrenceRule
}

@Serializable
enum class CompletionStatus { COMPLETED, SKIPPED }

@Serializable
data class CompletionRecord(
    val taskId: String,
    val occurrenceDate: LocalDate,
    val status: CompletionStatus,
    val recordedOnDate: LocalDate,         // Enables "Completed Today" even for overdue completions
    val recordedAtEpochMillis: Long
)
```

### 5.2 Validation Rules (`TaskValidator`, `REQ-001`)
- `title.trim()` must be non-empty (`AC-001.2`) and `<= 120` characters.
- `notes.trim()` must be `<= 500` characters.
- If `recurrence is RecurrenceRule.Weekly`, `daysOfWeek` must be non-empty (`AC-001.3`).

### 5.3 Recurrence Projection (`RecurrenceEngine`, `REQ-004`)
- `occursOn(task, date)`:
  - If `date < task.scheduledDate` → `false` (`AC-004.1`).
  - `None` → `date == task.scheduledDate`.
  - `Daily` → `true`.
  - `Weekly(days)` → `date.dayOfWeek in days`.
- `mostRecentOccurrenceBefore(task, beforeDate)`:
  - `None` → `task.scheduledDate` if `task.scheduledDate < beforeDate` else `null`.
  - `Daily` → `beforeDate - 1 day` if `beforeDate > task.scheduledDate` else `null`.
  - `Weekly(days)` → scan backward up to 7 days from `beforeDate - 1 day` (clamped at `>= task.scheduledDate`) to find the single latest matching weekday. Runs in $O(1)$ time.
- `nextOccurrenceOnOrAfter(task, fromDate)`:
  - `None` → `task.scheduledDate` if `task.scheduledDate >= fromDate` else `null`.
  - `Daily` → `max(fromDate, task.scheduledDate)`.
  - `Weekly(days)` → scan forward up to 7 days starting from `max(fromDate, task.scheduledDate)`. Runs in $O(1)$ time.

### 5.4 Today Plan & Rollover Rules (`TodayPlanner`, `REQ-002` + `REQ-005`)
Given `today`, `tasks`, and `records` (indexed by `(taskId, occurrenceDate)`):

1. **Overdue (`overdue`):**
   - **One-time (`None`):** Included if `task.scheduledDate < today` and no `COMPLETED`/`SKIPPED` record exists for `(task.id, task.scheduledDate)` (`AC-005.1`).
   - **Weekly (`Weekly`):** Included **only if** `occursOn(task, today)` is `false` AND `mostRecent = mostRecentOccurrenceBefore(task, today)` is non-null AND no `COMPLETED`/`SKIPPED` record exists for `(task.id, mostRecent)`. Guarantees **at most 1** overdue copy per weekly chore (`AC-005.3`).
   - **Daily (`Daily`):** Never placed in Overdue (Resolved Decision #1).
   - Sorted by: `occurrenceDate ASC`, `reminderTime ASC (nulls last)`, `createdAtEpochMillis ASC`.

2. **Today Active (`todayActive`):**
   - Every task where `occursOn(task, today)` is `true` and no `COMPLETED`/`SKIPPED` record exists for `(task.id, today)`.
   - For `Daily` tasks: `missedYesterday = (today - 1 day >= task.scheduledDate) && record(task.id, today - 1 day) == null` (`AC-005.5`).
   - Sorted by: `reminderTime ASC (nulls last)`, `createdAtEpochMillis ASC` (`REQ-002`).

3. **Completed Today (`completedToday`):**
   - All records with `status == COMPLETED` whose `recordedOnDate == today` (and whose parent `Task` still exists), mapped to `TaskOccurrence(task, record.occurrenceDate, COMPLETED)`.
   - Unchecking deletes that `CompletionRecord`; the occurrence automatically returns to **Today** (if `occurrenceDate == today`) or **Overdue** (if `occurrenceDate < today`) (`AC-002.3`).
   - Sorted by: `recordedAtEpochMillis DESC`.

4. **Daily Progress Summary (`AC-002.1`..`AC-002.3`):**
   - `completedCount = completedToday.size`
   - `totalCount = todayActive.size + overdue.size + completedToday.size`
   - Example: 3 tasks scheduled for today, 0 overdue, 1 completed → `1 of 3 done`. Checking/unchecking any Today or Overdue item increments/decrements smoothly with `0 <= completedCount <= totalCount`.

### 5.5 Week Plan (`WeekPlanner`, `REQ-003`, Resolved Decision #2)
- Weeks always start on **Monday** (`weekStart = date.minus(date.dayOfWeek.isoDayNumber - 1, DateTimeUnit.DAY)`).
- Projects 7 consecutive days (`weekStart .. weekStart + 6 days`).
- Each day includes all tasks where `occursOn(task, day)` is `true` and `record(task.id, day)?.status != SKIPPED`.
- Displays count badge (`activeCount` / `totalCount`) on each day chip/column, highlights `today`, and allows:
  - Previous Week / Next Week / **This Week** jump (`AC-003.3`).
  - Adding a task pre-filled with the selected day's `LocalDate` (`AC-003.2`).
  - Rescheduling a one-time task to another date (`AC-003.4`).

---

## 6. Local Reminders Architecture (`REQ-006`)

### 6.1 Shared `ReminderCoordinator` (`commonMain`)
Whenever a task is created, edited, completed, undone, skipped, rescheduled, or deleted—or when the app starts:
1. If `task.reminderTime == null` or the task was deleted → call `scheduler.cancel(task.id)` (`AC-006.2`).
2. Otherwise, find the earliest date `d >= today` where `RecurrenceEngine.occursOn(task, d)` is `true`, no `COMPLETED`/`SKIPPED` record exists for `(task.id, d)`, and `LocalDateTime(d, reminderTime) > now` (`AC-006.1`, `AC-006.4`).
3. If a future date `d` exists → call `scheduler.schedule(ScheduledReminder(...))`. Otherwise → `scheduler.cancel(task.id)`.
4. Permission flow (`AC-006.3`): Only when the user saves a task with `reminderTime != null`, call `scheduler.requestPermissionIfNeeded()`. If `DENIED`, saving **still succeeds** and `CarpeDiemStore` exposes a non-blocking banner message explaining reminders are muted until permission is granted.

### 6.2 Platform Implementations (`expect`/`actual`)
- **Android (`androidMain`):**
  - Uses `AlarmManager.setAndAllowWhileIdle(...)` (gracefully avoiding exact-alarm crash on API 31+ without special permission, or using `canScheduleExactAlarms()` when granted) targeting `ReminderBroadcastReceiver`.
  - Creates notification channel `carpediem_reminders` (high importance) and posts notification via `NotificationManagerCompat`.
  - Requests `POST_NOTIFICATIONS` on Android 13+ (API 33+) strictly when the user enables a reminder.
- **iOS (`iosMain`):**
  - Uses `UNUserNotificationCenter.currentNotificationCenter()`.
  - Requests `.alert | .sound | .badge` authorization only when the user enables a reminder.
  - Schedules `UNCalendarNotificationTrigger` with `NSDateComponents` (year, month, day, hour, minute) keyed by `task.id`; cancels via `removePendingNotificationRequestsWithIdentifiers([task.id])`.
- **Web (`wasmJsMain`):**
  - Checks/requests browser `Notification.requestPermission()` when a reminder is enabled.
  - Maintains in-tab `window.setTimeout` handles for scheduled reminders; when due, fires a browser `Notification` (if granted) **and** emits into `dueInAppReminders: Flow<ScheduledReminder>` so Compose displays a dismissible in-app due reminder banner.
  - Exposes `capabilityNote = "On Web, reminders fire while this tab is open. Background notifications when closed will come in a future sync release."` shown subtly inside the reminder picker.

---

## 7. UI & UX Design (`NFR-001`..`NFR-004`)

- **Visual Direction:** Calm, tactile Material 3 light & dark themes (warm stone/cream background in light mode, deep slate in dark mode, sage green primary for completion, muted terracotta/amber for Overdue).
- **Adaptive Shell (`NFR-002`):**
  - Width `< 600.dp`: `Scaffold` with bottom `NavigationBar` (`Today`, `Week`) + `FloatingActionButton` (`+`).
  - Width `>= 600.dp`: `Row` with `NavigationRail` + wide content pane; `WeekScreen` switches to a side-by-side 7-day planner + selected-day detail pane.
- **Fast Capture (`NFR-001`):**
  - Tapping `+` opens `TaskEditorDialog` with Title focused and `scheduledDate` pre-filled (`today` on Today tab, `selectedDate` on Week tab).
  - Entering a title and tapping **Save** completes in 3 interactions.
  - Optional controls: Notes, Date selector (Today / Tomorrow / quick day offsets / date input), Recurrence segmented pills (`None`, `Daily`, `Weekly` + Mon–Sun chips), and optional Reminder time toggle + hour/minute selector.
- **Overdue Card Quick Actions (`REQ-002`, `REQ-005`):**
  - Displays original due date chip (e.g., *Due Thu, Nov 26*).
  - One-time tasks: Complete checkbox, **Today**, **Tomorrow**.
  - Weekly recurring tasks: Complete checkbox, **Skip**.
- **Accessibility (`NFR-004`):** Minimum `48.dp` touch targets on checkboxes and action buttons, semantic `contentDescription` on all icon controls, high-contrast color tokens.

---

## 8. Voice Task Input Architecture (`REQ-008`, v1.1)

### 8.1 Pure Domain Phrase Parser (`commonMain/domain/engine/VoiceTaskParser.kt`)
- Stateless, deterministic parser taking `(transcript: String, today: LocalDate)` and returning:
  ```kotlin
  data class ParsedVoiceTask(
      val title: String,
      val scheduledDate: LocalDate?,      // null -> keep active default date
      val recurrence: RecurrenceRule?,    // null -> keep None / existing
      val reminderTime: LocalTime?,       // null -> no reminder parsed
      val rawTranscript: String,
  )
  ```
- **Extraction Order:**
  1. **Reminder Time:** Matches `at <noon|midnight|H(:MM)? am/pm|HH:MM>` (case-insensitive, validated `0..23` / `0..59`), extracts `LocalTime`, and removes the matched clause.
  2. **Recurrence:** Matches `daily` / `every day` / `everyday` (`Daily`), `every weekday` / `on weekdays` / `weekdays` (`Weekly(Mon..Fri)`), `every weekend` / `on weekends` / `weekends` (`Weekly(Sat, Sun)`), or `every <weekday list>` (supporting full/short weekday names joined by `,`, `and`, `&`) → `Weekly(days)`.
  3. **Date (when not recurring or alongside start date):** Matches `today`, `tomorrow`, or `(?:next|on)? <weekday>` → earliest matching weekday strictly after `today`.
  4. **Title Cleanup:** Collapses whitespace, strips trailing/leading dangling connectors (`on`, `at`, `for`, `,`, `-`), capitalizes the first character, and falls back to trimmed `rawTranscript` if the cleaned title would be blank.

### 8.2 `expect`/`actual` `VoiceInputClient` (`commonMain/voice/VoiceInputClient.kt`)
- Reactive state machine exposed via `StateFlow<VoiceInputState>`:
  - `Idle`, `Listening`, `Partial(transcript)`, `Result(transcript)`, `Error(reason: VoiceInputError)`
  - `VoiceInputError`: `PERMISSION_DENIED`, `UNSUPPORTED`, `NO_SPEECH`, `RECOGNITION_FAILED`
- **Android (`androidMain/voice/VoiceInputClient.android.kt`):**
  - Uses `android.speech.SpeechRecognizer` on the main looper with `EXTRA_PARTIAL_RESULTS = true`.
  - Requests `Manifest.permission.RECORD_AUDIO` on demand via `MainActivity` permission bridge (`AndroidAudioPermissionBridge`).
  - Declares `<uses-permission android:name="android.permission.RECORD_AUDIO" />` and `<queries>` for `android.speech.RecognitionService` in `AndroidManifest.xml`.
  - Returns `VoiceInputError.UNSUPPORTED` cleanly if `SpeechRecognizer.isRecognitionAvailable(context)` is `false`.
- **iOS (`iosMain/voice/VoiceInputClient.ios.kt`):**
  - Uses `SFSpeechRecognizer` + `AVAudioEngine` + `SFSpeechAudioBufferRecognitionRequest` (`shouldReportPartialResults = true`).
  - Requests both Speech Recognition (`SFSpeechRecognizer.requestAuthorization`) and Microphone (`AVAudioSession.requestRecordPermission`) permissions on demand.
  - Declares `NSSpeechRecognitionUsageDescription` and `NSMicrophoneUsageDescription` in `iosApp/iosApp/Info.plist`.
- **Web (`wasmJsMain/voice/VoiceInputClient.wasmJs.kt`):**
  - Uses browser `SpeechRecognition` / `webkitSpeechRecognition` (`interimResults = true`, `continuous = false`) via WasmJs JS interop.
  - Exposes `isSupported` and `capabilityNote`; returns `VoiceInputError.UNSUPPORTED` gracefully on browsers without Web Speech API support.

### 8.3 Store & UI Integration
- `CarpeDiemStore` observes `VoiceInputClient.state`:
  - `startVoiceCapture(forEditor: Boolean)` remembers whether voice was launched from a main screen or inside an open `TaskEditorDialog`, and triggers `voiceInputClient.startListening()`.
  - On `VoiceInputState.Result(transcript)`: parses with `VoiceTaskParser.parse(transcript, clock.today())`, opens `TaskEditorDialog` (or updates the active draft in place if already open) with parsed fields + a subtle `filledFromVoice = true` review badge, and resets `VoiceInputClient` to `Idle`.
  - On `VoiceInputState.Error(reason)`: shows a non-blocking snackbar message and resets cleanly (`AC-008.6`).
- **UI:**
  - Compact & Wide shells place a subtle tonal Mic FAB (`CarpeDiemIcons.Mic`, custom lightweight `ImageVector` in `commonMain`) alongside the primary `+` FAB.
  - `TaskEditorDialog` adds a Mic `trailingIcon` button on the Title `OutlinedTextField`.
  - `VoiceListeningDialog` renders while `Listening` / `Partial`, showing live transcript, a **Use text** / **Stop** action, and **Cancel**.

---

## 9. Verification Strategy

1. **Automated `commonTest` Suite (Primary Gate):**
   - Every Acceptance Criterion (`AC-001.1` through `AC-007.2`) has explicit unit/integration tests using `FakeAppClock`, `InMemoryPlatformStorage`, and `FakeReminderScheduler`.
2. **Multi-Target Build Verification:**
   - `./gradlew :composeApp:testDebugUnitTest` (runs `commonTest` on JVM quickly)
   - `./gradlew :composeApp:assembleDebug` (verifies Android compilation & manifest/resources)
   - `./gradlew :composeApp:wasmJsBrowserDistribution` (verifies Web WasmJs compilation & bundling)
   - `./gradlew :composeApp:linkDebugFrameworkIosSimulatorArm64` (verifies iOS Kotlin/Native compilation & `expect`/`actual` bindings)
3. **Interactive UI Verification:**
   - Run Web dev server and inspect Today View, Week View, Add/Edit Task, Overdue rollover, and reload persistence visually.
   - Optionally launch on Android Emulator via `android` CLI to verify mobile compact layout.
