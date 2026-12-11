package neth.iecal.questphone.app.screens.etc

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import neth.iecal.questphone.backed.repositories.QuestRepository
import neth.iecal.questphone.backed.repositories.UserRepository
import neth.iecal.questphone.core.blocker.DistractionBlockerStore
import neth.iecal.questphone.core.rules.HardnessTier
import neth.iecal.questphone.core.rules.UnifiedRulesStore
import neth.iecal.questphone.core.sync.AutoMirrorEngine
import neth.iecal.questphone.core.sync.QuestBlockBridge
import javax.inject.Inject

@HiltViewModel
class SyncHubViewModel @Inject constructor(
    val userRepository: UserRepository,
    questRepository: QuestRepository,
    @ApplicationContext private val ctx: Context,
) : ViewModel() {
    val status = QuestBlockBridge.status
    val rules = UnifiedRulesStore.profile
    val mirror = AutoMirrorEngine.telemetry
    val activeQuestCount = questRepository.getAllQuests()
        .map { list -> list.count { !it.is_destroyed } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    fun refresh() {
        QuestBlockBridge.refreshStatus(ctx)
        AutoMirrorEngine.triggerSync(ctx, debounceMs = 0L)
    }

    fun selectHardness(tier: HardnessTier) {
        UnifiedRulesStore.applyHardness(ctx, tier, broadcast = true)
        AutoMirrorEngine.recordBlockerLimitsUpdated(ctx)
        AutoMirrorEngine.notifyLocalChange(ctx)
    }
}

@Composable
fun SyncHubScreen(
    navController: NavHostController,
    vm: SyncHubViewModel = hiltViewModel(),
) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val syncStatus by vm.status.collectAsState()
    val mirror by vm.mirror.collectAsState()
    val rules by vm.rules.collectAsState()
    val qpCoins by vm.userRepository.coinsState.collectAsState()
    val qpStreak by vm.userRepository.currentStreakState.collectAsState()
    val activeQuests by vm.activeQuestCount.collectAsState()

    LaunchedEffect(Unit) { vm.refresh() }

    val blockerCfg = remember(mirror.cycles, rules) { DistractionBlockerStore.load(ctx) }
    val blockedAppsCount = remember(mirror.cycles) { vm.userRepository.getBlockedPackages().size }
    val appLimitsCount = remember(mirror.cycles) {
        val sp = ctx.getSharedPreferences("app_time_limits", Context.MODE_PRIVATE)
        sp.all.values.count { (it as? Int ?: 0) > 0 }
    }

    val liveGreen = Color(0xFF4CAF50)
    val accent = when {
        !syncStatus.peerInstalled -> cs.error
        mirror.parityMatched -> liveGreen
        else -> cs.primary
    }

    Scaffold(
        containerColor = cs.background,
        topBar = {
            SettingsTopBar(
                title = "Ecosystem Mirror",
                subtitle = if (syncStatus.peerInstalled) "QuestPhone <-> QuestBlock" else "QuestBlock not installed",
                onBack = { navController.popBackStack() },
                actions = {
                    IconButton(
                        onClick = {
                            vm.refresh()
                            Toast.makeText(ctx, "Mirroring now...", Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Re-sync", tint = cs.onSurface)
                    }
                }
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 36.dp)
        ) {
            // 1. Hero Live Mirror Card
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = cs.surfaceContainerLow,
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.13f), Color.Transparent)))
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(accent)
                                )
                                Text(
                                    text = when {
                                        !syncStatus.peerInstalled -> "Peer Disconnected"
                                        mirror.parityMatched -> "Auto-Mirror Live"
                                        else -> "Mirroring Changes"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = cs.onSurface
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = accent.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = if (syncStatus.peerInstalled && mirror.parityMatched) "100% PARITY" else "${mirror.cycles} CYCLES",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp,
                                    color = accent,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        // App <-> App Bridge Strip
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(cs.surfaceVariant.copy(alpha = 0.38f))
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("QuestPhone", fontSize = 11.sp, color = cs.onSurfaceVariant)
                                Text(
                                    "$qpCoins GC",
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = cs.onSurface
                                )
                                Text(
                                    "$activeQuests quests · ${qpStreak}d",
                                    fontSize = 11.sp,
                                    color = cs.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "<->",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 10.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.End
                            ) {
                                Text("QuestBlock", fontSize = 11.sp, color = cs.onSurfaceVariant)
                                Text(
                                    if (syncStatus.peerCoins >= 0) "${syncStatus.peerCoins} GC" else "--",
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = cs.onSurface
                                )
                                Text(
                                    if (syncStatus.peerInstalled) "${mirror.peerQuests} quests · ${syncStatus.peerStreak}d" else "Not installed",
                                    fontSize = 11.sp,
                                    color = cs.onSurfaceVariant
                                )
                            }
                        }

                        Text(
                            text = if (mirror.lastMirrorAt > 0L) {
                                "${mirror.lastNote.ifBlank { "Zero-touch automatic sync active" }} · ${qpFormatAgo(mirror.lastMirrorAt)}"
                            } else {
                                "Automatic bidirectional sync runs continuously without manual push/pull."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // 2. Mirrored Data Pillars (2x3 Bento Grid)
            item { SettingsSectionHeader("Mirrored Domains") }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        QpMirrorPillarCard("Economy", "$qpCoins GC · ${qpStreak}d", "Shared wallet & streak", Modifier.weight(1f))
                        QpMirrorPillarCard("6-Type Quests", "$activeQuests active", "Steps, streaks & ticks", Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        QpMirrorPillarCard("Vault & Apps", "$blockedAppsCount apps", "Distraction blocklist", Modifier.weight(1f))
                        QpMirrorPillarCard("Per-App Limits", "$appLimitsCount capped", "Daily free budgets", Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        QpMirrorPillarCard(
                            "Fun & Windows",
                            if (blockerCfg.funLimitMin > 0) "${blockerCfg.funLimitMin}m cap" else "Off",
                            "Quiet, Study & Exam",
                            Modifier.weight(1f)
                        )
                        QpMirrorPillarCard(
                            "Web & Guards",
                            "${blockerCfg.blockedSites.size} sites",
                            "Shorts, YT & Bedtime",
                            Modifier.weight(1f)
                        )
                    }
                }
            }

            // 3. Unified Hardness Tier Selector (2x2 Grid)
            item { SettingsSectionHeader("Unified Hardness") }
            item {
                val tiers = HardnessTier.entries
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    tiers.chunked(2).forEach { rowTiers ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            rowTiers.forEach { tier ->
                                val selected = rules.tier == tier
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (selected) cs.primary.copy(alpha = 0.16f) else cs.surfaceContainerLow,
                                    border = BorderStroke(
                                        if (selected) 1.5.dp else 1.dp,
                                        if (selected) cs.primary else cs.outline.copy(alpha = 0.22f)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable {
                                            vm.selectHardness(tier)
                                            Toast.makeText(ctx, "${tier.label} mirrored to both apps", Toast.LENGTH_SHORT).show()
                                        }
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = tier.label,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (selected) cs.primary else cs.onSurface
                                            )
                                            if (selected) {
                                                Icon(
                                                    Icons.Default.CheckCircle,
                                                    contentDescription = null,
                                                    tint = cs.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${tier.funLimitMin}m fun · ${tier.focusGiveUpPenalty} GC pen",
                                            fontSize = 11.sp,
                                            color = cs.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Blocking Authority & Auto-Yield
            item {
                val yielded = QuestBlockBridge.shouldYieldToQuestBlock(ctx)
                SettingsSectionCard {
                    SettingsActionRow(
                        title = if (yielded) "QuestBlock Enforcing Blocker" else "QuestPhone Enforcing Blocker",
                        subtitle = if (yielded) {
                            "QuestPhone isn't default launcher · Window Off, QuestBlock active"
                        } else {
                            "QuestPhone is default launcher · Tap to change Home app"
                        },
                        onClick = {
                            runCatching {
                                ctx.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun QpMirrorPillarCard(
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(cs.surfaceContainerLow)
            .border(1.dp, cs.outline.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
            .padding(13.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(text = title, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = cs.onSurfaceVariant)
        Text(text = value, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(text = subtitle, fontSize = 11.sp, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private fun qpFormatAgo(ts: Long): String {
    val sec = ((System.currentTimeMillis() - ts) / 1000L).coerceAtLeast(0L)
    return when {
        sec < 5L -> "Just now"
        sec < 60L -> "${sec}s ago"
        sec < 3600L -> "${sec / 60L}m ago"
        else -> "${sec / 3600L}h ago"
    }
}
