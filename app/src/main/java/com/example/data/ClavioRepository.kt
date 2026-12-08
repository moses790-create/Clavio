package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ClavioRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to access Clavio.")
    }

    private fun profileDoc(uid: String) = db.collection("profiles").document(uid)

    // --- PROFILE & QUOTA MANAGEMENT ---

    fun observeProfile(uid: String): Flow<StudentProfile?> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "profiles/$uid"
        emitAll(
            profileDoc(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            StudentProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureProfileExists(): Result<StudentProfile> {
        val currentUser = auth.currentUser
            ?: return Result.failure(IllegalStateException("User not signed in"))
        val uid = currentUser.uid
        val path = "profiles/$uid"
        return try {
            val docRef = profileDoc(uid)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(
                    StudentProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (existing != null) return Result.success(existing)
            }
            val displayName = currentUser.displayName?.trim().orEmpty()
                .ifBlank { currentUser.email?.substringBefore("@").orEmpty().ifBlank { "Student" } }
                .take(80)
            val email = currentUser.email?.trim().orEmpty().take(120)
            val today = todayIsoDate()
            val payload = mapOf(
                "userId" to uid,
                "fullName" to displayName,
                "email" to email,
                "college" to "",
                "degreeDepartment" to "",
                "semester" to 1,
                "planTier" to "free",
                "tutorQueriesUsed" to 0,
                "summariesUsed" to 0,
                "quizzesUsed" to 0,
                "lastResetDate" to today,
                "onboardingDone" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(
                StudentProfile(
                    id = uid,
                    userId = uid,
                    fullName = displayName,
                    email = email,
                    lastResetDate = today
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        fullName: String,
        college: String,
        degreeDepartment: String,
        semester: Int,
        onboardingDone: Boolean = true
    ): Result<Unit> {
        var path = "profiles/unauthenticated"
        return try {
            val uid = requireUserId()
            path = "profiles/$uid"
            val trimmedName = fullName.trim().take(80)
            require(trimmedName.isNotEmpty()) { "Name cannot be empty" }
            val safeSemester = semester.coerceIn(1, 12)
            profileDoc(uid).update(
                mapOf(
                    "fullName" to trimmedName,
                    "college" to college.trim().take(120),
                    "degreeDepartment" to degreeDepartment.trim().take(100),
                    "semester" to safeSemester,
                    "onboardingDone" to onboardingDone,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Atomically checks daily quota and increments the appropriate AI counter on Firestore.
     * Returns Result.success(true) if allowed, Result.success(false) if Free daily cap reached.
     */
    suspend fun consumeAiQuota(type: AiQuotaType): Result<Boolean> {
        var path = "profiles/unauthenticated"
        return try {
            val uid = requireUserId()
            path = "profiles/$uid"
            val docRef = profileDoc(uid)
            val today = todayIsoDate()
            val allowed = db.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists()) return@runTransaction false
                val planTier = snap.getString("planTier") ?: "free"
                val lastReset = snap.getString("lastResetDate") ?: today
                val isNewDay = today > lastReset

                val currentTutor = if (isNewDay) 0 else (snap.getLong("tutorQueriesUsed")?.toInt() ?: 0)
                val currentSummaries = if (isNewDay) 0 else (snap.getLong("summariesUsed")?.toInt() ?: 0)
                val currentQuizzes = if (isNewDay) 0 else (snap.getLong("quizzesUsed")?.toInt() ?: 0)

                if (planTier == "free") {
                    when (type) {
                        AiQuotaType.TUTOR -> if (currentTutor >= PlanLimits.FREE_TUTOR_DAILY) return@runTransaction false
                        AiQuotaType.SUMMARY -> if (currentSummaries >= PlanLimits.FREE_SUMMARY_DAILY) return@runTransaction false
                        AiQuotaType.QUIZ -> if (currentQuizzes >= PlanLimits.FREE_QUIZ_DAILY) return@runTransaction false
                    }
                }

                val nextTutor = currentTutor + if (type == AiQuotaType.TUTOR) 1 else 0
                val nextSummaries = currentSummaries + if (type == AiQuotaType.SUMMARY) 1 else 0
                val nextQuizzes = currentQuizzes + if (type == AiQuotaType.QUIZ) 1 else 0

                tx.update(
                    docRef,
                    mapOf(
                        "tutorQueriesUsed" to nextTutor,
                        "summariesUsed" to nextSummaries,
                        "quizzesUsed" to nextQuizzes,
                        "lastResetDate" to if (isNewDay) today else lastReset,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                true
            }.await()
            Result.success(allowed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun switchPlanTier(targetTier: String): Result<Unit> {
        var path = "profiles/unauthenticated"
        return try {
            val uid = requireUserId()
            path = "profiles/$uid"
            require(targetTier == "free" || targetTier == "pro") { "Invalid plan tier" }
            val docRef = profileDoc(uid)
            db.runTransaction { tx ->
                val snap = tx.get(docRef)
                val tutorUsed = snap.getLong("tutorQueriesUsed")?.toInt() ?: 0
                val summariesUsed = snap.getLong("summariesUsed")?.toInt() ?: 0
                val quizzesUsed = snap.getLong("quizzesUsed")?.toInt() ?: 0

                val updates = if (targetTier == "free") {
                    mapOf(
                        "planTier" to "free",
                        "tutorQueriesUsed" to tutorUsed.coerceAtMost(PlanLimits.FREE_TUTOR_DAILY),
                        "summariesUsed" to summariesUsed.coerceAtMost(PlanLimits.FREE_SUMMARY_DAILY),
                        "quizzesUsed" to quizzesUsed.coerceAtMost(PlanLimits.FREE_QUIZ_DAILY),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                } else {
                    mapOf(
                        "planTier" to "pro",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                }
                tx.update(docRef, updates)
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- EXAM CATEGORIES & SYLLABUS UNITS ---

    fun observeExamUnits(uid: String): Flow<List<ExamUnit>> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "profiles/$uid/exam_categories_units"
        emitAll(
            profileDoc(uid)
                .collection("exam_categories_units")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ExamUnit::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveExamUnit(
        existingId: String?,
        examCategory: String,
        subjectName: String,
        unitNumber: Int,
        unitTitle: String,
        examDate: String,
        syllabusTopics: String,
        status: String
    ): Result<Unit> {
        var path = "profiles/unauthenticated/exam_categories_units"
        return try {
            val uid = requireUserId()
            val col = profileDoc(uid).collection("exam_categories_units")
            val safeCategory = examCategory.trim().take(50)
            val safeSubject = subjectName.trim().take(80)
            val safeTitle = unitTitle.trim().take(120)
            val safeDate = examDate.trim()
            val safeStatus = if (status in listOf("not_started", "in_progress", "completed")) status else "not_started"
            require(safeCategory.isNotEmpty() && safeSubject.isNotEmpty() && safeTitle.isNotEmpty()) {
                "Category, subject, and unit title are required."
            }
            require(isValidIsoDateInput(safeDate)) { "Exam date must be YYYY-MM-DD." }

            if (existingId.isNullOrBlank()) {
                val docRef = col.document()
                path = docRef.path
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "examCategory" to safeCategory,
                        "subjectName" to safeSubject,
                        "unitNumber" to unitNumber.coerceIn(1, 20),
                        "unitTitle" to safeTitle,
                        "examDate" to safeDate,
                        "syllabusTopics" to syllabusTopics.trim().take(1500),
                        "status" to safeStatus,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val docRef = col.document(existingId)
                path = docRef.path
                docRef.update(
                    mapOf(
                        "examCategory" to safeCategory,
                        "subjectName" to safeSubject,
                        "unitNumber" to unitNumber.coerceIn(1, 20),
                        "unitTitle" to safeTitle,
                        "examDate" to safeDate,
                        "syllabusTopics" to syllabusTopics.trim().take(1500),
                        "status" to safeStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUnitStatus(unitId: String, status: String): Result<Unit> {
        var path = "profiles/unauthenticated/exam_categories_units/$unitId"
        return try {
            val uid = requireUserId()
            require(unitId.isNotBlank())
            require(status in listOf("not_started", "in_progress", "completed"))
            val docRef = profileDoc(uid).collection("exam_categories_units").document(unitId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteExamUnit(unitId: String): Result<Unit> {
        var path = "profiles/unauthenticated/exam_categories_units/$unitId"
        return try {
            val uid = requireUserId()
            require(unitId.isNotBlank())
            val docRef = profileDoc(uid).collection("exam_categories_units").document(unitId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- NOTES VAULT ---

    fun observeNotes(uid: String): Flow<List<StudyNote>> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "profiles/$uid/notes_vault"
        emitAll(
            profileDoc(uid)
                .collection("notes_vault")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StudyNote::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveNote(
        existingId: String?,
        subjectName: String,
        unitTitle: String,
        title: String,
        content: String,
        keyFormulas: String,
        noteType: String
    ): Result<Unit> {
        var path = "profiles/unauthenticated/notes_vault"
        return try {
            val uid = requireUserId()
            val col = profileDoc(uid).collection("notes_vault")
            val safeSubject = subjectName.trim().take(80)
            val safeUnit = unitTitle.trim().take(120)
            val safeTitle = title.trim().take(140)
            val safeContent = content.trim().take(15000)
            val safeFormulas = keyFormulas.trim().take(4000)
            val safeType = if (noteType in listOf("personal", "ai_summary", "ai_tutor")) noteType else "personal"
            require(safeSubject.isNotEmpty() && safeUnit.isNotEmpty() && safeTitle.isNotEmpty() && safeContent.isNotEmpty()) {
                "Subject, unit, title, and content are required."
            }

            if (existingId.isNullOrBlank()) {
                val docRef = col.document()
                path = docRef.path
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "subjectName" to safeSubject,
                        "unitTitle" to safeUnit,
                        "title" to safeTitle,
                        "content" to safeContent,
                        "keyFormulas" to safeFormulas,
                        "noteType" to safeType,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val docRef = col.document(existingId)
                path = docRef.path
                docRef.update(
                    mapOf(
                        "subjectName" to safeSubject,
                        "unitTitle" to safeUnit,
                        "title" to safeTitle,
                        "content" to safeContent,
                        "keyFormulas" to safeFormulas,
                        "noteType" to safeType,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteNote(noteId: String): Result<Unit> {
        var path = "profiles/unauthenticated/notes_vault/$noteId"
        return try {
            val uid = requireUserId()
            require(noteId.isNotBlank())
            val docRef = profileDoc(uid).collection("notes_vault").document(noteId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- STUDY TASKS ---

    fun observeTasks(uid: String): Flow<List<StudyTask>> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "profiles/$uid/study_tasks"
        emitAll(
            profileDoc(uid)
                .collection("study_tasks")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StudyTask::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveTask(
        existingId: String?,
        title: String,
        subjectName: String,
        unitTitle: String,
        examCategory: String,
        dueDate: String,
        priority: String,
        completed: Boolean = false
    ): Result<Unit> {
        var path = "profiles/unauthenticated/study_tasks"
        return try {
            val uid = requireUserId()
            val col = profileDoc(uid).collection("study_tasks")
            val safeTitle = title.trim().take(140)
            val safeSubject = subjectName.trim().take(80)
            val safeDate = dueDate.trim()
            val safePriority = if (priority in listOf("low", "medium", "high")) priority else "medium"
            require(safeTitle.isNotEmpty() && safeSubject.isNotEmpty()) {
                "Task title and subject are required."
            }
            require(isValidIsoDateInput(safeDate)) { "Due date must be YYYY-MM-DD." }

            if (existingId.isNullOrBlank()) {
                val docRef = col.document()
                path = docRef.path
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to safeTitle,
                        "subjectName" to safeSubject,
                        "unitTitle" to unitTitle.trim().take(120),
                        "examCategory" to examCategory.trim().take(50),
                        "dueDate" to safeDate,
                        "priority" to safePriority,
                        "completed" to completed,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val docRef = col.document(existingId)
                path = docRef.path
                docRef.update(
                    mapOf(
                        "title" to safeTitle,
                        "subjectName" to safeSubject,
                        "unitTitle" to unitTitle.trim().take(120),
                        "examCategory" to examCategory.trim().take(50),
                        "dueDate" to safeDate,
                        "priority" to safePriority,
                        "completed" to completed,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleTaskCompleted(taskId: String, completed: Boolean): Result<Unit> {
        var path = "profiles/unauthenticated/study_tasks/$taskId"
        return try {
            val uid = requireUserId()
            require(taskId.isNotBlank())
            val docRef = profileDoc(uid).collection("study_tasks").document(taskId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "completed" to completed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(taskId: String): Result<Unit> {
        var path = "profiles/unauthenticated/study_tasks/$taskId"
        return try {
            val uid = requireUserId()
            require(taskId.isNotBlank())
            val docRef = profileDoc(uid).collection("study_tasks").document(taskId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- QUIZ HISTORY ---

    fun observeQuizHistory(uid: String): Flow<List<QuizAttempt>> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "profiles/$uid/quiz_history"
        emitAll(
            profileDoc(uid)
                .collection("quiz_history")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        QuizAttempt::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun recordQuizAttempt(
        subjectName: String,
        unitTitle: String,
        questions: List<QuizQuestionRecord>,
        durationSeconds: Int
    ): Result<Unit> {
        var path = "profiles/unauthenticated/quiz_history"
        return try {
            val uid = requireUserId()
            require(questions.isNotEmpty()) { "Quiz must contain at least one question." }
            val boundedQuestions = questions.take(30)
            val total = boundedQuestions.size
            val correct = boundedQuestions.count { it.selectedIndex == it.correctIndex }
            val scorePercent = ((correct * 100.0) / total).toInt().coerceIn(0, 100)
            val weakTopics = boundedQuestions
                .filter { it.selectedIndex != it.correctIndex && it.topic.isNotBlank() }
                .map { it.topic.trim().take(80) }
                .distinct()
                .take(20)

            val docRef = profileDoc(uid).collection("quiz_history").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "subjectName" to subjectName.trim().take(80).ifBlank { "General" },
                    "unitTitle" to unitTitle.trim().take(120).ifBlank { "Unit Revision" },
                    "totalQuestions" to total,
                    "correctAnswers" to correct,
                    "scorePercent" to scorePercent,
                    "durationSeconds" to durationSeconds.coerceIn(0, 7200),
                    "weakTopics" to weakTopics,
                    "questions" to boundedQuestions.map { it.toFirestoreMap() },
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteQuizAttempt(attemptId: String): Result<Unit> {
        var path = "profiles/unauthenticated/quiz_history/$attemptId"
        return try {
            val uid = requireUserId()
            require(attemptId.isNotBlank())
            val docRef = profileDoc(uid).collection("quiz_history").document(attemptId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
