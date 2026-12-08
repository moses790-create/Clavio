package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "ClavioAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class ClavioAiService {

    private val tutorSystemInstruction = content {
        text(
            "You are Clavio, a concise, encouraging AI Study Companion for undergraduate Arts, Science, " +
                "and Engineering college students in India (preparing for CAT 1, CAT 2, internal tests, and semester exams). " +
                "Write crisp, exam-ready answers with clear headings, bullet points, key definitions, formulas, and a quick exam tip. " +
                "Keep language straightforward and structured for fast revision."
        )
    }

    private fun createTutorModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = tutorSystemInstruction,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryTutorModel by lazy {
        createTutorModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackTutorModel by lazy {
        createTutorModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val summarySchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Concise revision note title"),
            "summary" to Schema.string(description = "Structured, exam-ready unit summary with clear bullet points and definitions"),
            "keyFormulas" to Schema.string(description = "Important formulas, equations, theorems, or dates/terms to memorize; empty if none")
        )
    )

    private fun createSummaryModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = tutorSystemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = summarySchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primarySummaryModel by lazy {
        createSummaryModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackSummaryModel by lazy {
        createSummaryModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val quizSchema = Schema.obj(
        properties = mapOf(
            "questions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "question" to Schema.string(description = "Clear university exam MCQ question stem"),
                        "options" to Schema.array(
                            items = Schema.string(),
                            description = "Exactly 4 distinct answer choices"
                        ),
                        "correctIndex" to Schema.integer(description = "Zero-based index (0, 1, 2, or 3) of the correct option"),
                        "explanation" to Schema.string(description = "Simple, concise explanation of why the correct option is right"),
                        "topic" to Schema.string(description = "Short sub-topic label for weak-topic tracking")
                    )
                ),
                description = "List of unique multiple-choice questions"
            )
        )
    )

    private fun createQuizModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = tutorSystemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = quizSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryQuizModel by lazy {
        createQuizModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackQuizModel by lazy {
        createQuizModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun askTutorStream(
        studentDegree: String,
        semester: Int,
        subjectName: String,
        unitTitle: String,
        syllabusTopics: String,
        question: String,
        onChunk: (String) -> Unit
    ): String {
        val prompt = buildString {
            appendLine("Student Context: ${studentDegree.ifBlank { "Undergraduate Student" }}, Semester $semester (India).")
            appendLine("Subject: $subjectName")
            if (unitTitle.isNotBlank()) appendLine("Syllabus Unit: $unitTitle")
            if (syllabusTopics.isNotBlank()) appendLine("Unit Topics: $syllabusTopics")
            appendLine()
            appendLine("Student Doubt / Request:")
            appendLine(question.trim())
            appendLine()
            append("Give a clear, exam-ready explanation with key points, formulas/examples if applicable, and a brief 2-line exam tip.")
        }

        val fullText = runWithFallback(primaryTutorModel, fallbackTutorModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }
        if (fullText.isBlank()) {
            throw IllegalStateException("AI tutor returned an empty response. Please try again.")
        }
        return fullText
    }

    suspend fun generateUnitSummary(
        studentDegree: String,
        semester: Int,
        subjectName: String,
        unitTitle: String,
        syllabusTopics: String
    ): GeneratedSummary {
        val prompt = buildString {
            appendLine("Generate a high-yield college exam revision summary for an Indian undergraduate student.")
            appendLine("Degree: ${studentDegree.ifBlank { "Undergraduate" }}, Semester $semester")
            appendLine("Subject: $subjectName")
            appendLine("Unit: $unitTitle")
            if (syllabusTopics.isNotBlank()) appendLine("Topics to cover: $syllabusTopics")
            append("Return crisp structured revision notes and key formulas/definitions for quick exam prep.")
        }

        val rawJson = runWithFallback(primarySummaryModel, fallbackSummaryModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (rawJson.isBlank()) {
            throw IllegalStateException("AI returned an empty unit summary.")
        }

        val json = JSONObject(rawJson)
        val title = json.optString("title", "$unitTitle — Quick Revision").trim()
            .ifBlank { "$unitTitle — Quick Revision" }
        val summary = json.optString("summary", "").trim()
        val formulas = json.optString("keyFormulas", "").trim()
        if (summary.isBlank()) {
            throw IllegalStateException("Summary content was empty. Please try again.")
        }
        return GeneratedSummary(
            title = title.take(140),
            summary = summary.take(15000),
            keyFormulas = formulas.take(4000)
        )
    }

    suspend fun generateQuizMcqs(
        studentDegree: String,
        semester: Int,
        subjectName: String,
        unitTitle: String,
        syllabusTopics: String,
        questionCount: Int,
        avoidQuestions: List<String>
    ): List<QuizQuestionRecord> {
        val clampedCount = questionCount.coerceIn(3, 15)
        val prompt = buildString {
            appendLine("Create $clampedCount unique university-level multiple choice questions (MCQs) for an Indian college student.")
            appendLine("Degree: ${studentDegree.ifBlank { "Undergraduate" }}, Semester $semester")
            appendLine("Subject: $subjectName")
            appendLine("Unit: $unitTitle")
            if (syllabusTopics.isNotBlank()) appendLine("Syllabus Topics: $syllabusTopics")
            if (avoidQuestions.isNotEmpty()) {
                appendLine("Do NOT repeat or closely paraphrase these previously asked questions:")
                avoidQuestions.take(20).forEach { q -> appendLine("- $q") }
            }
            append("Each question must have exactly 4 distinct options, a valid correctIndex (0..3), a simple clear explanation, and a short topic label.")
        }

        val rawJson = runWithFallback(primaryQuizModel, fallbackQuizModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (rawJson.isBlank()) {
            throw IllegalStateException("AI returned an empty quiz response.")
        }

        val parsed = parseQuizQuestionsSafely(rawJson)
        if (parsed.isEmpty()) {
            throw IllegalStateException("AI returned malformed quiz questions. Please retry.")
        }
        return parsed
    }

    private fun parseQuizQuestionsSafely(rawJson: String): List<QuizQuestionRecord> {
        val root = JSONObject(rawJson)
        val arr = root.optJSONArray("questions") ?: return emptyList()
        val seenStems = mutableSetOf<String>()
        val results = mutableListOf<QuizQuestionRecord>()

        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val stem = obj.optString("question", "").trim()
            if (stem.isBlank()) continue
            val normalizedStem = stem.lowercase()
            if (!seenStems.add(normalizedStem)) continue

            val optArr = obj.optJSONArray("options") ?: continue
            val options = (0 until optArr.length())
                .map { optArr.optString(it, "").trim() }
                .filter { it.isNotBlank() }
                .take(4)
            if (options.size != 4) continue

            val correctIdx = obj.optInt("correctIndex", -1)
            if (correctIdx !in 0..3) continue

            val explanation = obj.optString("explanation", "").trim()
                .ifBlank { "Review this concept in your syllabus notes." }
            val topic = obj.optString("topic", "").trim()
                .ifBlank { "Core Concept" }

            results.add(
                QuizQuestionRecord(
                    question = stem,
                    options = options,
                    correctIndex = correctIdx,
                    selectedIndex = -1,
                    explanation = explanation,
                    topic = topic
                )
            )
        }
        return results
    }
}
