package neth.iecal.questphone.app.screens.etc

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import neth.iecal.questphone.backed.repositories.UserRepository
import neth.iecal.questphone.core.admin.DeviceAdminManager
import neth.iecal.questphone.core.notifications.NotificationBlockerService
import javax.inject.Inject

@HiltViewModel
class NotificationBlockerViewModel @Inject constructor(
    val userRepository: UserRepository
) : ViewModel() {

    private val _notifBlockEnabled = MutableStateFlow(userRepository.userInfo.notificationBlockEnabled)
    val notifBlockEnabled = _notifBlockEnabled.asStateFlow()

    private val _blockAllInFocus = MutableStateFlow(userRepository.userInfo.blockAllNotificationsInFocus)
    val blockAllInFocus = _blockAllInFocus.asStateFlow()

    private val _blockDistractingNotifs = MutableStateFlow(userRepository.userInfo.blockDistractingAppNotifications)
    val blockDistractingNotifs = _blockDistractingNotifs.asStateFlow()

    private val _adminEnabled = MutableStateFlow(userRepository.userInfo.adminLockEnabled)
    val adminEnabled = _adminEnabled.asStateFlow()

    fun setNotifBlock(v: Boolean) {
        _notifBlockEnabled.value = v
        userRepository.userInfo.notificationBlockEnabled = v
        userRepository.saveUserInfo()
    }

    fun setBlockAllInFocus(v: Boolean) {
        _blockAllInFocus.value = v
        userRepository.userInfo.blockAllNotificationsInFocus = v
        userRepository.saveUserInfo()
    }

    fun setBlockDistractingNotifs(v: Boolean) {
        _blockDistractingNotifs.value = v
        userRepository.userInfo.blockDistractingAppNotifications = v
        userRepository.saveUserInfo()
    }

    fun setAdminEnabled(v: Boolean) {
        _adminEnabled.value = v
        userRepository.userInfo.adminLockEnabled = v
        userRepository.saveUserInfo()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationBlockerSettingsScreen(
    navController: NavController,
    vm: NotificationBlockerViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val colors = MaterialTheme.colorScheme

    val notifBlockEnabled by vm.notifBlockEnabled.collectAsStateWithLifecycle()
    val blockAllInFocus by vm.blockAllInFocus.collectAsStateWithLifecycle()
    val blockDistractingNotifs by vm.blockDistractingNotifs.collectAsStateWithLifecycle()

    var hasNotifAccess by remember { mutableStateOf(NotificationBlockerService.isGranted(context)) }
    var hasDNDAccess by remember { mutableStateOf(NotificationBlockerService.isDNDGranted(context)) }
    var isAdminActive by remember { mutableStateOf(DeviceAdminManager.isAdminActive(context)) }

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            hasNotifAccess = NotificationBlockerService.isGranted(context)
            hasDNDAccess = NotificationBlockerService.isDNDGranted(context)
            isAdminActive = DeviceAdminManager.isAdminActive(context)
        }
    }

    val adminLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        isAdminActive = DeviceAdminManager.isAdminActive(context)
        vm.setAdminEnabled(isAdminActive)
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SettingsTopBar(
                title = "Notifications & Admin",
                subtitle = "Distraction silencing and uninstall guard",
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
            item { SettingsSectionHeader("Permissions") }

            item {
                PermissionCard(
                    title = "Notification Access",
                    description = "Required to intercept and cancel notifications from distracting apps.",
                    granted = hasNotifAccess,
                    onGrant = { NotificationBlockerService.openSettings(context) }
                )
            }

            item {
                PermissionCard(
                    title = "Do Not Disturb Access",
                    description = "Required to enable full DND silence during Deep Focus sessions.",
                    granted = hasDNDAccess,
                    onGrant = { NotificationBlockerService.openDNDSettings(context) }
                )
            }

            item { SettingsSectionHeader("Notification Blocker") }

            item {
                SettingsSectionCard {
                    GatedToggleRow(
                        title = "Enable Notification Blocker",
                        subtitle = "Block notifications from distracting apps",
                        enabled = hasNotifAccess,
                        checked = notifBlockEnabled,
                        onCheckedChange = { vm.setNotifBlock(it) }
                    )
                    HorizontalDivider(color = colors.outline.copy(alpha = 0.14f))
                    GatedToggleRow(
                        title = "Block All During Focus",
                        subtitle = "Silence every notification while Focus Mode is active",
                        enabled = hasNotifAccess && notifBlockEnabled,
                        checked = blockAllInFocus,
                        onCheckedChange = { vm.setBlockAllInFocus(it) }
                    )
                    HorizontalDivider(color = colors.outline.copy(alpha = 0.14f))
                    GatedToggleRow(
                        title = "Block Distracting App Notifications",
                        subtitle = "Cancel notifications from apps in your block list",
                        enabled = hasNotifAccess && notifBlockEnabled,
                        checked = blockDistractingNotifs,
                        onCheckedChange = { vm.setBlockDistractingNotifs(it) }
                    )
                }
            }

            item { SettingsSectionHeader("Device Admin (Optional)") }

            item {
                val activeGreen = Color(0xFF4CAF50)
                val warnAmber = Color(0xFFF59E0B)
                SettingsSectionCard(
                    accentBorder = if (isAdminActive) activeGreen.copy(alpha = 0.45f) else null
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Prevent Uninstallation",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.onSurface
                        )
                        SettingsBadge(
                            text = if (isAdminActive) "Active" else "Inactive",
                            color = if (isAdminActive) activeGreen else warnAmber
                        )
                    }
                    Text(
                        text = "Requires Device Admin deactivation before QuestPhone can be uninstalled. Useful for accountability, and reversible anytime.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                    if (!isAdminActive) {
                        Button(
                            onClick = {
                                adminLauncher.launch(DeviceAdminManager.buildActivationIntent(context))
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Activate Device Admin")
                        }
                    } else {
                        OutlinedButton(
                            onClick = {
                                DeviceAdminManager.deactivate(context)
                                isAdminActive = false
                                vm.setAdminEnabled(false)
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.error),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Deactivate Device Admin")
                        }
                    }
                    Text(
                        text = "System path: Settings > Security > Device Admins > QuestPhone",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionCard(
    title: String,
    description: String,
    granted: Boolean,
    onGrant: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val okGreen = Color(0xFF4CAF50)
    SettingsSectionCard(
        accentBorder = if (granted) okGreen.copy(alpha = 0.4f) else colors.error.copy(alpha = 0.35f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f).padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                Text(description, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            if (granted) {
                SettingsBadge(text = "Granted", color = okGreen)
            } else {
                TextButton(onClick = onGrant) { Text("Grant") }
            }
        }
    }
}

@Composable
private fun GatedToggleRow(
    title: String,
    subtitle: String,
    enabled: Boolean,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val alpha = if (enabled) 1f else 0.42f
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f).padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.onSurface.copy(alpha = alpha))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant.copy(alpha = alpha))
        }
        Switch(
            checked = checked && enabled,
            onCheckedChange = { if (enabled) onCheckedChange(it) },
            enabled = enabled
        )
    }
}
