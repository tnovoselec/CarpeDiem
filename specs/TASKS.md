# CarpeDiem — Implementation Plan & Traceability Matrix (v1.1)

> **Status:** v1.0 Released — Milestone 7 (v1.1 Voice Task Input) Ready to Implement  
> **References:** [SPEC.md](./SPEC.md) · [DESIGN.md](./DESIGN.md)

---

## 1. Ordered Implementation Tasks

### Milestone 1 — KMP Project Scaffolding & Build Verification
- [x] **TASK-001:** Initialize Gradle wrapper, `settings.gradle.kts`, root `build.gradle.kts`, and `gradle/libs.versions.toml` targeting Android, iOS (`iosArm64`, `iosSimulatorArm64`), and Web (`wasmJs`) with Compose Multiplatform, `kotlinx-datetime`, `kotlinx-coroutines`, and `kotlinx-serialization`.
- [x] **TASK-002:** Configure `:composeApp/build.gradle.kts`, Android `AndroidManifest.xml` & `MainActivity`, iOS `MainViewController` & `iosApp/` SwiftUI shell, and Web `index.html` & `Main.kt`.
- [x] **TASK-003:** Verify empty skeleton builds and `commonTest` executes cleanly via Gradle.

### Milestone 2 — Pure Domain Layer & Deterministic Unit Tests (`commonMain` + `commonTest`)
- [x] **TASK-004:** Implement core domain models (`Task`, `RecurrenceRule`, `CompletionRecord`, `TaskOccurrence`, `TodayPlan`, `WeekPlan`, `DaySchedule`) and `AppClock` (`NFR-003`).
- [x] **TASK-005:** Implement `TaskValidator` (`REQ-001`) + `TaskValidatorTest` covering `AC-001.2` and `AC-001.3`.
- [x] **TASK-006:** Implement `RecurrenceEngine` (`REQ-004`) + `RecurrenceEngineTest` covering `AC-004.1`, `AC-004.2`, `AC-004.3`, and `AC-003.1`.
- [x] **TASK-007:** Implement `TodayPlanner` (`REQ-002`, `REQ-005`) including Overdue rollover (one-time, Weekly max-1 cap, Daily "Missed yesterday" chip), sorting, and Completed Today + `TodayPlannerTest` covering `AC-002.1`..`AC-002.5` and `AC-005.1`..`AC-005.6`.
- [x] **TASK-008:** Implement `WeekPlanner` (`REQ-003`, Monday-start ISO week) + `WeekPlannerTest` covering `AC-003.1`..`AC-003.4`.

### Milestone 3 — Offline-First Persistence & Local Reminders (`expect`/`actual`)
- [x] **TASK-009:** Implement `StorageSnapshot`, `TaskRepository`, and `PlatformStorage` (`expect`/`actual` for Android file storage, iOS `NSUserDefaults`, Web `localStorage`) + `TaskRepositoryTest` covering `AC-001.1`, `AC-001.4`, `AC-001.5`, `AC-007.1`, `AC-007.2`.
- [x] **TASK-010:** Implement `ReminderCoordinator` in `commonMain` + `ReminderScheduler` (`expect`/`actual` for Android `AlarmManager` + `NotificationManager`, iOS `UNUserNotificationCenter`, Web `Notification` API + in-tab timer/banner) + `ReminderCoordinatorTest` covering `AC-006.1`..`AC-006.4`.

### Milestone 4 — Presentation State Holder (UDF) & Integration Tests
- [x] **TASK-011:** Implement `CarpeDiemUiState` and `CarpeDiemStore` wiring `TaskRepository`, `TodayPlanner`, `WeekPlanner`, `TaskValidator`, and `ReminderCoordinator` for all user actions (create, edit, delete, complete, undo, skip, move to today, move to tomorrow, reschedule, week navigation).
- [x] **TASK-012:** Write `CarpeDiemStoreTest` verifying end-to-end state transitions, persistence reloads, and reminder scheduling/cancellation across all ACs.

### Milestone 5 — Shared Compose Multiplatform Material 3 UI
- [x] **TASK-013:** Implement `CarpeDiemTheme` (Light & Dark Material 3 palette, calm typography) and adaptive `CarpeDiemApp` shell (`NavigationBar` on compact `< 600.dp`, `NavigationRail` on expanded `>= 600.dp`, in-app reminder banner, snackbar host) (`NFR-002`, `NFR-004`).
- [x] **TASK-014:** Implement `TodayScreen`: Header & Daily Progress bar, collapsible Overdue section (with Complete / Move to Today / Move to Tomorrow / Skip actions), Today active list (with "Missed yesterday" chip for daily chores), collapsible Completed Today section (1-tap Undo), and calm empty state (`REQ-002`, `REQ-005`).
- [x] **TASK-015:** Implement `WeekScreen`: Mon–Sun 7-day strip/grid with item counts, Previous/Next/This Week navigation, compact & wide split-pane layout, day-specific quick add, and one-time task rescheduling (`REQ-003`).
- [x] **TASK-016:** Implement `TaskEditorDialog` (Add/Edit form with inline validation, quick date controls, Recurrence selector with weekday chips, Reminder time selector + Web capability note) and recurring task delete confirmation dialog (`REQ-001`, `NFR-001`).

### Milestone 6 — Full Multi-Platform Build & Verification
- [x] **TASK-017:** Run full `commonTest` suite and verify 100% pass rate across all acceptance criteria.
- [x] **TASK-018:** Verify builds across all 3 targets: Android (`assembleDebug`), Web (`wasmJsBrowserDistribution`), and iOS (`linkDebugFrameworkIosSimulatorArm64`).
- [x] **TASK-019:** Visually smoke-test the running Web (and/or Android) app covering quick capture, Today/Overdue actions, Week planning, and reload persistence.

### Milestone 7 — Voice Task Input & Smart Phrase Parsing (v1.1)
- [ ] **TASK-020:** Implement `VoiceTaskParser` in `commonMain` (`REQ-008`) + `VoiceTaskParserTest` covering `AC-008.1`..`AC-008.4` (dates, `Daily`/`Weekly` recurrences, reminder times, title cleanup, edge cases).
- [ ] **TASK-021:** Implement `VoiceInputClient` interface & state machine in `commonMain` + `expect`/`actual` implementations for Android (`SpeechRecognizer` + `RECORD_AUDIO` permission bridge + Manifest), iOS (`SFSpeechRecognizer` + `AVAudioEngine` + `Info.plist` keys), and Web (`SpeechRecognition` / `webkitSpeechRecognition`).
- [ ] **TASK-022:** Wire `VoiceInputClient` and `VoiceTaskParser` into `CarpeDiemStore` & `CarpeDiemUiState` + expand `CarpeDiemStoreTest` covering `AC-008.1`..`AC-008.6` (quick-mic flow, in-editor dictation, error/permission/unsupported handling).
- [ ] **TASK-023:** Implement `CarpeDiemIcons.Mic`, `VoiceListeningDialog`, quick-mic FAB on Today/Week shells, and in-editor mic button + voice review badge in `TaskEditorDialog`.
- [ ] **TASK-024:** Verify full `commonTest` suite, Android/Web/iOS builds (including `xcodebuild`), and visual Web smoke test for voice UI controls.

---

## 2. Spec-to-Test Traceability Matrix

| Requirement | Acceptance Criteria | Implementation Module | Automated Test Coverage |
| :--- | :--- | :--- | :--- |
| **REQ-001** CRUD | `AC-001.1`..`AC-001.5` | `TaskValidator`, `TaskRepository`, `CarpeDiemStore`, `TaskEditorDialog` | `TaskValidatorTest`, `TaskRepositoryTest`, `CarpeDiemStoreTest` |
| **REQ-002** Today View | `AC-002.1`..`AC-002.5` | `TodayPlanner`, `CarpeDiemStore`, `TodayScreen` | `TodayPlannerTest`, `CarpeDiemStoreTest` |
| **REQ-003** Week View | `AC-003.1`..`AC-003.4` | `WeekPlanner`, `CarpeDiemStore`, `WeekScreen` | `WeekPlannerTest`, `CarpeDiemStoreTest` |
| **REQ-004** Recurrence | `AC-004.1`..`AC-004.3` | `RecurrenceEngine` | `RecurrenceEngineTest` |
| **REQ-005** Rollover | `AC-005.1`..`AC-005.6` | `TodayPlanner`, `CarpeDiemStore`, `TodayScreen` | `TodayPlannerTest`, `CarpeDiemStoreTest` |
| **REQ-006** Reminders | `AC-006.1`..`AC-006.4` | `ReminderCoordinator`, `ReminderScheduler` (Android/iOS/Web) | `ReminderCoordinatorTest`, `CarpeDiemStoreTest` |
| **REQ-007** Persistence | `AC-007.1`..`AC-007.2` | `TaskRepository`, `PlatformStorage` (Android/iOS/Web) | `TaskRepositoryTest`, `CarpeDiemStoreTest` |
| **REQ-008** Voice Input | `AC-008.1`..`AC-008.6` | `VoiceTaskParser`, `VoiceInputClient` (Android/iOS/Web), `CarpeDiemStore`, `VoiceListeningDialog` | `VoiceTaskParserTest`, `CarpeDiemStoreTest` |
| **NFR-001..004** | Speed, Adaptive UI, Deterministic Time, Accessibility | `AppClock`, `CarpeDiemApp`, `CarpeDiemTheme`, `TaskEditorDialog` | `commonTest` + UI smoke verification |
