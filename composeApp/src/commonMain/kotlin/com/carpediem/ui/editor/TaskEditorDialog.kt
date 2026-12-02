package com.carpediem.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.carpediem.domain.engine.NotesValidationError
import com.carpediem.domain.engine.RecurrenceValidationError
import com.carpediem.domain.engine.TaskValidator
import com.carpediem.domain.engine.TitleValidationError
import com.carpediem.domain.model.DaySchedule
import com.carpediem.domain.model.Task
import com.carpediem.presentation.RecurrenceMode
import com.carpediem.presentation.TaskEditorState
import com.carpediem.ui.components.CarpeDiemIcons
import com.carpediem.ui.components.IsoWeekdaysOrdered
import com.carpediem.ui.components.MetadataChip
import com.carpediem.ui.components.formatFullDate
import com.carpediem.ui.components.formatFullWeekday
import com.carpediem.ui.components.formatShortDueDate
import com.carpediem.ui.components.formatSingleLetterWeekday
import com.carpediem.ui.components.formatTime
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.minus
import kotlinx.datetime.plus

private val ReminderPresets = listOf(
    LocalTime(8, 0),
    LocalTime(9, 0),
    LocalTime(12, 0),
    LocalTime(18, 0),
    LocalTime(20, 0),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskEditorDialog(
    editor: TaskEditorState,
    today: LocalDate,
    reminderCapabilityNote: String?,
    onTitleChange: (String) -> Unit,
    onNotesChange: (String) -> Unit,
    onDateChange: (LocalDate) -> Unit,
    onRecurrenceModeChange: (RecurrenceMode) -> Unit,
    onToggleWeekday: (DayOfWeek) -> Unit,
    onReminderEnabledChange: (Boolean) -> Unit,
    onReminderTimeChange: (LocalTime) -> Unit,
    onStartVoice: () -> Unit,
    onSave: () -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val titleFocusRequester = remember { FocusRequester() }
    LaunchedEffect(editor.editingTaskId) {
        if (!editor.isEditing) {
            runCatching { titleFocusRequester.requestFocus() }
        }
    }

    val titleErrorText = when (editor.validation.titleError) {
        TitleValidationError.BLANK -> "Please enter a task title"
        TitleValidationError.TOO_LONG -> "Title must be ${TaskValidator.MAX_TITLE_LENGTH} characters or fewer"
        null -> null
    }
    val notesErrorText = when (editor.validation.notesError) {
        NotesValidationError.TOO_LONG -> "Notes must be ${TaskValidator.MAX_NOTES_LENGTH} characters or fewer"
        null -> null
    }
    val recurrenceErrorText = when (editor.validation.recurrenceError) {
        RecurrenceValidationError.WEEKLY_DAYS_EMPTY -> "Select at least one weekday"
        null -> null
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .widthIn(max = 560.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (editor.isEditing) "Edit task" else "New task",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close editor",
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (editor.filledFromVoice) {
                        MetadataChip(
                            text = "Filled from voice — review & save",
                            icon = CarpeDiemIcons.Mic,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }

                    OutlinedTextField(
                        value = editor.title,
                        onValueChange = onTitleChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(titleFocusRequester),
                        label = { Text("Task or chore") },
                        placeholder = { Text("e.g., Water plants, Take out trash") },
                        singleLine = true,
                        isError = titleErrorText != null,
                        supportingText = titleErrorText?.let { { Text(it) } },
                        trailingIcon = {
                            IconButton(
                                onClick = onStartVoice,
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                            ) {
                                Icon(
                                    imageVector = CarpeDiemIcons.Mic,
                                    contentDescription = "Dictate task by voice",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { onSave() }),
                    )

                    OutlinedTextField(
                        value = editor.notes,
                        onValueChange = onNotesChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Notes (optional)") },
                        placeholder = { Text("Helpful details or checklist notes") },
                        minLines = 2,
                        maxLines = 4,
                        isError = notesErrorText != null,
                        supportingText = notesErrorText?.let { { Text(it) } },
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                        ),
                    )

                    // Date selector
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (editor.recurrenceMode == RecurrenceMode.NONE) "Scheduled date" else "Starts on",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            IconButton(
                                onClick = { onDateChange(editor.scheduledDate.minus(1, DateTimeUnit.DAY)) },
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                    contentDescription = "Previous day",
                                )
                            }
                            Text(
                                text = formatFullDate(editor.scheduledDate),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            IconButton(
                                onClick = { onDateChange(editor.scheduledDate.plus(1, DateTimeUnit.DAY)) },
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = "Next day",
                                )
                            }
                        }
                        val tomorrow = today.plus(1, DateTimeUnit.DAY)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = editor.scheduledDate == today,
                                onClick = { onDateChange(today) },
                                label = { Text("Today") },
                            )
                            FilterChip(
                                selected = editor.scheduledDate == tomorrow,
                                onClick = { onDateChange(tomorrow) },
                                label = { Text("Tomorrow") },
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Recurrence selector
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Repeat",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilterChip(
                                selected = editor.recurrenceMode == RecurrenceMode.NONE,
                                onClick = { onRecurrenceModeChange(RecurrenceMode.NONE) },
                                label = { Text("One-time") },
                            )
                            FilterChip(
                                selected = editor.recurrenceMode == RecurrenceMode.DAILY,
                                onClick = { onRecurrenceModeChange(RecurrenceMode.DAILY) },
                                label = { Text("Daily") },
                            )
                            FilterChip(
                                selected = editor.recurrenceMode == RecurrenceMode.WEEKLY,
                                onClick = { onRecurrenceModeChange(RecurrenceMode.WEEKLY) },
                                label = { Text("Weekly") },
                            )
                        }

                        if (editor.recurrenceMode == RecurrenceMode.WEEKLY) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                for (day in IsoWeekdaysOrdered) {
                                    val selected = day in editor.selectedWeekdays
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .semantics {
                                                contentDescription = formatFullWeekday(day)
                                            }
                                            .clickable { onToggleWeekday(day) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerLow
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outlineVariant
                                            },
                                        ),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = formatSingleLetterWeekday(day),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.onPrimary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                            if (recurrenceErrorText != null) {
                                Text(
                                    text = recurrenceErrorText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Reminder selector
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Reminder",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = if (editor.reminderEnabled) {
                                        "Alert at ${formatTime(editor.reminderTime)}"
                                    } else {
                                        "Off"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = editor.reminderEnabled,
                                onCheckedChange = onReminderEnabledChange,
                            )
                        }

                        if (editor.reminderEnabled) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    OutlinedButton(
                                        onClick = { onReminderTimeChange(shiftTime(editor.reminderTime, -60)) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                    ) { Text("-1h") }
                                    OutlinedButton(
                                        onClick = { onReminderTimeChange(shiftTime(editor.reminderTime, -15)) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                    ) { Text("-15m") }
                                }

                                Text(
                                    text = formatTime(editor.reminderTime),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )

                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    OutlinedButton(
                                        onClick = { onReminderTimeChange(shiftTime(editor.reminderTime, 15)) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                    ) { Text("+15m") }
                                    OutlinedButton(
                                        onClick = { onReminderTimeChange(shiftTime(editor.reminderTime, 60)) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                    ) { Text("+1h") }
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                for (preset in ReminderPresets) {
                                    FilterChip(
                                        selected = editor.reminderTime == preset,
                                        onClick = { onReminderTimeChange(preset) },
                                        label = { Text(formatTime(preset)) },
                                    )
                                }
                            }

                            if (!reminderCapabilityNote.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Info,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = reminderCapabilityNote,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (editor.isEditing && onDelete != null) {
                        TextButton(
                            onClick = onDelete,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = MaterialTheme.colorScheme.error,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Delete")
                        }
                    } else {
                        Spacer(Modifier.width(1.dp))
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = onSave,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Save")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RecurringDeleteConfirmDialog(
    task: Task,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete recurring chore?") },
        text = {
            Text(
                "\"${task.title}\" repeats on a schedule. Deleting it removes all future occurrences and cancels its reminder.",
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
            ) {
                Text("Delete series")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RescheduleTaskDialog(
    task: Task,
    today: LocalDate,
    weekDays: List<DaySchedule>,
    onSelectDate: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val tomorrow = today.plus(1, DateTimeUnit.DAY)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reschedule \"${task.title}\"") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Currently on ${formatShortDueDate(task.scheduledDate)}. Pick a new day:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = task.scheduledDate == today,
                        onClick = { onSelectDate(today) },
                        label = { Text("Today") },
                    )
                    FilterChip(
                        selected = task.scheduledDate == tomorrow,
                        onClick = { onSelectDate(tomorrow) },
                        label = { Text("Tomorrow") },
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (day in weekDays) {
                        FilterChip(
                            selected = task.scheduledDate == day.date,
                            onClick = { onSelectDate(day.date) },
                            label = { Text(formatShortDueDate(day.date)) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
    )
}

private fun shiftTime(time: LocalTime, deltaMinutes: Int): LocalTime {
    val totalMinutes = ((time.hour * 60 + time.minute + deltaMinutes) % (24 * 60) + (24 * 60)) % (24 * 60)
    return LocalTime(hour = totalMinutes / 60, minute = totalMinutes % 60)
}
