package neth.iecal.questphone.app.screens.etc

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.navigation.NavController
import dagger.hilt.android.lifecycle.HiltViewModel
import neth.iecal.questphone.backed.repositories.UserRepository
import javax.inject.Inject

@HiltViewModel
class QuestNotificationsViewModel @Inject constructor(
    val userRepository: UserRepository
) : ViewModel()

@Composable
fun QuestNotificationsScreen(
    navController: NavController,
    vm: QuestNotificationsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val u = vm.userRepository.userInfo

    var briefingEnabled by remember { mutableStateOf(u.dailyBriefingEnabled) }
    var briefingHour by remember { mutableIntStateOf(u.dailyBriefingHour) }
    var questReminder by remember { mutableStateOf(u.questReminderEnabled) }
    var streakWarning by remember { mutableStateOf(u.streakWarningEnabled) }

    fun save() {
        u.dailyBriefingEnabled = briefingEnabled
        u.dailyBriefingHour = briefingHour
        u.questReminderEnabled = questReminder
        u.streakWarningEnabled = streakWarning
        vm.userRepository.saveUserInfo()
        scheduleQuestNotifications(context, vm.userRepository)
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SettingsTopBar(
                title = "Quest Notifications",
                subtitle = "Briefings, reminders & streak alerts",
                onBack = { save(); navController.popBackStack() },
                actions = {
                    TextButton(onClick = { save(); navController.popBackStack() }) {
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            item {
                SettingsSectionHeader("Daily Alerts")
                SettingsSectionCard {
                    SettingsToggleRow(
                        title = "Morning Daily Briefing",
                        subtitle = "Morning summary of today's quests and active streak",
                        checked = briefingEnabled,
                        onCheckedChange = { briefingEnabled = it }
                    )
                    if (briefingEnabled) {
                        HorizontalDivider(color = colors.outline.copy(alpha = 0.2f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Briefing Hour", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalIconButton(
                                    onClick = { if (briefingHour > 5) briefingHour-- },
                                    modifier = Modifier.size(32.dp)
                                ) { Text("-", fontWeight = FontWeight.Bold) }
                                Text(
                                    text = "%02d:00".format(briefingHour),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.onSurface
                                )
                                FilledTonalIconButton(
                                    onClick = { if (briefingHour < 11) briefingHour++ },
                                    modifier = Modifier.size(32.dp)
                                ) { Text("+", fontWeight = FontWeight.Bold) }
                            }
                        }
                    }
                }
            }

            item {
                SettingsSectionCard {
                    SettingsToggleRow(
                        title = "Quest Reminders",
                        subtitle = "Notify when a scheduled quest window opens",
                        checked = questReminder,
                        onCheckedChange = { questReminder = it }
                    )
                    HorizontalDivider(color = colors.outline.copy(alpha = 0.2f))
                    SettingsToggleRow(
                        title = "Streak Warning",
                        subtitle = "Remind at 9:00 PM if today's quests are still incomplete",
                        checked = streakWarning,
                        onCheckedChange = { streakWarning = it }
                    )
                }
            }

            item {
                Button(
                    onClick = { sendTestNotification(context) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary
                    )
                ) {
                    Text("Send Test Notification", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private const val NOTIF_CHANNEL_QUESTS = "quest_reminders"

fun scheduleQuestNotifications(context: Context, userRepository: UserRepository) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val channel = NotificationChannel(
            NOTIF_CHANNEL_QUESTS, "Quest Reminders", NotificationManager.IMPORTANCE_DEFAULT
        ).apply { description = "Quest start reminders and streak warnings" }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }
}

fun sendTestNotification(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val channel = NotificationChannel(
            NOTIF_CHANNEL_QUESTS, "Quest Reminders", NotificationManager.IMPORTANCE_DEFAULT
        )
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }
    val notif = NotificationCompat.Builder(context, NOTIF_CHANNEL_QUESTS)
        .setSmallIcon(android.R.drawable.ic_popup_reminder)
        .setContentTitle("QuestPhone")
        .setContentText("Notifications are working. Your quests await.")
        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        .setAutoCancel(true)
        .build()
    try {
        NotificationManagerCompat.from(context).notify(9999, notif)
    } catch (_: SecurityException) {}
}
