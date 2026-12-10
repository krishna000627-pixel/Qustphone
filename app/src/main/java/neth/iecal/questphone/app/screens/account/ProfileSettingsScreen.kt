package neth.iecal.questphone.app.screens.account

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
import neth.iecal.questphone.app.screens.etc.SettingsSectionCard
import neth.iecal.questphone.app.screens.etc.SettingsSectionHeader
import neth.iecal.questphone.app.screens.etc.SettingsTopBar
import neth.iecal.questphone.app.theme.LocalCustomTheme
import neth.iecal.questphone.backed.repositories.UserRepository
import javax.inject.Inject

@HiltViewModel
class ProfileSettingsViewModel @Inject constructor(
    val userRepository: UserRepository
) : ViewModel() {
    val info get() = userRepository.userInfo
    fun save() = userRepository.saveUserInfo()
}

@Composable
fun ProfileSettingsScreen(
    navController: NavController,
    vm: ProfileSettingsViewModel = hiltViewModel()
) {
    val info = vm.info
    val colors = MaterialTheme.colorScheme
    val currency = LocalCustomTheme.current.labels.currency

    var fullName    by remember { mutableStateOf(info.full_name) }
    var dob         by remember { mutableStateOf(info.profileDob) }
    var profileType by remember { mutableStateOf(info.profileType) }
    var classField  by remember { mutableStateOf(info.profileClass) }
    var skills      by remember { mutableStateOf(info.profileSkills) }
    var sideHustle  by remember { mutableStateOf(info.profileSideHustle) }
    var focusStart  by remember { mutableStateOf("${info.focusStartHour}:${info.focusStartMin.toString().padStart(2, '0')}") }
    var focusEnd    by remember { mutableStateOf("${info.focusEndHour}:${info.focusEndMin.toString().padStart(2, '0')}") }
    var coinRatio   by remember { mutableStateOf(info.coinToMinuteRatio.toString()) }
    var appName     by remember { mutableStateOf(info.launcherAppName) }

    fun saveAll() {
        info.full_name = fullName
        info.profileDob = dob
        info.profileType = profileType
        info.profileClass = classField
        info.profileSkills = skills
        info.profileSideHustle = sideHustle
        runCatching {
            val (sh, sm) = focusStart.split(":").map { it.toInt() }
            info.focusStartHour = sh; info.focusStartMin = sm
        }
        runCatching {
            val (eh, em) = focusEnd.split(":").map { it.toInt() }
            info.focusEndHour = eh; info.focusEndMin = em
        }
        info.coinToMinuteRatio = coinRatio.toIntOrNull() ?: 100
        info.launcherAppName = appName.ifBlank { "QuestPhone" }
        vm.save()
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SettingsTopBar(
                title = "Profile Settings",
                subtitle = "Identity, focus window & reward rate",
                onBack = { saveAll(); navController.popBackStack() },
                actions = {
                    TextButton(onClick = { saveAll(); navController.popBackStack() }) {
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
            contentPadding = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SettingsSectionHeader("Identity")
                SettingsSectionCard {
                    ProfileField("Full Name", fullName) { fullName = it }
                    ProfileField("Date of Birth (DD/MM/YY)", dob) { dob = it }

                    Text(
                        text = "Profile Track",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("school", "college", "work").forEach { type ->
                            FilterChip(
                                selected = profileType == type,
                                onClick = { profileType = type },
                                label = { Text(type.replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }

                    ProfileField(
                        label = when (profileType) {
                            "school" -> "Class (e.g. 12th PCM)"
                            "college" -> "Course (e.g. B.Tech CSE)"
                            else -> "Role (e.g. Software Engineer)"
                        },
                        value = classField
                    ) { classField = it }
                    ProfileField("Skills", skills) { skills = it }
                    ProfileField("Side Project (optional)", sideHustle) { sideHustle = it }
                }
            }

            item {
                SettingsSectionHeader("Focus Schedule")
                SettingsSectionCard {
                    Text(
                        text = "Mon–Fri focus window (24-hour format, e.g. 7:50 to 16:00)",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = focusStart,
                            onValueChange = { focusStart = it },
                            label = { Text("Start (H:MM)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = focusEnd,
                            onValueChange = { focusEnd = it },
                            label = { Text("End (H:MM)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item {
                SettingsSectionHeader("$currency to Free Time")
                SettingsSectionCard {
                    Text(
                        text = "How many ${currency.lowercase()} equal 1 minute of free screen time",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                    ProfileField("$currency per minute (e.g. 100)", coinRatio) { coinRatio = it }
                    val c = coinRatio.toIntOrNull() ?: 100
                    Text(
                        text = "$c ${currency.lowercase()} = 1 minute free time",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF4CAF50)
                    )
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun ProfileField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        shape = RoundedCornerShape(12.dp)
    )
}
