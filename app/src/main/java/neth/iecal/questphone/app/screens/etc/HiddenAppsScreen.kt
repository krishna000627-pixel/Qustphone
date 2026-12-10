package neth.iecal.questphone.app.screens.etc

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import neth.iecal.questphone.core.services.INTENT_ACTION_REFRESH_APP_BLOCKER

@Composable
fun HiddenAppsScreen(
    navController: NavController,
    settingsVm: LauncherSettingsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var hiddenPackages by remember { mutableStateOf(settingsVm.getHiddenPackages()) }
    var showUnhideDialog by remember { mutableStateOf("") }

    if (showUnhideDialog.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { showUnhideDialog = "" },
            title = { Text("Unhide App") },
            text = {
                val name = try {
                    context.packageManager.getApplicationLabel(
                        context.packageManager.getApplicationInfo(showUnhideDialog, 0)
                    ).toString()
                } catch (_: Exception) { showUnhideDialog }
                Text("Show \"$name\" in the app drawer again?")
            },
            confirmButton = {
                TextButton(onClick = {
                    settingsVm.unhidePackage(showUnhideDialog)
                    hiddenPackages = settingsVm.getHiddenPackages()
                    context.sendBroadcast(Intent(INTENT_ACTION_REFRESH_APP_BLOCKER))
                    showUnhideDialog = ""
                }) {
                    Text("Unhide", color = colors.primary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showUnhideDialog = "" }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SettingsTopBar(
                title = "Hidden Apps",
                subtitle = "${hiddenPackages.size} hidden from launcher drawer",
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
                Text(
                    text = "Long-press any app in the drawer to hide it. Hidden apps stay installed and unblocked.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }

            if (hiddenPackages.isEmpty()) {
                item {
                    SettingsEmptyState(
                        title = "No Hidden Apps",
                        subtitle = "Long-press an app in your drawer whenever you want to tuck it away."
                    )
                }
            } else {
                items(hiddenPackages.toList()) { pkg ->
                    val appName = try {
                        context.packageManager.getApplicationLabel(
                            context.packageManager.getApplicationInfo(pkg, 0)
                        ).toString()
                    } catch (_: Exception) { pkg }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.outline.copy(alpha = 0.24f), RoundedCornerShape(14.dp))
                            .clickable { showUnhideDialog = pkg }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = appName,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.onSurface
                            )
                            Text(
                                text = pkg,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                        SettingsBadge(text = "Unhide")
                    }
                }
            }
        }
    }
}
