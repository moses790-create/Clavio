package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AiQuotaType
import com.example.data.ExamUnit
import com.example.data.StudentProfile
import com.example.data.TutorChatMessage
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.QuotaPillBar
import com.example.ui.theme.CoralBright
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.MidnightNavy

private val TUTOR_QUICK_PROMPTS = listOf(
    "Explain key concepts in crisp 5-point exam format",
    "List important formulas & definitions for revision",
    "Write a structured 16-mark university exam answer",
    "Give 3 likely CAT exam short-answer questions & solutions"
)

@Composable
fun AiTutorScreen(
    profile: StudentProfile?,
    examUnits: List<ExamUnit>,
    messages: List<TutorChatMessage>,
    isLoading: Boolean,
    streamingText: String,
    errorMessage: String?,
    onAskTutor: (subject: String, unit: String, topics: String, question: String) -> Unit,
    onSaveMessageToNotes: (TutorChatMessage) -> Unit,
    onClearChat: () -> Unit,
    onUpgradeClick: () -> Unit
) {
    var selectedUnitId by remember { mutableStateOf<String?>(null) }
    val selectedUnit = remember(examUnits, selectedUnitId) {
        examUnits.firstOrNull { it.id == selectedUnitId }
    }
    var customSubject by remember { mutableStateOf("") }
    var customUnit by remember { mutableStateOf("") }
    var questionText by remember { mutableStateOf("") }

    val activeSubject = selectedUnit?.subjectName ?: customSubject.ifBlank { "General Subject" }
    val activeUnit = selectedUnit?.let { "Unit ${it.unitNumber}: ${it.unitTitle}" }
        ?: customUnit.ifBlank { "Core Unit" }
    val activeTopics = selectedUnit?.syllabusTopics.orEmpty()

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size, streamingText.length) {
        val totalItems = messages.size + (if (isLoading) 1 else 0)
        if (totalItems > 0) {
            listState.animateScrollToItem((totalItems - 1).coerceAtLeast(0))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        QuotaPillBar(
            profile = profile,
            quotaType = AiQuotaType.TUTOR,
            onUpgradeClick = onUpgradeClick
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Subject / Syllabus Unit Context Picker
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Study Context (Subject & Unit)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (messages.isNotEmpty()) {
                        IconButton(
                            onClick = onClearChat,
                            modifier = Modifier
                                .size(32.dp)
                                .testTag("clear_tutor_chat_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = "Clear conversation",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                if (examUnits.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            FilterChip(
                                selected = selectedUnitId == null,
                                onClick = { selectedUnitId = null },
                                label = { Text("Custom Topic") }
                            )
                        }
                        items(examUnits, key = { it.id }) { unit ->
                            FilterChip(
                                selected = selectedUnitId == unit.id,
                                onClick = { selectedUnitId = unit.id },
                                label = {
                                    Text("${unit.subjectName} · U${unit.unitNumber}")
                                }
                            )
                        }
                    }
                }

                if (selectedUnit == null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = customSubject,
                            onValueChange = { customSubject = it.take(80) },
                            label = { Text("Subject") },
                            placeholder = { Text("e.g., Data Structures") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tutor_subject_input")
                        )
                        OutlinedTextField(
                            value = customUnit,
                            onValueChange = { customUnit = it.take(100) },
                            label = { Text("Unit / Topic") },
                            placeholder = { Text("e.g., Unit 2 Trees") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tutor_unit_input")
                        )
                    }
                } else {
                    Text(
                        text = "${selectedUnit.examCategory} · ${selectedUnit.subjectName} — Unit ${selectedUnit.unitNumber}: ${selectedUnit.unitTitle}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Chat Feed
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (messages.isEmpty() && !isLoading) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.AutoAwesome,
                        title = "Ask Clavio AI Study Tutor",
                        subtitle = "Select a syllabus unit above or type any college subject doubt. Get concise, exam-ready explanations and save them straight to your Notes Vault."
                    )
                }
                item {
                    Text(
                        text = "Quick Exam Prompts",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(TUTOR_QUICK_PROMPTS) { prompt ->
                            AssistChip(
                                onClick = { questionText = prompt },
                                label = { Text(prompt, maxLines = 1) }
                            )
                        }
                    }
                }
            }

            items(messages, key = { it.id }) { msg ->
                TutorMessageBubble(
                    message = msg,
                    onSaveToVault = { onSaveMessageToNotes(msg) }
                )
            }

            if (isLoading) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    text = if (streamingText.isBlank()) "Clavio AI is thinking..." else "Clavio AI is writing...",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (streamingText.isNotBlank()) {
                                Text(
                                    text = streamingText,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }
            }

            if (errorMessage != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }
        }

        // Bottom Doubt Input Bar
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = questionText,
                    onValueChange = { questionText = it.take(1000) },
                    placeholder = { Text("Ask a doubt on $activeSubject...") },
                    maxLines = 3,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tutor_question_input")
                )
                Spacer(modifier = Modifier.width(8.dp))
                FilledIconButton(
                    onClick = {
                        val q = questionText.trim()
                        if (q.isNotEmpty() && !isLoading) {
                            questionText = ""
                            onAskTutor(activeSubject, activeUnit, activeTopics, q)
                        }
                    },
                    enabled = questionText.isNotBlank() && !isLoading,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = CoralBright,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("tutor_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send doubt to Clavio AI"
                    )
                }
            }
        }
    }
}

@Composable
private fun TutorMessageBubble(
    message: TutorChatMessage,
    onSaveToVault: () -> Unit
) {
    if (message.fromUser) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            Surface(
                shape = RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp),
                color = MidnightNavy,
                modifier = Modifier.fillMaxWidth(0.88f)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "${message.subjectName} · ${message.unitTitle}",
                        style = MaterialTheme.typography.labelSmall,
                        color = CoralBright
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White
                    )
                }
            }
        }
    } else {
        Surface(
            shape = RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp),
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
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Clavio AI Tutor",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    TextButton(
                        onClick = onSaveToVault,
                        enabled = !message.savedToNotes,
                        modifier = Modifier.testTag("save_tutor_to_notes_button")
                    ) {
                        Icon(
                            imageVector = if (message.savedToNotes) Icons.Rounded.BookmarkAdded else Icons.Rounded.BookmarkAdd,
                            contentDescription = "Save to Notes Vault",
                            tint = if (message.savedToNotes) EmeraldSuccess else MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (message.savedToNotes) "Saved" else "Save to Vault",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (message.savedToNotes) EmeraldSuccess else MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
