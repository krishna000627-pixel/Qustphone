package neth.iecal.questphone.app.screens.etc

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import neth.iecal.questphone.app.navigation.RootRoute
import neth.iecal.questphone.core.blocker.DistractionBlockerStore
import neth.iecal.questphone.core.blocker.QuestPhoneAccessibilityService

private val FUN_LIMIT_PRESETS = listOf(0, 15, 30, 45, 60, 90, 120)
private val POPULAR_BLOCKED_SITES = listOf("instagram.com", "reddit.com", "x.com", "facebook.com", "tiktok.com")

@Composable
fun DistractionBlockerScreen(navController: NavHostController) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme

    var cfg by remember { mutableStateOf(DistractionBlockerStore.load(ctx)) }
    var siteInput by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val accessibilityOn = QuestPhoneAccessibilityService.isRunning()
    val funUsedMin = remember(cfg) { DistractionBlockerStore.funMinutesUsedToday(ctx) }
    val effectiveLimit = remember(cfg) { DistractionBlockerStore.effectiveFunLimitMin(ctx) }
    val (ytShortsBlocked, igReelsBlocked) = remember(cfg) { DistractionBlockerStore.shortsBlockedToday(ctx) }
    val inLockWindow = remember(cfg) { DistractionBlockerStore.isInLockWindowNow(ctx) }

    fun reload() {
        cfg = DistractionBlockerStore.load(ctx)
    }

    Scaffold(
        containerColor = cs.background,
        topBar = {
            SettingsTopBar(
                title = "Distraction Blocker",
                subtitle = "QuestBlock-grade shield · Commitment Lock active",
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
            // 1. Live Shield Status Hero Card
            item {
                SettingsSectionCard(
                    accentBorder = if (accessibilityOn) cs.primary.copy(alpha = 0.45f) else cs.error.copy(alpha = 0.4f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = if (accessibilityOn) cs.primary else cs.error,
                                modifier = Modifier.size(26.dp)
                            )
                            Column {
                                Text(
                                    text = if (accessibilityOn) "Accessibility Shield Active" else "Accessibility Shield Off",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = cs.onSurface
                                )
                                Text(
                                    text = if (accessibilityOn) {
                                        "Shorts, Websites, YT Study Gate & Anti-Tamper live"
                                    } else {
                                        "Enable for Shorts/Reels, Website Blocker & Anti-Tamper"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant
                                )
                            }
                        }
                        if (!accessibilityOn) {
                            FilledTonalButton(
                                onClick = {
                                    runCatching {
                                        ctx.startActivity(
                                            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("Enable", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        } else {
                            SettingsBadge(text = "LIVE", color = Color(0xFF4CAF50))
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ShieldMetricTile(
                            label = "Fun Used",
                            value = if (effectiveLimit > 0) "${funUsedMin}/${effectiveLimit}m" else "${funUsedMin}m",
                            modifier = Modifier.weight(1f)
                        )
                        ShieldMetricTile(
                            label = "Shorts Blocked",
                            value = "${ytShortsBlocked + igReelsBlocked}",
                            modifier = Modifier.weight(1f)
                        )
                        ShieldMetricTile(
                            label = "Window",
                            value = if (inLockWindow) "Locked" else "Open",
                            modifier = Modifier.weight(1f)
                        )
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
                                        reload()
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
                        onCheckedChange = { DistractionBlockerStore.setExamMode(ctx, it); reload() }
                    )
                    HorizontalDivider(color = cs.outline.copy(alpha = 0.14f))
                    BlockerToggleRow(
                        title = "Quiet Hours (${cfg.quietStartHour}:00–${cfg.quietEndHour}:00)",
                        subtitle = "Hard-locks distraction apps during sleep window",
                        checked = cfg.quietEnabled,
                        onCheckedChange = { DistractionBlockerStore.setQuietHours(ctx, it); reload() }
                    )
                    HorizontalDivider(color = cs.outline.copy(alpha = 0.14f))
                    BlockerToggleRow(
                        title = "Study Hours (${cfg.studyStartHour}:00–${cfg.studyEndHour}:00)",
                        subtitle = "Blocks fun apps during core study hours",
                        checked = cfg.studyHoursEnabled,
                        onCheckedChange = { DistractionBlockerStore.setStudyHours(ctx, it); reload() }
                    )
                    HorizontalDivider(color = cs.outline.copy(alpha = 0.14f))
                    BlockerToggleRow(
                        title = "Unlock Carry-Over",
                        subtitle = "Pause paid coin-unlock timer when you leave the app",
                        checked = cfg.unlockCarryOver,
                        onCheckedChange = { DistractionBlockerStore.setUnlockCarryOver(ctx, it); reload() }
                    )
                    HorizontalDivider(color = cs.outline.copy(alpha = 0.14f))
                    BlockerToggleRow(
                        title = "Pause Media at Limit / Focus",
                        subtitle = "Automatically stops background music & video playback",
                        checked = cfg.pauseMediaAtLimit,
                        onCheckedChange = { DistractionBlockerStore.setPauseMediaAtLimit(ctx, it); reload() }
                    )
                }
            }

            // 4. Accessibility Guards (Shorts, YT Study Gate, Anti-Tamper, Focus Escape, Bedtime)
            item { SettingsSectionHeader("In-App & System Guards") }
            item {
                SettingsSectionCard {
                    BlockerToggleRow(
                        title = "Block YouTube Shorts & Instagram Reels",
                        subtitle = "Blocks short-form feeds without blocking the whole app",
                        checked = cfg.blockShortsReels,
                        onCheckedChange = { DistractionBlockerStore.setBlockShortsReels(ctx, it); reload() }
                    )
                    HorizontalDivider(color = cs.outline.copy(alpha = 0.14f))
                    BlockerToggleRow(
                        title = "YouTube Study Gate",
                        subtitle = "Allows study lectures; blocks fun videos during lock/limit",
                        checked = cfg.ytStudyGate,
                        onCheckedChange = { DistractionBlockerStore.setYtStudyGate(ctx, it); reload() }
                    )
                    HorizontalDivider(color = cs.outline.copy(alpha = 0.14f))
                    BlockerToggleRow(
                        title = "Strict Anti-Tamper Guard",
                        subtitle = "Blocks Force Stop & Uninstall for QuestPhone in Settings",
                        checked = cfg.antiTamper,
                        onCheckedChange = { DistractionBlockerStore.setAntiTamper(ctx, it); reload() }
                    )
                    HorizontalDivider(color = cs.outline.copy(alpha = 0.14f))
                    BlockerToggleRow(
                        title = "Hard Focus Escape Guard",
                        subtitle = "Blocks Notification Shade, Quick Settings & Recents in Focus",
                        checked = cfg.focusEscapeGuard,
                        onCheckedChange = { DistractionBlockerStore.setFocusEscapeGuard(ctx, it); reload() }
                    )
                    HorizontalDivider(color = cs.outline.copy(alpha = 0.14f))
                    BlockerToggleRow(
                        title = "Auto-Bedtime at Fun Limit",
                        subtitle = "Triggers Android Bedtime Quick Settings tile when limit hits",
                        checked = cfg.autoBedtime,
                        onCheckedChange = { DistractionBlockerStore.setAutoBedtime(ctx, it); reload() }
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
                                    DistractionBlockerStore.addBlockedSite(ctx, siteInput)
                                    siteInput = ""
                                    reload()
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
                                        DistractionBlockerStore.addBlockedSite(ctx, preset)
                                        reload()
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
                                            reload()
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
                        onClick = { navController.navigate(RootRoute.SelectApps.route) }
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
private fun ShieldMetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(cs.surfaceVariant.copy(alpha = 0.45f))
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = cs.onSurface
        )
        Text(
            text = label,
            fontSize = 10.sp,
            color = cs.onSurfaceVariant
        )
    }
}

@Composable
private fun BlockerToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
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
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
