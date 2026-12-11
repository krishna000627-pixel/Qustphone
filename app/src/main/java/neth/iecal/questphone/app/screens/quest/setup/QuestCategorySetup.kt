package neth.iecal.questphone.app.screens.quest.setup

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import neth.iecal.questphone.app.screens.quest.QUEST_CATEGORIES

@Composable
fun QuestCategoryPicker(
    selectedCategory: String,
    selectedColor: Long,
    onCategorySelected: (String, Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    var customCategory by remember { mutableStateOf("") }
    val allCategories = QUEST_CATEGORIES + listOf("Custom" to 0xFF607D8BL)

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Category",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = cs.onSurface
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(allCategories) { (name, colorVal) ->
                val isSelected = selectedCategory == name
                val chipColor = Color(colorVal)
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isSelected) chipColor.copy(alpha = 0.2f) else cs.surfaceContainerHighest,
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) chipColor else cs.outlineVariant.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { onCategorySelected(name, colorVal) }
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) chipColor else cs.onSurfaceVariant
                        )
                    }
                }
            }
        }
        if (selectedCategory == "Custom") {
            OutlinedTextField(
                value = customCategory,
                onValueChange = {
                    customCategory = it
                    onCategorySelected(it, selectedColor)
                },
                label = { Text("Custom category name") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
