package neth.iecal.questphone.app.screens.etc

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.navigation.NavController
import dagger.hilt.android.lifecycle.HiltViewModel
import neth.iecal.questphone.app.screens.soloLeveling.SoloLevelingStorage
import neth.iecal.questphone.backed.repositories.UserRepository
import neth.iecal.questphone.core.rpg.AppRenameDefaults
import javax.inject.Inject

data class RpgTermEntry(
    val label: String,
    val defaultTerm: String,
    val getter: (UserRepository) -> String,
    val setter: (UserRepository, String) -> Unit
)

@HiltViewModel
class RpgSettingsViewModel @Inject constructor(
    val userRepository: UserRepository
) : ViewModel() {

    var rpgEnabled by mutableStateOf(userRepository.userInfo.rpgModeEnabled)
    var appRenameEnabled by mutableStateOf(userRepository.userInfo.rpgAppRenameEnabled)
    var appliedStyle by mutableStateOf(
        userRepository.userInfo.appRenames.let { renames ->
            AppRenameDefaults.STYLES.firstOrNull { style ->
                AppRenameDefaults.forStyle(style).any { (k, v) -> renames[k] == v }
            } ?: ""
        }
    )

    val termEntries = listOf(
        RpgTermEntry("Quest / Task", "Quest",
            { it.userInfo.rpgTermQuest }, { r, v -> r.userInfo.rpgTermQuest = v; r.saveUserInfo() }),
        RpgTermEntry("Coins / Currency", "Gold",
            { it.userInfo.rpgTermCoins }, { r, v -> r.userInfo.rpgTermCoins = v; r.saveUserInfo() }),
        RpgTermEntry("Level", "Power Level",
            { it.userInfo.rpgTermLevel }, { r, v -> r.userInfo.rpgTermLevel = v; r.saveUserInfo() }),
        RpgTermEntry("Streak", "Discipline",
            { it.userInfo.rpgTermStreak }, { r, v -> r.userInfo.rpgTermStreak = v; r.saveUserInfo() }),
        RpgTermEntry("XP", "Cultivation XP",
            { it.userInfo.rpgTermXp }, { r, v -> r.userInfo.rpgTermXp = v; r.saveUserInfo() }),
        RpgTermEntry("App Drawer", "Grimoire",
            { it.userInfo.rpgTermAppDrawer }, { r, v -> r.userInfo.rpgTermAppDrawer = v; r.saveUserInfo() }),
        RpgTermEntry("Settings", "Sanctum",
            { it.userInfo.rpgTermSettings }, { r, v -> r.userInfo.rpgTermSettings = v; r.saveUserInfo() }),
        RpgTermEntry("Store", "Emporium",
            { it.userInfo.rpgTermStore }, { r, v -> r.userInfo.rpgTermStore = v; r.saveUserInfo() }),
    )

    fun toggleRpgEnabled(v: Boolean) {
        rpgEnabled = v
        userRepository.userInfo.rpgModeEnabled = v
        userRepository.saveUserInfo()
    }

    fun toggleAppRename(v: Boolean) {
        appRenameEnabled = v
        userRepository.userInfo.rpgAppRenameEnabled = v
        userRepository.saveUserInfo()
    }

    fun applyRenameStyle(style: String, overwrite: Boolean = false) {
        AppRenameDefaults.applyStyle(style, userRepository, overwrite)
        appliedStyle = style
        appRenameEnabled = true
        userRepository.userInfo.rpgAppRenameEnabled = true
        userRepository.saveUserInfo()
    }

    fun clearRenameStyle(style: String) {
        AppRenameDefaults.clearStyle(style, userRepository)
        appliedStyle = ""
        userRepository.saveUserInfo()
    }

    fun resetTerms() {
        userRepository.userInfo.apply {
            rpgTermQuest = "Mission"
            rpgTermCoins = "Gold"
            rpgTermLevel = "Power Level"
            rpgTermStreak = "Discipline"
            rpgTermXp = "Cultivation XP"
            rpgTermAppDrawer = "Grimoire"
            rpgTermSettings = "Sanctum"
            rpgTermStore = "Emporium"
        }
        userRepository.saveUserInfo()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RpgSettingsScreen(navController: NavController, vm: RpgSettingsViewModel = hiltViewModel()) {
    val colors = MaterialTheme.colorScheme

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SettingsTopBar(
                title = "RPG Mode",
                subtitle = "Terminology, app renames, and immersion",
                onBack = { navController.popBackStack() }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp)
        ) {
            item {
                SettingsSectionHeader("Core Mode")
                SettingsSectionCard {
                    SettingsToggleRow(
                        title = "Enable RPG Mode",
                        subtitle = "Renames UI labels to custom RPG terms across the launcher.",
                        checked = vm.rpgEnabled,
                        onCheckedChange = { vm.toggleRpgEnabled(it) }
                    )
                }
            }

            item {
                SettingsSectionHeader("App Rename Style")
                SettingsSectionCard {
                    Text(
                        "Rename apps across your launcher in one tap using built-in presets.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )

                    val styleInfo = mapOf(
                        "rpg" to Triple(
                            "RPG",
                            Color(0xFFF59E0B),
                            "Chrome -> Iron Browser, YouTube -> Bard's Stage, Notes -> Tome of Notes"
                        ),
                        "friendly" to Triple(
                            "Friendly",
                            Color(0xFF4CAF50),
                            "Clean short labels. Chrome -> Chrome, YouTube -> YouTube, Maps -> Maps"
                        ),
                        "minimal" to Triple(
                            "Minimal",
                            Color(0xFF38BDF8),
                            "Ultra short. Chrome -> Browser, YouTube -> Video, WhatsApp -> Chat"
                        )
                    )

                    styleInfo.forEach { (style, info) ->
                        val (label, color, preview) = info
                        val isActive = vm.appliedStyle == style
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .border(
                                    width = if (isActive) 1.5.dp else 1.dp,
                                    color = if (isActive) color else colors.outline.copy(alpha = 0.22f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { if (!isActive) vm.applyRenameStyle(style, true) }
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isActive,
                                onClick = { if (!isActive) vm.applyRenameStyle(style, true) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(label, style = MaterialTheme.typography.titleSmall, color = color)
                                Text(preview, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                            }
                            if (isActive) {
                                TextButton(onClick = { vm.clearRenameStyle(style) }) {
                                    Text("Clear", fontSize = 11.sp, color = colors.error)
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .border(
                                width = if (vm.appliedStyle.isBlank()) 1.5.dp else 1.dp,
                                color = if (vm.appliedStyle.isBlank()) colors.primary else colors.outline.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable {
                                if (vm.appliedStyle.isNotBlank()) vm.clearRenameStyle(vm.appliedStyle)
                                vm.toggleAppRename(false)
                            }
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = vm.appliedStyle.isBlank(),
                            onClick = {
                                if (vm.appliedStyle.isNotBlank()) vm.clearRenameStyle(vm.appliedStyle)
                                vm.toggleAppRename(false)
                            }
                        )
                        Column {
                            Text("Real Names", style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                            Text(
                                "Use original app names from Android",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }

                    Text(
                        "Tip: Long-press any app in the drawer to rename it individually.",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.primary
                    )
                }
            }

            item {
                AnimatedVisibility(visible = vm.rpgEnabled) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SettingsSectionHeader("Custom UI Terms")
                            TextButton(onClick = { vm.resetTerms() }) { Text("Reset Defaults") }
                        }
                        SettingsSectionCard {
                            vm.termEntries.forEachIndexed { idx, entry ->
                                var value by remember { mutableStateOf(entry.getter(vm.userRepository)) }
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "${entry.label} (default: ${entry.defaultTerm})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onSurfaceVariant
                                    )
                                    OutlinedTextField(
                                        value = value,
                                        onValueChange = {
                                            value = it
                                            if (it.isNotBlank()) entry.setter(vm.userRepository, it)
                                        },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                        placeholder = { Text(entry.defaultTerm) }
                                    )
                                }
                                if (idx < vm.termEntries.lastIndex) {
                                    HorizontalDivider(color = colors.outline.copy(alpha = 0.14f))
                                }
                            }
                        }
                    }
                }
            }

            item {
                var useWallpaper by remember {
                    mutableStateOf(vm.userRepository.userInfo.useDeviceWallpaper)
                }
                SettingsSectionHeader("Visual Bridge")
                SettingsSectionCard {
                    SettingsToggleRow(
                        title = "Use Device Wallpaper",
                        subtitle = "Show your phone's wallpaper behind the launcher UI.",
                        checked = useWallpaper,
                        onCheckedChange = {
                            useWallpaper = it
                            vm.userRepository.userInfo.useDeviceWallpaper = it
                            vm.userRepository.saveUserInfo()
                            val ctx2 = navController.context
                            ctx2.getSharedPreferences("user_info", android.content.Context.MODE_PRIVATE)
                                .edit().putBoolean("useDeviceWallpaper", it).apply()
                        }
                    )
                }
            }

            item {
                var slEnabled by remember { mutableStateOf(SoloLevelingStorage.isEnabled(navController.context)) }
                var gateEnabled by remember { mutableStateOf(SoloLevelingStorage.isGateWarningEnabled(navController.context)) }
                SettingsSectionHeader("Solo Leveling Mode")
                SettingsSectionCard {
                    SettingsToggleRow(
                        title = "Solo Leveling Mode",
                        subtitle = "Transform the launcher into a Solo Leveling IRL progression system.",
                        checked = slEnabled,
                        onCheckedChange = {
                            slEnabled = it
                            SoloLevelingStorage.setEnabled(navController.context, it)
                            vm.userRepository.userInfo.soloLevelingMode = it
                            vm.userRepository.saveUserInfo()
                        }
                    )
                    if (slEnabled) {
                        HorizontalDivider(color = colors.outline.copy(alpha = 0.14f))
                        SettingsToggleRow(
                            title = "Gate Warnings",
                            subtitle = "Show a warning prompt before opening distraction apps.",
                            checked = gateEnabled,
                            onCheckedChange = {
                                gateEnabled = it
                                SoloLevelingStorage.setGateWarningEnabled(navController.context, it)
                            }
                        )
                    }
                }
            }
        }
    }
}
