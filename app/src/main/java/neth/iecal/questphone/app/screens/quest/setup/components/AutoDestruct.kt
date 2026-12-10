package neth.iecal.questphone.app.screens.quest.setup.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import neth.iecal.questphone.data.QuestInfoState
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private const val NEVER_DESTRUCT_DATE = "9999-06-21"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateSelector(
    title: String = "Auto Destroy",
    initialDate: String = NEVER_DESTRUCT_DATE,
    onSelected: (String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    var showDialog by remember { mutableStateOf(false) }
    var currentDate by remember(initialDate) { mutableStateOf(initialDate) }

    val isNever = currentDate.isBlank() || currentDate == NEVER_DESTRUCT_DATE
    val todayMillis = remember { Instant.now().toEpochMilli() }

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
                imageVector = Icons.Rounded.EventBusy,
                contentDescription = null,
                tint = if (isNever) cs.onSurfaceVariant else cs.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface
                )
                Text(
                    text = if (isNever) "Never" else "Expires on $currentDate",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isNever) cs.onSurfaceVariant else cs.primary
                )
            }

            if (!isNever) {
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        currentDate = NEVER_DESTRUCT_DATE
                        onSelected(NEVER_DESTRUCT_DATE)
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear date",
                        tint = cs.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = cs.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }

    if (showDialog) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = todayMillis,
            initialDisplayedMonthMillis = todayMillis,
            yearRange = (LocalDate.now().year)..(LocalDate.now().year + 10)
        )
        DatePickerDialog(
            onDismissRequest = { showDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = datePickerState.selectedDateMillis
                        if (millis != null) {
                            val formatted = LocalDate.ofEpochDay(millis / 86_400_000)
                                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
                            currentDate = formatted
                            onSelected(formatted)
                        }
                        showDialog = false
                    }
                ) {
                    Text("Save", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(
                state = datePickerState,
                showModeToggle = true
            )
        }
    }
}

@Composable
fun AutoDestruct(questInfoState: QuestInfoState) {
    DateSelector(
        title = "Auto Destroy",
        initialDate = questInfoState.initialAutoDestruct
    ) {
        questInfoState.initialAutoDestruct = it
    }
}