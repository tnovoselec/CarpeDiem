# CarpeDiem — Product Specification (v1.1)

> **Status:** Locked (v1.1) — Updated 2026-12-02 (Added `REQ-008` Voice Task Input)  
> **App Name:** CarpeDiem  
> **Target Platforms:** Android, iOS, Web (Compose Multiplatform)  
> **Storage Mode:** Local-only, offline-first (v1.x)

---

## 1. Problem Statement & Goals

### Problem
Daily and weekly chores are easy to forget when they live only in memory or in static checklists that reset poorly. Missing a chore one day often causes it to disappear out of sight—or pile up in a discouraging mess.

### Goals
1. **Practical daily & weekly organization:** Give a calm, clear view of what needs attention **Today**, what is coming up **This Week**, and what was **missed** so chores actually get done.
2. **Learn Spec-Driven Development (SDD):** Keep this specification as the single source of truth—driving architecture, implementation tasks, and automated tests.
3. **Learn Modern Kotlin Multiplatform (KMP):** Build a real shared codebase using Compose Multiplatform across Android, iOS, and Web, exercising shared domain logic, `commonTest`, persistence, and `expect`/`actual` platform APIs (local reminders).

---

## 2. Ubiquitous Language (Glossary)

Using consistent terms across the spec, UI, code, and tests avoids misunderstandings:

| Term | Definition |
| :--- | :--- |
| **Task** | A user-created item representing a one-time to-do or a recurring chore. |
| **Recurrence Rule** | The schedule describing how often a recurring task repeats (`None`, `Daily`, or `Weekly` on selected weekdays). |
| **Occurrence** | A specific scheduled instance of a Task on a given calendar date (`LocalDate`). A one-time Task has 1 occurrence; a recurring Task projects occurrences onto matching dates. |
| **Completion Record** | A saved record indicating that a Task's occurrence for a specific `LocalDate` was completed or explicitly skipped. |
| **Overdue (Rollover)** | An uncompleted, unskipped occurrence from a date strictly before `today` that automatically surfaces in the Today view so it isn't forgotten. |
| **Reminder** | An optional local alert scheduled at a specific time (`LocalTime`) on an occurrence's date. |

---

## 3. Scope & Non-Goals (v1)

### In Scope (v1.x)
- Create, edit, complete, undo, reschedule, skip, and delete tasks/chores.
- **Today View** with Overdue rollover, Today's active tasks, and Completed Today.
- **Week View** showing a 7-day plan with projected recurring chores and quick rescheduling.
- **Recurring chores** (`None`, `Daily`, `Weekly` on chosen weekdays).
- **Local reminders / notifications** tailored to each platform's capabilities.
- **Local persistence** across app restarts and browser reloads.
- **Voice task input (v1.1)** with deterministic natural-language parsing of date, recurrence, and reminder time into the Task Editor for 1-tap review & Save.

### Explicit Non-Goals (Out of Scope for v1.x)
- User accounts, login, or cloud sync across devices (candidate for v2).
- Multi-user collaboration or shared households.
- Two-way Google Calendar / Apple Calendar sync.
- Subtasks or file attachments.
- Server-backed Web Push notifications when the browser tab is closed.
- Cloud/LLM speech transcription backends (v1.1 uses native OS / browser speech APIs).

---

## 4. Functional Requirements & Acceptance Criteria

### REQ-001: Task & Chore Management (CRUD)
Users can create, view, edit, and delete both one-time tasks and recurring chores quickly.

**Task Attributes:**
- `title`: Required, non-blank text (max 120 characters).
- `notes`: Optional supporting details (max 500 characters).
- `scheduledDate`: Calendar date (`LocalDate`), defaults to `today` (or the selected day in Week View).
- `recurrence`: `None` (default), `Daily`, or `Weekly(daysOfWeek: Set<DayOfWeek>)` (must contain at least 1 weekday).
- `reminderTime`: Optional `LocalTime` (e.g., `09:00`, `18:30`).

**Acceptance Criteria:**
- **AC-001.1:** Given the user opens the Add Task form, when they enter a non-blank title and tap Save, then the task is persisted and immediately appears on its scheduled date.
- **AC-001.2:** Given the user leaves the title blank (or whitespace-only), when they attempt to Save, then saving is blocked and a clear inline validation hint is shown.
- **AC-001.3:** Given the user selects `Weekly` recurrence with no weekdays selected, when they attempt to Save, then saving is blocked until at least one weekday is chosen.
- **AC-001.4:** Given an existing task, when the user edits its title, notes, date, recurrence, or reminder and saves, then the updated values persist and the UI updates immediately.
- **AC-001.5:** Given an existing task, when the user deletes it (with confirmation for recurring series), then it is removed from Today and Week views and any pending reminder is cancelled.

---

### REQ-002: Today View (Daily Command Center)
Users see everything actionable right now on a single focused screen.

**Sections (in order):**
1. **Header & Daily Progress:** Displays today's date (e.g., *Saturday, Nov 28*) and completion summary (e.g., *2 of 5 done*).
2. **Overdue (Rollover):** Only shown when ≥ 1 overdue occurrence exists. Displays each item with its original due date (e.g., *Due Thu, Nov 26*) and quick actions: **Complete**, **Move to Today** / **Move to Tomorrow** (for one-time tasks), or **Skip** (for recurring items).
3. **Today:** Active (uncompleted) occurrences scheduled for today, sorted by reminder time (timed items first), then creation order.
4. **Completed Today:** Collapsible section showing occurrences completed today (checked state), allowing 1-tap **Undo** in case of accidental taps.

**Acceptance Criteria:**
- **AC-002.1:** Given 3 tasks scheduled for today and 1 completed, when opening Today View, then the progress summary shows `1 of 3 done`, 2 tasks appear under **Today**, and 1 appears under **Completed Today**.
- **AC-002.2:** Given a user checks off a task in **Today**, then it moves to **Completed Today** and the progress counter increments immediately.
- **AC-002.3:** Given a user unchecks a task in **Completed Today**, then it moves back to **Today** (or **Overdue** if its scheduled date is before today) and the progress counter decrements.
- **AC-002.4:** Given there are zero overdue items, then the **Overdue** section header is hidden to keep the UI calm and uncluttered.
- **AC-002.5:** Given there are no active tasks for today and no overdue tasks, then a friendly empty state is displayed with a prompt to add a task or plan the week.

---

### REQ-003: Week View (7-Day Planner)
Users can visualize their week, spot busy days, and plan chores ahead.

**Capabilities:**
- Displays a 7-day week (Monday–Sunday) with navigation to **Previous Week**, **Next Week**, and **Jump to This Week**.
- Each day shows an indicator/count of scheduled items (combining one-time tasks and projected recurring chores).
- Selecting a day shows that day's list of occurrences (and on wider screens such as Web/tablet, displays a multi-column or split view).
- Users can **Add a task directly for any selected day** and **Reschedule** a one-time task to another day.

**Acceptance Criteria:**
- **AC-003.1:** Given a recurring chore set to `Weekly(Mon, Thu)` starting on or before this week, when viewing the Week View, then the chore appears on both Monday and Thursday of that week (and future weeks).
- **AC-003.2:** Given the user navigates to Next Week and adds a task on Wednesday, then the task is created with that Wednesday's `LocalDate` and appears there immediately.
- **AC-003.3:** Given the user taps **Today / This Week** while browsing another week, then the view returns to the current week with today highlighted.
- **AC-003.4:** Given a one-time task on Tuesday, when the user reschedules it to Friday, then it disappears from Tuesday, appears on Friday, and updates any associated reminder.

---

### REQ-004: Recurring Chore Engine
Recurring chores repeat reliably without requiring manual re-entry.

**Rules:**
- A recurring task has a `startDate` (`scheduledDate`) and never projects occurrences *before* `startDate`.
- **`Daily`:** Projects an occurrence on every date `>= startDate`.
- **`Weekly(daysOfWeek)`:** Projects an occurrence on every date `>= startDate` whose `DayOfWeek` is in `daysOfWeek`.
- Completing an occurrence records completion for `(taskId, occurrenceDate)` only—future occurrences remain uncompleted.
- Skipping an occurrence records a skip for `(taskId, occurrenceDate)` so it no longer appears as overdue or active for that date.

**Acceptance Criteria:**
- **AC-004.1:** Given a `Daily` chore with `startDate = 2026-11-28`, when querying occurrences for `2026-11-27`, then no occurrence is projected; when querying `2026-11-28` and `2026-11-29`, an occurrence is projected for each day.
- **AC-004.2:** Given a `Daily` chore completed on `2026-11-28`, when `today` becomes `2026-11-29`, then `2026-11-29` appears uncompleted while `2026-11-28` remains recorded as completed.
- **AC-004.3:** Given a `Weekly(Tue, Fri)` chore completed on Tuesday, then Friday's occurrence in the same week remains uncompleted.

---

### REQ-005: Unfinished Rollover (Never Forget Chores)
Missed tasks stay visible without causing an overwhelming pile of duplicates.

**Rollover Rules:**
1. **One-time tasks:** Any uncompleted one-time task with `scheduledDate < today` appears in Today's **Overdue** section until completed, rescheduled to `>= today`, or deleted.
2. **Weekly recurring chores:** If the **most recent** scheduled occurrence strictly before `today` is neither completed nor skipped (and `today` is not itself a scheduled day for that chore), that single most recent occurrence appears in **Overdue** until completed, skipped, or the next scheduled occurrence arrives. *(Prevents 5 stale copies of "Take out trash" piling up after a vacation.)*
3. **Daily recurring chores:** Past missed daily occurrences do **not** pile up in **Overdue** because today's fresh occurrence is already scheduled in **Today**. Instead, if yesterday's occurrence (`today - 1 day`, provided `yesterday >= startDate`) was neither completed nor skipped, today's card displays a subtle **"Missed yesterday"** indicator chip.

**Acceptance Criteria:**
- **AC-005.1:** Given a one-time task due 3 days ago that is not completed, when viewing Today View, then it appears in **Overdue** with its original due date.
- **AC-005.2:** Given the user taps **Move to Today** on an overdue one-time task, then its `scheduledDate` updates to `today` and it moves from **Overdue** into **Today**.
- **AC-005.3:** Given a `Weekly(Tue)` chore that was missed on Tuesday (2 weeks ago) AND missed on Tuesday (this week), when viewing Today View on Thursday, then **at most 1** overdue occurrence (this week's Tuesday) appears in **Overdue**.
- **AC-005.4:** Given the user taps **Skip** on an overdue recurring occurrence, then it disappears from **Overdue** without affecting future scheduled occurrences.
- **AC-005.5:** Given a `Daily` chore with `startDate <= yesterday` that was neither completed nor skipped yesterday, when viewing Today View, then only today's occurrence appears in **Today** (none in **Overdue**) with a subtle **"Missed yesterday"** indicator chip.
- **AC-005.6:** Given the user taps **Move to Tomorrow** on an overdue one-time task, then its `scheduledDate` updates to `today + 1 day`, it leaves **Overdue** (and Today View), appears on tomorrow in Week View, and updates any associated reminder.

---

### REQ-006: Local Reminders & Notifications
Users can attach a reminder time to any task so the device nudges them before they forget.

**Platform-Honest Behavior:**
- **Android:** Schedules a local OS notification via Android notification/alarm APIs. Requests `POST_NOTIFICATIONS` permission on Android 13+ only when the user enables a reminder.
- **iOS:** Schedules a local notification via `UNUserNotificationCenter`. Requests notification authorization only when the user enables a reminder.
- **Web (Local-only v1):** Uses the browser Notifications API while the app tab is open (requesting permission when the user enables a reminder) AND displays an in-app due reminder banner. Clearly informs the user on Web that background alerts when the tab is closed require a future cloud/push v2.

**Acceptance Criteria:**
- **AC-006.1:** Given a user sets a reminder for `18:00` on a task scheduled for today, when saved, then the platform reminder scheduler registers a notification for `today at 18:00`.
- **AC-006.2:** Given a task with a scheduled reminder, when the user completes or deletes the task before the reminder fires, then the pending notification is cancelled.
- **AC-006.3:** Given the user denies notification permissions on any platform, then saving the task still succeeds without crashing, and the UI displays a non-blocking message explaining that reminders are muted until permission is granted.
- **AC-006.4:** Given a recurring task with a reminder time, then the next upcoming uncompleted occurrence is scheduled for notification (and rescheduled for the subsequent occurrence upon completion/app launch).

---

### REQ-007: Local Offline-First Persistence
All user data is saved locally on the device/browser and survives restarts.

**Acceptance Criteria:**
- **AC-007.1:** Given the user creates tasks, completes a chore, and closes/reopens the app (or refreshes the browser tab on Web), then all tasks, recurrence rules, and completion/skip states are fully preserved.
- **AC-007.2:** Given the device has no internet connection, then all v1 features work identically with zero errors.

---

### REQ-008: Voice Task Input & Smart Phrase Parsing (v1.1)
Users can dictate a task or recurring chore by voice from either the main screens (Today / Week) or inside the Task Editor, with smart natural-language extraction into the editable draft.

**Entry Points & Review Flow:**
- **Quick-Mic Action:** Accessible on both Today and Week screens alongside the Add (`+`) action. Tapping it starts listening immediately; once speech completes, it opens `TaskEditorDialog` pre-filled with the parsed draft (defaulting date context to `today` on Today View or `selectedWeekDate` on Week View) for 1-tap review & Save.
- **In-Editor Mic Action:** Accessible inside `TaskEditorDialog` (on the Title field) to dictate or replace the draft's title and parsed schedule fields without leaving the dialog.
- **Listening Overlay:** Displays active listening state, live partial transcript when available, and **Stop / Done** + **Cancel** controls.

**Deterministic Phrase Parsing (`commonMain`):**
- **Title:** Remaining cleaned phrase after extracting date, recurrence, and time clauses (capitalized; falls back to raw transcript if extraction would leave the title blank).
- **Date:** Recognizes `today`, `tomorrow`, and weekday references (`on Friday`, `next Monday`, `Thursday` → earliest matching weekday strictly after `today`).
- **Recurrence:** Recognizes `daily` / `every day` / `everyday` (`Daily`), `weekdays` / `every weekday` (`Weekly(Mon..Fri)`), `weekends` / `every weekend` (`Weekly(Sat, Sun)`), and `every <weekdays>` (e.g., `every Tuesday`, `every Mon and Thu`, `every Monday, Wednesday, and Friday`).
- **Reminder Time:** Recognizes `at <time>` (e.g., `at 6pm`, `at 6:30 pm`, `at 9:30 am`, `at 18:30`, `at noon`, `at midnight`).

**Platform-Honest Behavior:**
- **Android:** Uses Android `SpeechRecognizer`, requesting `RECORD_AUDIO` permission only when the user taps the mic. Gracefully reports unavailability if no speech recognition service is present.
- **iOS:** Uses `SFSpeechRecognizer` + `AVAudioEngine`, requesting Speech Recognition and Microphone permissions only when the user taps the mic (`NSSpeechRecognitionUsageDescription` & `NSMicrophoneUsageDescription` declared in `Info.plist`).
- **Web (`wasmJs`):** Uses the browser Web Speech API (`SpeechRecognition` / `webkitSpeechRecognition`). On unsupported browsers (e.g., Firefox), reports a friendly non-blocking message and keeps manual entry unaffected.

**Acceptance Criteria:**
- **AC-008.1:** Given the user speaks *"Take out trash every Tuesday at 6pm"*, when speech finishes, then the Task Editor opens pre-filled with title `"Take out trash"`, recurrence `Weekly(Tue)`, and reminder enabled at `18:00` (not auto-saved until the user taps Save).
- **AC-008.2:** Given the user speaks *"Call dentist tomorrow at 9:30 am"*, when speech finishes, then the Task Editor opens with title `"Call dentist"`, `scheduledDate = today + 1 day`, recurrence `None`, and reminder enabled at `09:30`.
- **AC-008.3:** Given the user speaks *"Water plants every Monday and Thursday"* or *"Take vitamins daily at 8am"*, then the parser extracts the corresponding `Weekly(Mon, Thu)` or `Daily` rule and clean title.
- **AC-008.4:** Given the user speaks a plain phrase with no date/recurrence/time (e.g., *"Buy milk and eggs"*), then the title is populated cleanly while preserving the default date (`today` or selected Week day) and leaving recurrence `None` and reminder off.
- **AC-008.5:** Given the user taps the mic inside `TaskEditorDialog` while editing or drafting a task, when speech finishes, then the editor draft updates in place with the parsed values for review.
- **AC-008.6:** Given microphone/speech permission is denied, no speech is detected, or the platform/browser does not support speech recognition, then the app never crashes, returns to idle cleanly, and displays a non-blocking message explaining why voice input couldn't start.

---

## 5. Non-Functional Requirements

- **NFR-001 (Speed of Capture):** Adding a basic task takes at most 3 user interactions (tap Add → type title → tap Save).
- **NFR-002 (Responsive Layout):** Adapts cleanly to mobile portrait (Android/iOS) and desktop/tablet widths (Web) using Material 3 adaptive navigation (bottom navigation bar on compact widths, navigation rail / spacious layout on wide screens).
- **NFR-003 (Deterministic Time Logic):** All date, rollover, and recurrence calculations live in `commonMain` using `kotlinx-datetime` (`LocalDate`, `LocalTime`) and an injectable clock so every business rule is 100% unit-testable in `commonTest`.
- **NFR-004 (Calm UX & Accessibility):** Clear typography, high contrast (light & dark theme support), touch targets ≥ 48dp, and meaningful content descriptions.

---

## 6. Resolved Decisions (Locked)

All ambiguities from Phase 1 have been explicitly resolved before moving to technical design:

1. **Daily Chore Rollover Behavior (REQ-005):**  
   **Decision:** Option A — Keep only today's fresh instance in **Today** with a subtle *"Missed yesterday"* chip when yesterday's occurrence (`>= startDate`) was neither completed nor skipped.

2. **First Day of the Week (REQ-003):**  
   **Decision:** **Monday** (ISO standard, Mon–Sun).

3. **Overdue Quick Actions (REQ-002 / REQ-005):**  
   **Decision:** Include **Move to Tomorrow** alongside **Complete**, **Move to Today** (for one-time tasks), and **Skip** (for recurring items).

4. **Voice Input Parsing & Confirmation (REQ-008, Locked 2026-12-02):**  
   **Decision:** Smart deterministic phrase parsing in `commonMain` (title, date, recurrence, reminder time) that pre-fills `TaskEditorDialog` for 1-tap review & Save, triggered from both a quick-mic action on Today/Week screens and an in-editor mic button.
