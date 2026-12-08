package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ExamUnit
import com.example.data.StudyTask
import com.example.data.daysUntilIsoDate
import com.example.data.formatIsoDateFromMillis
import com.example.data.isValidIsoDateInput
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.CoralBright
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoAccent
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.WarmAmber
import java.util.Calendar

private val EXAM_CATEGORY_PRESETS = listOf("CAT 1", "CAT 2", "Semester Exam", "Model Exam", "Lab Internal")

@Composable
fun ExamPlannerScreen(
    examUnits: List<ExamUnit>,
    tasks: List<StudyTask>,
    onSaveUnit: (
        existingId: String?,
        category: String,
        subject: String,
        unitNumber: Int,
        unitTitle: String,
        examDate: String,
        topics: String,
        status: String,
        onDone: () -> Unit
    ) -> Unit,
    onCycleUnitStatus: (ExamUnit) -> Unit,
    onDeleteUnit: (String) -> Unit,
    onSaveTask: (
        existingId: String?,
        title: String,
        subject: String,
        unitTitle: String,
        examCategory: String,
        dueDate: String,
        priority: String,
        completed: Boolean,
        onDone: () -> Unit
    ) -> Unit,
    onToggleTask: (StudyTask) -> Unit,
    onDeleteTask: (String) -> Unit
) {
    var activeSegment by remember { mutableIntStateOf(0) } // 0 = Syllabus & Exams, 1 = Study Tasks
    var selectedCategory by remember { mutableStateOf("All") }
    var taskFilter by remember { mutableStateOf("all") } // all, pending, completed

    var editingUnit by remember { mutableStateOf<ExamUnit?>(null) }
    var showUnitDialog by remember { mutableStateOf(false) }

    var editingTask by remember { mutableStateOf<StudyTask?>(null) }
    var showTaskDialog by remember { mutableStateOf(false) }

    val categories = remember(examUnits) {
        listOf("All") + examUnits.map { it.examCategory }.filter { it.isNotBlank() }.distinct()
    }
    val upcomingExams = remember(examUnits) {
        examUnits.mapNotNull { u ->
            val days = daysUntilIsoDate(u.examDate)
            if (days != null && days >= 0) u to days else null
        }.sortedBy { it.second }
    }

    val filteredUnits = remember(examUnits, selectedCategory) {
        if (selectedCategory == "All") examUnits
        else examUnits.filter { it.examCategory.equals(selectedCategory, ignoreCase = true) }
    }

    val filteredTasks = remember(tasks, taskFilter) {
        when (taskFilter) {
            "pending" -> tasks.filter { !it.completed }
            "completed" -> tasks.filter { it.completed }
            else -> tasks
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Upcoming Exam Countdowns Strip
            if (upcomingExams.isNotEmpty()) {
                item {
                    Text(
                        text = "Upcoming Exam Countdowns",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(upcomingExams.take(6), key = { it.first.id }) { (unit, daysLeft) ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.width(178.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = unit.examCategory.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF94A3B8)
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = if (daysLeft <= 3) CoralBright else IndigoAccent
                                        ) {
                                            Text(
                                                text = if (daysLeft == 0) "TODAY" else "D-$daysLeft",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = unit.subjectName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Unit ${unit.unitNumber}: ${unit.unitTitle}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFCBD5E1),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = unit.examDate,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = WarmAmber
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Segmented Switcher
            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = activeSegment == 0,
                        onClick = { activeSegment = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier.testTag("planner_units_tab")
                    ) {
                        Text("Exams & Units (${examUnits.size})")
                    }
                    SegmentedButton(
                        selected = activeSegment == 1,
                        onClick = { activeSegment = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier.testTag("planner_tasks_tab")
                    ) {
                        Text("Study Tasks (${tasks.count { !it.completed }} left)")
                    }
                }
            }

            if (activeSegment == 0) {
                if (categories.size > 1) {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(categories) { cat ->
                                FilterChip(
                                    selected = selectedCategory == cat,
                                    onClick = { selectedCategory = cat },
                                    label = { Text(cat) }
                                )
                            }
                        }
                    }
                }

                if (filteredUnits.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.CalendarMonth,
                            title = "Plan your CAT & Semester Syllabus",
                            subtitle = "Add your exam categories (CAT 1, CAT 2, Semester Exams), subjects, syllabus units, and exam dates to track real countdowns.",
                            actionLabel = "Add Syllabus Unit",
                            onAction = {
                                editingUnit = null
                                showUnitDialog = true
                            },
                            actionTag = "empty_add_unit_button"
                        )
                    }
                } else {
                    items(filteredUnits, key = { it.id }) { unit ->
                        ExamUnitCard(
                            unit = unit,
                            onCycleStatus = { onCycleUnitStatus(unit) },
                            onEdit = {
                                editingUnit = unit
                                showUnitDialog = true
                            },
                            onDelete = { onDeleteUnit(unit.id) }
                        )
                    }
                }
            } else {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "all" to "All (${tasks.size})",
                            "pending" to "Pending (${tasks.count { !it.completed }})",
                            "completed" to "Done (${tasks.count { it.completed }})"
                        ).forEach { (key, label) ->
                            item {
                                FilterChip(
                                    selected = taskFilter == key,
                                    onClick = { taskFilter = key },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                }

                if (filteredTasks.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.TaskAlt,
                            title = if (tasks.isEmpty()) "No study tasks yet" else "No tasks in this filter",
                            subtitle = "Break down your exam preparation into daily achievable study tasks linked to your subjects.",
                            actionLabel = if (tasks.isEmpty()) "Add Study Task" else null,
                            onAction = if (tasks.isEmpty()) {
                                {
                                    editingTask = null
                                    showTaskDialog = true
                                }
                            } else null,
                            actionTag = "empty_add_task_button"
                        )
                    }
                } else {
                    items(filteredTasks, key = { it.id }) { task ->
                        StudyTaskCard(
                            task = task,
                            onToggle = { onToggleTask(task) },
                            onEdit = {
                                editingTask = task
                                showTaskDialog = true
                            },
                            onDelete = { onDeleteTask(task.id) }
                        )
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                if (activeSegment == 0) {
                    editingUnit = null
                    showUnitDialog = true
                } else {
                    editingTask = null
                    showTaskDialog = true
                }
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp)
                .testTag(if (activeSegment == 0) "add_unit_fab" else "add_task_fab")
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = if (activeSegment == 0) "Add exam syllabus unit" else "Add study task"
            )
        }
    }

    if (showUnitDialog) {
        ExamUnitEditorDialog(
            initial = editingUnit,
            onDismiss = { showUnitDialog = false },
            onSave = { cat, subj, num, title, date, topics, status ->
                onSaveUnit(editingUnit?.id, cat, subj, num, title, date, topics, status) {
                    showUnitDialog = false
                }
            }
        )
    }

    if (showTaskDialog) {
        StudyTaskEditorDialog(
            initial = editingTask,
            examUnits = examUnits,
            onDismiss = { showTaskDialog = false },
            onSave = { title, subj, unitTitle, category, dueDate, priority ->
                onSaveTask(
                    editingTask?.id,
                    title,
                    subj,
                    unitTitle,
                    category,
                    dueDate,
                    priority,
                    editingTask?.completed ?: false
                ) {
                    showTaskDialog = false
                }
            }
        )
    }
}

@Composable
private fun ExamUnitCard(
    unit: ExamUnit,
    onCycleStatus: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val (statusLabel, statusColor) = when (unit.status) {
        "completed" -> "Completed" to EmeraldSuccess
        "in_progress" -> "In Progress" to WarmAmber
        else -> "Not Started" to MaterialTheme.colorScheme.onSurfaceVariant
    }
    val days = daysUntilIsoDate(unit.examDate)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = unit.examCategory,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    if (days != null) {
                        Text(
                            text = when {
                                days < 0 -> "Past (${unit.examDate})"
                                days == 0 -> "Exam Today!"
                                else -> "In $days days (${unit.examDate})"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (days in 0..5) CoralBright else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit unit", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete unit",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Text(
                text = "${unit.subjectName} — Unit ${unit.unitNumber}: ${unit.unitTitle}",
                style = MaterialTheme.typography.titleMedium
            )
            if (unit.syllabusTopics.isNotBlank()) {
                Text(
                    text = unit.syllabusTopics,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = statusColor.copy(alpha = 0.14f),
                modifier = Modifier
                    .clickable(onClick = onCycleStatus)
                    .testTag("cycle_unit_status_${unit.id}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (unit.status == "completed") Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = "Toggle syllabus status",
                        tint = statusColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "$statusLabel · Tap to update",
                        style = MaterialTheme.typography.labelMedium,
                        color = statusColor
                    )
                }
            }
        }
    }
}

@Composable
private fun StudyTaskCard(
    task: StudyTask,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val priorityColor = when (task.priority) {
        "high" -> CoralBright
        "medium" -> WarmAmber
        else -> EmeraldSuccess
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = task.completed,
                onCheckedChange = { onToggle() },
                modifier = Modifier.testTag("task_checkbox_${task.id}")
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (task.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = buildString {
                            append(task.subjectName)
                            if (task.unitTitle.isNotBlank()) append(" · ${task.unitTitle}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = priorityColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = task.priority.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = priorityColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                if (task.dueDate.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(top = 3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Due ${task.dueDate}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Rounded.Edit, contentDescription = "Edit task", modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete task",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExamUnitEditorDialog(
    initial: ExamUnit?,
    onDismiss: () -> Unit,
    onSave: (String, String, Int, String, String, String, String) -> Unit
) {
    var category by remember { mutableStateOf(initial?.examCategory ?: "CAT 1") }
    var subject by remember { mutableStateOf(initial?.subjectName.orEmpty()) }
    var unitNumberText by remember { mutableStateOf((initial?.unitNumber ?: 1).toString()) }
    var unitTitle by remember { mutableStateOf(initial?.unitTitle.orEmpty()) }
    var examDate by remember { mutableStateOf(initial?.examDate.orEmpty()) }
    var topics by remember { mutableStateOf(initial?.syllabusTopics.orEmpty()) }
    var status by remember { mutableStateOf(initial?.status ?: "not_started") }

    val dateValid = isValidIsoDateInput(examDate.trim())
    val unitNum = unitNumberText.toIntOrNull()?.coerceIn(1, 20) ?: 1

    fun dateOffsetDays(days: Int): String {
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, days) }
        return formatIsoDateFromMillis(cal.timeInMillis)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Exam & Syllabus Unit" else "Edit Syllabus Unit") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it.take(50) },
                    label = { Text("Exam Category *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EXAM_CATEGORY_PRESETS.forEach { preset ->
                        FilterChip(
                            selected = category == preset,
                            onClick = { category = preset },
                            label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it.take(80) },
                    label = { Text("Subject Name *") },
                    placeholder = { Text("e.g., Operating Systems, Organic Chemistry") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = unitNumberText,
                        onValueChange = { unitNumberText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Unit #") },
                        singleLine = true,
                        modifier = Modifier.width(84.dp)
                    )
                    OutlinedTextField(
                        value = unitTitle,
                        onValueChange = { unitTitle = it.take(120) },
                        label = { Text("Unit Title *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = examDate,
                    onValueChange = { examDate = it.take(10) },
                    label = { Text("Exam Date (YYYY-MM-DD)") },
                    placeholder = { Text("2026-12-20") },
                    isError = !dateValid,
                    supportingText = if (!dateValid) {
                        { Text("Use YYYY-MM-DD format or leave blank") }
                    } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AssistChip(onClick = { examDate = dateOffsetDays(7) }, label = { Text("+7d") })
                    AssistChip(onClick = { examDate = dateOffsetDays(14) }, label = { Text("+14d") })
                    AssistChip(onClick = { examDate = dateOffsetDays(30) }, label = { Text("+30d") })
                }
                OutlinedTextField(
                    value = topics,
                    onValueChange = { topics = it.take(1500) },
                    label = { Text("Key Syllabus Topics") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("not_started" to "Not Started", "in_progress" to "Studying", "completed" to "Done")
                        .forEach { (k, lbl) ->
                            FilterChip(
                                selected = status == k,
                                onClick = { status = k },
                                label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(category, subject, unitNum, unitTitle, examDate.trim(), topics, status)
                },
                enabled = category.isNotBlank() && subject.isNotBlank() && unitTitle.isNotBlank() && dateValid,
                modifier = Modifier.testTag("save_unit_dialog_button")
            ) {
                Text("Save Unit")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun StudyTaskEditorDialog(
    initial: StudyTask?,
    examUnits: List<ExamUnit>,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var subject by remember { mutableStateOf(initial?.subjectName ?: examUnits.firstOrNull()?.subjectName.orEmpty()) }
    var unitTitle by remember { mutableStateOf(initial?.unitTitle ?: examUnits.firstOrNull()?.unitTitle.orEmpty()) }
    var examCategory by remember { mutableStateOf(initial?.examCategory ?: examUnits.firstOrNull()?.examCategory ?: "CAT 1") }
    var dueDate by remember { mutableStateOf(initial?.dueDate.orEmpty()) }
    var priority by remember { mutableStateOf(initial?.priority ?: "medium") }

    val dateValid = isValidIsoDateInput(dueDate.trim())

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Study Task" else "Edit Study Task") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(140) },
                    label = { Text("Task Title *") },
                    placeholder = { Text("e.g., Revise Unit 2 derivations & solve PYQs") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it.take(80) },
                    label = { Text("Subject *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = unitTitle,
                    onValueChange = { unitTitle = it.take(120) },
                    label = { Text("Unit (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dueDate,
                    onValueChange = { dueDate = it.take(10) },
                    label = { Text("Due Date (YYYY-MM-DD)") },
                    isError = !dateValid,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("low" to "Low", "medium" to "Medium", "high" to "High").forEach { (k, lbl) ->
                        FilterChip(
                            selected = priority == k,
                            onClick = { priority = k },
                            label = { Text(lbl) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, subject, unitTitle, examCategory, dueDate.trim(), priority) },
                enabled = title.isNotBlank() && subject.isNotBlank() && dateValid,
                modifier = Modifier.testTag("save_task_dialog_button")
            ) {
                Text("Save Task")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
