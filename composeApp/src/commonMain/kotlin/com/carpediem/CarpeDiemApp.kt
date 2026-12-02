package com.carpediem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.carpediem.data.LocalTaskRepository
import com.carpediem.data.createPlatformStorage
import com.carpediem.domain.clock.SystemAppClock
import com.carpediem.presentation.AppTab
import com.carpediem.presentation.CarpeDiemStore
import com.carpediem.presentation.CarpeDiemUiState
import com.carpediem.reminders.ReminderCoordinator
import com.carpediem.reminders.createReminderScheduler
import com.carpediem.ui.components.CarpeDiemIcons
import com.carpediem.ui.components.DueReminderBanner
import com.carpediem.ui.editor.RecurringDeleteConfirmDialog
import com.carpediem.ui.editor.RescheduleTaskDialog
import com.carpediem.ui.editor.TaskEditorDialog
import com.carpediem.ui.theme.CarpeDiemTheme
import com.carpediem.ui.today.TodayScreen
import com.carpediem.ui.voice.VoiceListeningDialog
import com.carpediem.ui.week.WeekScreen
import com.carpediem.voice.VoiceInputState
import com.carpediem.voice.createVoiceInputClient

private val WideScreenBreakpoint = 600.dp

@Composable
fun CarpeDiemApp(
    storeOverride: CarpeDiemStore? = null,
) {
    val coroutineScope = rememberCoroutineScope()
    val store = storeOverride ?: remember(coroutineScope) {
        val clock = SystemAppClock()
        val repository = LocalTaskRepository(createPlatformStorage())
        val reminderCoordinator = ReminderCoordinator(clock, createReminderScheduler())
        val voiceInputClient = createVoiceInputClient()
        CarpeDiemStore(
            repository = repository,
            clock = clock,
            reminderCoordinator = reminderCoordinator,
            scope = coroutineScope,
            voiceInputClient = voiceInputClient,
        )
    }

    val uiState by store.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        store.dismissSnackbar()
    }

    CarpeDiemTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isWide = maxWidth >= WideScreenBreakpoint

                if (isWide) {
                    WideCarpeDiemShell(
                        uiState = uiState,
                        snackbarHostState = snackbarHostState,
                        store = store,
                    )
                } else {
                    CompactCarpeDiemShell(
                        uiState = uiState,
                        snackbarHostState = snackbarHostState,
                        store = store,
                    )
                }
            }

            CarpeDiemDialogs(
                uiState = uiState,
                store = store,
            )
        }
    }
}

@Composable
private fun CompactCarpeDiemShell(
    uiState: CarpeDiemUiState,
    snackbarHostState: SnackbarHostState,
    store: CarpeDiemStore,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SmallFloatingActionButton(
                    onClick = { store.startVoiceCapture(fromEditor = false) },
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ) {
                    Icon(
                        imageVector = CarpeDiemIcons.Mic,
                        contentDescription = "Add task by voice",
                    )
                }
                FloatingActionButton(
                    onClick = { store.openCreateTask() },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add task",
                    )
                }
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
            ) {
                NavigationBarItem(
                    selected = uiState.activeTab == AppTab.TODAY,
                    onClick = { store.selectTab(AppTab.TODAY) },
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Today",
                        )
                    },
                    label = { Text("Today") },
                )
                NavigationBarItem(
                    selected = uiState.activeTab == AppTab.WEEK,
                    onClick = { store.selectTab(AppTab.WEEK) },
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.DateRange,
                            contentDescription = "Week",
                        )
                    },
                    label = { Text("Week") },
                )
            }
        },
    ) { innerPadding ->
        MainContentArea(
            uiState = uiState,
            isWideLayout = false,
            store = store,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        )
    }
}

@Composable
private fun WideCarpeDiemShell(
    uiState: CarpeDiemUiState,
    snackbarHostState: SnackbarHostState,
    store: CarpeDiemStore,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .safeDrawingPadding(),
        ) {
            NavigationRail(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                header = {
                    Spacer(Modifier.height(8.dp))
                    FloatingActionButton(
                        onClick = { store.openCreateTask() },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add task",
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    SmallFloatingActionButton(
                        onClick = { store.startVoiceCapture(fromEditor = false) },
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ) {
                        Icon(
                            imageVector = CarpeDiemIcons.Mic,
                            contentDescription = "Add task by voice",
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                },
            ) {
                NavigationRailItem(
                    selected = uiState.activeTab == AppTab.TODAY,
                    onClick = { store.selectTab(AppTab.TODAY) },
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Today",
                        )
                    },
                    label = { Text("Today") },
                )
                NavigationRailItem(
                    selected = uiState.activeTab == AppTab.WEEK,
                    onClick = { store.selectTab(AppTab.WEEK) },
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.DateRange,
                            contentDescription = "Week",
                        )
                    },
                    label = { Text("Week") },
                )
            }

            MainContentArea(
                uiState = uiState,
                isWideLayout = true,
                store = store,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun MainContentArea(
    uiState: CarpeDiemUiState,
    isWideLayout: Boolean,
    store: CarpeDiemStore,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        uiState.activeReminderBanner?.let { dueReminder ->
            DueReminderBanner(
                reminder = dueReminder,
                onDismiss = store::dismissReminderBanner,
            )
        }

        Box(modifier = Modifier.weight(1f)) {
            when (uiState.activeTab) {
                AppTab.TODAY -> TodayScreen(
                    todayPlan = uiState.todayPlan,
                    isCompletedExpanded = uiState.isCompletedSectionExpanded,
                    onToggleCompletedExpanded = store::toggleCompletedSectionExpanded,
                    onToggleComplete = store::toggleComplete,
                    onSkipOverdue = store::skipOccurrence,
                    onMoveToToday = store::moveTaskToToday,
                    onMoveToTomorrow = store::moveTaskToTomorrow,
                    onEditTask = store::openEditTask,
                    onDeleteTask = store::requestDeleteTask,
                    onAddTask = { store.openCreateTask() },
                    onPlanWeek = { store.selectTab(AppTab.WEEK) },
                )

                AppTab.WEEK -> WeekScreen(
                    weekPlan = uiState.weekPlan,
                    selectedDate = uiState.selectedWeekDate,
                    isWideLayout = isWideLayout,
                    onPreviousWeek = store::previousWeek,
                    onNextWeek = store::nextWeek,
                    onJumpToThisWeek = store::jumpToThisWeek,
                    onSelectDate = store::selectWeekDay,
                    onAddTaskForDate = { date -> store.openCreateTask(date) },
                    onToggleComplete = store::toggleComplete,
                    onEditTask = store::openEditTask,
                    onRescheduleTask = store::openReschedule,
                    onDeleteTask = store::requestDeleteTask,
                )
            }
        }
    }
}

@Composable
private fun CarpeDiemDialogs(
    uiState: CarpeDiemUiState,
    store: CarpeDiemStore,
) {
    uiState.editor?.let { editor ->
        TaskEditorDialog(
            editor = editor,
            today = uiState.todayPlan.today,
            reminderCapabilityNote = uiState.reminderCapabilityNote,
            onTitleChange = store::updateDraftTitle,
            onNotesChange = store::updateDraftNotes,
            onDateChange = store::updateDraftDate,
            onRecurrenceModeChange = store::updateDraftRecurrenceMode,
            onToggleWeekday = store::toggleDraftWeekday,
            onReminderEnabledChange = store::updateDraftReminderEnabled,
            onReminderTimeChange = store::updateDraftReminderTime,
            onStartVoice = { store.startVoiceCapture(fromEditor = true) },
            onSave = store::saveDraft,
            onDelete = editor.editingTaskId?.let { id -> { store.requestDeleteTask(id) } },
            onDismiss = store::dismissEditor,
        )
    }

    if (uiState.voiceInputState is VoiceInputState.Listening || uiState.voiceInputState is VoiceInputState.Partial) {
        VoiceListeningDialog(
            voiceState = uiState.voiceInputState,
            capabilityNote = uiState.voiceCapabilityNote,
            onStop = store::stopVoiceCapture,
            onCancel = store::cancelVoiceCapture,
        )
    }

    uiState.pendingDeleteTask?.let { pendingDelete ->
        RecurringDeleteConfirmDialog(
            task = pendingDelete,
            onConfirm = store::confirmDeleteTask,
            onDismiss = store::dismissDeleteDialog,
        )
    }

    uiState.reschedulingTask?.let { task ->
        RescheduleTaskDialog(
            task = task,
            today = uiState.todayPlan.today,
            weekDays = uiState.weekPlan.days,
            onSelectDate = { newDate -> store.rescheduleTask(task.id, newDate) },
            onDismiss = store::dismissReschedule,
        )
    }
}
