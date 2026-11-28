package com.carpediem.ui.today

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import com.carpediem.domain.model.TodayPlan
import com.carpediem.ui.components.OverdueOccurrenceCard
import com.carpediem.ui.components.TaskOccurrenceCard
import com.carpediem.ui.components.formatFullDate
import com.carpediem.ui.theme.CarpeDiemTheme
import kotlinx.datetime.LocalDate

@Composable
fun TodayScreen(
    todayPlan: TodayPlan,
    isCompletedExpanded: Boolean,
    onToggleCompletedExpanded: () -> Unit,
    onToggleComplete: (taskId: String, occurrenceDate: LocalDate) -> Unit,
    onSkipOverdue: (taskId: String, occurrenceDate: LocalDate) -> Unit,
    onMoveToToday: (taskId: String) -> Unit,
    onMoveToTomorrow: (taskId: String) -> Unit,
    onEditTask: (taskId: String) -> Unit,
    onDeleteTask: (taskId: String) -> Unit,
    onAddTask: () -> Unit,
    onPlanWeek: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = CarpeDiemTheme.extendedColors

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "header") {
                TodayHeaderCard(todayPlan = todayPlan)
            }

            if (todayPlan.hasOverdue) {
                item(key = "overdue-header") {
                    Spacer(Modifier.height(6.dp))
                    SectionHeaderRow(
                        title = "Overdue",
                        count = todayPlan.overdue.size,
                        accentColor = extended.overdueAccent,
                    )
                }
                items(
                    items = todayPlan.overdue,
                    key = { "overdue-${it.task.id}-${it.occurrenceDate}" },
                ) { occurrence ->
                    OverdueOccurrenceCard(
                        occurrence = occurrence,
                        onComplete = { onToggleComplete(occurrence.task.id, occurrence.occurrenceDate) },
                        onMoveToToday = { onMoveToToday(occurrence.task.id) },
                        onMoveToTomorrow = { onMoveToTomorrow(occurrence.task.id) },
                        onSkip = { onSkipOverdue(occurrence.task.id, occurrence.occurrenceDate) },
                        onEdit = { onEditTask(occurrence.task.id) },
                    )
                }
            }

            if (todayPlan.todayActive.isNotEmpty()) {
                item(key = "today-header") {
                    Spacer(Modifier.height(6.dp))
                    SectionHeaderRow(
                        title = "Today",
                        count = todayPlan.todayActive.size,
                        accentColor = MaterialTheme.colorScheme.primary,
                    )
                }
                items(
                    items = todayPlan.todayActive,
                    key = { "today-${it.task.id}-${it.occurrenceDate}" },
                ) { occurrence ->
                    TaskOccurrenceCard(
                        occurrence = occurrence,
                        onToggleComplete = { onToggleComplete(occurrence.task.id, occurrence.occurrenceDate) },
                        onEdit = { onEditTask(occurrence.task.id) },
                        onDelete = { onDeleteTask(occurrence.task.id) },
                    )
                }
            }

            if (todayPlan.isAllClear) {
                item(key = "empty-state") {
                    Spacer(Modifier.height(8.dp))
                    TodayEmptyStateCard(
                        completedCount = todayPlan.completedCount,
                        onAddTask = onAddTask,
                        onPlanWeek = onPlanWeek,
                    )
                }
            }

            if (todayPlan.completedToday.isNotEmpty()) {
                item(key = "completed-header") {
                    Spacer(Modifier.height(6.dp))
                    CompletedSectionHeader(
                        count = todayPlan.completedToday.size,
                        expanded = isCompletedExpanded,
                        onToggle = onToggleCompletedExpanded,
                    )
                }
                if (isCompletedExpanded) {
                    items(
                        items = todayPlan.completedToday,
                        key = { "completed-${it.task.id}-${it.occurrenceDate}" },
                    ) { occurrence ->
                        TaskOccurrenceCard(
                            occurrence = occurrence,
                            onToggleComplete = { onToggleComplete(occurrence.task.id, occurrence.occurrenceDate) },
                            onEdit = { onEditTask(occurrence.task.id) },
                            onDelete = { onDeleteTask(occurrence.task.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayHeaderCard(
    todayPlan: TodayPlan,
) {
    val progress = if (todayPlan.totalCount > 0) {
        todayPlan.completedCount.toFloat() / todayPlan.totalCount.toFloat()
    } else {
        0f
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Text(
                text = "Today",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = formatFullDate(todayPlan.today),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (todayPlan.totalCount == 0) {
                        "No chores scheduled yet"
                    } else {
                        "${todayPlan.completedCount} of ${todayPlan.totalCount} done"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (todayPlan.totalCount > 0) {
                    val percent = ((progress * 100).toInt()).coerceIn(0, 100)
                    Text(
                        text = "$percent%",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (todayPlan.totalCount > 0) {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.primaryContainer,
                    strokeCap = StrokeCap.Round,
                )
            }
        }
    }
}

@Composable
private fun SectionHeaderRow(
    title: String,
    count: Int,
    accentColor: androidx.compose.ui.graphics.Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = accentColor,
        )
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = accentColor.copy(alpha = 0.14f),
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = accentColor,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun CompletedSectionHeader(
    count: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onToggle),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "Completed today ($count)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                contentDescription = if (expanded) "Collapse completed tasks" else "Expand completed tasks",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TodayEmptyStateCard(
    completedCount: Int,
    onAddTask: () -> Unit,
    onPlanWeek: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp),
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = if (completedCount > 0) {
                    "All caught up for today"
                } else {
                    "Your day is clear"
                },
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (completedCount > 0) {
                    "You finished everything on your list. Add something new or look ahead to the rest of the week."
                } else {
                    "Capture a quick task or set up your recurring chores so nothing slips through the cracks."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(18.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onAddTask,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Add task")
                }
                OutlinedButton(
                    onClick = onPlanWeek,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DateRange,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Plan week")
                }
            }
        }
    }
}
