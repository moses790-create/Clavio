package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AiQuotaType
import com.example.data.ExamUnit
import com.example.data.QuizAttempt
import com.example.data.QuizQuestionRecord
import com.example.data.StudentProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.QuotaPillBar
import com.example.ui.theme.CoralBright
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoAccent
import com.example.ui.theme.IndigoBright
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.WarmAmber
import com.example.viewmodel.QuizSessionState
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PracticeQuizScreen(
    profile: StudentProfile?,
    examUnits: List<ExamUnit>,
    quizHistory: List<QuizAttempt>,
    quizState: QuizSessionState,
    onStartQuiz: (subject: String, unit: String, topics: String, count: Int, timerEnabled: Boolean) -> Unit,
    onSelectOption: (questionIdx: Int, optionIdx: Int) -> Unit,
    onNavigateQuestion: (Int) -> Unit,
    onTickTimer: () -> Unit,
    onSubmitQuiz: () -> Unit,
    onRetryQuiz: (Boolean) -> Unit,
    onResetToSetup: () -> Unit,
    onUpgradeClick: () -> Unit
) {
    var selectedUnitId by remember { mutableStateOf(examUnits.firstOrNull()?.id) }
    val selectedUnit = examUnits.firstOrNull { it.id == selectedUnitId }
    var subject by remember(selectedUnit) { mutableStateOf(selectedUnit?.subjectName.orEmpty()) }
    var unitTitle by remember(selectedUnit) { mutableStateOf(selectedUnit?.unitTitle.orEmpty()) }
    var topics by remember(selectedUnit) { mutableStateOf(selectedUnit?.syllabusTopics.orEmpty()) }
    var questionCount by remember { mutableIntStateOf(5) }
    var timerEnabled by remember { mutableStateOf(true) }
    var viewingPastAttempt by remember { mutableStateOf<QuizAttempt?>(null) }

    when (quizState) {
        QuizSessionState.Setup -> {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    QuotaPillBar(
                        profile = profile,
                        quotaType = AiQuotaType.QUIZ,
                        onUpgradeClick = onUpgradeClick
                    )
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Quiz,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Configure AI Practice Quiz",
                                    style = MaterialTheme.typography.titleLarge
                                )
                            }

                            if (examUnits.isNotEmpty()) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    item {
                                        FilterChip(
                                            selected = selectedUnitId == null,
                                            onClick = { selectedUnitId = null },
                                            label = { Text("Custom") }
                                        )
                                    }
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
                                placeholder = { Text("e.g., Microeconomics, Computer Networks") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("quiz_subject_input")
                            )

                            OutlinedTextField(
                                value = unitTitle,
                                onValueChange = { unitTitle = it.take(120) },
                                label = { Text("Syllabus Unit *") },
                                placeholder = { Text("e.g., Unit 3 Transport Layer") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("quiz_unit_input")
                            )

                            OutlinedTextField(
                                value = topics,
                                onValueChange = { topics = it.take(1000) },
                                label = { Text("Focus Topics (optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Text(
                                text = "Number of Questions",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(5, 8, 10).forEach { count ->
                                    FilterChip(
                                        selected = questionCount == count,
                                        onClick = { questionCount = count },
                                        label = { Text("$count MCQs") }
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Countdown Timer",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "1 min per question (${questionCount}:00 total)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = timerEnabled,
                                    onCheckedChange = { timerEnabled = it },
                                    modifier = Modifier.testTag("quiz_timer_switch")
                                )
                            }

                            Button(
                                onClick = {
                                    onStartQuiz(subject, unitTitle, topics, questionCount, timerEnabled)
                                },
                                enabled = subject.isNotBlank() && unitTitle.isNotBlank(),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = CoralBright),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("start_quiz_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Generate Practice Quiz",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        }
                    }
                }

                // Quiz History section
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = "Past Quiz Attempts (${quizHistory.size})",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }

                if (quizHistory.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Quiz,
                            title = "No quiz attempts yet",
                            subtitle = "Generate a unit-wise MCQ quiz above. Every completed attempt is saved automatically to track your scores and weak topics."
                        )
                    }
                } else {
                    items(quizHistory, key = { it.id }) { attempt ->
                        QuizHistoryCard(
                            attempt = attempt,
                            onClick = { viewingPastAttempt = attempt }
                        )
                    }
                }
            }
        }

        QuizSessionState.Generating -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                CircularProgressIndicator(modifier = Modifier.size(48.dp))
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = "Crafting unique exam MCQs...",
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Clavio AI is generating fresh questions with simple explanations while avoiding previously asked stems.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        is QuizSessionState.Active -> {
            LaunchedEffect(quizState.timerEnabled, quizState.remainingSeconds) {
                if (quizState.timerEnabled && quizState.remainingSeconds > 0) {
                    delay(1_000L)
                    onTickTimer()
                }
            }

            val currentQ = quizState.questions[quizState.currentIndex]
            val answeredCount = quizState.questions.count { it.selectedIndex in 0..3 }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header & Timer bar
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = quizState.subjectName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CoralBright
                                )
                                Text(
                                    text = "Question ${quizState.currentIndex + 1} of ${quizState.questions.size}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White
                                )
                            }
                            if (quizState.timerEnabled) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (quizState.remainingSeconds <= 30) CrimsonError else IndigoAccent
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Timer,
                                            contentDescription = "Remaining time",
                                            tint = Color.White,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = formatTimer(quizState.remainingSeconds),
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }
                        LinearProgressIndicator(
                            progress = { (quizState.currentIndex + 1f) / quizState.questions.size.toFloat() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = CoralBright,
                            trackColor = Color(0xFF334155)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (currentQ.topic.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = currentQ.topic,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = currentQ.question,
                        style = MaterialTheme.typography.titleLarge
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    val optionLabels = listOf("A", "B", "C", "D")
                    currentQ.options.forEachIndexed { optIdx, optText ->
                        val isSelected = currentQ.selectedIndex == optIdx
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectOption(quizState.currentIndex, optIdx) }
                                .testTag("quiz_option_$optIdx")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Text(
                                        text = optionLabels.getOrElse(optIdx) { "${optIdx + 1}" },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                                Text(
                                    text = optText,
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Bottom Quiz Navigation
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { onNavigateQuestion(quizState.currentIndex - 1) },
                        enabled = quizState.currentIndex > 0,
                        modifier = Modifier.testTag("quiz_prev_button")
                    ) {
                        Text("Previous")
                    }

                    Text(
                        text = "$answeredCount/${quizState.questions.size} answered",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (quizState.currentIndex < quizState.questions.lastIndex) {
                        Button(
                            onClick = { onNavigateQuestion(quizState.currentIndex + 1) },
                            modifier = Modifier.testTag("quiz_next_button")
                        ) {
                            Text("Next")
                        }
                    } else {
                        Button(
                            onClick = onSubmitQuiz,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                            modifier = Modifier.testTag("submit_quiz_button")
                        ) {
                            Text("Submit Quiz")
                        }
                    }
                }
            }
        }

        is QuizSessionState.Review -> {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(top = 10.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MidnightNavy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "${quizState.subjectName} · ${quizState.unitTitle}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFF94A3B8)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "${quizState.scorePercent}%",
                                        style = MaterialTheme.typography.displaySmall,
                                        color = if (quizState.scorePercent >= 70) EmeraldSuccess else CoralBright
                                    )
                                    Text(
                                        text = "${quizState.correctCount} / ${quizState.questions.size} correct · ${formatTimer(quizState.durationSeconds)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFE2E8F0)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (quizState.savedToHistory) EmeraldSuccess.copy(alpha = 0.2f) else WarmAmber.copy(alpha = 0.2f)
                                ) {
                                    Text(
                                        text = if (quizState.savedToHistory) "Saved to History" else "Saving...",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (quizState.savedToHistory) EmeraldSuccess else WarmAmber,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }

                            if (quizState.weakTopics.isNotEmpty()) {
                                Text(
                                    text = "Topics to Revise:",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CoralBright
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    quizState.weakTopics.forEach { topic ->
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = CoralBright.copy(alpha = 0.18f)
                                        ) {
                                            Text(
                                                text = topic,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFFFFD6CC),
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onRetryQuiz(timerEnabled) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("retry_quiz_button")
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Retry", color = Color.White)
                                }
                                Button(
                                    onClick = onResetToSetup,
                                    colors = ButtonDefaults.buttonColors(containerColor = CoralBright),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("new_quiz_button")
                                ) {
                                    Text("New Quiz")
                                }
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "Answer Review & Explanations",
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                itemsIndexed(quizState.questions) { idx, q ->
                    QuestionReviewCard(index = idx + 1, record = q)
                }
            }
        }

        is QuizSessionState.Error -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Quiz Generation Failed",
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = quizState.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = onResetToSetup,
                    modifier = Modifier.testTag("quiz_error_back_button")
                ) {
                    Text("Back to Quiz Setup")
                }
            }
        }
    }

    // Past Attempt Detail Modal
    viewingPastAttempt?.let { attempt ->
        AlertDialog(
            onDismissRequest = { viewingPastAttempt = null },
            title = {
                Column {
                    Text("${attempt.subjectName} · ${attempt.scorePercent}%", style = MaterialTheme.typography.titleLarge)
                    Text(attempt.unitTitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    attempt.questions.forEachIndexed { idx, q ->
                        QuestionReviewCard(index = idx + 1, record = q)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewingPastAttempt = null }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun QuestionReviewCard(index: Int, record: QuizQuestionRecord) {
    val isCorrect = record.selectedIndex == record.correctIndex
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isCorrect) EmeraldSuccess.copy(alpha = 0.5f) else CrimsonError.copy(alpha = 0.5f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (isCorrect) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
                    contentDescription = if (isCorrect) "Correct" else "Incorrect",
                    tint = if (isCorrect) EmeraldSuccess else CrimsonError,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Q$index · ${record.topic.ifBlank { "Concept" }}",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isCorrect) EmeraldSuccess else CrimsonError
                )
            }
            Text(text = record.question, style = MaterialTheme.typography.titleSmall)
            val yourChoice = record.options.getOrNull(record.selectedIndex) ?: "Not answered"
            val rightChoice = record.options.getOrNull(record.correctIndex) ?: ""
            Text(
                text = "Your answer: $yourChoice",
                style = MaterialTheme.typography.bodySmall,
                color = if (isCorrect) EmeraldSuccess else CrimsonError
            )
            if (!isCorrect) {
                Text(
                    text = "Correct answer: $rightChoice",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = EmeraldSuccess
                )
            }
            Text(
                text = "Explanation: ${record.explanation}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun QuizHistoryCard(
    attempt: QuizAttempt,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = attempt.subjectName,
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = "${attempt.unitTitle} · ${attempt.correctAnswers}/${attempt.totalQuestions} correct",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (attempt.weakTopics.isNotEmpty()) {
                    Text(
                        text = "Weak: ${attempt.weakTopics.take(2).joinToString(", ")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = CoralBright
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (attempt.scorePercent >= 70) EmeraldSuccess.copy(alpha = 0.14f) else IndigoBright.copy(alpha = 0.16f)
            ) {
                Text(
                    text = "${attempt.scorePercent}%",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (attempt.scorePercent >= 70) EmeraldSuccess else IndigoAccent,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }
}

private fun formatTimer(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val m = safe / 60
    val s = safe % 60
    return "%02d:%02d".format(m, s)
}
