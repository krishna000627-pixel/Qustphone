package neth.iecal.questphone.app.screens.etc

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.navigation.NavHostController
import neth.iecal.questphone.app.navigation.RootRoute
import neth.iecal.questphone.app.screens.onboard.subscreens.SelectAppsModes
import neth.iecal.questphone.core.blocker.DistractionBlockerStore
import neth.iecal.questphone.core.blocker.QuestPhoneAccessibilityService

private val FUN_LIMIT_PRESETS = listOf(0, 15, 30, 45, 60, 90, 120)
private val POPULAR_BLOCKED_SITES = listOf("instagram.com", "reddit.com", "x.com", "facebook.com", "tiktok.com")

@Composable
fun DistractionBlockerScreen(navController: NavHostController) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val lifecycleOwner = LocalLifecycleOwner.current

    var cfg by remember { mutableStateOf(DistractionBlockerStore.load(ctx)) }
    var accessibilityOn by remember { mutableStateOf(QuestPhoneAccessibilityService.isEnabled(ctx)) }
    var siteInput by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    fun reload(syncPeer: Boolean = false) {
        cfg = DistractionBlockerStore.load(ctx)
        accessibilityOn = QuestPhoneAccessibilityService.isEnabled(ctx)
        if (syncPeer) {
            neth.iecal.questphone.core.sync.AutoMirrorEngine.recordBlockerLimitsUpdated(ctx)
            neth.iecal.questphone.core.sync.AutoMirrorEngine.notifyLocalChange(ctx)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                reload()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun requireAccessibilityIfEnabling(enabling: Boolean, apply: () -> Unit) {
        apply()
        reload(syncPeer = true)
        if (enabling && !accessibilityOn) {
            statusMessage = "Turn on QuestPhone in Accessibility Settings to activate this guard."
            QuestPhoneAccessibilityService.openAccessibilitySettings(ctx)
        }
    }

    val funUsedMin = remember(cfg) { DistractionBlockerStore.funMinutesUsedToday(ctx) }
    val effectiveLimit = remember(cfg) { DistractionBlockerStore.effectiveFunLimitMin(ctx) }
    val (ytShortsBlocked, igReelsBlocked) = remember(cfg) { DistractionBlockerStore.shortsBlockedToday(ctx) }
    val inLockWindow = remember(cfg) { DistractionBlockerStore.isInLockWindowNow(ctx) }

    val activeGuardsCount = remember(cfg) {
        listOf(
            cfg.blockShortsReels,
            cfg.ytStudyGate,
            cfg.antiTamper,
            cfg.focusEscapeGuard,
            cfg.autoBedtime,
            cfg.blockedSites.isNotEmpty()
        ).count { it }
    }

    val shieldGreen = Color(0xFF4CAF50)
    val shieldAmber = Color(0xFFFFB74D)

    Scaffold(
        containerColor = cs.background,
        topBar = {
            SettingsTopBar(
                title = "Distraction Blocker",
                subtitle = if (accessibilityOn) "Live Shield · $activeGuardsCount/6 guards active" else "Accessibility needed for in-app guards",
                onBack = { navController.popBackStack() }
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 36.dp)
        ) {
            // 1. Enhanced Live Shield Hero Card
            item {
                val accent = if (accessibilityOn) shieldGreen else cs.error
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = cs.surfaceContainerLow,
                    border = BorderStroke(1.dp, accent.copy(alpha = if (accessibilityOn) 0.45f else 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(enabled = !accessibilityOn) {
                            QuestPhoneAccessibilityService.openAccessibilitySettings(ctx)
                        }
                ) {
                    Column(
                        modifier = Modifier
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        accent.copy(alpha = 0.12f),
                                        Color.Transparent
                                    )
                                )
                            )
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(accent.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (accessibilityOn) Icons.Default.CheckCircle else Icons.Default.Shield,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Column {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(accent)
                                        )
                                        Text(
                                            text = if (accessibilityOn) "Accessibility Shield Live" else "Accessibility Off",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = cs.onSurface
                                        )
                                    }
                                    Text(
                                        text = if (accessibilityOn) {
                                            "Shorts/Reels, Website Blocker, Study Gate & Anti-Tamper active"
                                        } else {
                                            "Tap to open Android Accessibility Settings and enable QuestPhone"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.onSurfaceVariant
                                    )
                                }
                            }
                            if (accessibilityOn) {
                                SettingsBadge(text = "LIVE", color = shieldGreen)
                            }
                        }

                        if (!accessibilityOn) {
                            Button(
                                onClick = { QuestPhoneAccessibilityService.openAccessibilitySettings(ctx) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = cs.primary,
                                    contentColor = cs.onPrimary
                                ),
                                contentPadding = PaddingValues(vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Open Accessibility Settings",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ShieldMetricTile(
                                label = "Fun Used",
                                value = if (effectiveLimit > 0) "${funUsedMin}/${effectiveLimit}m" else "${funUsedMin}m",
                                accent = if (effectiveLimit > 0 && funUsedMin >= effectiveLimit) cs.error else cs.primary,
                                modifier = Modifier.weight(1f)
                            )
                            ShieldMetricTile(
                                label = "Shorts Blocked",
                                value = "${ytShortsBlocked + igReelsBlocked}",
                                accent = shieldAmber,
                                modifier = Modifier.weight(1f)
                            )
                            val yieldingToQuestBlock = neth.iecal.questphone.core.sync.QuestBlockBridge.shouldYieldToQuestBlock(ctx)
                            val windowLabel = when {
                                yieldingToQuestBlock -> "Off"
                                inLockWindow -> "Locked"
                                else -> "Open"
                            }
                            ShieldMetricTile(
                                label = "Window",
                                value = windowLabel,
                                accent = when {
                                    yieldingToQuestBlock -> cs.onSurfaceVariant
                                    inLockWindow -> cs.error
                                    else -> shieldGreen
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            if (statusMessage != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = cs.primary.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = statusMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.primary,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // 2. Daily Fun & Games Limit + Commitment Lock
            item { SettingsSectionHeader("Daily Fun Limit & Commitment Lock") }
            item {
                SettingsSectionCard {
                    Text(
                        text = "Tightening applies immediately. Loosening waits until midnight.",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(FUN_LIMIT_PRESETS) { mins ->
                            val selected = cfg.funLimitMin == mins
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) cs.primary.copy(alpha = 0.18f) else cs.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .border(
                                        1.dp,
                                        if (selected) cs.primary else cs.outline.copy(alpha = 0.25f),
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        val appliedNow = DistractionBlockerStore.setFunLimitMin(ctx, mins)
                                        reload(syncPeer = true)
                                        statusMessage = if (appliedNow) {
                                            if (mins == 0) "Daily Fun Limit turned off." else "Daily Fun Limit set to ${mins}m immediately."
                                        } else {
                                            "Commitment Lock: raising limit to ${if (mins == 0) "Off" else "${mins}m"} takes effect at midnight."
                                        }
                                    }
                            ) {
                                Text(
                                    text = if (mins == 0) "Off" else "${mins}m",
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) cs.primary else cs.onSurface,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                    if (cfg.pendingFunLimitMin != null) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Queued for midnight: ${if (cfg.pendingFunLimitMin == 0) "Off" else "${cfg.pendingFunLimitMin}m"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.primary
                        )
                    }
                }
            }

            // 3. Lock Windows & Behavior
            item { SettingsSectionHeader("Lock Windows & Smart Rules") }
            item {
                SettingsSectionCard {
                    BlockerToggleRow(
                        title = "Exam Mode",
                        subtitle = "Caps Fun at ${DistractionBlockerStore.EXAM_FUN_LIMIT_MIN}m and locks 08:00–20:00",
                        checked = cfg.examMode,
                        onCheckedChange = { DistractionBlockerStore.setExamMode(ctx, it); reload(syncPeer = true) }
                    )
                    HorizontalDivider(color = cs.outline.copy(alpha = 0.14f))
                    BlockerToggleRow(
                        title = "Quiet Hours (${cfg.quietStartHour}:00–${cfg.quietEndHour}:00)",
                        subtitle = "Hard-locks distraction apps during sleep window",
                        checked = cfg.quietEnabled,
                        onCheckedChange = { DistractionBlockerStore.setQuietHours(ctx, it); reload(syncPeer = true) }
                    )
                    HorizontalDivider(color = cs.outline.copy(alpha = 0.14f))
                    BlockerToggleRow(
                        title = "Study Hours (${cfg.studyStartHour}:00–${cfg.studyEndHour}:00)",
                        subtitle = "Blocks fun apps during core study hours",
                        checked = cfg.studyHoursEnabled,
                        onCheckedChange = { DistractionBlockerStore.setStudyHours(ctx, it); reload(syncPeer = true) }
                    )
                    HorizontalDivider(color = cs.outline.copy(alpha = 0.14f))
                    BlockerToggleRow(
                        title = "Unlock Carry-Over",
                        subtitle = "Pause paid coin-unlock timer when you leave the app",
                        checked = cfg.unlockCarryOver,
                        onCheckedChange = { DistractionBlockerStore.setUnlockCarryOver(ctx, it); reload(syncPeer = true) }
                    )
                    HorizontalDivider(color = cs.outline.copy(alpha = 0.14f))
                    BlockerToggleRow(
                        title = "Pause Media at Limit / Focus",
                        subtitle = "Automatically stops background music & video playback",
                        checked = cfg.pauseMediaAtLimit,
                        onCheckedChange = { DistractionBlockerStore.setPauseMediaAtLimit(ctx, it); reload(syncPeer = true) }
                    )
                }
            }

            // 4. Accessibility Guards (auto-opens Settings if Accessibility not granted)
            item {
                SettingsSectionHeader(
                    if (accessibilityOn) "In-App & System Guards" else "In-App & System Guards (Requires Accessibility)"
                )
            }
            item {
                SettingsSectionCard {
                    BlockerToggleRow(
                        title = "Block YouTube Shorts & Instagram Reels",
                        subtitle = "Blocks short-form feeds without blocking the whole app",
                        checked = cfg.blockShortsReels,
                        onCheckedChange = { enabled ->
                            requireAccessibilityIfEnabling(enabled) {
                                DistractionBlockerStore.setBlockShortsReels(ctx, enabled)
                            }
                        }
                    )
                    HorizontalDivider(color = cs.outline.copy(alpha = 0.14f))
                    BlockerToggleRow(
                        title = "YouTube Study Gate",
                        subtitle = "Allows study lectures; blocks fun videos during lock/limit",
                        checked = cfg.ytStudyGate,
                        onCheckedChange = { enabled ->
                            requireAccessibilityIfEnabling(enabled) {
                                DistractionBlockerStore.setYtStudyGate(ctx, enabled)
                            }
                        }
                    )
                    HorizontalDivider(color = cs.outline.copy(alpha = 0.14f))
                    BlockerToggleRow(
                        title = "Strict Anti-Tamper Guard",
                        subtitle = "Blocks Force Stop & Uninstall for QuestPhone in Settings",
                        checked = cfg.antiTamper,
                        onCheckedChange = { enabled ->
                            requireAccessibilityIfEnabling(enabled) {
                                DistractionBlockerStore.setAntiTamper(ctx, enabled)
                            }
                        }
                    )
                    HorizontalDivider(color = cs.outline.copy(alpha = 0.14f))
                    BlockerToggleRow(
                        title = "Hard Focus Escape Guard",
                        subtitle = "Blocks Notification Shade, Quick Settings & Recents in Focus",
                        checked = cfg.focusEscapeGuard,
                        onCheckedChange = { enabled ->
                            requireAccessibilityIfEnabling(enabled) {
                                DistractionBlockerStore.setFocusEscapeGuard(ctx, enabled)
                            }
                        }
                    )
                    HorizontalDivider(color = cs.outline.copy(alpha = 0.14f))
                    BlockerToggleRow(
                        title = "Auto-Bedtime at Fun Limit",
                        subtitle = "Triggers Android Bedtime Quick Settings tile when limit hits",
                        checked = cfg.autoBedtime,
                        onCheckedChange = { enabled ->
                            requireAccessibilityIfEnabling(enabled) {
                                DistractionBlockerStore.setAutoBedtime(ctx, enabled)
                            }
                        }
                    )
                }
            }

            // 5. Browser Website Blocker
            item { SettingsSectionHeader("Browser Website Blocker (${cfg.blockedSites.size})") }
            item {
                SettingsSectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = siteInput,
                            onValueChange = { siteInput = it },
                            placeholder = { Text("e.g. instagram.com", fontSize = 13.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        FilledIconButton(
                            onClick = {
                                if (siteInput.isNotBlank()) {
                                    requireAccessibilityIfEnabling(true) {
                                        DistractionBlockerStore.addBlockedSite(ctx, siteInput)
                                        siteInput = ""
                                    }
                                }
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add site")
                        }
                    }

                    // Quick add presets
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(POPULAR_BLOCKED_SITES.filter { it !in cfg.blockedSites }) { preset ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = cs.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        requireAccessibilityIfEnabling(true) {
                                            DistractionBlockerStore.addBlockedSite(ctx, preset)
                                        }
                                    }
                            ) {
                                Text(
                                    text = "+ $preset",
                                    fontSize = 11.sp,
                                    color = cs.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    if (cfg.blockedSites.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            cfg.blockedSites.sorted().forEach { domain ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(cs.surfaceVariant.copy(alpha = 0.35f))
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = domain,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = cs.onSurface
                                    )
                                    IconButton(
                                        onClick = {
                                            DistractionBlockerStore.removeBlockedSite(ctx, domain)
                                            reload(syncPeer = true)
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Remove",
                                            tint = cs.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 6. Related Controls
            item { SettingsSectionHeader("Apps & Unified Rules") }
            item {
                SettingsSectionCard {
                    SettingsActionRow(
                        title = "Blocked & Distraction Apps",
                        subtitle = "Pick which apps are locked behind coins & rules",
                        onClick = {
                            navController.navigate(
                                "${RootRoute.SelectApps.route}${SelectAppsModes.ALLOW_ADD_AND_REMOVE.ordinal}"
                            )
                        }
                    )
                    HorizontalDivider(color = cs.outline.copy(alpha = 0.14f))
                    SettingsActionRow(
                        title = "Per-App Time Limits",
                        subtitle = "Configure daily free minutes per app",
                        onClick = { navController.navigate(RootRoute.AppTimeLimit.route) }
                    )
                    HorizontalDivider(color = cs.outline.copy(alpha = 0.14f))
                    SettingsActionRow(
                        title = "Unified Hardness & Sync Hub",
                        subtitle = "Switch Casual / Balanced / Strict / Exam across both apps",
                        onClick = { navController.navigate(RootRoute.SyncHub.route) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ShieldMetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(cs.surfaceVariant.copy(alpha = 0.4f))
            .border(1.dp, cs.outline.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            color = cs.onSurfaceVariant
        )
        Text(
            text = value,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = accent
        )
    }
}

@Composable
private fun BlockerToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
