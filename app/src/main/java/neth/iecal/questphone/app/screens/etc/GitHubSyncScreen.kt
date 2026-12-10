package neth.iecal.questphone.app.screens.etc

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import neth.iecal.questphone.core.sync.GitHubSyncManager
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject

@HiltViewModel
class GitHubSyncViewModel @Inject constructor(
    val mgr: GitHubSyncManager
) : ViewModel() {
    val syncState = mgr.syncState
    val lastSync = mgr.lastSync
    fun configure(token: String, repo: String) = mgr.configure(token, repo)
    fun push() = viewModelScope.launch { mgr.push() }
    fun pull() = viewModelScope.launch { mgr.pull() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GitHubSyncScreen(
    navController: NavController,
    vm: GitHubSyncViewModel = hiltViewModel()
) {
    val colors = MaterialTheme.colorScheme
    val syncState by vm.syncState.collectAsState()
    val lastSync by vm.lastSync.collectAsState()

    var token by remember { mutableStateOf(vm.mgr.getToken()) }
    var repo by remember { mutableStateOf(vm.mgr.getRepo()) }
    var showToken by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(vm.mgr.isConfigured()) }

    val fmt = SimpleDateFormat("dd MMM yyyy · HH:mm", Locale.getDefault())
    val lastSyncStr = if (lastSync > 0L) fmt.format(Date(lastSync)) else "Never"

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SettingsTopBar(
                title = "GitHub Sync",
                subtitle = if (saved) "Auto-sync active" else "Not configured",
                onBack = { navController.popBackStack() }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SettingsSectionHeader("How It Works")
            SettingsSectionCard {
                Text(
                    "Your data is stored as a single JSON file in a private GitHub repository you own. " +
                        "Auto-syncs after every quest completion and retries when internet returns. " +
                        "Restore is blocked if remote data is older than 30 days.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }

            SettingsSectionHeader("GitHub Configuration")
            SettingsSectionCard {
                Text(
                    "1. Create a private GitHub repo (e.g. questphone-backup)\n" +
                        "2. Generate a Personal Access Token with 'repo' scope at github.com/settings/tokens",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )

                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it; saved = false },
                    label = { Text("Personal Access Token") },
                    visualTransformation = if (showToken) VisualTransformation.None
                    else PasswordVisualTransformation(),
                    trailingIcon = {
                        TextButton(onClick = { showToken = !showToken }) {
                            Text(if (showToken) "Hide" else "Show", fontSize = 11.sp)
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                OutlinedTextField(
                    value = repo,
                    onValueChange = { repo = it; saved = false },
                    label = { Text("Repository (owner/repo-name)") },
                    placeholder = { Text("username/questphone-backup") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                Button(
                    onClick = {
                        vm.configure(token, repo)
                        saved = true
                    },
                    enabled = token.isNotBlank() && repo.contains("/"),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Save Configuration")
                }

                if (saved) {
                    SettingsBadge(text = "Configured · Auto-sync active", color = Color(0xFF4CAF50))
                }
            }

            if (saved) {
                SettingsSectionHeader("Manual Sync")
                SettingsSectionCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { vm.push() },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Push Now")
                        }
                        OutlinedButton(
                            onClick = { vm.pull() },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Pull & Restore")
                        }
                    }

                    val (statusColor, statusText) = when (val s = syncState) {
                        is GitHubSyncManager.SyncStatus.Idle -> colors.onSurfaceVariant to "Waiting for changes..."
                        is GitHubSyncManager.SyncStatus.Syncing -> Color(0xFFF59E0B) to s.msg
                        is GitHubSyncManager.SyncStatus.Success -> Color(0xFF4CAF50) to s.message
                        is GitHubSyncManager.SyncStatus.Error -> colors.error to s.message
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SettingsBadge(
                            text = when (syncState) {
                                is GitHubSyncManager.SyncStatus.Idle -> "Idle"
                                is GitHubSyncManager.SyncStatus.Syncing -> "Syncing"
                                is GitHubSyncManager.SyncStatus.Success -> "Synced"
                                is GitHubSyncManager.SyncStatus.Error -> "Error"
                            },
                            color = statusColor
                        )
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = statusColor
                        )
                    }

                    Text(
                        text = "Last sync: $lastSyncStr",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }

            SettingsSectionHeader("Pull Warning")
            SettingsSectionCard(accentBorder = colors.error.copy(alpha = 0.4f)) {
                Text(
                    "Pull overwrites your local data with the remote backup. Only use Pull on a freshly installed device or after data loss. Data older than 30 days cannot be restored.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}
