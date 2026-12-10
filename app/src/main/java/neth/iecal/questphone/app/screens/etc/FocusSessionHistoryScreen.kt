package neth.iecal.questphone.app.screens.etc

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.navigation.NavController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import neth.iecal.questphone.app.theme.LocalCustomTheme
import neth.iecal.questphone.backed.repositories.UserRepository
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@Serializable
data class FocusSession(
    val startMs: Long,
    val durationMs: Long,
    val coinsEarned: Int,
    val phase: String
)

private const val PREFS_KEY = "focus_sessions"
private const val DATA_KEY = "sessions_json"

object FocusSessionStore {
    private val json = Json { ignoreUnknownKeys = true }

    fun save(context: Context, session: FocusSession) {
        val prefs = prefs(context)
        val existing = load(context).toMutableList()
        existing.add(0, session)
        val trimmed = existing.take(90)
        prefs.edit().putString(DATA_KEY, json.encodeToString(trimmed)).apply()
    }

    fun load(context: Context): List<FocusSession> {
        val raw = prefs(context).getString(DATA_KEY, null) ?: return emptyList()
        return try { json.decodeFromString(raw) } catch (_: Exception) { emptyList() }
    }

    fun todayStats(context: Context): Pair<Int, Long> {
        val todaySdf = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
        val today = todaySdf.format(Date())
        val sessions = load(context).filter {
            todaySdf.format(Date(it.startMs)) == today && it.phase == "WORK"
        }
        return sessions.sumOf { it.coinsEarned } to sessions.sumOf { it.durationMs }
    }

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_KEY, Context.MODE_PRIVATE)
}

@HiltViewModel
class FocusSessionHistoryViewModel @Inject constructor(
    val userRepository: UserRepository
) : ViewModel()

@Composable
fun FocusSessionHistoryScreen(
    navController: NavController,
    vm: FocusSessionHistoryViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val labels = LocalCustomTheme.current.labels

    val sessions = remember { FocusSessionStore.load(context) }
    val workSessions = sessions.filter { it.phase == "WORK" }
    val totalCoins = workSessions.sumOf { it.coinsEarned }
    val totalFocusMs = workSessions.sumOf { it.durationMs }

    val byDate = workSessions.groupBy {
        SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(it.startMs))
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SettingsTopBar(
                title = "Focus History",
                subtitle = "${workSessions.size} completed sessions",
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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                SettingsSectionCard(accentBorder = colors.primary.copy(alpha = 0.32f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        FocusStatChip("Sessions", "${workSessions.size}", colors.primary)
                        FocusStatChip("Focus Time", formatMs(totalFocusMs), Color(0xFF4CAF50))
                        FocusStatChip(labels.currency, "+$totalCoins", colors.secondary)
                    }
                }
            }

            if (workSessions.isEmpty()) {
                item {
                    SettingsEmptyState(
                        title = "No Focus Sessions Yet",
                        subtitle = "Complete a session in ${labels.focus} to record your history here."
                    )
                }
            } else {
                byDate.forEach { (date, daySessions) ->
                    item {
                        SettingsSectionHeader(date)
                    }
                    items(daySessions) { session ->
                        SettingsSectionCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(session.startMs)),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.onSurface
                                    )
                                    Text(
                                        text = formatMs(session.durationMs),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                                SettingsBadge(
                                    text = "+${session.coinsEarned} ${labels.currency}",
                                    color = colors.primary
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
private fun FocusStatChip(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontWeight = FontWeight.Bold, color = color, fontSize = 18.sp)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun formatMs(ms: Long): String {
    val h = ms / 3_600_000
    val m = (ms % 3_600_000) / 60_000
    return if (h > 0) "${h}h ${m}m" else "${m}m"
}
