package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

object PlanLimits {
    const val FREE_TUTOR_DAILY = 5
    const val FREE_SUMMARY_DAILY = 2
    const val FREE_QUIZ_DAILY = 2
    const val PRO_PRICE_INR = 19
}

enum class AiQuotaType {
    TUTOR,
    SUMMARY,
    QUIZ
}

@Keep
@IgnoreExtraProperties
data class StudentProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val college: String = "",
    val degreeDepartment: String = "",
    val semester: Int = 1,
    val planTier: String = "free",
    val tutorQueriesUsed: Int = 0,
    val summariesUsed: Int = 0,
    val quizzesUsed: Int = 0,
    val lastResetDate: String = todayIsoDate(),
    val onboardingDone: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isProPlan(): Boolean = planTier == "pro"

    fun effectiveTutorUsed(today: String = todayIsoDate()): Int =
        if (lastResetDate == today) tutorQueriesUsed else 0

    fun effectiveSummariesUsed(today: String = todayIsoDate()): Int =
        if (lastResetDate == today) summariesUsed else 0

    fun effectiveQuizzesUsed(today: String = todayIsoDate()): Int =
        if (lastResetDate == today) quizzesUsed else 0

    fun remainingFor(type: AiQuotaType, today: String = todayIsoDate()): Int {
        if (isProPlan()) return Int.MAX_VALUE
        return when (type) {
            AiQuotaType.TUTOR -> (PlanLimits.FREE_TUTOR_DAILY - effectiveTutorUsed(today)).coerceAtLeast(0)
            AiQuotaType.SUMMARY -> (PlanLimits.FREE_SUMMARY_DAILY - effectiveSummariesUsed(today)).coerceAtLeast(0)
            AiQuotaType.QUIZ -> (PlanLimits.FREE_QUIZ_DAILY - effectiveQuizzesUsed(today)).coerceAtLeast(0)
        }
    }
}

@Keep
@IgnoreExtraProperties
data class ExamUnit(
    @DocumentId val id: String = "",
    val userId: String = "",
    val examCategory: String = "CAT 1",
    val subjectName: String = "",
    val unitNumber: Int = 1,
    val unitTitle: String = "",
    val examDate: String = "",
    val syllabusTopics: String = "",
    val status: String = "not_started",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudyNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subjectName: String = "",
    val unitTitle: String = "",
    val title: String = "",
    val content: String = "",
    val keyFormulas: String = "",
    val noteType: String = "personal",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudyTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val subjectName: String = "",
    val unitTitle: String = "",
    val examCategory: String = "",
    val dueDate: String = "",
    val priority: String = "medium",
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class QuizQuestionRecord(
    val question: String = "",
    val options: List<String> = emptyList(),
    val correctIndex: Int = 0,
    val selectedIndex: Int = -1,
    val explanation: String = "",
    val topic: String = ""
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "question" to question.take(500),
        "options" to options.take(4).map { it.take(200) },
        "correctIndex" to correctIndex,
        "selectedIndex" to selectedIndex,
        "explanation" to explanation.take(600),
        "topic" to topic.take(100)
    )
}

@Keep
@IgnoreExtraProperties
data class QuizAttempt(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subjectName: String = "",
    val unitTitle: String = "",
    val totalQuestions: Int = 0,
    val correctAnswers: Int = 0,
    val scorePercent: Int = 0,
    val durationSeconds: Int = 0,
    val weakTopics: List<String> = emptyList(),
    val questions: List<QuizQuestionRecord> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class TutorChatMessage(
    val id: String,
    val fromUser: Boolean,
    val text: String,
    val subjectName: String,
    val unitTitle: String,
    val savedToNotes: Boolean = false
)

data class GeneratedSummary(
    val title: String,
    val summary: String,
    val keyFormulas: String
)

data class SubjectProgress(
    val subjectName: String,
    val totalUnits: Int,
    val completedUnits: Int,
    val inProgressUnits: Int,
    val totalTasks: Int,
    val completedTasks: Int,
    val averageQuizScore: Int?,
    val completionPercent: Int
)

data class DailyActivityPoint(
    val label: String,
    val dateIso: String,
    val count: Int
)

data class WeakTopicStat(
    val topic: String,
    val subjectName: String,
    val missCount: Int
)

fun todayIsoDate(): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    return sdf.format(Date())
}

fun formatIsoDateFromMillis(millis: Long): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    return sdf.format(Date(millis))
}

fun daysUntilIsoDate(dateStr: String): Int? {
    if (dateStr.length != 10) return null
    return try {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        sdf.isLenient = false
        val target = sdf.parse(dateStr) ?: return null
        val todayCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val targetCal = Calendar.getInstance().apply {
            time = target
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val diffMillis = targetCal.timeInMillis - todayCal.timeInMillis
        TimeUnit.MILLISECONDS.toDays(diffMillis).toInt()
    } catch (_: Exception) {
        null
    }
}

fun isValidIsoDateInput(dateStr: String): Boolean {
    if (dateStr.isEmpty()) return true
    if (!Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(dateStr)) return false
    return try {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        sdf.isLenient = false
        sdf.parse(dateStr) != null
    } catch (_: Exception) {
        false
    }
}
