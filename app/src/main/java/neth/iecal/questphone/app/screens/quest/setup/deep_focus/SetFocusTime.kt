package neth.iecal.questphone.app.screens.quest.setup.deep_focus

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nethical.questphone.data.quest.focus.FocusTimeConfig

@Composable
fun SetFocusTimeUI(
    focusTime: FocusTimeConfig,
    onUpdate: (FocusTimeConfig) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        TimeInputRow(
            label = "Initial Focus Time",
            description = "Starting duration for your focus sessions",
            time = focusTime.initialTime,
            unit = focusTime.initialUnit,
            onUpdate = { value, unit ->
                val initial = convertToMinutes(value, unit)
                val goal = convertToMinutes(focusTime.finalTime, focusTime.finalUnit)
                if (initial in 0..goal) {
                    onUpdate(focusTime.copy(initialTime = value, initialUnit = unit))
                }
            }
        )

        TimeInputRow(
            label = "Daily Increment",
            description = "Minutes added to your target each day",
            time = focusTime.incrementTime,
            unit = focusTime.incrementUnit,
            availableUnits = listOf("m"),
            onUpdate = { value, unit ->
                onUpdate(focusTime.copy(incrementTime = value, incrementUnit = unit))
            }
        )

        TimeInputRow(
            label = "Goal Focus Time",
            description = "Maximum duration to build up to",
            time = focusTime.finalTime,
            unit = focusTime.finalUnit,
            onUpdate = { value, unit ->
                val initial = convertToMinutes(focusTime.initialTime, focusTime.initialUnit)
                val goal = convertToMinutes(value, unit)
                if (goal >= initial) {
                    onUpdate(focusTime.copy(finalTime = value, finalUnit = unit))
                }
            }
        )
    }
}

@Composable
fun TimeInputRow(
    label: String,
    description: String = "",
    time: String,
    unit: String,
    onUpdate: (String, String) -> Unit,
    availableUnits: List<String> = listOf("h", "m")
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            color = cs.onSurface,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.titleSmall
        )
        if (description.isNotEmpty()) {
            Text(
                text = description,
                color = cs.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
        }
        TimeUnitSelector(
            selectedUnit = unit,
            onSelect = { onUpdate(time, it) },
            units = availableUnits,
            time = time,
            onUpdate = onUpdate,
            unit = unit,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun TimeUnitSelector(
    selectedUnit: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    time: String,
    unit: String,
    onUpdate: (String, String) -> Unit,
    units: List<String>
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = cs.surfaceContainerLowest,
            border = BorderStroke(1.dp, cs.outlineVariant),
            modifier = Modifier
                .weight(0.38f)
                .height(44.dp)
        ) {
            BasicTextField(
                value = time,
                onValueChange = { newValue ->
                    if (newValue.isEmpty() || newValue.all { it.isDigit() }) {
                        onUpdate(newValue, unit)
                    }
                },
                singleLine = true,
                cursorBrush = SolidColor(cs.primary),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                textStyle = TextStyle(
                    color = cs.onSurface,
                    fontSize = 16.sp,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.SemiBold
                ),
                modifier = Modifier.fillMaxWidth(),
                decorationBox = { innerTextField ->
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .padding(horizontal = 8.dp)
                    ) {
                        if (time.isEmpty()) {
                            Text(
                                text = "0",
                                color = cs.onSurfaceVariant.copy(alpha = 0.5f),
                                fontSize = 16.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                        innerTextField()
                    }
                }
            )
        }

        Row(
            modifier = Modifier.weight(0.62f),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            units.forEach { currentUnit ->
                val isSelected = selectedUnit == currentUnit
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) cs.primary else cs.surfaceContainerHighest,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isSelected) cs.primary else cs.outlineVariant.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelect(currentUnit) }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (currentUnit == "h") "Hours" else "Minutes",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isSelected) cs.onPrimary else cs.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/**
 * Converts time to minutes based on the unit ("h" or "m").
 */
fun convertToMinutes(value: String, unit: String): Int {
    val time = value.toIntOrNull() ?: return 0
    return if (unit == "h") time * 60 else time
}