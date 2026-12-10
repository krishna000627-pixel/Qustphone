package neth.iecal.questphone.app.screens.quest.setup.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import neth.iecal.questphone.data.QuestInfoState
import nethical.questphone.core.core.utils.formatHour

@Composable
fun SetTimeRange(initialTimeRange: QuestInfoState) {
    val cs = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    var showDialog by remember { mutableStateOf(false) }

    val startHour = initialTimeRange.initialTimeRange.getOrElse(0) { 0 }.coerceIn(0, 23)
    val endHour = initialTimeRange.initialTimeRange.getOrElse(1) { 24 }.coerceIn(startHour + 1, 24)
    val isFullDay = startHour == 0 && endHour == 24
    val valueText = if (isFullDay) "Full Day" else "${formatHour(startHour)} – ${formatHour(endHour)}"

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = cs.surfaceContainerHighest.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                showDialog = true
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Schedule,
                contentDescription = null,
                tint = cs.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Active Window",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface
                )
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isFullDay) cs.onSurfaceVariant else cs.primary
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = cs.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }

    if (showDialog) {
        TimeRangeDialog(
            initialStartHour = startHour,
            initialEndHour = endHour,
            onDismiss = { showDialog = false },
            onConfirm = { newStart, newEnd ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                val normalizedEnd = if (newEnd == 0) 24 else newEnd
                initialTimeRange.initialTimeRange = listOf(newStart, normalizedEnd)
                showDialog = false
            }
        )
    }
}

@Composable
fun TimeRangeDialog(
    initialStartHour: Int,
    initialEndHour: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    var startHour by remember { mutableIntStateOf(initialStartHour.coerceIn(0, 23)) }
    var endHour by remember { mutableIntStateOf(initialEndHour.coerceIn(startHour + 1, 24)) }
    val haptic = LocalHapticFeedback.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cs.surfaceContainerHigh,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Active Window",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface
                )
                TextButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        startHour = 0
                        endHour = 24
                    }
                ) {
                    Text("Full Day", style = MaterialTheme.typography.labelMedium)
                }
            }
        },
        text = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Start",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    HourPicker(
                        selectedHour = startHour,
                        availableHours = (0..23).toList(),
                        onHourSelected = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            startHour = it
                            if (endHour <= startHour) endHour = startHour + 1
                        }
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "End",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    HourPicker(
                        selectedHour = endHour,
                        availableHours = ((startHour + 1)..24).toList(),
                        onHourSelected = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            endHour = it
                        }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(startHour, endHour) }) {
                Text("Save", fontWeight = FontWeight.SemiBold, color = cs.primary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = cs.onSurfaceVariant)
            }
        }
    )
}

@Composable
fun HourPicker(
    selectedHour: Int,
    availableHours: List<Int>,
    onHourSelected: (Int) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(selectedHour, availableHours) {
        val index = availableHours.indexOf(selectedHour)
        if (index >= 0) {
            listState.animateScrollToItem(index, scrollOffset = -56)
        }
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = cs.surfaceContainerLowest,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.4f)),
        modifier = Modifier
            .height(176.dp)
            .width(104.dp)
    ) {
        LazyColumn(
            state = listState,
            horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = PaddingValues(vertical = 56.dp)
        ) {
            items(availableHours) { hour ->
                val isSelected = hour == selectedHour
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            onHourSelected(hour)
                            coroutineScope.launch {
                                val index = availableHours.indexOf(hour)
                                if (index >= 0) {
                                    listState.animateScrollToItem(index, scrollOffset = -56)
                                }
                            }
                        }
                        .padding(vertical = 6.dp)
                ) {
                    Text(
                        text = formatHour(hour),
                        fontSize = if (isSelected) 17.sp else 14.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) cs.primary else cs.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
