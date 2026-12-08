package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiQuotaType
import com.example.data.ClavioAiService
import com.example.data.ClavioRepository
import com.example.data.DailyActivityPoint
import com.example.data.ExamUnit
import com.example.data.QuizAttempt
import com.example.data.QuizQuestionRecord
import com.example.data.StudentProfile
import com.example.data.StudyNote
import com.example.data.StudyTask
import com.example.data.SubjectProgress
import com.example.data.TutorChatMessage
import com.example.data.WeakTopicStat
import com.example.data.daysUntilIsoDate
import com.example.data.formatIsoDateFromMillis
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

private const val TAG = "ClavioViewModel"

sealed interface DataState<out T> {
    data object Loading : DataState<Nothing>
    data class Success<T>(val data: T) : DataState<T>
    data class Error(val message: String) : DataState<Nothing>
}

sealed interface QuizSessionState {
    data object Setup : QuizSessionState
    data object Generating : QuizSessionState
    data class Active(
        val subjectName: String,
        val unitTitle: String,
        val questions: List<QuizQuestionRecord>,
        val currentIndex: Int,
        val timerEnabled: Boolean,
        val totalSeconds: Int,
        val remainingSeconds: Int,
        val startedAtMillis: Long
    ) : QuizSessionState

    data class Review(
        val subjectName: String,
        val unitTitle: String,
        val questions: List<QuizQuestionRecord>,
        val correctCount: Int,
        val scorePercent: Int,
        val durationSeconds: Int,
        val weakTopics: List<String>,
        val savedToHistory: Boolean
    ) : QuizSessionState

    data class Error(val message: String) : QuizSessionState
}

data class ProgressSnapshot(
    val overallCompletionPercent: Int,
    val totalUnits: Int,
    val completedUnits: Int,
    val inProgressUnits: Int,
    val totalTasks: Int,
    val completedTasks: Int,
    val pendingTasks: Int,
    val totalNotes: Int,
    val totalQuizzes: Int,
    val averageQuizScore: Int?,
    val subjectBreakdown: List<SubjectProgress>,
    val weeklyActivity: List<DailyActivityPoint>,
    val upcomingExams: List<Pair<ExamUnit, Int>>,
    val weakTopics: List<WeakTopicStat>
)

class ClavioViewModel(
    private val userId: String,
    private val repository: ClavioRepository,
    private val aiService: ClavioAiService
) : ViewModel() {

    init {
        viewModelScope.launch {
            repository.ensureProfileExists().onFailure { e ->
                _snackbarMessage.value = e.localizedMessage ?: "Failed to initialize profile."
            }
        }
    }

    private fun <T> kotlinx.coroutines.flow.Flow<T>.toDataStateFlow(
        errorPrefix: String
    ): StateFlow<DataState<T>> = this
        .map<T, DataState<T>> { DataState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            emit(DataState.Error(root.message ?: errorPrefix))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = DataState.Loading
        )

    val profileState: StateFlow<DataState<StudentProfile?>> =
        repository.observeProfile(userId).toDataStateFlow("Failed to load student profile")

    val examUnitsState: StateFlow<DataState<List<ExamUnit>>> =
        repository.observeExamUnits(userId).toDataStateFlow("Failed to load exam units")

    val notesState: StateFlow<DataState<List<StudyNote>>> =
        repository.observeNotes(userId).toDataStateFlow("Failed to load notes vault")

    val tasksState: StateFlow<DataState<List<StudyTask>>> =
        repository.observeTasks(userId).toDataStateFlow("Failed to load study tasks")

    val quizHistoryState: StateFlow<DataState<List<QuizAttempt>>> =
        repository.observeQuizHistory(userId).toDataStateFlow("Failed to load quiz history")

    val progressSnapshot: StateFlow<ProgressSnapshot> = combine(
        examUnitsState,
        tasksState,
        notesState,
        quizHistoryState
    ) { unitsRes, tasksRes, notesRes, quizzesRes ->
        val units = (unitsRes as? DataState.Success)?.data.orEmpty()
        val tasks = (tasksRes as? DataState.Success)?.data.orEmpty()
        val notes = (notesRes as? DataState.Success)?.data.orEmpty()
        val quizzes = (quizzesRes as? DataState.Success)?.data.orEmpty()
        computeRealProgress(units, tasks, notes, quizzes)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = computeRealProgress(emptyList(), emptyList(), emptyList(), emptyList())
    )

    // --- UI Feedback & Modals ---
    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _upgradeModalReason = MutableStateFlow<String?>(null)
    val upgradeModalReason: StateFlow<String?> = _upgradeModalReason.asStateFlow()

    private val _isBusyAction = MutableStateFlow(false)
    val isBusyAction: StateFlow<Boolean> = _isBusyAction.asStateFlow()

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showUpgradeModal(reason: String = "Unlock unlimited AI tutoring, unit summaries, practice quizzes, and detailed weak-topic analytics.") {
        _upgradeModalReason.value = reason
    }

    fun dismissUpgradeModal() {
        _upgradeModalReason.value = null
    }

    // --- Profile & Plan Actions ---

    fun saveProfile(
        fullName: String,
        college: String,
        degreeDepartment: String,
        semester: Int,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusyAction.value = true
            val result = repository.updateProfile(
                fullName = fullName,
                college = college,
                degreeDepartment = degreeDepartment,
                semester = semester,
                onboardingDone = true
            )
            _isBusyAction.value = false
            result.onSuccess {
                _snackbarMessage.value = "Academic profile updated"
                onComplete()
            }.onFailure { e ->
                _snackbarMessage.value = e.localizedMessage ?: "Unable to update profile"
            }
        }
    }

    fun switchPlanTier(targetTier: String) {
        viewModelScope.launch {
            _isBusyAction.value = true
            val result = repository.switchPlanTier(targetTier)
            _isBusyAction.value = false
            result.onSuccess {
                _upgradeModalReason.value = null
                _snackbarMessage.value = if (targetTier == "pro") {
                    "Clavio Pro (₹19/month) activated! Unlimited AI study access unlocked."
                } else {
                    "Switched to Clavio Free plan (₹0/month)."
                }
            }.onFailure { e ->
                _snackbarMessage.value = e.localizedMessage ?: "Could not update subscription tier"
            }
        }
    }

    // --- Exam Planner & Study Tasks CRUD ---

    fun saveExamUnit(
        existingId: String?,
        examCategory: String,
        subjectName: String,
        unitNumber: Int,
        unitTitle: String,
        examDate: String,
        syllabusTopics: String,
        status: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = repository.saveExamUnit(
                existingId, examCategory, subjectName, unitNumber, unitTitle, examDate, syllabusTopics, status
            )
            result.onSuccess {
                _snackbarMessage.value = if (existingId == null) "Syllabus unit added" else "Syllabus unit updated"
                onSuccess()
            }.onFailure { e ->
                _snackbarMessage.value = e.localizedMessage ?: "Failed to save syllabus unit"
            }
        }
    }

    fun cycleUnitStatus(unit: ExamUnit) {
        val next = when (unit.status) {
            "not_started" -> "in_progress"
            "in_progress" -> "completed"
            else -> "not_started"
        }
        viewModelScope.launch {
            repository.updateUnitStatus(unit.id, next).onFailure { e ->
                _snackbarMessage.value = e.localizedMessage ?: "Failed to update unit status"
            }
        }
    }

    fun deleteExamUnit(unitId: String) {
        viewModelScope.launch {
            repository.deleteExamUnit(unitId).onSuccess {
                _snackbarMessage.value = "Unit removed"
            }.onFailure { e ->
                _snackbarMessage.value = e.localizedMessage ?: "Failed to delete unit"
            }
        }
    }

    fun saveTask(
        existingId: String?,
        title: String,
        subjectName: String,
        unitTitle: String,
        examCategory: String,
        dueDate: String,
        priority: String,
        completed: Boolean = false,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = repository.saveTask(
                existingId, title, subjectName, unitTitle, examCategory, dueDate, priority, completed
            )
            result.onSuccess {
                _snackbarMessage.value = if (existingId == null) "Study task added" else "Study task updated"
                onSuccess()
            }.onFailure { e ->
                _snackbarMessage.value = e.localizedMessage ?: "Failed to save study task"
            }
        }
    }

    fun toggleTaskCompleted(task: StudyTask) {
        viewModelScope.launch {
            repository.toggleTaskCompleted(task.id, !task.completed).onFailure { e ->
                _snackbarMessage.value = e.localizedMessage ?: "Failed to update task"
            }
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            repository.deleteTask(taskId).onSuccess {
                _snackbarMessage.value = "Task deleted"
            }.onFailure { e ->
                _snackbarMessage.value = e.localizedMessage ?: "Failed to delete task"
            }
        }
    }

    // --- Notes Vault CRUD + AI Summary Generator ---

    private val _isGeneratingSummary = MutableStateFlow(false)
    val isGeneratingSummary: StateFlow<Boolean> = _isGeneratingSummary.asStateFlow()

    fun saveNote(
        existingId: String?,
        subjectName: String,
        unitTitle: String,
        title: String,
        content: String,
        keyFormulas: String,
        noteType: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = repository.saveNote(
                existingId, subjectName, unitTitle, title, content, keyFormulas, noteType
            )
            result.onSuccess {
                _snackbarMessage.value = if (existingId == null) "Saved to Notes Vault" else "Note updated"
                onSuccess()
            }.onFailure { e ->
                _snackbarMessage.value = e.localizedMessage ?: "Failed to save note"
            }
        }
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch {
            repository.deleteNote(noteId).onSuccess {
                _snackbarMessage.value = "Note deleted"
            }.onFailure { e ->
                _snackbarMessage.value = e.localizedMessage ?: "Failed to delete note"
            }
        }
    }

    fun generateAndSaveAiSummary(
        subjectName: String,
        unitTitle: String,
        syllabusTopics: String
    ) {
        if (subjectName.isBlank() || unitTitle.isBlank()) {
            _snackbarMessage.value = "Select or enter a subject and unit first."
            return
        }
        viewModelScope.launch {
            _isGeneratingSummary.value = true
            try {
                val quotaResult = repository.consumeAiQuota(AiQuotaType.SUMMARY)
                val allowed = quotaResult.getOrElse { e ->
                    _snackbarMessage.value = e.localizedMessage ?: "Quota verification failed"
                    return@launch
                }
                if (!allowed) {
                    showUpgradeModal(
                        "You've used all 2 Free AI unit summaries for today. Upgrade to Clavio Pro (₹19/month) for unlimited unit summaries & revision notes."
                    )
                    return@launch
                }

                val profile = (profileState.value as? DataState.Success)?.data
                val generated = aiService.generateUnitSummary(
                    studentDegree = profile?.degreeDepartment.orEmpty(),
                    semester = profile?.semester ?: 1,
                    subjectName = subjectName.trim(),
                    unitTitle = unitTitle.trim(),
                    syllabusTopics = syllabusTopics.trim()
                )
                repository.saveNote(
                    existingId = null,
                    subjectName = subjectName.trim(),
                    unitTitle = unitTitle.trim(),
                    title = generated.title,
                    content = generated.summary,
                    keyFormulas = generated.keyFormulas,
                    noteType = "ai_summary"
                ).onSuccess {
                    _snackbarMessage.value = "AI summary generated & saved to Notes Vault!"
                }.onFailure { e ->
                    _snackbarMessage.value = e.localizedMessage ?: "Summary created but failed to save."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Unit summary timed out", e)
                _snackbarMessage.value = "Summary generation timed out. Please try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Unit summary failed", e)
                _snackbarMessage.value = e.localizedMessage ?: "AI summary generation failed."
            } finally {
                _isGeneratingSummary.value = false
            }
        }
    }

    // --- AI Study Assistant (Tutor) ---

    private val _tutorMessages = MutableStateFlow<List<TutorChatMessage>>(emptyList())
    val tutorMessages: StateFlow<List<TutorChatMessage>> = _tutorMessages.asStateFlow()

    private val _isTutorLoading = MutableStateFlow(false)
    val isTutorLoading: StateFlow<Boolean> = _isTutorLoading.asStateFlow()

    private val _tutorStreamingText = MutableStateFlow("")
    val tutorStreamingText: StateFlow<String> = _tutorStreamingText.asStateFlow()

    private val _tutorError = MutableStateFlow<String?>(null)
    val tutorError: StateFlow<String?> = _tutorError.asStateFlow()

    fun askAiTutor(
        subjectName: String,
        unitTitle: String,
        syllabusTopics: String,
        question: String
    ) {
        val cleanQuestion = question.trim()
        if (cleanQuestion.isEmpty()) return
        val cleanSubject = subjectName.trim().ifBlank { "General Studies" }
        val cleanUnit = unitTitle.trim().ifBlank { "General Unit" }

        viewModelScope.launch {
            _tutorError.value = null
            _isTutorLoading.value = true
            _tutorStreamingText.value = ""
            try {
                val quotaResult = repository.consumeAiQuota(AiQuotaType.TUTOR)
                val allowed = quotaResult.getOrElse { e ->
                    _tutorError.value = e.localizedMessage ?: "Unable to check daily AI quota."
                    return@launch
                }
                if (!allowed) {
                    showUpgradeModal(
                        "You've used all 5 Free AI Tutor queries today. Upgrade to Clavio Pro (₹19/month) for unlimited doubt solving."
                    )
                    return@launch
                }

                val userMsg = TutorChatMessage(
                    id = UUID.randomUUID().toString(),
                    fromUser = true,
                    text = cleanQuestion,
                    subjectName = cleanSubject,
                    unitTitle = cleanUnit
                )
                _tutorMessages.value = _tutorMessages.value + userMsg

                val profile = (profileState.value as? DataState.Success)?.data
                val answer = aiService.askTutorStream(
                    studentDegree = profile?.degreeDepartment.orEmpty(),
                    semester = profile?.semester ?: 1,
                    subjectName = cleanSubject,
                    unitTitle = cleanUnit,
                    syllabusTopics = syllabusTopics,
                    question = cleanQuestion,
                    onChunk = { partial -> _tutorStreamingText.value = partial }
                )

                val aiMsg = TutorChatMessage(
                    id = UUID.randomUUID().toString(),
                    fromUser = false,
                    text = answer,
                    subjectName = cleanSubject,
                    unitTitle = cleanUnit
                )
                _tutorMessages.value = _tutorMessages.value + aiMsg
                _tutorStreamingText.value = ""
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Tutor request timed out", e)
                _tutorError.value = "Clavio AI timed out. Please try asking again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Tutor request failed", e)
                _tutorError.value = e.localizedMessage ?: "AI tutor request failed."
            } finally {
                _isTutorLoading.value = false
                _tutorStreamingText.value = ""
            }
        }
    }

    fun saveTutorMessageToVault(message: TutorChatMessage) {
        viewModelScope.launch {
            val title = message.text.lineSequence()
                .map { it.trim().trimStart('#', '*', '-', ' ') }
                .firstOrNull { it.isNotBlank() }
                ?.take(100)
                ?: "AI Tutor Note — ${message.unitTitle}"
            val result = repository.saveNote(
                existingId = null,
                subjectName = message.subjectName,
                unitTitle = message.unitTitle,
                title = title,
                content = message.text,
                keyFormulas = "",
                noteType = "ai_tutor"
            )
            result.onSuccess {
                _tutorMessages.value = _tutorMessages.value.map {
                    if (it.id == message.id) it.copy(savedToNotes = true) else it
                }
                _snackbarMessage.value = "Saved response to Notes Vault"
            }.onFailure { e ->
                _snackbarMessage.value = e.localizedMessage ?: "Failed to save note"
            }
        }
    }

    fun clearTutorChat() {
        _tutorMessages.value = emptyList()
        _tutorError.value = null
    }

    // --- Practice Quiz Engine ---

    private val _quizState = MutableStateFlow<QuizSessionState>(QuizSessionState.Setup)
    val quizState: StateFlow<QuizSessionState> = _quizState.asStateFlow()

    fun startNewQuiz(
        subjectName: String,
        unitTitle: String,
        syllabusTopics: String,
        questionCount: Int,
        timerEnabled: Boolean
    ) {
        val cleanSubject = subjectName.trim()
        val cleanUnit = unitTitle.trim()
        if (cleanSubject.isBlank() || cleanUnit.isBlank()) {
            _snackbarMessage.value = "Choose or enter both a subject and syllabus unit."
            return
        }

        viewModelScope.launch {
            _quizState.value = QuizSessionState.Generating
            try {
                val quotaResult = repository.consumeAiQuota(AiQuotaType.QUIZ)
                val allowed = quotaResult.getOrElse { e ->
                    _quizState.value = QuizSessionState.Error(e.localizedMessage ?: "Quota check failed.")
                    return@launch
                }
                if (!allowed) {
                    _quizState.value = QuizSessionState.Setup
                    showUpgradeModal(
                        "You've completed your 2 Free Practice Quizzes today. Upgrade to Clavio Pro (₹19/month) for unlimited MCQ practice!"
                    )
                    return@launch
                }

                val previousQuestions = (quizHistoryState.value as? DataState.Success)
                    ?.data
                    .orEmpty()
                    .filter { it.subjectName.equals(cleanSubject, ignoreCase = true) }
                    .flatMap { it.questions }
                    .map { it.question }
                    .distinct()
                    .take(20)

                val profile = (profileState.value as? DataState.Success)?.data
                val mcqs = aiService.generateQuizMcqs(
                    studentDegree = profile?.degreeDepartment.orEmpty(),
                    semester = profile?.semester ?: 1,
                    subjectName = cleanSubject,
                    unitTitle = cleanUnit,
                    syllabusTopics = syllabusTopics,
                    questionCount = questionCount,
                    avoidQuestions = previousQuestions
                )

                val totalSeconds = mcqs.size * 60
                _quizState.value = QuizSessionState.Active(
                    subjectName = cleanSubject,
                    unitTitle = cleanUnit,
                    questions = mcqs,
                    currentIndex = 0,
                    timerEnabled = timerEnabled,
                    totalSeconds = totalSeconds,
                    remainingSeconds = totalSeconds,
                    startedAtMillis = System.currentTimeMillis()
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Quiz generation timed out", e)
                _quizState.value = QuizSessionState.Error("Quiz generation timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Quiz generation failed", e)
                _quizState.value = QuizSessionState.Error(
                    e.localizedMessage ?: "Unable to generate quiz questions right now."
                )
            }
        }
    }

    fun selectQuizOption(questionIndex: Int, optionIndex: Int) {
        val current = _quizState.value as? QuizSessionState.Active ?: return
        if (questionIndex !in current.questions.indices) return
        val updated = current.questions.toMutableList()
        updated[questionIndex] = updated[questionIndex].copy(selectedIndex = optionIndex)
        _quizState.value = current.copy(questions = updated)
    }

    fun navigateQuizQuestion(newIndex: Int) {
        val current = _quizState.value as? QuizSessionState.Active ?: return
        if (newIndex in current.questions.indices) {
            _quizState.value = current.copy(currentIndex = newIndex)
        }
    }

    fun tickQuizTimer() {
        val current = _quizState.value as? QuizSessionState.Active ?: return
        if (!current.timerEnabled) return
        val next = (current.remainingSeconds - 1).coerceAtLeast(0)
        if (next == 0) {
            submitActiveQuiz()
        } else {
            _quizState.value = current.copy(remainingSeconds = next)
        }
    }

    fun submitActiveQuiz() {
        val current = _quizState.value as? QuizSessionState.Active ?: return
        val elapsedSeconds = ((System.currentTimeMillis() - current.startedAtMillis) / 1000L)
            .toInt()
            .coerceIn(1, 7200)
        val correct = current.questions.count { it.selectedIndex == it.correctIndex }
        val scorePercent = ((correct * 100.0) / current.questions.size).toInt().coerceIn(0, 100)
        val weakTopics = current.questions
            .filter { it.selectedIndex != it.correctIndex && it.topic.isNotBlank() }
            .map { it.topic.trim() }
            .distinct()

        _quizState.value = QuizSessionState.Review(
            subjectName = current.subjectName,
            unitTitle = current.unitTitle,
            questions = current.questions,
            correctCount = correct,
            scorePercent = scorePercent,
            durationSeconds = elapsedSeconds,
            weakTopics = weakTopics,
            savedToHistory = false
        )

        viewModelScope.launch {
            repository.recordQuizAttempt(
                subjectName = current.subjectName,
                unitTitle = current.unitTitle,
                questions = current.questions,
                durationSeconds = elapsedSeconds
            ).onSuccess {
                val review = _quizState.value as? QuizSessionState.Review
                if (review != null) {
                    _quizState.value = review.copy(savedToHistory = true)
                }
            }.onFailure { e ->
                _snackbarMessage.value = e.localizedMessage ?: "Score computed, but failed to save attempt."
            }
        }
    }

    fun retryReviewedQuiz(timerEnabled: Boolean = false) {
        val review = _quizState.value as? QuizSessionState.Review ?: return
        val resetQuestions = review.questions.map { it.copy(selectedIndex = -1) }
        val totalSeconds = resetQuestions.size * 60
        _quizState.value = QuizSessionState.Active(
            subjectName = review.subjectName,
            unitTitle = review.unitTitle,
            questions = resetQuestions,
            currentIndex = 0,
            timerEnabled = timerEnabled,
            totalSeconds = totalSeconds,
            remainingSeconds = totalSeconds,
            startedAtMillis = System.currentTimeMillis()
        )
    }

    fun resetQuizToSetup() {
        _quizState.value = QuizSessionState.Setup
    }

    // --- Real Analytics Computation (Zero Fabricated Metrics) ---

    private fun computeRealProgress(
        units: List<ExamUnit>,
        tasks: List<StudyTask>,
        notes: List<StudyNote>,
        quizzes: List<QuizAttempt>
    ): ProgressSnapshot {
        val completedUnits = units.count { it.status == "completed" }
        val inProgressUnits = units.count { it.status == "in_progress" }
        val completedTasks = tasks.count { it.completed }
        val pendingTasks = tasks.count { !it.completed }

        val unitScore = if (units.isNotEmpty()) {
            (completedUnits + inProgressUnits * 0.4) / units.size
        } else null
        val taskScore = if (tasks.isNotEmpty()) {
            completedTasks.toDouble() / tasks.size
        } else null

        val overallPercent = when {
            unitScore != null && taskScore != null -> ((unitScore * 0.6 + taskScore * 0.4) * 100).toInt()
            unitScore != null -> (unitScore * 100).toInt()
            taskScore != null -> (taskScore * 100).toInt()
            else -> 0
        }.coerceIn(0, 100)

        val allSubjects = (units.map { it.subjectName } +
            tasks.map { it.subjectName } +
            quizzes.map { it.subjectName })
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()

        val subjectBreakdown = allSubjects.map { subject ->
            val sUnits = units.filter { it.subjectName.equals(subject, ignoreCase = true) }
            val sTasks = tasks.filter { it.subjectName.equals(subject, ignoreCase = true) }
            val sQuizzes = quizzes.filter { it.subjectName.equals(subject, ignoreCase = true) }
            val sCompUnits = sUnits.count { it.status == "completed" }
            val sInProg = sUnits.count { it.status == "in_progress" }
            val sCompTasks = sTasks.count { it.completed }
            val avgQuiz = if (sQuizzes.isNotEmpty()) sQuizzes.map { it.scorePercent }.average().toInt() else null

            val sUnitPct = if (sUnits.isNotEmpty()) (sCompUnits + sInProg * 0.4) / sUnits.size else null
            val sTaskPct = if (sTasks.isNotEmpty()) sCompTasks.toDouble() / sTasks.size else null
            val pct = when {
                sUnitPct != null && sTaskPct != null -> ((sUnitPct * 0.6 + sTaskPct * 0.4) * 100).toInt()
                sUnitPct != null -> (sUnitPct * 100).toInt()
                sTaskPct != null -> (sTaskPct * 100).toInt()
                avgQuiz != null -> avgQuiz
                else -> 0
            }.coerceIn(0, 100)

            SubjectProgress(
                subjectName = subject,
                totalUnits = sUnits.size,
                completedUnits = sCompUnits,
                inProgressUnits = sInProg,
                totalTasks = sTasks.size,
                completedTasks = sCompTasks,
                averageQuizScore = avgQuiz,
                completionPercent = pct
            )
        }

        // Last 7 days study activity from real timestamps (notes + quizzes + tasks)
        val dayLabelFmt = SimpleDateFormat("EEE", Locale.US)
        val activityByIso = mutableMapOf<String, Int>()
        notes.forEach { n ->
            val millis = (n.updatedAt ?: n.createdAt)?.toDate()?.time ?: return@forEach
            val key = formatIsoDateFromMillis(millis)
            activityByIso[key] = (activityByIso[key] ?: 0) + 1
        }
        tasks.forEach { t ->
            if (t.completed) {
                val millis = (t.updatedAt ?: t.createdAt)?.toDate()?.time ?: return@forEach
                val key = formatIsoDateFromMillis(millis)
                activityByIso[key] = (activityByIso[key] ?: 0) + 1
            }
        }
        quizzes.forEach { q ->
            val millis = q.createdAt?.toDate()?.time ?: return@forEach
            val key = formatIsoDateFromMillis(millis)
            activityByIso[key] = (activityByIso[key] ?: 0) + 1
        }

        val weeklyActivity = (6 downTo 0).map { daysBack ->
            val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -daysBack) }
            val date = Date(cal.timeInMillis)
            val iso = formatIsoDateFromMillis(cal.timeInMillis)
            DailyActivityPoint(
                label = dayLabelFmt.format(date),
                dateIso = iso,
                count = activityByIso[iso] ?: 0
            )
        }

        // Upcoming exams sorted by soonest date
        val upcomingExams = units
            .mapNotNull { u ->
                val days = daysUntilIsoDate(u.examDate)
                if (days != null && days >= 0) u to days else null
            }
            .sortedBy { it.second }

        // Weak topics aggregated from real quiz_history misses
        val weakTopicCounts = mutableMapOf<Pair<String, String>, Int>()
        quizzes.forEach { attempt ->
            attempt.weakTopics.forEach { topic ->
                val clean = topic.trim()
                if (clean.isNotEmpty()) {
                    val key = clean to attempt.subjectName
                    weakTopicCounts[key] = (weakTopicCounts[key] ?: 0) + 1
                }
            }
        }
        val weakTopics = weakTopicCounts.entries
            .map { (pair, count) -> WeakTopicStat(topic = pair.first, subjectName = pair.second, missCount = count) }
            .sortedByDescending { it.missCount }

        val averageQuizScore = if (quizzes.isNotEmpty()) {
            quizzes.map { it.scorePercent }.average().toInt()
        } else null

        return ProgressSnapshot(
            overallCompletionPercent = overallPercent,
            totalUnits = units.size,
            completedUnits = completedUnits,
            inProgressUnits = inProgressUnits,
            totalTasks = tasks.size,
            completedTasks = completedTasks,
            pendingTasks = pendingTasks,
            totalNotes = notes.size,
            totalQuizzes = quizzes.size,
            averageQuizScore = averageQuizScore,
            subjectBreakdown = subjectBreakdown,
            weeklyActivity = weeklyActivity,
            upcomingExams = upcomingExams,
            weakTopics = weakTopics
        )
    }
}
