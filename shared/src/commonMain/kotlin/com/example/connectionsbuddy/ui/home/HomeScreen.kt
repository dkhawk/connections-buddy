package com.example.connectionsbuddy.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.connectionsbuddy.data.ReminderSettings
import com.example.connectionsbuddy.platform.DailyPlayStatus
import com.example.connectionsbuddy.ui.theme.ConnectionsBuddyTheme
import com.example.connectionsbuddy.ui.tutorial.TutorialStepSpec
import com.example.connectionsbuddy.ui.tutorial.SpotlightOverlay
import com.example.connectionsbuddy.ui.tutorial.TutorialTargetIds
import com.example.connectionsbuddy.ui.tutorial.rememberTutorialTargetRegistry
import com.example.connectionsbuddy.ui.tutorial.tutorialTarget

private val HomeBg = Color(0xFFF7F9FA)
private val Navy = Color(0xFF1A365D)
private val AccentBlue = Color(0xFF6A9BF1)
private val AccentBlueTint = Color(0xFFEBF2FE)
private val MutedText = Color(0xFF64748B)
private val CardBorder = Color(0xFFE2E8F0)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    hasPreviousGame: Boolean,
    appVersion: String,
    buildDate: String,
    onOpenImage: () -> Unit,
    onResumeGame: () -> Unit,
    onOpenConnectionsGame: () -> Unit = {},
    showTutorial: Boolean = false,
    onStartTutorial: () -> Unit = {},
    onStartDemoPuzzle: () -> Unit = {},
    onDismissTutorial: () -> Unit = {},
    reminderSettings: ReminderSettings = ReminderSettings(),
    dailyPlayStatus: DailyPlayStatus = DailyPlayStatus.NOT_PLAYED_TODAY,
    notificationPermissionDenied: Boolean = false,
    onRequestNotificationPermission: ((Boolean) -> Unit) -> Unit = { it(true) },
    onUpdateReminderSettings: (ReminderSettings) -> Unit = {},
    onOpenSettings: (() -> Unit)? = null
) {
    val tutorialRegistry = rememberTutorialTargetRegistry()
    var tutorialStepIndex by remember(showTutorial) { mutableStateOf(0) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    val tutorialSteps = remember(hasPreviousGame, appVersion, buildDate) {
        buildList {
            add(
                TutorialStepSpec(
                    targetId = null,
                    title = "Welcome to Connections Buddy!",
                    description = "Let's take a quick tour of the app, then watch a short simulation of solving a classic puzzle.",
                    primaryLabel = "Start Tour →",
                    footerNote = "Version $appVersion · Built $buildDate"
                )
            )
            add(
                TutorialStepSpec(
                    targetId = TutorialTargetIds.HOME_IMPORT_CARD,
                    title = "Two ways to import",
                    description = "Share a screenshot straight from the puzzle app, or pick a saved screenshot from your photos."
                )
            )
            add(
                TutorialStepSpec(
                    targetId = TutorialTargetIds.HOME_OPEN_IMAGE,
                    title = "Open a puzzle screenshot",
                    description = "Tap here to choose a screenshot. You'll crop the 4×4 grid once per screen size, review any red OCR warnings, and start organizing."
                )
            )
            if (hasPreviousGame) {
                add(
                    TutorialStepSpec(
                        targetId = TutorialTargetIds.HOME_RESUME_GAME,
                        title = "Resume where you left off",
                        description = "Your current board and colors are saved automatically. Tap here anytime to pick back up."
                    )
                )
            }
            add(
                TutorialStepSpec(
                    targetId = TutorialTargetIds.HOME_HELP_ICON,
                    title = "Replay this tour anytime",
                    description = "Tap the ? icon whenever you want a refresher. Next, see how to crop a screenshot, fix OCR errors, and play a sample puzzle.",
                    primaryLabel = "Screenshot Steps →"
                )
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = HomeBg,
            topBar = {
                TopAppBar(
                    title = {},
                    actions = {
                        IconButton(
                            onClick = {
                                if (onOpenSettings != null) {
                                    onOpenSettings()
                                } else {
                                    showSettingsDialog = true
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = "Reminder settings",
                                tint = Navy
                            )
                        }
                        IconButton(
                            onClick = onStartTutorial,
                            modifier = Modifier.tutorialTarget(tutorialRegistry, TutorialTargetIds.HOME_HELP_ICON)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                                contentDescription = "How to use",
                                tint = Navy
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = HomeBg)
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 480.dp)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Hero mini 4x4 reverse-rainbow tile badge
                    ReverseRainbowBadge()

                    Spacer(modifier = Modifier.height(20.dp))

                    Text(
                        text = "Connections Buddy",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            color = Navy,
                            letterSpacing = (-0.5).sp
                        ),
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "Organize puzzle words before you guess.",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = MutedText,
                            lineHeight = 21.sp
                        ),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )

                    Spacer(modifier = Modifier.height(28.dp))

                    // Import options card
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .tutorialTarget(tutorialRegistry, TutorialTargetIds.HOME_IMPORT_CARD),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, CardBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                text = "IMPORT A PUZZLE",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = MutedText,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                )
                            )
                            ImportHintRow(
                                icon = Icons.Outlined.Share,
                                title = "Share a screenshot",
                                subtitle = "Tap to open NYT Games (or Connections in browser), then share a screenshot here.",
                                onClick = onOpenConnectionsGame,
                                showExternalIcon = true
                            )
                            HorizontalDivider(color = CardBorder)
                            ImportHintRow(
                                icon = Icons.Outlined.PhotoLibrary,
                                title = "Open an image",
                                subtitle = "Choose an existing puzzle screenshot from your photos.",
                                onClick = onOpenImage
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(28.dp))

                    Button(
                        onClick = onOpenImage,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .tutorialTarget(tutorialRegistry, TutorialTargetIds.HOME_OPEN_IMAGE),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AccentBlue,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Open Image",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (hasPreviousGame) {
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = onResumeGame,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .tutorialTarget(tutorialRegistry, TutorialTargetIds.HOME_RESUME_GAME),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Color.White,
                                contentColor = Navy
                            ),
                            border = BorderStroke(1.dp, CardBorder)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Resume Previous Game",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    TextButton(onClick = onStartTutorial) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                            contentDescription = null,
                            tint = AccentBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "How to Use",
                            color = AccentBlue,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "v$appVersion · $buildDate",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = MutedText.copy(alpha = 0.8f)
                        ),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        if (showSettingsDialog) {
            ReminderSettingsDialog(
                settings = reminderSettings,
                dailyStatus = dailyPlayStatus,
                appVersion = appVersion,
                buildDate = buildDate,
                permissionDenied = notificationPermissionDenied,
                onTogglePlayReminder = { enabled ->
                    if (enabled) {
                        onRequestNotificationPermission { granted ->
                            if (granted) {
                                onUpdateReminderSettings(reminderSettings.copy(playReminderEnabled = true))
                            }
                        }
                    } else {
                        onUpdateReminderSettings(reminderSettings.copy(playReminderEnabled = false))
                    }
                },
                onChangePlayTime = { hour, minute ->
                    onUpdateReminderSettings(
                        reminderSettings.copy(
                            playReminderHour = hour,
                            playReminderMinute = minute
                        )
                    )
                },
                onToggleUnfinishedReminder = { enabled ->
                    if (enabled) {
                        onRequestNotificationPermission { granted ->
                            if (granted) {
                                onUpdateReminderSettings(reminderSettings.copy(unfinishedReminderEnabled = true))
                            }
                        }
                    } else {
                        onUpdateReminderSettings(reminderSettings.copy(unfinishedReminderEnabled = false))
                    }
                },
                onChangeUnfinishedTime = { hour, minute ->
                    onUpdateReminderSettings(
                        reminderSettings.copy(
                            unfinishedReminderHour = hour,
                            unfinishedReminderMinute = minute
                        )
                    )
                },
                onDismiss = { showSettingsDialog = false }
            )
        }

        if (showTutorial) {
            val safeIndex = tutorialStepIndex.coerceIn(0, tutorialSteps.lastIndex)
            SpotlightOverlay(
                step = tutorialSteps[safeIndex],
                stepIndex = safeIndex,
                totalSteps = tutorialSteps.size,
                registry = tutorialRegistry,
                onNext = {
                    if (safeIndex < tutorialSteps.lastIndex) {
                        tutorialStepIndex = safeIndex + 1
                    } else {
                        onStartDemoPuzzle()
                    }
                },
                onBack = if (safeIndex > 0) {
                    { tutorialStepIndex = safeIndex - 1 }
                } else {
                    null
                },
                onSkip = onDismissTutorial
            )
        }
    }
}

@Composable
private fun ReverseRainbowBadge() {
    val rowColors = listOf(
        Color(0xFFD7B4F3), // Purple
        Color(0xFF92D2F2), // Blue
        Color(0xFFA0E6BA), // Green
        Color(0xFFFFD384)  // Yellow
    )
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, CardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            rowColors.forEach { rowColor ->
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    repeat(4) {
                        Box(
                            modifier = Modifier
                                .size(width = 16.dp, height = 12.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(rowColor)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ImportHintRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)? = null,
    showExternalIcon: Boolean = false
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(AccentBlueTint),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = AccentBlue,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    color = Navy,
                    fontWeight = FontWeight.Bold
                )
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = MutedText,
                    lineHeight = 18.sp
                )
            )
        }
        if (showExternalIcon) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                contentDescription = "Open NYT Connections",
                tint = AccentBlue,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenPreview() {
    ConnectionsBuddyTheme {
        HomeScreen(
            hasPreviousGame = true,
            appVersion = "1.1.0",
            buildDate = "Dec 26, 2026",
            onOpenImage = {},
            onResumeGame = {}
        )
    }
}
