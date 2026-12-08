package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AiQuotaType
import com.example.data.ExamUnit
import com.example.data.StudentProfile
import com.example.data.StudyNote
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.QuotaPillBar
import com.example.ui.theme.CoralBright
import com.example.ui.theme.IndigoAccent
import com.example.ui.theme.IndigoBright
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MidnightNavy

@Composable
fun NotesVaultScreen(
    profile: StudentProfile?,
    notes: List<StudyNote>,
    examUnits: List<ExamUnit>,
    isGeneratingSummary: Boolean,
    onSaveNote: (
        existingId: String?,
        subject: String,
        unit: String,
        title: String,
        content: String,
        formulas: String,
        noteType: String,
        onDone: () -> Unit
    ) -> Unit,
    onDeleteNote: (String) -> Unit,
    onGenerateAiSummary: (subject: String, unit: String, topics: String) -> Unit,
    onUpgradeClick: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedSubject by remember { mutableStateOf("All") }
    var selectedType by remember { mutableStateOf("all") }

    var editingNote by remember { mutableStateOf<StudyNote?>(null) }
    var showNoteEditor by remember { mutableStateOf(false) }
    var viewingNote by remember { mutableStateOf<StudyNote?>(null) }
    var showAiSummaryDialog by remember { mutableStateOf(false) }

    val subjects = remember(notes) {
        listOf("All") + notes.map { it.subjectName.trim() }.filter { it.isNotBlank() }.distinct().sorted()
    }

    val filteredNotes = remember(notes, searchQuery, selectedSubject, selectedType) {
        val q = searchQuery.trim().lowercase()
        notes.filter { note ->
            val matchSubject = selectedSubject == "All" || note.subjectName.equals(selectedSubject, ignoreCase = true)
            val matchType = selectedType == "all" || note.noteType == selectedType
            val matchSearch = q.isEmpty() ||
                note.title.lowercase().contains(q) ||
                note.subjectName.lowercase().contains(q) ||
                note.unitTitle.lowercase().contains(q) ||
                note.content.lowercase().contains(q) ||
                note.keyFormulas.lowercase().contains(q)
            matchSubject && matchType && matchSearch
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
            item {
                QuotaPillBar(
                    profile = profile,
                    quotaType = AiQuotaType.SUMMARY,
                    onUpgradeClick = onUpgradeClick
                )
            }

            // Generate AI Unit Summary CTA Card
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "AI Unit Revision Summary",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                            Text(
                                text = "Turn any syllabus unit into exam-ready notes + key formulas.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFCBD5E1)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Button(
                            onClick = { showAiSummaryDialog = true },
                            enabled = !isGeneratingSummary,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CoralBright,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("generate_ai_summary_button")
                        ) {
                            if (isGeneratingSummary) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Generate")
                            }
                        }
                    }
                }
            }

            // Search bar
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    placeholder = { Text("Search notes, units, or formulas...") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("notes_search_input")
                )
            }

            // Subject & Type Filters
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (subjects.size > 1) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(subjects) { subj ->
                                FilterChip(
                                    selected = selectedSubject == subj,
                                    onClick = { selectedSubject = subj },
                                    label = { Text(subj) }
                                )
                            }
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "all" to "All Notes",
                            "personal" to "Personal",
                            "ai_summary" to "AI Summaries",
                            "ai_tutor" to "AI Tutor Saves"
                        ).forEach { (key, label) ->
                            item {
                                FilterChip(
                                    selected = selectedType == key,
                                    onClick = { selectedType = key },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                }
            }

            if (filteredNotes.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.MenuBook,
                        title = if (notes.isEmpty()) "Your Notes Vault is empty" else "No matching notes found",
                        subtitle = if (notes.isEmpty()) {
                            "Create your first personal study note or let Clavio AI generate a structured unit summary with key formulas."
                        } else {
                            "Try clearing your search filter or switching subjects."
                        },
                        actionLabel = if (notes.isEmpty()) "Add First Note" else null,
                        onAction = if (notes.isEmpty()) {
                            {
                                editingNote = null
                                showNoteEditor = true
                            }
                        } else null,
                        actionTag = "empty_add_note_button"
                    )
                }
            } else {
                items(filteredNotes, key = { it.id }) { note ->
                    NoteVaultCard(
                        note = note,
                        onOpenRevision = { viewingNote = note },
                        onEdit = {
                            editingNote = note
                            showNoteEditor = true
                        },
                        onDelete = { onDeleteNote(note.id) }
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingNote = null
                showNoteEditor = true
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp)
                .testTag("add_note_fab")
        ) {
            Icon(imageVector = Icons.Rounded.Add, contentDescription = "Add personal note")
        }
    }

    // Quick Revision View Dialog
    viewingNote?.let { note ->
        AlertDialog(
            onDismissRequest = { viewingNote = null },
            title = {
                Column {
                    Text(
                        text = "${note.subjectName} · ${note.unitTitle}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(text = note.title, style = MaterialTheme.typography.titleLarge)
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = note.content,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (note.keyFormulas.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MidnightNavy,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Functions,
                                        contentDescription = null,
                                        tint = CoralBright,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "KEY FORMULAS & DEFINITIONS",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = CoralBright
                                    )
                                }
                                Text(
                                    text = note.keyFormulas,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = Color(0xFFE2E8F0)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewingNote = null }) {
                    Text("Done Revising")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        editingNote = note
                        viewingNote = null
                        showNoteEditor = true
                    }
                ) {
                    Text("Edit")
                }
            }
        )
    }

    // Add / Edit Note Dialog
    if (showNoteEditor) {
        NoteEditorDialog(
            initial = editingNote,
            examUnits = examUnits,
            onDismiss = { showNoteEditor = false },
            onSave = { subj, unit, title, content, formulas, type ->
                onSaveNote(editingNote?.id, subj, unit, title, content, formulas, type) {
                    showNoteEditor = false
                }
            }
        )
    }

    // Generate AI Summary Dialog
    if (showAiSummaryDialog) {
        AiSummaryRequestDialog(
            examUnits = examUnits,
            onDismiss = { showAiSummaryDialog = false },
            onGenerate = { subj, unit, topics ->
                showAiSummaryDialog = false
                onGenerateAiSummary(subj, unit, topics)
            }
        )
    }
}

@Composable
private fun NoteVaultCard(
    note: StudyNote,
    onOpenRevision: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val badgeLabel = when (note.noteType) {
        "ai_summary" -> "AI SUMMARY"
        "ai_tutor" -> "AI TUTOR"
        else -> "PERSONAL"
    }
    val badgeColor = when (note.noteType) {
        "ai_summary" -> IndigoAccent
        "ai_tutor" -> CoralBright
        else -> MaterialTheme.colorScheme.tertiary
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenRevision)
            .testTag("note_card_${note.id}")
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
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = badgeColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = badgeColor,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = "${note.subjectName} · ${note.unitTitle}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit note",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete note",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Text(
                text = note.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = note.content,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            if (note.keyFormulas.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                            RoundedCornerShape(10.dp)
                        )
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Functions,
                        contentDescription = null,
                        tint = IndigoBright,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = note.keyFormulas,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun NoteEditorDialog(
    initial: StudyNote?,
    examUnits: List<ExamUnit>,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String) -> Unit
) {
    var subject by remember { mutableStateOf(initial?.subjectName ?: examUnits.firstOrNull()?.subjectName.orEmpty()) }
    var unit by remember { mutableStateOf(initial?.unitTitle ?: examUnits.firstOrNull()?.unitTitle.orEmpty()) }
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var content by remember { mutableStateOf(initial?.content.orEmpty()) }
    var formulas by remember { mutableStateOf(initial?.keyFormulas.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New Study Note" else "Edit Study Note") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it.take(80) },
                    label = { Text("Subject *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = unit,
                    onValueChange = { unit = it.take(120) },
                    label = { Text("Syllabus Unit *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(140) },
                    label = { Text("Note Heading *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it.take(15000) },
                    label = { Text("Notes / Explanation *") },
                    minLines = 4,
                    maxLines = 7,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = formulas,
                    onValueChange = { formulas = it.take(4000) },
                    label = { Text("Key Formulas / Definitions (optional)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(subject, unit, title, content, formulas, initial?.noteType ?: "personal")
                },
                enabled = subject.isNotBlank() && unit.isNotBlank() && title.isNotBlank() && content.isNotBlank(),
                modifier = Modifier.testTag("save_note_dialog_button")
            ) {
                Text("Save Note")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun AiSummaryRequestDialog(
    examUnits: List<ExamUnit>,
    onDismiss: () -> Unit,
    onGenerate: (String, String, String) -> Unit
) {
    var selectedUnitId by remember { mutableStateOf(examUnits.firstOrNull()?.id) }
    val selectedUnit = examUnits.firstOrNull { it.id == selectedUnitId }
    var subject by remember(selectedUnit) { mutableStateOf(selectedUnit?.subjectName.orEmpty()) }
    var unitTitle by remember(selectedUnit) { mutableStateOf(selectedUnit?.unitTitle.orEmpty()) }
    var topics by remember(selectedUnit) { mutableStateOf(selectedUnit?.syllabusTopics.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Generate AI Unit Summary") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (examUnits.isNotEmpty()) {
                    Text(
                        text = "Pick a planned unit or type custom details:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(examUnits, key = { it.id }) { u ->
                            FilterChip(
                                selected = selectedUnitId == u.id,
                                onClick = { selectedUnitId = u.id },
                                label = { Text("${u.subjectName} · U${u.unitNumber}") }
                            )
                        }
                    }
                }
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
                    label = { Text("Unit Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = topics,
                    onValueChange = { topics = it.take(1000) },
                    label = { Text("Key Topics (optional)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onGenerate(subject, unitTitle, topics) },
                enabled = subject.isNotBlank() && unitTitle.isNotBlank(),
                modifier = Modifier.testTag("confirm_generate_summary_button")
            ) {
                Text("Generate & Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
