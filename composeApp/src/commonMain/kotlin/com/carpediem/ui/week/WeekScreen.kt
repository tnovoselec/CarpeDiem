package com.carpediem.ui.week

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.carpediem.domain.model.DaySchedule
import com.carpediem.domain.model.WeekPlan
import com.carpediem.ui.components.TaskOccurrenceCard
import com.carpediem.ui.components.formatFullDate
import com.carpediem.ui.components.formatShortWeekday
import com.carpediem.ui.components.formatWeekRange
import kotlinx.datetime.LocalDate

@Composable
fun WeekScreen(
    weekPlan: WeekPlan,
    selectedDate: LocalDate,
    isWideLayout: Boolean,
    onPreviousWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onJumpToThisWeek: () -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onAddTaskForDate: (LocalDate) -> Unit,
    onToggleComplete: (taskId: String, occurrenceDate: LocalDate) -> Unit,
    onEditTask: (taskId: String) -> Unit,
    onRescheduleTask: (taskId: String) -> Unit,
    onDeleteTask: (taskId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedSchedule = weekPlan.days.firstOrNull { it.date == selectedDate }
        ?: weekPlan.days.first()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        WeekNavigationHeader(
            weekPlan = weekPlan,
            selectedDate = selectedDate,
            onPreviousWeek = onPreviousWeek,
            onNextWeek = onNextWeek,
            onJumpToThisWeek = onJumpToThisWeek,
        )

        Spacer(Modifier.height(12.dp))

        if (isWideLayout) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 1120.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                LazyColumn(
                    modifier = Modifier
                        .weight(0.44f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    items(items = weekPlan.days, key = { it.date.toString() }) { day ->
                        WideDayOverviewCard(
                            schedule = day,
                            selected = day.date == selectedSchedule.date,
                            onClick = { onSelectDate(day.date) },
                        )
                    }
                }

                SelectedDayDetailPane(
                    schedule = selectedSchedule,
                    onAddTaskForDate = { onAddTaskForDate(selectedSchedule.date) },
                    onToggleComplete = onToggleComplete,
                    onEditTask = onEditTask,
                    onRescheduleTask = onRescheduleTask,
                    onDeleteTask = onDeleteTask,
                    modifier = Modifier
                        .weight(0.56f)
                        .fillMaxHeight(),
                )
            }
        } else {
            CompactWeekStrip(
                days = weekPlan.days,
                selectedDate = selectedSchedule.date,
                onSelectDate = onSelectDate,
            )

            Spacer(Modifier.height(14.dp))

            SelectedDayDetailPane(
                schedule = selectedSchedule,
                onAddTaskForDate = { onAddTaskForDate(selectedSchedule.date) },
                onToggleComplete = onToggleComplete,
                onEditTask = onEditTask,
                onRescheduleTask = onRescheduleTask,
                onDeleteTask = onDeleteTask,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
        }
    }
}

@Composable
private fun WeekNavigationHeader(
    weekPlan: WeekPlan,
    selectedDate: LocalDate,
    onPreviousWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onJumpToThisWeek: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Week",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = formatWeekRange(weekPlan.weekStart, weekPlan.weekEnd),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (!weekPlan.isCurrentWeek || selectedDate != weekPlan.today) {
                OutlinedButton(
                    onClick = onJumpToThisWeek,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = "This Week",
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
            IconButton(
                onClick = onPreviousWeek,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "Previous week",
                )
            }
            IconButton(
                onClick = onNextWeek,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Next week",
                )
            }
        }
    }
}

@Composable
private fun CompactWeekStrip(
    days: List<DaySchedule>,
    selectedDate: LocalDate,
    onSelectDate: (LocalDate) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        for (day in days) {
            val isSelected = day.date == selectedDate
            val containerColor = when {
                isSelected -> MaterialTheme.colorScheme.primary
                day.isToday -> MaterialTheme.colorScheme.primaryContainer
                else -> MaterialTheme.colorScheme.surfaceContainerLow
            }
            val contentColor = when {
                isSelected -> MaterialTheme.colorScheme.onPrimary
                day.isToday -> MaterialTheme.colorScheme.onPrimaryContainer
                else -> MaterialTheme.colorScheme.onSurface
            }

            Surface(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 76.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectDate(day.date) },
                shape = RoundedCornerShape(14.dp),
                color = containerColor,
                border = if (day.isToday && !isSelected) {
                    BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                } else {
                    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isSelected) 0f else 1f))
                },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp, horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = formatShortWeekday(day.date.dayOfWeek),
                        style = MaterialTheme.typography.labelSmall,
                        color = contentColor.copy(alpha = if (isSelected) 0.9f else 0.75f),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = day.date.day.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = if (isSelected || day.isToday) FontWeight.Bold else FontWeight.Medium,
                        color = contentColor,
                    )
                    Spacer(Modifier.height(4.dp))
                    if (day.totalCount > 0) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.22f)
                                    } else {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    },
                                )
                                .padding(horizontal = 6.dp, vertical = 1.dp),
                        ) {
                            Text(
                                text = day.totalCount.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) contentColor else MaterialTheme.colorScheme.primary,
                            )
                        }
                    } else {
                        Spacer(Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun WideDayOverviewCard(
    schedule: DaySchedule,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val containerColor = when {
        selected -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surface
    }
    val border = when {
        selected -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        schedule.isToday -> BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
        else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = border,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = formatFullDate(schedule.date),
                        style = MaterialTheme.typography.titleSmall,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    )
                    if (schedule.isToday) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primary,
                        ) {
                            Text(
                                text = "Today",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }
                }

                Text(
                    text = when {
                        schedule.totalCount == 0 -> "Free"
                        schedule.completedCount == schedule.totalCount -> "${schedule.totalCount} done"
                        else -> "${schedule.activeCount} active · ${schedule.totalCount} total"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }

            if (schedule.occurrences.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                val previewTitles = schedule.occurrences.take(2).joinToString(" · ") { it.task.title }
                val suffix = if (schedule.occurrences.size > 2) " +${schedule.occurrences.size - 2} more" else ""
                Text(
                    text = "$previewTitles$suffix",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SelectedDayDetailPane(
    schedule: DaySchedule,
    onAddTaskForDate: () -> Unit,
    onToggleComplete: (taskId: String, occurrenceDate: LocalDate) -> Unit,
    onEditTask: (taskId: String) -> Unit,
    onRescheduleTask: (taskId: String) -> Unit,
    onDeleteTask: (taskId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = formatFullDate(schedule.date),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (schedule.totalCount == 0) {
                            "Nothing planned"
                        } else {
                            "${schedule.completedCount} of ${schedule.totalCount} completed"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                FilledTonalButton(
                    onClick = onAddTaskForDate,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Add")
                }
            }

            Spacer(Modifier.height(12.dp))

            if (schedule.occurrences.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No tasks scheduled for this day.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 72.dp),
                ) {
                    items(
                        items = schedule.occurrences,
                        key = { "week-${it.task.id}-${it.occurrenceDate}" },
                    ) { occurrence ->
                        TaskOccurrenceCard(
                            occurrence = occurrence,
                            onToggleComplete = { onToggleComplete(occurrence.task.id, occurrence.occurrenceDate) },
                            onEdit = { onEditTask(occurrence.task.id) },
                            onDelete = { onDeleteTask(occurrence.task.id) },
                            onReschedule = { onRescheduleTask(occurrence.task.id) },
                        )
                    }
                }
            }
        }
    }
}
