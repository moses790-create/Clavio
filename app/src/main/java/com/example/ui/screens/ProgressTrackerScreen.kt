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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.DailyActivityPoint
import com.example.data.QuizAttempt
import com.example.data.StudentProfile
import com.example.data.SubjectProgress
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.CoralBright
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoAccent
import com.example.ui.theme.IndigoBright
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.WarmAmber
import com.example.viewmodel.ProgressSnapshot

@Composable
fun ProgressTrackerScreen(
    profile: StudentProfile?,
    snapshot: ProgressSnapshot,
    recentQuizzes: List<QuizAttempt>,
    isBusy: Boolean,
    onCompleteOnboarding: (String, String, String, Int) -> Unit,
    onJumpToPlanner: () -> Unit,
    onJumpToQuiz: () -> Unit,
    onUpgradeClick: () -> Unit
) {
    val isPro = profile?.isProPlan() == true
    val firstName = profile?.fullName?.substringBefore(" ")?.ifBlank { "Student" } ?: "Student"

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (profile != null && !profile.onboardingDone) {
            item {
                OnboardingProfilePromptCard(
                    profile = profile,
                    isBusy = isBusy,
                    onSave = onCompleteOnboarding
                )
            }
        }

        // Hero Readiness Summary Card on Deep Navy surface (#13243D)
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .background(
                            Brush.linearGradient(
                                listOf(MaterialTheme.colorScheme.surface, Color(0xFF1A3154))
                            )
                        )
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Hi $firstName",
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White
                            )
                            Text(
                                text = buildString {
                                    if (!profile?.degreeDepartment.isNullOrBlank()) {
                                        append(profile?.degreeDepartment)
                                        append(" · Sem ${profile?.semester ?: 1}")
                                    } else {
                                        append("Real-time study readiness from your records")
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF94A3B8)
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${snapshot.overallCompletionPercent}%",
                                style = MaterialTheme.typography.displaySmall,
                                color = CoralBright
                            )
                            Text(
                                text = "SYLLABUS READY",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF94A3B8)
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { snapshot.overallCompletionPercent / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(6.dp)),
                        color = CoralBright,
                        trackColor = Color(0xFF334155)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatMiniChip(
                            label = "Units Done",
                            value = "${snapshot.completedUnits}/${snapshot.totalUnits}",
                            accent = IndigoBright,
                            modifier = Modifier.weight(1f)
                        )
                        StatMiniChip(
                            label = "Tasks",
                            value = "${snapshot.completedTasks}/${snapshot.totalTasks}",
                            accent = EmeraldSuccess,
                            modifier = Modifier.weight(1f)
                        )
                        StatMiniChip(
                            label = "Avg Quiz",
                            value = snapshot.averageQuizScore?.let { "$it%" } ?: "—",
                            accent = WarmAmber,
                            modifier = Modifier.weight(1f)
                        )
                        StatMiniChip(
                            label = "Notes",
                            value = "${snapshot.totalNotes}",
                            accent = CoralBright,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Weekly Study Activity Chart (7-day real counts)
        item {
            WeeklyActivityCard(points = snapshot.weeklyActivity)
        }

        // Subject-Wise Completion Breakdown
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Subject-Wise Progress",
                    style = MaterialTheme.typography.titleMedium
                )
                TextButton(onClick = onJumpToPlanner) {
                    Text("Open Planner")
                }
            }
        }

        if (snapshot.subjectBreakdown.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.BarChart,
                    title = "No syllabus progress recorded yet",
                    subtitle = "Add your exam categories, subjects, and study tasks in the Exam Planner to compute real subject-wise completion percentages.",
                    actionLabel = "Set Up Exam Planner",
                    onAction = onJumpToPlanner,
                    actionTag = "progress_open_planner_button"
                )
            }
        } else {
            items(snapshot.subjectBreakdown, key = { it.subjectName }) { sp ->
                SubjectProgressCard(sp)
            }
        }

        // Upcoming Exams Countdown
        if (snapshot.upcomingExams.isNotEmpty()) {
            item {
                Text(
                    text = "Upcoming Exams",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            items(snapshot.upcomingExams.take(4), key = { it.first.id }) { (unit, daysLeft) ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Column {
                                Text(
                                    text = "${unit.subjectName} · ${unit.examCategory}",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Unit ${unit.unitNumber}: ${unit.unitTitle} (${unit.examDate})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (daysLeft <= 4) CoralBright.copy(alpha = 0.16f) else IndigoAccent.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = if (daysLeft == 0) "TODAY" else "${daysLeft}d left",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (daysLeft <= 4) CoralBright else IndigoAccent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }

        // Weak Topics Analytics (Basic on Free, Detailed on Pro)
        item {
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
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = WarmAmber
                    )
                    Text(
                        text = if (isPro) "Detailed Weak-Topic Analytics (Pro)" else "Weak Topics Radar",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }

        if (snapshot.weakTopics.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.TrendingUp,
                    title = "No weak topics detected yet",
                    subtitle = "Take a Practice Quiz and Clavio will automatically identify topics you missed so you know exactly what to revise before exams.",
                    actionLabel = "Take Practice Quiz",
                    onAction = onJumpToQuiz,
                    actionTag = "progress_open_quiz_button"
                )
            }
        } else {
            val visibleTopics = if (isPro) snapshot.weakTopics else snapshot.weakTopics.take(3)
            items(visibleTopics, key = { "${it.subjectName}_${it.topic}" }) { stat ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, CoralBright.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = stat.topic, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = stat.subjectName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = CoralBright.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "${stat.missCount} missed",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = CoralBright,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            if (!isPro && snapshot.weakTopics.size > 3) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MidnightNavy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = WarmAmber)
                                Text(
                                    text = "+${snapshot.weakTopics.size - 3} more weak topics. Unlock full Pro analytics for ₹19/mo.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFE2E8F0)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = onUpgradeClick,
                                colors = ButtonDefaults.buttonColors(containerColor = CoralBright),
                                modifier = Modifier.testTag("weak_topics_upgrade_button")
                            ) {
                                Text("Pro ₹19")
                            }
                        }
                    }
                }
            }
        }

        // Recent Quiz Score History
        if (recentQuizzes.isNotEmpty()) {
            item {
                Text(
                    text = "Recent Quiz Score History",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            items(recentQuizzes.take(5), key = { it.id }) { attempt ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${attempt.subjectName} — ${attempt.unitTitle}",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "${attempt.correctAnswers}/${attempt.totalQuestions} correct",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "${attempt.scorePercent}%",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (attempt.scorePercent >= 70) EmeraldSuccess else CoralBright
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatMiniChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF1E293B)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF94A3B8),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun WeeklyActivityCard(points: List<DailyActivityPoint>) {
    val maxCount = (points.maxOfOrNull { it.count } ?: 0).coerceAtLeast(1)
    val totalWeekActions = points.sumOf { it.count }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Weekly Study Activity",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = if (totalWeekActions == 0) {
                            "Complete tasks, save notes, or finish quizzes to log activity"
                        } else {
                            "$totalWeekActions recorded study actions in the last 7 days"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Bottom
            ) {
                points.forEach { pt ->
                    val fraction = (pt.count.toFloat() / maxCount.toFloat()).coerceIn(0f, 1f)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (pt.count > 0) "${pt.count}" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .width(20.dp)
                                .height((10 + 62 * fraction).dp)
                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                .background(
                                    if (pt.count > 0) CoralBright else MaterialTheme.colorScheme.surfaceVariant
                                )
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = pt.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SubjectProgressCard(subject: SubjectProgress) {
    Surface(
        shape = RoundedCornerShape(16.dp),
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
                Text(text = subject.subjectName, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "${subject.completionPercent}%",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            LinearProgressIndicator(
                progress = { subject.completionPercent / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = IndigoAccent,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Units: ${subject.completedUnits}/${subject.totalUnits}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Tasks: ${subject.completedTasks}/${subject.totalTasks}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Quiz Avg: ${subject.averageQuizScore?.let { "$it%" } ?: "—"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
