package neth.iecal.questphone.app.screens.etc

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.navigation.NavController
import dagger.hilt.android.lifecycle.HiltViewModel
import neth.iecal.questphone.backed.repositories.UserRepository
import javax.inject.Inject

@HiltViewModel
class StatSettingsViewModel @Inject constructor(
    val userRepository: UserRepository
) : ViewModel()

@Composable
fun StatSettingsScreen(
    navController: NavController,
    vm: StatSettingsViewModel = hiltViewModel()
) {
    val colors = MaterialTheme.colorScheme
    val sp = vm.userRepository.userInfo.statPoints
    var name1 by remember { mutableStateOf(sp.name1) }
    var name2 by remember { mutableStateOf(sp.name2) }
    var name3 by remember { mutableStateOf(sp.name3) }
    var name4 by remember { mutableStateOf(sp.name4) }

    val statColors = listOf(Color(0xFFE05A55), Color(0xFF9B6BFF), Color(0xFF38BDF8), Color(0xFF4CAF50))
    val vals = listOf(sp.value1, sp.value2, sp.value3, sp.value4)
    val names = listOf(name1, name2, name3, name4)
    val setters = listOf<(String) -> Unit>(
        { name1 = it }, { name2 = it }, { name3 = it }, { name4 = it }
    )

    fun save() {
        vm.userRepository.userInfo.statPoints = sp.copy(
            name1 = name1.ifBlank { "Strength" },
            name2 = name2.ifBlank { "Intelligence" },
            name3 = name3.ifBlank { "Focus" },
            name4 = name4.ifBlank { "Discipline" }
        )
        vm.userRepository.saveUserInfo()
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SettingsTopBar(
                title = "Stat Settings",
                subtitle = "Rename your 4 RPG attributes",
                onBack = { save(); navController.popBackStack() },
                actions = {
                    TextButton(onClick = { save(); navController.popBackStack() }) {
                        Text("Save", color = colors.primary, fontWeight = FontWeight.Bold)
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            items(4) { i ->
                val accent = statColors[i]
                val value = vals[i]
                SettingsSectionCard(accentBorder = accent.copy(alpha = 0.35f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "$value",
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
                        SettingsBadge(text = "Attribute ${i + 1}", color = accent)
                    }
                    LinearProgressIndicator(
                        progress = { (value % 100) / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = accent,
                        trackColor = colors.surfaceVariant
                    )
                    OutlinedTextField(
                        value = names[i],
                        onValueChange = { setters[i](it) },
                        label = { Text("Attribute Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                    )
                }
            }

            item {
                SettingsSectionHeader("Allocation Guide")
                SettingsSectionCard {
                    listOf(
                        "Attribute 1 (Strength) — physical training, exercise, sports",
                        "Attribute 2 (Intelligence) — study, reading, learning",
                        "Attribute 3 (Focus) — deep work, meditation, no-phone blocks",
                        "Attribute 4 (Discipline) — daily habits, routines, consistency"
                    ).forEach { tip ->
                        Text(
                            text = tip,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
