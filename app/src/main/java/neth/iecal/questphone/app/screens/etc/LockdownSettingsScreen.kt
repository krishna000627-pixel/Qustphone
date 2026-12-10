package neth.iecal.questphone.app.screens.etc

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.navigation.NavController
import dagger.hilt.android.lifecycle.HiltViewModel
import neth.iecal.questphone.backed.repositories.UserRepository
import javax.inject.Inject

@HiltViewModel
class LockdownSettingsViewModel @Inject constructor(
    val userRepository: UserRepository
) : ViewModel() {
    var escalationEnabled by mutableStateOf(userRepository.userInfo.lockdownEscalationEnabled)

    fun setEscalation(v: Boolean) {
        escalationEnabled = v
        userRepository.userInfo.lockdownEscalationEnabled = v
        userRepository.saveUserInfo()
    }

    fun resetMissedDays() {
        userRepository.userInfo.missedQuestDays = 0
        userRepository.userInfo.panicButtonCooldownMs = 0L
        userRepository.saveUserInfo()
    }

    val missedDays get() = userRepository.userInfo.missedQuestDays
    val panicCooldownRemaining get() = LockdownEscalationManager.panicCooldownSeconds(userRepository)
}

@Composable
fun LockdownSettingsScreen(
    navController: NavController,
    vm: LockdownSettingsViewModel = hiltViewModel()
) {
    val colors = MaterialTheme.colorScheme
    var refreshTick by remember { mutableIntStateOf(0) }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SettingsTopBar(
                title = "Lockdown Escalation",
                subtitle = "Automatic discipline rules for missed days",
                onBack = { navController.popBackStack() }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SettingsSectionHeader("Escalation Policy")
                SettingsSectionCard {
                    SettingsToggleRow(
                        title = "Enable Lockdown Escalation",
                        subtitle = "Missing quests 3 days in a row activates Stranger Mode for 24 hours and adds a 60s panic-button cooldown.",
                        checked = vm.escalationEnabled,
                        onCheckedChange = { vm.setEscalation(it) }
                    )
                }
            }

            item(key = refreshTick) {
                SettingsSectionHeader("Current Status")
                SettingsSectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Consecutive Missed Days",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                        SettingsBadge(
                            text = "${vm.missedDays} / 3",
                            color = if (vm.missedDays >= 2) colors.error else colors.primary
                        )
                    }

                    val cooldown = vm.panicCooldownRemaining
                    if (cooldown > 0) {
                        Surface(
                            color = colors.errorContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Panic button locked for ${cooldown / 60}m ${cooldown % 60}s",
                                modifier = Modifier.padding(12.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onErrorContainer,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    } else {
                        Surface(
                            color = Color(0xFF4CAF50).copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No active lockdown",
                                modifier = Modifier.padding(12.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF4CAF50),
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            vm.resetMissedDays()
                            refreshTick++
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.45f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.primary)
                    ) {
                        Text("Reset Missed Day Counter", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
