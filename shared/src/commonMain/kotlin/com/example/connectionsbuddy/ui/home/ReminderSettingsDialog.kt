package com.example.connectionsbuddy.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.connectionsbuddy.data.ReminderSettings
import com.example.connectionsbuddy.data.formatReminderTime
import com.example.connectionsbuddy.platform.DailyPlayStatus

private val SettingsNavy = Color(0xFF1A365D)
private val SettingsMuted = Color(0xFF64748B)
private val SettingsBorder = Color(0xFFE2E8F0)
private val SettingsWarningBg = Color(0xFFFFF7ED)
private val SettingsWarningText = Color(0xFFC2410C)

internal fun shiftReminderTime(hour: Int, minute: Int, deltaMinutes: Int): Pair<Int, Int> {
    val total = ((hour * 60 + minute + deltaMinutes) % (24 * 60) + (24 * 60)) % (24 * 60)
    return (total / 60) to (total % 60)
}

@Composable
fun ReminderSettingsDialog(
    settings: ReminderSettings,
    dailyStatus: DailyPlayStatus,
    appVersion: String,
    buildDate: String,
    permissionDenied: Boolean,
    onTogglePlayReminder: (Boolean) -> Unit,
    onChangePlayTime: (Int, Int) -> Unit,
    onToggleUnfinishedReminder: (Boolean) -> Unit,
    onChangeUnfinishedTime: (Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.NotificationsActive,
                    contentDescription = null,
                    tint = SettingsNavy,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Streak Reminders",
                    color = SettingsNavy,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                DailyStatusBadge(status = dailyStatus)

                if (permissionDenied) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(SettingsWarningBg)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = "Notifications are blocked. Enable them in system settings to receive reminders.",
                            style = MaterialTheme.typography.bodySmall.copy(color = SettingsWarningText)
                        )
                    }
                }

                ReminderSection(
                    title = "Daily play reminder",
                    subtitle = "Alert me if I haven't started today's puzzle.",
                    enabled = settings.playReminderEnabled,
                    hour = settings.playReminderHour,
                    minute = settings.playReminderMinute,
                    presets = listOf(17 to 0, 18 to 0, 19 to 0),
                    decreaseLabel = "Earlier play reminder time",
                    increaseLabel = "Later play reminder time",
                    toggleLabel = "Toggle daily play reminder",
                    onToggle = onTogglePlayReminder,
                    onChangeTime = onChangePlayTime
                )

                HorizontalDivider(color = SettingsBorder)

                ReminderSection(
                    title = "Unfinished puzzle reminder",
                    subtitle = "Alert me if today's puzzle is still in progress.",
                    enabled = settings.unfinishedReminderEnabled,
                    hour = settings.unfinishedReminderHour,
                    minute = settings.unfinishedReminderMinute,
                    presets = listOf(19 to 0, 20 to 0, 21 to 0),
                    decreaseLabel = "Earlier unfinished reminder time",
                    increaseLabel = "Later unfinished reminder time",
                    toggleLabel = "Toggle unfinished puzzle reminder",
                    onToggle = onToggleUnfinishedReminder,
                    onChangeTime = onChangeUnfinishedTime
                )

                Text(
                    text = "Turn both off to disable reminders completely.",
                    style = MaterialTheme.typography.labelSmall.copy(color = SettingsMuted)
                )

                Text(
                    text = "v$appVersion · $buildDate",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = SettingsMuted.copy(alpha = 0.75f)
                    )
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun DailyStatusBadge(status: DailyPlayStatus) {
    val (bg, fg, label, showCheck) = when (status) {
        DailyPlayStatus.COMPLETED_TODAY -> StatusStyle(
            bg = Color(0xFFDCFCE7),
            fg = Color(0xFF166534),
            label = "Completed today",
            showCheck = true
        )
        DailyPlayStatus.IN_PROGRESS -> StatusStyle(
            bg = Color(0xFFEBF2FE),
            fg = Color(0xFF1D4ED8),
            label = "Puzzle in progress",
            showCheck = false
        )
        DailyPlayStatus.NOT_PLAYED_TODAY -> StatusStyle(
            bg = Color(0xFFF1F5F9),
            fg = Color(0xFF475569),
            label = "Not played today",
            showCheck = false
        )
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.15f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (showCheck) Icons.Outlined.CheckCircle else Icons.Outlined.Schedule,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "Today: $label",
                style = MaterialTheme.typography.labelMedium.copy(
                    color = fg,
                    fontWeight = FontWeight.SemiBold
                )
            )
        }
    }
}

private data class StatusStyle(
    val bg: Color,
    val fg: Color,
    val label: String,
    val showCheck: Boolean
)

@Composable
private fun ReminderSection(
    title: String,
    subtitle: String,
    enabled: Boolean,
    hour: Int,
    minute: Int,
    presets: List<Pair<Int, Int>>,
    decreaseLabel: String,
    increaseLabel: String,
    toggleLabel: String,
    onToggle: (Boolean) -> Unit,
    onChangeTime: (Int, Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = SettingsNavy,
                        fontWeight = FontWeight.Bold
                    )
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = SettingsMuted,
                        lineHeight = 16.sp
                    )
                )
            }
            Switch(
                checked = enabled,
                onCheckedChange = onToggle,
                modifier = Modifier.semantics { contentDescription = toggleLabel }
            )
        }

        if (enabled) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFF8FAFC),
                border = BorderStroke(1.dp, SettingsBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = {
                            val (newH, newM) = shiftReminderTime(hour, minute, -30)
                            onChangeTime(newH, newM)
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Remove,
                            contentDescription = decreaseLabel,
                            tint = SettingsNavy
                        )
                    }
                    Text(
                        text = formatReminderTime(hour, minute),
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = SettingsNavy,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    IconButton(
                        onClick = {
                            val (newH, newM) = shiftReminderTime(hour, minute, 30)
                            onChangeTime(newH, newM)
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = increaseLabel,
                            tint = SettingsNavy
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presets.forEach { (presetHour, presetMinute) ->
                    FilterChip(
                        selected = hour == presetHour && minute == presetMinute,
                        onClick = { onChangeTime(presetHour, presetMinute) },
                        label = {
                            Text(
                                text = formatReminderTime(presetHour, presetMinute),
                                fontSize = 11.sp
                            )
                        }
                    )
                }
            }
        }
    }
}
