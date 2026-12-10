package neth.iecal.questphone.app.screens.quest.setup.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import neth.iecal.questphone.data.QuestInfoState
import nethical.questphone.data.DayOfWeek

@Composable
fun SelectDaysOfWeek(
    baseQuest: QuestInfoState,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val cs = MaterialTheme.colorScheme
    val allDays = DayOfWeek.entries.toSet()
    val weekdays = setOf(
        DayOfWeek.MON,
        DayOfWeek.TUE,
        DayOfWeek.WED,
        DayOfWeek.THU,
        DayOfWeek.FRI
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Repeat Days",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface
                )
                Text(
                    text = if (baseQuest.selectedDays.isEmpty()) {
                        "Pick at least one day"
                    } else if (baseQuest.selectedDays.size == 7) {
                        "Every day"
                    } else {
                        "${baseQuest.selectedDays.size} days selected"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (baseQuest.selectedDays.isEmpty()) cs.error else cs.onSurfaceVariant
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                QuickDayChip(
                    label = "Every Day",
                    selected = baseQuest.selectedDays == allDays,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        baseQuest.selectedDays = allDays
                    }
                )
                QuickDayChip(
                    label = "Weekdays",
                    selected = baseQuest.selectedDays == weekdays,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        baseQuest.selectedDays = weekdays
                    }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            DayOfWeek.entries.forEach { day ->
                DayPillButton(
                    day = day,
                    isSelected = day in baseQuest.selectedDays,
                    onToggle = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        baseQuest.selectedDays = if (day in baseQuest.selectedDays) {
                            baseQuest.selectedDays - day
                        } else {
                            baseQuest.selectedDays + day
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun QuickDayChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (selected) cs.primaryContainer else cs.surfaceContainerHighest,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) cs.primary.copy(alpha = 0.5f) else cs.outlineVariant.copy(alpha = 0.5f)
        ),
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun DayPillButton(
    day: DayOfWeek,
    isSelected: Boolean,
    onToggle: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) cs.primary else cs.surfaceContainerHighest,
        animationSpec = tween(durationMillis = 160),
        label = "dayBg"
    )
    val fgColor by animateColorAsState(
        targetValue = if (isSelected) cs.onPrimary else cs.onSurfaceVariant,
        animationSpec = tween(durationMillis = 160),
        label = "dayFg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) cs.primary else cs.outlineVariant.copy(alpha = 0.5f),
        animationSpec = tween(durationMillis = 160),
        label = "dayBorder"
    )

    Surface(
        onClick = onToggle,
        shape = CircleShape,
        color = bgColor,
        contentColor = fgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.size(40.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            Text(
                text = day.name.first().toString(),
                fontSize = 14.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}