package neth.iecal.questphone.app.screens.etc

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import androidx.navigation.NavController
import dagger.hilt.android.lifecycle.HiltViewModel
import neth.iecal.questphone.app.navigation.RootRoute
import neth.iecal.questphone.app.theme.LocalCustomTheme
import neth.iecal.questphone.backed.repositories.QuestRepository
import neth.iecal.questphone.backed.repositories.UserRepository
import neth.iecal.questphone.core.sync.QuestBlockBridge
import neth.iecal.questphone.core.focus.*
import neth.iecal.questphone.core.services.LockScreenService
import neth.iecal.questphone.core.sync.SyncState
import neth.iecal.questphone.core.sync.SyncViewModel
import nethical.questphone.core.core.utils.managers.isAccessibilityServiceEnabled
import nethical.questphone.core.core.utils.managers.isSetAsAssistantApp
import nethical.questphone.core.core.utils.managers.isSetToDefaultLauncher
import nethical.questphone.core.core.utils.managers.openAssistantSettings
import nethical.questphone.core.core.utils.managers.openDefaultLauncherSettings
import javax.inject.Inject

@HiltViewModel
class LauncherSettingsViewModel @Inject constructor(
    val userRepository: UserRepository,
    val questRepository: QuestRepository,
) : ViewModel() {
    fun syncWithQuestBlock(context: Context) {
        viewModelScope.launch {
            val u = userRepository.userInfo
            val count = questRepository.getAllQuestsAsList().count { !it.is_destroyed }
            QuestBlockBridge.requestSync(context, u.coins, u.xp, u.streak.currentStreak, count)
        }
    }

    fun pushBalanceToQuestBlock(context: Context) {
        viewModelScope.launch {
            val u = userRepository.userInfo
            val count = questRepository.getAllQuestsAsList().count { !it.is_destroyed }
            QuestBlockBridge.pushBalanceReconcile(context, u.coins, u.xp, u.streak.currentStreak, count)
        }
    }

    fun pullBalanceFromQuestBlock(context: Context): Boolean {
        val snap = QuestBlockBridge.refreshStatus(context)
        if (snap.peerCoins < 0) return false
        userRepository.reconcileExternalCoins(snap.peerCoins, "Pulled balance from QuestBlock")
        return true
    }

    fun pushQuestsToQuestBlock(context: Context, onSent: (Int) -> Unit) {
        viewModelScope.launch {
            val u = userRepository.userInfo
            val list = questRepository.getAllQuestsAsList().filter { !it.is_destroyed }
            QuestBlockBridge.pushQuests(context, list, u.coins, u.xp, u.streak.currentStreak)
            onSent(list.size)
        }
    }
    fun getHiddenPackages(): Set<String> = userRepository.getHiddenPackages()
    fun unhidePackage(pkg: String) {
        userRepository.unhidePackage(pkg)
    }
    fun getPluginPackages(): Set<String> = userRepository.getPluginPackages()
    fun addPlugin(pkg: String) { userRepository.addPluginPackage(pkg) }
    fun removePlugin(pkg: String) { userRepository.removePluginPackage(pkg) }
    fun getAllInstalledApps(context: Context): List<android.content.pm.ApplicationInfo> =
        context.packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
            .filter { context.packageManager.getLaunchIntentForPackage(it.packageName) != null }
            .sortedBy { context.packageManager.getApplicationLabel(it).toString() }

    // -- Game Booster Plugin -----------------------------------------------
    fun getGameBoosterPackage(): String = userRepository.getGameBoosterPackage()
    fun getGameBoosterName(): String = userRepository.getGameBoosterName()
    fun setGameBoosterPackage(pkg: String, displayName: String = "") = userRepository.setGameBoosterPackage(pkg, displayName)
    fun getGameApps(): Set<String> = userRepository.getGameApps()
    fun addGameApp(pkg: String) = userRepository.addGameApp(pkg)
    fun removeGameApp(pkg: String) = userRepository.removeGameApp(pkg)

    fun getSidePanelHidden(): Set<String> = userRepository.getSidePanelHidden()
    fun setPanelItemHidden(key: String, hidden: Boolean) = userRepository.setPanelItemHidden(key, hidden)
    fun getSidePanelOrder(): List<String> = userRepository.getSidePanelOrder()
    fun saveSidePanelOrder(order: List<String>) = userRepository.saveSidePanelOrder(order)

    // Stranger mode whitelist
    fun getStrangerWhitelist(context: Context): Set<String> =
        context.getStrangerWhitelist()
    fun saveStrangerWhitelist(context: Context, set: Set<String>) {
        context.saveStrangerWhitelist(set)
        userRepository.updateStrangerWhitelistSaved(set)
    }

    // Custom voice actions (kept for sub-screen compatibility)
    fun getCustomVoiceActions() = userRepository.getCustomVoiceActions()
    fun addVoiceAction(action: nethical.questphone.data.CustomVoiceAction) =
        userRepository.addCustomVoiceAction(action)
    fun removeVoiceAction(phrase: String) = userRepository.removeCustomVoiceAction(phrase)

    // Study quota
    fun getPrimeStudyPackage() = userRepository.getPrimeStudyPackage()
    fun setPrimeStudyPackage(pkg: String) = userRepository.setPrimeStudyPackage(pkg)
    fun getDailyStudyQuotaHours() = userRepository.getDailyStudyQuotaHours()
    fun setDailyStudyQuotaHours(hours: Float) = userRepository.setDailyStudyQuotaHours(hours)
    fun setStudyQuotaBlockDate(date: String) = userRepository.setStudyQuotaBlockDate(date)
    fun getStudyApps() = userRepository.getStudyApps()
}

// All possible panel item keys — must match HomeScreen allSidePanelItems contentDesc
val ALL_PANEL_ITEMS = listOf(
    "Customize", "Ascension Hall", "Store", "Add Quest",
    "Profile", "Quest Analytics",
    "Focus Timer", "Settings"
)
// Settings must always be visible
val PANEL_ALWAYS_VISIBLE = setOf("Settings")

private enum class SettingsCategory(val label: String) {
    ALL("All"),
    LAUNCHER("Launcher"),
    FOCUS("Focus"),
    PRIVACY("Privacy"),
    RPG("RPG"),
    SYNC("Sync"),
    LIFE("Life"),
    SYSTEM("System")
}

private fun hasUsageStatsAccess(context: Context): Boolean {
    return try {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        mode == AppOpsManager.MODE_ALLOWED
    } catch (_: Exception) {
        false
    }
}

private fun isIgnoringBatteryOptimizations(context: Context): Boolean {
    return try {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        pm.isIgnoringBatteryOptimizations(context.packageName)
    } catch (_: Exception) {
        false
    }
}

private fun hasNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    } else true
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LauncherSettingsScreen(
    navController: NavController,
    settingsVm: LauncherSettingsViewModel = hiltViewModel(),
    syncVm: SyncViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val themeLabels = LocalCustomTheme.current.labels

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(SettingsCategory.ALL) }
    var permissionsExpanded by remember { mutableStateOf(false) }
    var sidePanelExpanded by remember { mutableStateOf(false) }
    var wifiSyncExpanded by remember { mutableStateOf(false) }

    // Live states
    var focusEnabled by remember { mutableStateOf(context.isFocusSchedulingEnabled()) }
    var strangerMode by remember { mutableStateOf(context.isStrangerMode()) }
    val serverRunning by syncVm.serverRunning.collectAsState()
    val syncState by syncVm.syncState.collectAsState()
    val deviceIp by syncVm.deviceIp.collectAsState()
    var targetIp by remember { mutableStateOf("") }

    // Permission states (checked on demand — never forced on app launch)
    var refreshTick by remember { mutableIntStateOf(0) }
    val isDefaultLauncher = remember(refreshTick) { isSetToDefaultLauncher(context) }
    val hasUsageAccess = remember(refreshTick) { hasUsageStatsAccess(context) }
    val hasOverlay = remember(refreshTick) { Settings.canDrawOverlays(context) }
    val hasAccessibility = remember(refreshTick) { isAccessibilityServiceEnabled(context, LockScreenService::class.java) }
    val hasBatteryKeepAlive = remember(refreshTick) { isIgnoringBatteryOptimizations(context) }
    var hasNotifPerm by remember(refreshTick) { mutableStateOf(hasNotificationPermission(context)) }
    val grantedCount = listOf(
        isDefaultLauncher, hasUsageAccess, hasOverlay, hasAccessibility, hasBatteryKeepAlive, hasNotifPerm
    ).count { it }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPerm = granted
        refreshTick++
    }


    // Side panel state
    var panelVisibility by remember {
        mutableStateOf(
            ALL_PANEL_ITEMS.associateWith { key ->
                key !in settingsVm.getSidePanelHidden()
            }.toMutableMap()
        )
    }
    var panelOrder by remember {
        val saved = settingsVm.getSidePanelOrder().filter { it in ALL_PANEL_ITEMS }
        val order = if (saved.isEmpty()) ALL_PANEL_ITEMS.toMutableList()
        else (saved + ALL_PANEL_ITEMS.filter { it !in saved }).toMutableList()
        mutableStateOf(order)
    }

    fun navigateSafe(route: String) {
        try {
            navController.navigate(route) { launchSingleTop = true }
        } catch (_: Exception) {}
    }

    fun matches(category: SettingsCategory, vararg keywords: String): Boolean {
        if (selectedCategory != SettingsCategory.ALL && selectedCategory != category) return false
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) return true
        return keywords.any { it.lowercase().contains(q) } || category.label.lowercase().contains(q)
    }

    val showLauncher = matches(SettingsCategory.LAUNCHER, "customize", "theme", "wallpaper", "side panel", "hidden apps", "widgets", "profile", "launcher")
    val showFocus = matches(SettingsCategory.FOCUS, "focus", "gatekeeper", "study", "quota", "tracker", "timer", "pomodoro", "time limit", "youtube", "screen time", "notification", "lockdown", "game booster")
    val showPrivacy = matches(SettingsCategory.PRIVACY, "stranger", "whitelist", "app locker", "pin", "privacy")
    val showRpg = matches(SettingsCategory.RPG, "ascension", "play hub", "stats", "rpg", "coin", "reward", "transaction", "stat", "quest", "json", "converter")
    val showSync = matches(SettingsCategory.SYNC, "backup", "restore", "github", "wifi", "sync", "plugin", "store")
    val showLife = matches(SettingsCategory.LIFE, "my life", "notes", "flashcards", "people", "tools")
    val showSystem = matches(SettingsCategory.SYSTEM, "assistant", "setup", "wizard", "onboard", "crash", "debug", "permission", "battery", "system")

    Scaffold(
        containerColor = scheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = scheme.background),
                navigationIcon = {
                    IconButton(onClick = { try { navController.popBackStack() } catch (_: Exception) {} }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(themeLabels.settings, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(scheme.primary.copy(alpha = 0.14f))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                "v528",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = scheme.primary
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        "Search settings, categories, tools...",
                        fontSize = 14.sp,
                        color = scheme.onSurface.copy(alpha = 0.45f)
                    )
                },
                leadingIcon = {
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = null,
                        tint = scheme.onSurface.copy(alpha = 0.55f),
                        modifier = Modifier.size(20.dp)
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear", modifier = Modifier.size(18.dp))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = scheme.surface,
                    unfocusedContainerColor = scheme.surface,
                    focusedBorderColor = scheme.primary.copy(alpha = 0.55f),
                    unfocusedBorderColor = scheme.outline.copy(alpha = 0.25f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            )

            // Category Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SettingsCategory.entries.forEach { cat ->
                    val selected = selectedCategory == cat
                    FilterChip(
                        selected = selected,
                        onClick = { selectedCategory = cat },
                        label = {
                            Text(
                                cat.label,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            )
                        },
                        shape = RoundedCornerShape(999.dp)
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // On-Demand Permissions & Keep-Alive Card (never forced on startup)
                if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.SYSTEM || searchQuery.contains("perm", ignoreCase = true)) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(scheme.surface)
                                .border(1.dp, scheme.primary.copy(alpha = 0.22f), RoundedCornerShape(18.dp))
                                .clickable { permissionsExpanded = !permissionsExpanded; refreshTick++ }
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    TonalIconBadge(Icons.Rounded.VerifiedUser, scheme.primary)
                                    Column {
                                        Text(
                                            "Permissions & Keep-Alive",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = scheme.onSurface
                                        )
                                        Text(
                                            "Optional on-demand setup — skipped on launch",
                                            fontSize = 11.sp,
                                            color = scheme.onSurface.copy(alpha = 0.55f)
                                        )
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    StatusPill(
                                        text = "$grantedCount/6",
                                        active = grantedCount == 6
                                    )
                                    Icon(
                                        if (permissionsExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        tint = scheme.onSurface.copy(alpha = 0.6f)
                                    )
                                }
                            }

                            LinearProgressIndicator(
                                progress = { grantedCount / 6f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = scheme.primary,
                                trackColor = scheme.primary.copy(alpha = 0.14f)
                            )

                            AnimatedVisibility(visible = permissionsExpanded) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(top = 4.dp)
                                ) {
                                    PermissionActionRow("Default Launcher", isDefaultLauncher) {
                                        openDefaultLauncherSettings(context)
                                    }
                                    PermissionActionRow("Usage Access (App Blocker)", hasUsageAccess) {
                                        try {
                                            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                        } catch (_: Exception) {}
                                    }
                                    PermissionActionRow("Display Over Other Apps", hasOverlay) {
                                        try {
                                            context.startActivity(
                                                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        } catch (_: Exception) {}
                                    }
                                    PermissionActionRow("Accessibility (Lock Action)", hasAccessibility) {
                                        try {
                                            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                        } catch (_: Exception) {}
                                    }
                                    PermissionActionRow("Battery Keep-Alive", hasBatteryKeepAlive) {
                                        try {
                                            context.startActivity(
                                                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        } catch (_: Exception) {}
                                    }
                                    PermissionActionRow("Notifications", hasNotifPerm) {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 1. LAUNCHER & APPEARANCE
                if (showLauncher) {
                    item {
                        SettingsGroupCard(title = "LAUNCHER & APPEARANCE") {
                            if (matches(SettingsCategory.LAUNCHER, "customize", "theme", "wallpaper")) {
                                SettingsNavRow(
                                    icon = Icons.Rounded.Palette,
                                    title = "${themeLabels.customize} & Themes",
                                    subtitle = "Themes, live wallpaper, fonts and home layout",
                                    onClick = { navigateSafe(RootRoute.Customize.route) }
                                )
                            }
                            if (matches(SettingsCategory.LAUNCHER, "side panel", "order", "shortcuts")) {
                                SettingsExpandRow(
                                    icon = Icons.Rounded.ViewSidebar,
                                    title = "Side Panel Items",
                                    subtitle = "Hold and drag to reorder · toggle visibility",
                                    expanded = sidePanelExpanded,
                                    onToggle = { sidePanelExpanded = !sidePanelExpanded }
                                )
                                AnimatedVisibility(visible = sidePanelExpanded) {
                                    val haptics = LocalHapticFeedback.current
                                    val rowHeightPx = with(LocalDensity.current) { 54.dp.toPx() }
                                    var draggedKey by remember { mutableStateOf<String?>(null) }
                                    var dragOffsetY by remember { mutableFloatStateOf(0f) }

                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(top = 6.dp, bottom = 6.dp)
                                    ) {
                                        panelOrder.forEach { key ->
                                            val isAlwaysOn = key in PANEL_ALWAYS_VISIBLE
                                            val isVisible = panelVisibility[key] ?: true
                                            val isDragging = draggedKey == key
                                            val currentOrder by rememberUpdatedState(panelOrder)

                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .zIndex(if (isDragging) 1f else 0f)
                                                    .graphicsLayer {
                                                        translationY = if (isDragging) dragOffsetY else 0f
                                                        scaleX = if (isDragging) 1.02f else 1f
                                                        scaleY = if (isDragging) 1.02f else 1f
                                                    }
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(
                                                        if (isDragging) scheme.primaryContainer.copy(alpha = 0.55f)
                                                        else scheme.background.copy(alpha = 0.6f)
                                                    )
                                                    .border(
                                                        width = if (isDragging) 1.dp else 0.dp,
                                                        color = if (isDragging) scheme.primary.copy(alpha = 0.6f) else Color.Transparent,
                                                        shape = RoundedCornerShape(12.dp)
                                                    )
                                                    .pointerInput(key) {
                                                        detectDragGesturesAfterLongPress(
                                                            onDragStart = {
                                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                draggedKey = key
                                                                dragOffsetY = 0f
                                                            },
                                                            onDragEnd = {
                                                                draggedKey = null
                                                                dragOffsetY = 0f
                                                            },
                                                            onDragCancel = {
                                                                draggedKey = null
                                                                dragOffsetY = 0f
                                                            },
                                                            onDrag = { change, dragAmount ->
                                                                change.consume()
                                                                dragOffsetY += dragAmount.y
                                                                val list = currentOrder
                                                                val curIdx = list.indexOf(key)
                                                                if (curIdx != -1) {
                                                                    if (dragOffsetY > rowHeightPx * 0.7f && curIdx < list.lastIndex) {
                                                                        val updated = list.toMutableList()
                                                                        updated.removeAt(curIdx)
                                                                        updated.add(curIdx + 1, key)
                                                                        panelOrder = updated
                                                                        settingsVm.saveSidePanelOrder(updated)
                                                                        dragOffsetY -= rowHeightPx
                                                                    } else if (dragOffsetY < -rowHeightPx * 0.7f && curIdx > 0) {
                                                                        val updated = list.toMutableList()
                                                                        updated.removeAt(curIdx)
                                                                        updated.add(curIdx - 1, key)
                                                                        panelOrder = updated
                                                                        settingsVm.saveSidePanelOrder(updated)
                                                                        dragOffsetY += rowHeightPx
                                                                    }
                                                                }
                                                            }
                                                        )
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.DragHandle,
                                                        contentDescription = "Hold to reorder",
                                                        tint = if (isDragging) scheme.primary else scheme.onSurfaceVariant,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(Modifier.width(10.dp))
                                                    Text(key, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                                }
                                                if (isAlwaysOn) {
                                                    StatusPill("Pinned", active = true)
                                                } else {
                                                    Switch(
                                                        checked = isVisible,
                                                        onCheckedChange = { checked ->
                                                            panelVisibility = panelVisibility.toMutableMap().apply { put(key, checked) }
                                                            settingsVm.setPanelItemHidden(key, !checked)
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            if (matches(SettingsCategory.LAUNCHER, "hidden apps", "drawer")) {
                                SettingsNavRow(
                                    icon = Icons.Rounded.VisibilityOff,
                                    title = "Hidden Apps",
                                    subtitle = "Manage apps hidden from the launcher drawer",
                                    onClick = { navigateSafe(RootRoute.HiddenAppsSettings.route) }
                                )
                            }
                            if (matches(SettingsCategory.LAUNCHER, "widgets")) {
                                SettingsNavRow(
                                    icon = Icons.Rounded.Widgets,
                                    title = "Widgets",
                                    subtitle = "Configure home screen widgets",
                                    onClick = { navigateSafe(RootRoute.WidgetScreen.route) }
                                )
                            }
                            if (matches(SettingsCategory.LAUNCHER, "profile", "account")) {
                                SettingsNavRow(
                                    icon = Icons.Rounded.Person,
                                    title = "Profile Settings",
                                    subtitle = "Name, avatar and player profile details",
                                    onClick = { navigateSafe(RootRoute.ProfileSettings.route) }
                                )
                            }
                        }
                    }
                }

                // 2. FOCUS & STUDY GUARDRAILS
                if (showFocus) {
                    item {
                        SettingsGroupCard(title = "FOCUS & STUDY GUARDRAILS") {
                            if (matches(SettingsCategory.FOCUS, "focus", "gatekeeper", "schedule")) {
                                SettingsToggleRow(
                                    icon = Icons.Rounded.Shield,
                                    title = "Focus Gatekeeper",
                                    subtitle = "Mon–Fri auto-schedule blocks non-study apps",
                                    checked = focusEnabled,
                                    onCheckedChange = {
                                        focusEnabled = it
                                        context.setFocusSchedulingEnabled(it)
                                    }
                                )
                            }
                            if (matches(SettingsCategory.FOCUS, "focus timer", "pomodoro")) {
                                SettingsNavRow(
                                    icon = Icons.Rounded.Timer,
                                    title = themeLabels.focus,
                                    subtitle = "Pomodoro sessions that reward coins",
                                    onClick = { navigateSafe(RootRoute.FocusTimer.route) }
                                )
                            }
                            if (matches(SettingsCategory.FOCUS, "focus", "history", "session")) {
                                SettingsNavRow(
                                    icon = Icons.Rounded.History,
                                    title = "Focus Session History",
                                    subtitle = "Past deep work sessions and streaks",
                                    onClick = { navigateSafe(RootRoute.FocusSessionHistory.route) }
                                )
                            }
                            if (matches(SettingsCategory.FOCUS, "study quota", "target")) {
                                SettingsNavRow(
                                    icon = Icons.Rounded.MenuBook,
                                    title = "Study Quota",
                                    subtitle = "Daily study target and next-day enforcement",
                                    onClick = { navigateSafe(RootRoute.StudyQuotaSettings.route) }
                                )
                            }
                            if (matches(SettingsCategory.FOCUS, "study tracker", "study")) {
                                SettingsNavRow(
                                    icon = Icons.Rounded.School,
                                    title = "Study Tracker",
                                    subtitle = "Log study hours and subject progress",
                                    onClick = { navigateSafe(RootRoute.StudyTracker.route) }
                                )
                            }
                            if (matches(SettingsCategory.FOCUS, "app time limit", "limit")) {
                                SettingsNavRow(
                                    icon = Icons.Rounded.HourglassBottom,
                                    title = "App Time Limits",
                                    subtitle = "Per-app daily usage caps",
                                    onClick = { navigateSafe(RootRoute.AppTimeLimit.route) }
                                )
                            }
                            if (matches(SettingsCategory.FOCUS, "youtube", "allowance")) {
                                SettingsNavRow(
                                    icon = Icons.Rounded.PlayCircle,
                                    title = "YouTube Allowance",
                                    subtitle = "Control study vs entertainment YouTube budget",
                                    onClick = { navigateSafe(RootRoute.YouTubeAllowance.route) }
                                )
                            }
                            if (matches(SettingsCategory.FOCUS, "screen time", "weekly")) {
                                SettingsNavRow(
                                    icon = Icons.Rounded.BarChart,
                                    title = "Screen Time Stats",
                                    subtitle = "Daily and weekly device usage breakdown",
                                    onClick = { navigateSafe(RootRoute.ShowScreentimeStats.route) }
                                )
                            }
                            if (matches(SettingsCategory.FOCUS, "lockdown", "escalation", "panic")) {
                                SettingsNavRow(
                                    icon = Icons.Rounded.GppGood,
                                    title = "Lockdown Escalation",
                                    subtitle = "Strict escalation tiers and panic cooldown",
                                    onClick = { navigateSafe(RootRoute.LockdownSettings.route) }
                                )
                            }
                            if (matches(SettingsCategory.FOCUS, "notification", "blocker", "admin")) {
                                SettingsNavRow(
                                    icon = Icons.Rounded.NotificationsOff,
                                    title = "Notification Blocker & Admin",
                                    subtitle = "Mute distracting notifications and uninstall guard",
                                    onClick = { navigateSafe(RootRoute.NotificationBlockerSettings.route) }
                                )
                            }
                            if (matches(SettingsCategory.FOCUS, "game booster", "games")) {
                                SettingsNavRow(
                                    icon = Icons.Rounded.SportsEsports,
                                    title = "Game Booster",
                                    subtitle = "Dedicated game hub and hide games from drawer",
                                    onClick = { navigateSafe(RootRoute.GameBoosterSettings.route) }
                                )
                            }
                        }
                    }
                }

                // 3. PRIVACY & VAULT
                if (showPrivacy) {
                    item {
                        SettingsGroupCard(title = "PRIVACY & LOCK") {
                            if (matches(SettingsCategory.PRIVACY, "stranger", "whitelist")) {
                                SettingsToggleRow(
                                    icon = Icons.Rounded.NoAccounts,
                                    title = "Stranger Mode",
                                    subtitle = "Hides all apps except your whitelist in drawer",
                                    checked = strangerMode,
                                    onCheckedChange = { on ->
                                        strangerMode = on
                                        context.setStrangerMode(on)
                                    }
                                )
                                SettingsNavRow(
                                    icon = Icons.Rounded.Checklist,
                                    title = "Stranger Mode Whitelist",
                                    subtitle = "Choose apps visible while Stranger Mode is active",
                                    onClick = { navigateSafe(RootRoute.StrangerModeSettings.route) }
                                )
                            }
                            if (matches(SettingsCategory.PRIVACY, "app locker", "pin", "lock")) {
                                SettingsNavRow(
                                    icon = Icons.Rounded.Lock,
                                    title = "App Locker",
                                    subtitle = "Protect selected apps behind a PIN",
                                    onClick = { navigateSafe(RootRoute.AppLockerSettings.route) }
                                )
                            }

                        }
                    }
                }

                // 4. RPG, QUESTS & ECONOMY
                if (showRpg) {
                    item {
                        SettingsGroupCard(title = "RPG, QUESTS & ECONOMY") {
                            if (matches(SettingsCategory.RPG, "ascension", "arena", "boss")) {
                                SettingsNavRow(
                                    icon = Icons.Rounded.AutoAwesome,
                                    title = themeLabels.ascension,
                                    subtitle = "Battle power, boss battles, quest chains and ranks",
                                    onClick = { navigateSafe(RootRoute.AscensionHall.route) }
                                )
                            }
                            if (matches(SettingsCategory.RPG, "play hub", "store", "bank")) {
                                SettingsNavRow(
                                    icon = Icons.Rounded.Explore,
                                    title = "Play Hub",
                                    subtitle = "Quick hub for quests, bank and store",
                                    onClick = { navigateSafe(RootRoute.PlayHub.route) }
                                )
                            }
                            if (matches(SettingsCategory.RPG, "stats hub", "analytics")) {
                                SettingsNavRow(
                                    icon = Icons.Rounded.Insights,
                                    title = "Stats Hub",
                                    subtitle = "Productivity score, history and streaks",
                                    onClick = { navigateSafe(RootRoute.StatsHub.route) }
                                )
                            }
                            if (matches(SettingsCategory.RPG, "rpg mode", "labels")) {
                                SettingsNavRow(
                                    icon = Icons.Rounded.Tune,
                                    title = "RPG Mode",
                                    subtitle = "Switch UI terminology to RPG style",
                                    onClick = { navigateSafe(RootRoute.RpgSettings.route) }
                                )
                            }
                            if (matches(SettingsCategory.RPG, "stat settings", "rename")) {
                                SettingsNavRow(
                                    icon = Icons.Rounded.EditAttributes,
                                    title = "Stat Settings",
                                    subtitle = "Rename Strength, Intelligence, Focus and Discipline",
                                    onClick = { navigateSafe(RootRoute.StatSettings.route) }
                                )
                            }
                            if (matches(SettingsCategory.RPG, "coin", "reward", "ratio")) {
                                SettingsNavRow(
                                    icon = Icons.Rounded.MonetizationOn,
                                    title = "Coin Reward Ratio",
                                    subtitle = "Tune coin rewards per quest difficulty",
                                    onClick = { navigateSafe(RootRoute.SetCoinRewardRatio.route) }
                                )
                            }
                            if (matches(SettingsCategory.RPG, "coin", "transaction", "log")) {
                                SettingsNavRow(
                                    icon = Icons.Rounded.ReceiptLong,
                                    title = "Coin Transaction Log",
                                    subtitle = "Audit earned and spent coins",
                                    onClick = { navigateSafe(RootRoute.CoinTransactionLog.route) }
                                )
                            }
                            if (matches(SettingsCategory.RPG, "quest", "notifications", "reminder")) {
                                SettingsNavRow(
                                    icon = Icons.Rounded.NotificationsActive,
                                    title = "Quest Notifications",
                                    subtitle = "Daily reminders and streak alerts",
                                    onClick = { navigateSafe(RootRoute.QuestNotifications.route) }
                                )
                            }
                            if (matches(SettingsCategory.RPG, "json", "converter", "import")) {
                                SettingsNavRow(
                                    icon = Icons.Rounded.DataObject,
                                    title = "JSON Quest Converter",
                                    subtitle = "Import structured JSON quests into QuestPhone",
                                    onClick = { navigateSafe(RootRoute.JsonQuestConverter.route) }
                                )
                            }
                        }
                    }
                }

                // 5. SYNC, BACKUP & PLUGINS
                if (showSync) {
                    item {
                        var qbSyncExpanded by remember { mutableStateOf(true) }
                        var qbAutoYield by remember { mutableStateOf(QuestBlockBridge.isAutoYieldEnabled(context)) }
                        var qbCoinSync by remember { mutableStateOf(QuestBlockBridge.isCoinSyncEnabled(context)) }
                        var qbQuestSync by remember { mutableStateOf(QuestBlockBridge.isQuestSyncEnabled(context)) }
                        val qbStatus by QuestBlockBridge.status.collectAsState()
                        val qpCoins by settingsVm.userRepository.coinsState.collectAsState()
                        LaunchedEffect(Unit) {
                            QuestBlockBridge.refreshStatus(context)
                            settingsVm.syncWithQuestBlock(context)
                        }
                        SettingsGroupCard(title = "SYNC, BACKUP & PLUGINS") {
                            if (matches(SettingsCategory.SYNC, "questblock", "coin", "sync", "bridge")) {
                                val qbSubtitle = when {
                                    !qbStatus.peerInstalled -> "QuestBlock not installed"
                                    qbStatus.peerCoins >= 0 -> {
                                        val diff = qpCoins - qbStatus.peerCoins
                                        "QuestPhone: $qpCoins GC | QuestBlock: ${qbStatus.peerCoins} GC" +
                                            if (diff == 0) " (Matched)" else " (Diff ${if (diff > 0) "+$diff" else "$diff"})"
                                    }
                                    else -> "Installed · Tap Sync Now to connect"
                                }
                                SettingsExpandRow(
                                    icon = Icons.Rounded.Sync,
                                    title = "QuestBlock Link",
                                    subtitle = qbSubtitle,
                                    expanded = qbSyncExpanded,
                                    onToggle = { qbSyncExpanded = !qbSyncExpanded }
                                )
                                AnimatedVisibility(visible = qbSyncExpanded) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(top = 6.dp, bottom = 8.dp)
                                    ) {
                                        val statusText = buildString {
                                            append(
                                                if (!qbStatus.peerInstalled) "QuestBlock app not found"
                                                else if (qbStatus.peerLastSeenAt > 0L) "Connected"
                                                else "Ready to sync"
                                            )
                                            if (qbStatus.peerLastSeenAt > 0L) {
                                                append(if (qbStatus.peerYielded) " · Blocker paused (QuestPhone Home)" else " · Blocker active")
                                            }
                                            if (qbStatus.pendingCount > 0) append(" · ${qbStatus.pendingCount} pending")
                                        }
                                        Button(
                                            onClick = { navigateSafe(RootRoute.SyncHub.route) },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) { Text("Open Ecosystem Sync Hub") }
                                        Text(
                                            text = statusText,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (qbStatus.peerInstalled && qbStatus.peerLastSeenAt > 0L) Color(0xFF4CAF50) else scheme.onSurface.copy(alpha = 0.75f)
                                        )
                                        if (qbStatus.lastSummary.isNotBlank()) {
                                            Text(qbStatus.lastSummary, fontSize = 11.sp, color = scheme.onSurface.copy(alpha = 0.65f))
                                        }
                                        val qpYieldedNow = remember(qbAutoYield, refreshTick, isDefaultLauncher) {
                                            QuestBlockBridge.shouldYieldToQuestBlock(context, forceRefresh = true)
                                        }
                                        val blockerStatusLine = when {
                                            !qbStatus.peerInstalled -> "QuestPhone Blocker: Active (QuestBlock not installed)"
                                            qpYieldedNow -> "QuestPhone Blocker: Paused (not default launcher) · QuestBlock: Active"
                                            isDefaultLauncher -> "QuestPhone Blocker: Active (default launcher) · QuestBlock: Paused"
                                            else -> "QuestPhone Blocker: Active (auto-pause disabled)"
                                        }
                                        Text(
                                            text = blockerStatusLine,
                                            fontSize = 11.sp,
                                            color = if (qpYieldedNow) Color(0xFFFFB74D) else scheme.onSurface.copy(alpha = 0.7f)
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text("Auto-pause when not default launcher", fontSize = 13.sp, color = scheme.onSurface)
                                                Text("Turns QuestPhone blocker off on other launchers so QuestBlock takes over", fontSize = 11.sp, color = scheme.onSurface.copy(alpha = 0.65f))
                                            }
                                            Switch(
                                                checked = qbAutoYield,
                                                onCheckedChange = {
                                                    qbAutoYield = it
                                                    QuestBlockBridge.setAutoYieldEnabled(context, it)
                                                    settingsVm.syncWithQuestBlock(context)
                                                }
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text("Guaranteed Coin Sync", fontSize = 13.sp, color = scheme.onSurface)
                                                Text("Durable outbox + ACK dedup keeps coins matched", fontSize = 11.sp, color = scheme.onSurface.copy(alpha = 0.65f))
                                            }
                                            Switch(
                                                checked = qbCoinSync,
                                                onCheckedChange = {
                                                    qbCoinSync = it
                                                    QuestBlockBridge.setCoinSyncEnabled(context, it)
                                                }
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text("Cross-app Quest Sync", fontSize = 13.sp, color = scheme.onSurface)
                                                Text("Push and import active quests between both apps", fontSize = 11.sp, color = scheme.onSurface.copy(alpha = 0.65f))
                                            }
                                            Switch(
                                                checked = qbQuestSync,
                                                onCheckedChange = {
                                                    qbQuestSync = it
                                                    QuestBlockBridge.setQuestSyncEnabled(context, it)
                                                }
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Button(
                                                onClick = {
                                                    settingsVm.syncWithQuestBlock(context)
                                                    android.widget.Toast.makeText(context, "Sync request sent to QuestBlock", android.widget.Toast.LENGTH_SHORT).show()
                                                },
                                                modifier = Modifier.weight(1f)
                                            ) { Text("Sync Now") }
                                            OutlinedButton(
                                                onClick = {
                                                    settingsVm.pushQuestsToQuestBlock(context) { n ->
                                                        android.widget.Toast.makeText(context, "Sent $n quest(s) to QuestBlock", android.widget.Toast.LENGTH_SHORT).show()
                                                    }
                                                },
                                                modifier = Modifier.weight(1f)
                                            ) { Text("Push Quests") }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = {
                                                    settingsVm.pushBalanceToQuestBlock(context)
                                                    android.widget.Toast.makeText(context, "Pushed balance to QuestBlock", android.widget.Toast.LENGTH_SHORT).show()
                                                },
                                                modifier = Modifier.weight(1f)
                                            ) { Text("Push Coins") }
                                            OutlinedButton(
                                                onClick = {
                                                    val ok = settingsVm.pullBalanceFromQuestBlock(context)
                                                    val msg = if (ok) "Matched coins to QuestBlock" else "Tap Sync Now first to read QuestBlock balance"
                                                    android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                                                },
                                                modifier = Modifier.weight(1f)
                                            ) { Text("Pull Coins") }
                                        }
                                        OutlinedButton(
                                            onClick = { openDefaultLauncherSettings(context) },
                                            modifier = Modifier.fillMaxWidth()
                                        ) { Text("Switch Default Home Launcher") }
                                    }
                                }
                            }
                            if (matches(SettingsCategory.SYNC, "backup", "restore", "export")) {
                                SettingsNavRow(
                                    icon = Icons.Rounded.Backup,
                                    title = "Backup & Restore",
                                    subtitle = "Export or restore local QuestPhone data",
                                    onClick = { navigateSafe(RootRoute.BackupRestore.route) }
                                )
                            }
                            if (matches(SettingsCategory.SYNC, "github", "sync")) {
                                SettingsNavRow(
                                    icon = Icons.Rounded.CloudSync,
                                    title = "GitHub Sync",
                                    subtitle = "Sync quests and progress to your GitHub repo",
                                    onClick = { navigateSafe(RootRoute.GitHubSync.route) }
                                )
                            }
                            if (matches(SettingsCategory.SYNC, "wifi", "sync", "lan")) {
                                SettingsExpandRow(
                                    icon = Icons.Rounded.Wifi,
                                    title = "WiFi Sync",
                                    subtitle = if (serverRunning) "Server active on $deviceIp" else "Sync directly between devices on local WiFi",
                                    expanded = wifiSyncExpanded,
                                    onToggle = { wifiSyncExpanded = !wifiSyncExpanded }
                                )
                                AnimatedVisibility(visible = wifiSyncExpanded) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(top = 6.dp, bottom = 6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("Local Sync Server ($deviceIp)", fontSize = 12.sp, color = scheme.onSurface.copy(alpha = 0.75f))
                                            Switch(
                                                checked = serverRunning,
                                                onCheckedChange = { if (serverRunning) syncVm.stopServer() else syncVm.startServer() }
                                            )
                                        }
                                        OutlinedTextField(
                                            value = targetIp,
                                            onValueChange = { targetIp = it },
                                            label = { Text("Target Device IP") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = { syncVm.syncFrom(targetIp.trim()) },
                                                enabled = targetIp.isNotBlank(),
                                                modifier = Modifier.weight(1f)
                                            ) { Text("Pull") }
                                            Button(
                                                onClick = { syncVm.pushTo(targetIp.trim()) },
                                                enabled = targetIp.isNotBlank(),
                                                modifier = Modifier.weight(1f)
                                            ) { Text("Push") }
                                        }
                                        when (val st = syncState) {
                                            is SyncState.Success -> Text(st.message, fontSize = 12.sp, color = Color(0xFF4CAF50))
                                            is SyncState.Error -> Text(st.message, fontSize = 12.sp, color = scheme.error)
                                            else -> {}
                                        }
                                    }
                                }
                            }
                            if (matches(SettingsCategory.SYNC, "plugin", "store")) {
                                SettingsNavRow(
                                    icon = Icons.Rounded.Extension,
                                    title = "Plugin Store",
                                    subtitle = "Browse companion apps and plugins",
                                    onClick = { navigateSafe(RootRoute.PluginStore.route) }
                                )
                            }
                        }
                    }
                }

                // 6. MY LIFE & TOOLS
                if (showLife) {
                    item {
                        SettingsGroupCard(title = "MY LIFE & TOOLS") {
                            if (matches(SettingsCategory.LIFE, "my life", "panel")) {
                                SettingsNavRow(
                                    icon = Icons.Rounded.Dashboard,
                                    title = "My Life Settings",
                                    subtitle = "Configure personal dashboard cards",
                                    onClick = { navigateSafe(RootRoute.MyLifeSettings.route) }
                                )
                            }
                            if (matches(SettingsCategory.LIFE, "notes", "markdown")) {
                                SettingsNavRow(
                                    icon = Icons.Rounded.Description,
                                    title = "Notes",
                                    subtitle = "Open built-in workspace notes",
                                    onClick = { navigateSafe(RootRoute.NotesList.route) }
                                )
                            }
                            if (matches(SettingsCategory.LIFE, "flashcards", "anki", "decks")) {
                                SettingsNavRow(
                                    icon = Icons.Rounded.Style,
                                    title = "Flashcards",
                                    subtitle = "Spaced repetition decks and review sessions",
                                    onClick = { navigateSafe(RootRoute.DeckList.route) }
                                )
                            }
                            if (matches(SettingsCategory.LIFE, "people", "contacts", "database")) {
                                SettingsNavRow(
                                    icon = Icons.Rounded.Groups,
                                    title = "People Database",
                                    subtitle = "Personal notes and reminders about people",
                                    onClick = { navigateSafe(RootRoute.PeopleDatabase.route) }
                                )
                            }
                        }
                    }
                }

                // 7. SYSTEM & DIAGNOSTICS
                if (showSystem) {
                    item {
                        val isAssistant = remember(refreshTick) { isSetAsAssistantApp(context) }
                        SettingsGroupCard(title = "SYSTEM & DIAGNOSTICS") {
                            if (matches(SettingsCategory.SYSTEM, "assistant", "role")) {
                                SettingsNavRow(
                                    icon = Icons.Rounded.Assistant,
                                    title = "Digital Assistant Role",
                                    subtitle = if (isAssistant) "QuestPhone is your default assistant" else "Optional system assistant role",
                                    badge = if (isAssistant) "Active" else null,
                                    onClick = { openAssistantSettings(context) }
                                )
                            }
                            if (matches(SettingsCategory.SYSTEM, "setup", "wizard", "onboard")) {
                                SettingsNavRow(
                                    icon = Icons.Rounded.AutoFixHigh,
                                    title = "Run Setup Wizard",
                                    subtitle = "Re-open onboarding manually if desired",
                                    onClick = { navigateSafe(RootRoute.OnBoard.route) }
                                )
                            }
                            if (matches(SettingsCategory.SYSTEM, "debug", "internals")) {
                                SettingsNavRow(
                                    icon = Icons.Rounded.BugReport,
                                    title = "Debug Centre",
                                    subtitle = "Inspect internals and test utilities",
                                    onClick = { navigateSafe(RootRoute.DebugCentre.route) }
                                )
                            }
                            if (matches(SettingsCategory.SYSTEM, "crash", "log")) {
                                SettingsNavRow(
                                    icon = Icons.Rounded.ErrorOutline,
                                    title = "Crash Log",
                                    subtitle = "View latest crash trace for debugging",
                                    onClick = { navigateSafe(RootRoute.CrashLog.route) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TonalIconBadge(icon: ImageVector, tint: Color) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(tint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun StatusPill(text: String, active: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val themeLabels = LocalCustomTheme.current.labels
    val bg = if (active) Color(0xFF2E7D32).copy(alpha = 0.18f) else scheme.primary.copy(alpha = 0.12f)
    val fg = if (active) Color(0xFF4CAF50) else scheme.primary
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = fg)
    }
}

@Composable
private fun PermissionActionRow(label: String, granted: Boolean, onGrant: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val themeLabels = LocalCustomTheme.current.labels
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(scheme.background.copy(alpha = 0.55f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 13.sp, color = scheme.onSurface, modifier = Modifier.weight(1f))
        if (granted) {
            StatusPill("Granted", active = true)
        } else {
            FilledTonalButton(
                onClick = onGrant,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier.height(30.dp)
            ) {
                Text("Grant", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val themeLabels = LocalCustomTheme.current.labels
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp,
            color = scheme.primary.copy(alpha = 0.85f),
            modifier = Modifier.padding(start = 4.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(scheme.surface)
                .border(1.dp, scheme.outline.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badge: String? = null,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val themeLabels = LocalCustomTheme.current.labels
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TonalIconBadge(icon, scheme.primary)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                subtitle,
                fontSize = 11.sp,
                color = scheme.onSurface.copy(alpha = 0.55f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (badge != null) {
            StatusPill(badge, active = true)
        }
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = scheme.onSurface.copy(alpha = 0.4f),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun SettingsExpandRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val themeLabels = LocalCustomTheme.current.labels
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onToggle)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TonalIconBadge(icon, scheme.primary)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
            Text(
                subtitle,
                fontSize = 11.sp,
                color = scheme.onSurface.copy(alpha = 0.55f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            contentDescription = null,
            tint = scheme.onSurface.copy(alpha = 0.5f),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val themeLabels = LocalCustomTheme.current.labels
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TonalIconBadge(icon, scheme.primary)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
            Text(
                subtitle,
                fontSize = 11.sp,
                color = scheme.onSurface.copy(alpha = 0.55f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
