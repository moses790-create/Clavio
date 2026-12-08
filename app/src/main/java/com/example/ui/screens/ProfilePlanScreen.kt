package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.PlanLimits
import com.example.data.StudentProfile
import com.example.ui.components.ClavioCenteredBrandLockup
import com.example.ui.components.ClavioWordmark
import com.example.ui.theme.CoralBright
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.DeepNavySurface
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.NavyOutline
import com.example.ui.theme.OnNavySecondary
import com.example.ui.theme.SparkWhite
import com.example.ui.theme.WarmAmber

private val DEGREE_PRESETS = listOf(
    "B.Tech CSE",
    "B.E. ECE",
    "B.Sc Computer Science",
    "B.Sc Physics",
    "B.A. Economics",
    "B.Com",
    "BCA",
    "BBA"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileAndPlansScreen(
    profile: StudentProfile?,
    isBusy: Boolean,
    onSaveProfile: (String, String, String, Int) -> Unit,
    onSwitchPlan: (String) -> Unit,
    onSignOut: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var fullName by remember(profile?.fullName) { mutableStateOf(profile?.fullName.orEmpty()) }
    var college by remember(profile?.college) { mutableStateOf(profile?.college.orEmpty()) }
    var degree by remember(profile?.degreeDepartment) { mutableStateOf(profile?.degreeDepartment.orEmpty()) }
    var semester by remember(profile?.semester) { mutableIntStateOf(profile?.semester ?: 1) }

    val isPro = profile?.isProPlan() == true

    Scaffold(
        containerColor = MidnightNavy,
        topBar = {
            TopAppBar(
                title = {
                    ClavioWordmark(
                        wordmarkHeight = 22.dp,
                        showBadge = true,
                        badgeSize = 32.dp,
                        subtitle = "Profile & Plans"
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("profile_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = "Sign out"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Current Plan & Daily Quota Card on Deep Navy surface (#13243D)
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = DeepNavySurface,
                border = BorderStroke(1.dp, NavyOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .background(
                            Brush.linearGradient(
                                listOf(DeepNavySurface, Color(0xFF1A3154))
                            )
                        )
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "CURRENT SUBSCRIPTION",
                                style = MaterialTheme.typography.labelSmall,
                                color = OnNavySecondary
                            )
                            Text(
                                text = if (isPro) "Clavio Pro · ₹19/mo" else "Clavio Free · ₹0/mo",
                                style = MaterialTheme.typography.headlineSmall,
                                color = SparkWhite
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (isPro) WarmAmber.copy(alpha = 0.2f) else CoralPrimary.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, if (isPro) WarmAmber else CoralPrimary)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WorkspacePremium,
                                    contentDescription = null,
                                    tint = if (isPro) WarmAmber else SparkWhite,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (isPro) "ACTIVE PRO" else "FREE TIER",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (isPro) WarmAmber else SparkWhite
                                )
                            }
                        }
                    }

                    QuotaMeterRow(
                        label = "AI Study Tutor",
                        used = profile?.effectiveTutorUsed() ?: 0,
                        max = PlanLimits.FREE_TUTOR_DAILY,
                        isPro = isPro
                    )
                    QuotaMeterRow(
                        label = "AI Unit Summaries",
                        used = profile?.effectiveSummariesUsed() ?: 0,
                        max = PlanLimits.FREE_SUMMARY_DAILY,
                        isPro = isPro
                    )
                    QuotaMeterRow(
                        label = "AI Practice Quizzes",
                        used = profile?.effectiveQuizzesUsed() ?: 0,
                        max = PlanLimits.FREE_QUIZ_DAILY,
                        isPro = isPro
                    )
                    Text(
                        text = "Daily Free quotas reset automatically at midnight (Last sync: ${profile?.lastResetDate ?: "Today"}).",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF94A3B8)
                    )
                }
            }

            // Free vs. Pro Plan Comparison
            Text(
                text = "Compare Plans (Free ₹0 vs. Pro ₹19/mo)",
                style = MaterialTheme.typography.titleLarge
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PlanCompareCard(
                    title = "Free Plan",
                    price = "₹0 / mo",
                    isCurrent = !isPro,
                    highlighted = false,
                    perks = listOf(
                        "5 AI Tutor queries / day",
                        "2 AI Unit Summaries / day",
                        "2 Practice Quizzes / day",
                        "Standard Exam Planner",
                        "Basic Progress Tracker"
                    ),
                    actionLabel = if (!isPro) "Current Plan" else "Switch to Free",
                    enabled = isPro && !isBusy,
                    onClick = { onSwitchPlan("free") },
                    testTag = "select_free_plan_button",
                    modifier = Modifier.weight(1f)
                )

                PlanCompareCard(
                    title = "Pro Plan",
                    price = "₹19 / mo",
                    isCurrent = isPro,
                    highlighted = true,
                    perks = listOf(
                        "Unlimited AI Tutor queries",
                        "Unlimited Unit Summaries",
                        "Unlimited Practice Quizzes",
                        "Detailed Weak-Topic Analytics",
                        "Priority Gemini AI access"
                    ),
                    actionLabel = if (isPro) "Current Plan" else "Upgrade · ₹19",
                    enabled = !isPro && !isBusy,
                    onClick = { onSwitchPlan("pro") },
                    testTag = "upgrade_pro_button",
                    modifier = Modifier.weight(1f)
                )
            }

            // Student Academic Profile Form
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.School,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Student Academic Profile",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }

                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it.take(80) },
                        label = { Text("Full Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_name_input")
                    )

                    OutlinedTextField(
                        value = college,
                        onValueChange = { college = it.take(120) },
                        label = { Text("College / University") },
                        placeholder = { Text("e.g., Anna University, Delhi University, VIT") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_college_input")
                    )

                    OutlinedTextField(
                        value = degree,
                        onValueChange = { degree = it.take(100) },
                        label = { Text("Degree & Department") },
                        placeholder = { Text("e.g., B.Tech CSE, B.Sc Physics, B.A. English") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_degree_input")
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        DEGREE_PRESETS.forEach { preset ->
                            FilterChip(
                                selected = degree.equals(preset, ignoreCase = true),
                                onClick = { degree = preset },
                                label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    Text(
                        text = "Current Semester: Sem $semester",
                        style = MaterialTheme.typography.titleSmall
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        (1..8).forEach { sem ->
                            FilterChip(
                                selected = semester == sem,
                                onClick = { semester = sem },
                                label = { Text("Sem $sem") }
                            )
                        }
                    }

                    Button(
                        onClick = { onSaveProfile(fullName, college, degree, semester) },
                        enabled = fullName.isNotBlank() && !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("save_profile_button")
                    ) {
                        Text(if (isBusy) "Saving..." else "Save Academic Profile")
                    }
                }
            }

            OutlinedButton(
                onClick = onSignOut,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("profile_sign_out_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sign Out (${profile?.email.orEmpty().ifBlank { "Google Account" }})")
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun QuotaMeterRow(
    label: String,
    used: Int,
    max: Int,
    isPro: Boolean
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.bodySmall, color = Color(0xFFE2E8F0))
            Text(
                text = if (isPro) "$used used · Unlimited" else "$used / $max used",
                style = MaterialTheme.typography.labelSmall,
                color = if (isPro) EmeraldSuccess else if (used >= max) CoralBright else Color(0xFFCBD5E1)
            )
        }
        LinearProgressIndicator(
            progress = { if (isPro) 1f else (used.toFloat() / max.toFloat()).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = if (isPro) EmeraldSuccess else if (used >= max) CoralBright else CoralPrimary,
            trackColor = Color(0xFF284369)
        )
    }
}

@Composable
private fun PlanCompareCard(
    title: String,
    price: String,
    isCurrent: Boolean,
    highlighted: Boolean,
    perks: List<String>,
    actionLabel: String,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = if (highlighted) Color(0xFF182C4C) else DeepNavySurface,
        border = BorderStroke(
            width = if (highlighted) 1.5.dp else 1.dp,
            color = if (highlighted) CoralPrimary else NavyOutline
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = SparkWhite
            )
            Text(
                text = price,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = if (highlighted) CoralPrimary else SparkWhite
            )
            perks.forEach { perk ->
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = if (highlighted) CoralPrimary else EmeraldSuccess,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(14.dp)
                    )
                    Text(
                        text = perk,
                        style = MaterialTheme.typography.bodySmall,
                        color = OnNavySecondary
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onClick,
                enabled = enabled,
                shape = RoundedCornerShape(12.dp),
                colors = if (highlighted) {
                    ButtonDefaults.buttonColors(containerColor = CoralPrimary, contentColor = SparkWhite)
                } else {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(testTag)
            ) {
                Text(
                    text = if (isCurrent) "Active" else actionLabel,
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingProfilePromptCard(
    profile: StudentProfile,
    isBusy: Boolean,
    onSave: (String, String, String, Int) -> Unit
) {
    var name by remember(profile.fullName) { mutableStateOf(profile.fullName) }
    var college by remember { mutableStateOf(profile.college) }
    var degree by remember { mutableStateOf(profile.degreeDepartment) }
    var semester by remember { mutableIntStateOf(profile.semester) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = DeepNavySurface,
        border = BorderStroke(1.5.dp, CoralPrimary.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MidnightNavy)
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                ClavioCenteredBrandLockup(
                    wordmarkHeight = 40.dp,
                    subtitle = "AI Study Companion"
                )
            }
            Text(
                text = "Personalize Clavio for your degree",
                style = MaterialTheme.typography.titleMedium,
                color = CoralPrimary
            )
            Text(
                text = "Add your college, department, and semester so Gemini tailors answers and quizzes to your Indian university syllabus.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = college,
                onValueChange = { college = it.take(120) },
                label = { Text("College / University") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_college_input")
            )
            OutlinedTextField(
                value = degree,
                onValueChange = { degree = it.take(100) },
                label = { Text("Degree & Department (e.g., B.Tech CSE / B.Sc Maths)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_degree_input")
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                (1..8).forEach { sem ->
                    FilterChip(
                        selected = semester == sem,
                        onClick = { semester = sem },
                        label = { Text("Sem $sem") }
                    )
                }
            }
            Button(
                onClick = { onSave(name.ifBlank { "Student" }, college, degree, semester) },
                enabled = !isBusy,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_complete_button")
            ) {
                Text(if (isBusy) "Saving..." else "Save & Start Studying")
            }
        }
    }
}
