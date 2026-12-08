package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOutUser
import com.example.data.ClavioAiService
import com.example.data.ClavioRepository
import com.example.firebase.configureAppCheck
import com.example.ui.components.ClavioCenteredBrandLockup
import com.example.ui.components.ClavioLogoMark
import com.example.ui.components.ClavioOfficialWordmark
import com.example.ui.components.PlanBadge
import com.example.ui.components.UpgradeToProModal
import com.example.ui.screens.AiTutorScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ExamPlannerScreen
import com.example.ui.screens.NotesVaultScreen
import com.example.ui.screens.PracticeQuizScreen
import com.example.ui.screens.ProfileAndPlansScreen
import com.example.ui.screens.ProgressTrackerScreen
import com.example.ui.theme.ClavioTheme
import com.example.ui.theme.DeepNavySurface
import com.example.ui.theme.MidnightNavy
import com.example.viewmodel.ClavioViewModel
import com.example.viewmodel.DataState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay

enum class ClavioTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    PROGRESS("Progress", Icons.Rounded.Insights, Icons.Outlined.Insights, "nav_progress"),
    TUTOR("AI Tutor", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_tutor"),
    NOTES("Notes", Icons.Rounded.MenuBook, Icons.Outlined.MenuBook, "nav_notes"),
    PLANNER("Planner", Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_planner"),
    QUIZ("Quiz", Icons.Rounded.Quiz, Icons.Outlined.Quiz, "nav_quiz")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent BEFORE Compose UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        setContent {
            ClavioTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    ClavioAppRoot()
                }
            }
        }
    }
}

@Composable
private fun ClavioAppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var showSplash by rememberSaveable { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        delay(850L)
        showSplash = false
    }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (currentUser == null) {
            AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
        } else {
            val uid = currentUser!!.uid
            key(uid) {
                AuthenticatedClavioShell(currentUserId = uid)
            }
        }

        // Branded Splash Overlay with prominent centered official Clavio logo on #0B192C navy
        AnimatedVisibility(
            visible = showSplash,
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MidnightNavy),
                contentAlignment = Alignment.Center
            ) {
                ClavioCenteredBrandLockup(
                    wordmarkHeight = 64.dp,
                    subtitle = "AI Study Companion"
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedClavioShell(currentUserId: String) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: ClavioViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                ClavioViewModel(
                    userId = currentUserId,
                    repository = ClavioRepository(appContext),
                    aiService = ClavioAiService()
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val unitsState by viewModel.examUnitsState.collectAsStateWithLifecycle()
    val notesState by viewModel.notesState.collectAsStateWithLifecycle()
    val tasksState by viewModel.tasksState.collectAsStateWithLifecycle()
    val quizHistoryState by viewModel.quizHistoryState.collectAsStateWithLifecycle()
    val progressSnapshot by viewModel.progressSnapshot.collectAsStateWithLifecycle()

    val tutorMessages by viewModel.tutorMessages.collectAsStateWithLifecycle()
    val isTutorLoading by viewModel.isTutorLoading.collectAsStateWithLifecycle()
    val tutorStreamingText by viewModel.tutorStreamingText.collectAsStateWithLifecycle()
    val tutorError by viewModel.tutorError.collectAsStateWithLifecycle()
    val isGeneratingSummary by viewModel.isGeneratingSummary.collectAsStateWithLifecycle()
    val quizState by viewModel.quizState.collectAsStateWithLifecycle()

    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val upgradeModalReason by viewModel.upgradeModalReason.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusyAction.collectAsStateWithLifecycle()

    val profile = (profileState as? DataState.Success)?.data
    val examUnits = (unitsState as? DataState.Success)?.data.orEmpty()
    val notes = (notesState as? DataState.Success)?.data.orEmpty()
    val tasks = (tasksState as? DataState.Success)?.data.orEmpty()
    val quizHistory = (quizHistoryState as? DataState.Success)?.data.orEmpty()

    var currentTab by rememberSaveable { mutableStateOf(ClavioTab.PROGRESS) }
    var showProfilePlans by rememberSaveable { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    // Surface Firestore listener errors cleanly via snackbar
    val streamError = listOf(profileState, unitsState, notesState, tasksState, quizHistoryState)
        .filterIsInstance<DataState.Error>()
        .firstOrNull()
        ?.message
    LaunchedEffect(streamError) {
        if (!streamError.isNullOrBlank()) {
            snackbarHostState.showSnackbar(streamError)
        }
    }

    if (showProfilePlans) {
        ProfileAndPlansScreen(
            profile = profile,
            isBusy = isBusy,
            onSaveProfile = { name, college, degree, sem ->
                viewModel.saveProfile(name, college, degree, sem)
            },
            onSwitchPlan = { tier -> viewModel.switchPlanTier(tier) },
            onSignOut = {
                signOutUser(credentialManager = credentialManager, scope = scope)
            },
            onBack = { showProfilePlans = false }
        )
    } else {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            Scaffold(
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MidnightNavy
                        ),
                        title = {
                            ClavioOfficialWordmark(
                                height = 28.dp
                            )
                        },
                        actions = {
                            PlanBadge(
                                isPro = profile?.isProPlan() == true,
                                onClick = { showProfilePlans = true }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            IconButton(
                                onClick = { showProfilePlans = true },
                                modifier = Modifier.testTag("open_profile_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountCircle,
                                    contentDescription = "Profile and subscription plans"
                                )
                            }
                        }
                    )
                },
                bottomBar = {
                    if (!useNavRail) {
                        NavigationBar(
                            containerColor = DeepNavySurface
                        ) {
                            ClavioTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavRail) {
                        NavigationRail(
                            containerColor = DeepNavySurface,
                            header = {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                ) {
                                    ClavioLogoMark(size = 38.dp)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "clavio",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        ) {
                            ClavioTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        when (currentTab) {
                            ClavioTab.PROGRESS -> ProgressTrackerScreen(
                                profile = profile,
                                snapshot = progressSnapshot,
                                recentQuizzes = quizHistory,
                                isBusy = isBusy,
                                onCompleteOnboarding = { name, college, degree, sem ->
                                    viewModel.saveProfile(name, college, degree, sem)
                                },
                                onJumpToPlanner = { currentTab = ClavioTab.PLANNER },
                                onJumpToQuiz = { currentTab = ClavioTab.QUIZ },
                                onUpgradeClick = { showProfilePlans = true }
                            )

                            ClavioTab.TUTOR -> AiTutorScreen(
                                profile = profile,
                                examUnits = examUnits,
                                messages = tutorMessages,
                                isLoading = isTutorLoading,
                                streamingText = tutorStreamingText,
                                errorMessage = tutorError,
                                onAskTutor = viewModel::askAiTutor,
                                onSaveMessageToNotes = viewModel::saveTutorMessageToVault,
                                onClearChat = viewModel::clearTutorChat,
                                onUpgradeClick = { showProfilePlans = true }
                            )

                            ClavioTab.NOTES -> NotesVaultScreen(
                                profile = profile,
                                notes = notes,
                                examUnits = examUnits,
                                isGeneratingSummary = isGeneratingSummary,
                                onSaveNote = viewModel::saveNote,
                                onDeleteNote = viewModel::deleteNote,
                                onGenerateAiSummary = viewModel::generateAndSaveAiSummary,
                                onUpgradeClick = { showProfilePlans = true }
                            )

                            ClavioTab.PLANNER -> ExamPlannerScreen(
                                examUnits = examUnits,
                                tasks = tasks,
                                onSaveUnit = viewModel::saveExamUnit,
                                onCycleUnitStatus = viewModel::cycleUnitStatus,
                                onDeleteUnit = viewModel::deleteExamUnit,
                                onSaveTask = viewModel::saveTask,
                                onToggleTask = viewModel::toggleTaskCompleted,
                                onDeleteTask = viewModel::deleteTask
                            )

                            ClavioTab.QUIZ -> PracticeQuizScreen(
                                profile = profile,
                                examUnits = examUnits,
                                quizHistory = quizHistory,
                                quizState = quizState,
                                onStartQuiz = viewModel::startNewQuiz,
                                onSelectOption = viewModel::selectQuizOption,
                                onNavigateQuestion = viewModel::navigateQuizQuestion,
                                onTickTimer = viewModel::tickQuizTimer,
                                onSubmitQuiz = viewModel::submitActiveQuiz,
                                onRetryQuiz = viewModel::retryReviewedQuiz,
                                onResetToSetup = viewModel::resetQuizToSetup,
                                onUpgradeClick = { showProfilePlans = true }
                            )
                        }
                    }
                }
            }
        }
    }

    upgradeModalReason?.let { reason ->
        UpgradeToProModal(
            reason = reason,
            isBusy = isBusy,
            onActivatePro = { viewModel.switchPlanTier("pro") },
            onDismiss = { viewModel.dismissUpgradeModal() }
        )
    }
}
