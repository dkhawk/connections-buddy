package com.example.connectionsbuddy.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Spellcheck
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
import com.example.connectionsbuddy.ui.theme.ConnectionsBuddyTheme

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
    onResumeGame: () -> Unit
) {
    var showHelpDialog by remember { mutableStateOf(false) }

    if (showHelpDialog) {
        HelpTutorialDialog(
            appVersion = appVersion,
            buildDate = buildDate,
            onDismiss = { showHelpDialog = false }
        )
    }

    Scaffold(
        containerColor = HomeBg,
        topBar = {
            TopAppBar(
                title = {},
                actions = {
                    IconButton(onClick = { showHelpDialog = true }) {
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
                    modifier = Modifier.fillMaxWidth(),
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
                            subtitle = "Take a screenshot of the puzzle and share it directly to Connections Buddy."
                        )
                        HorizontalDivider(color = CardBorder)
                        ImportHintRow(
                            icon = Icons.Outlined.PhotoLibrary,
                            title = "Open an image",
                            subtitle = "Choose an existing puzzle screenshot from your photos."
                        )
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))

                Button(
                    onClick = onOpenImage,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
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
                            .height(54.dp),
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

                TextButton(onClick = { showHelpDialog = true }) {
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
    subtitle: String
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth()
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
    }
}

@Composable
private fun HelpTutorialDialog(
    appVersion: String,
    buildDate: String,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = {
            Text(
                text = "How to Use",
                style = MaterialTheme.typography.titleLarge.copy(
                    color = Navy,
                    fontWeight = FontWeight.ExtraBold
                )
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                TutorialStep(
                    icon = Icons.Outlined.Share,
                    title = "1. Import a puzzle",
                    description = "Share a screenshot directly to Connections Buddy, or tap Open Image to select one from your photos."
                )
                TutorialStep(
                    icon = Icons.Outlined.Crop,
                    title = "2. Calibrate the grid",
                    description = "Drag the green box edges or corners around the 4×4 tiles. Your crop is saved separately for each screen size (like portrait vs. unfolded)."
                )
                TutorialStep(
                    icon = Icons.Outlined.Spellcheck,
                    title = "3. Verify words & images",
                    description = "Possible OCR errors are highlighted in red. Tap any tile to edit text, pick a spelling suggestion, or switch non-word tiles (like emojis) to their cropped image."
                )
                TutorialStep(
                    icon = Icons.Outlined.Palette,
                    title = "4. Assign colors",
                    description = "Tap a colored handle on the left (Purple, Blue, Green, or Yellow) to select it, then tap up to 4 tiles. Double-tap a word to edit it, or long-press to search the web."
                )
                TutorialStep(
                    icon = Icons.Outlined.DragIndicator,
                    title = "5. Reorder rows",
                    description = "Grab the grip handle on the left edge of any row and drag up or down to arrange groups into reverse rainbow order."
                )
                HorizontalDivider(color = CardBorder)
                Text(
                    text = "Version $appVersion · Built $buildDate",
                    style = MaterialTheme.typography.labelSmall.copy(color = MutedText),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AccentBlue,
                    contentColor = Color.White
                )
            ) {
                Text("Got it", fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun TutorialStep(
    icon: ImageVector,
    title: String,
    description: String
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(AccentBlueTint),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = AccentBlue,
                modifier = Modifier.size(18.dp)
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
                text = description,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = MutedText,
                    lineHeight = 18.sp
                )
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
