package neth.iecal.questphone.app.screens.etc

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import neth.iecal.questphone.backed.repositories.UserRepository
import neth.iecal.questphone.core.utils.UsageStatsHelper
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/** packageName -> daily limit in minutes (0 = no limit) */
private const val LIMITS_PREFS = "app_time_limits"

@HiltViewModel
class AppTimeLimitViewModel @Inject constructor(
    val userRepository: UserRepository
) : ViewModel() {

    private val _appUsage = MutableStateFlow<List<AppUsageEntry>>(emptyList())
    val appUsage = _appUsage.asStateFlow()

    fun load(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            val helper = UsageStatsHelper(context)
            val stats = helper.getForegroundStatsByDay(LocalDate.now())
            val pm = context.packageManager
            val prefs = context.getSharedPreferences(LIMITS_PREFS, Context.MODE_PRIVATE)
            _appUsage.value = stats
                .filter { it.totalTime > 60_000 }
                .map { stat ->
                    val label = try {
                        pm.getApplicationInfo(stat.packageName, 0).loadLabel(pm).toString()
                    } catch (_: PackageManager.NameNotFoundException) { stat.packageName }
                    AppUsageEntry(
                        packageName = stat.packageName,
                        appLabel = label,
                        usedMs = stat.totalTime,
                        limitMinutes = prefs.getInt(stat.packageName, 0)
                    )
                }
                .sortedByDescending { it.usedMs }
        }
    }

    fun setLimit(context: Context, packageName: String, minutes: Int) {
        context.getSharedPreferences(LIMITS_PREFS, Context.MODE_PRIVATE)
            .edit().putInt(packageName, minutes).apply()
        neth.iecal.questphone.core.blocker.DistractionBlockerStore.setAppFreeLimitMin(context, packageName, minutes)
        neth.iecal.questphone.core.sync.AutoMirrorEngine.recordBlockedUpdated(context)
        neth.iecal.questphone.core.sync.AutoMirrorEngine.notifyLocalChange(context)
        _appUsage.value = _appUsage.value.map {
            if (it.packageName == packageName) it.copy(limitMinutes = minutes) else it
        }
    }
}

data class AppUsageEntry(
    val packageName: String,
    val appLabel: String,
    val usedMs: Long,
    val limitMinutes: Int
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTimeLimitScreen(
    navController: NavController,
    vm: AppTimeLimitViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val apps by vm.appUsage.collectAsState()
    var editingPkg by remember { mutableStateOf<String?>(null) }
    var limitInput by remember { mutableStateOf("") }

    LaunchedEffect(Unit) { vm.load(context) }

    if (editingPkg != null) {
        AlertDialog(
            onDismissRequest = { editingPkg = null },
            title = { Text("Set Daily Limit", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Enter daily cap in minutes (0 removes the limit).",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = limitInput,
                        onValueChange = { limitInput = it.filter(Char::isDigit) },
                        label = { Text("Minutes") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val mins = limitInput.toIntOrNull() ?: 0
                    vm.setLimit(context, editingPkg!!, mins)
                    editingPkg = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingPkg = null }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SettingsTopBar(
                title = "App Time Limits",
                subtitle = "Daily usage caps per app",
                onBack = { navController.popBackStack() }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp)
        ) {
            item {
                SettingsSectionCard {
                    Text(
                        "Set a daily usage cap per app. Once the limit is reached, the app stays blocked for the rest of the day.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }

            if (apps.isEmpty()) {
                item {
                    SettingsEmptyState(
                        title = "No usage recorded today",
                        subtitle = "Apps used for more than 1 minute today will appear here."
                    )
                }
            } else {
                item { SettingsSectionHeader("Today's Active Apps (${apps.size})") }
                items(apps, key = { it.packageName }) { entry ->
                    val pm = context.packageManager
                    val icon = remember(entry.packageName) {
                        try { pm.getApplicationIcon(entry.packageName).toBitmap().asImageBitmap() }
                        catch (_: Exception) { null }
                    }
                    val usedMin = TimeUnit.MILLISECONDS.toMinutes(entry.usedMs)
                    val overLimit = entry.limitMinutes > 0 && usedMin >= entry.limitMinutes

                    SettingsSectionCard(
                        accentBorder = if (overLimit) colors.error.copy(alpha = 0.55f) else null
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (icon != null) {
                                Image(
                                    bitmap = icon,
                                    contentDescription = entry.appLabel,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = entry.appLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.onSurface
                                )
                                Text(
                                    text = "Used ${usedMin}m" +
                                        if (entry.limitMinutes > 0) " / ${entry.limitMinutes}m limit" else " · No limit",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (overLimit) colors.error else colors.onSurfaceVariant
                                )
                            }
                            if (overLimit) {
                                SettingsBadge(text = "Reached", color = colors.error)
                            }
                            TextButton(onClick = {
                                limitInput = entry.limitMinutes.takeIf { it > 0 }?.toString() ?: ""
                                editingPkg = entry.packageName
                            }) {
                                Text(
                                    text = if (entry.limitMinutes > 0) "Edit" else "Set",
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
