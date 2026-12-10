package neth.iecal.questphone.app.screens.etc

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import neth.iecal.questphone.backed.repositories.UserRepository
import neth.iecal.questphone.core.sync.FreeSyncClient
import neth.iecal.questphone.core.sync.SyncResult
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject

@HiltViewModel
class CloudSyncViewModel @Inject constructor(
    private val userRepository: UserRepository
) : ViewModel() {
    private val _status = MutableStateFlow("")
    val status = _status.asStateFlow()
    private val _isError = MutableStateFlow(false)
    val isError = _isError.asStateFlow()
    private val _loading = MutableStateFlow(false)
    val loading = _loading.asStateFlow()

    fun push(ctx: android.content.Context) {
        viewModelScope.launch {
            _loading.value = true
            _isError.value = false
            _status.value = "Pushing..."
            val result = FreeSyncClient.push(ctx, userRepository.userInfo)
            when (result) {
                is SyncResult.Success -> {
                    _isError.value = false
                    _status.value = result.message
                }
                is SyncResult.Error -> {
                    _isError.value = true
                    _status.value = result.message
                }
                else -> {
                    _isError.value = true
                    _status.value = "Sync disabled"
                }
            }
            _loading.value = false
        }
    }

    fun pull(ctx: android.content.Context) {
        viewModelScope.launch {
            _loading.value = true
            _isError.value = false
            _status.value = "Pulling..."
            val (result, data) = FreeSyncClient.pull(ctx)
            when (result) {
                is SyncResult.Success -> {
                    if (data != null) {
                        _isError.value = false
                        _status.value = "Pulled successfully"
                    }
                }
                is SyncResult.Error -> {
                    _isError.value = true
                    _status.value = result.message
                }
                else -> {
                    _isError.value = true
                    _status.value = "Sync disabled"
                }
            }
            _loading.value = false
        }
    }

    fun deleteRemote(ctx: android.content.Context) {
        viewModelScope.launch {
            _loading.value = true
            val result = FreeSyncClient.deleteRemote(ctx)
            when (result) {
                is SyncResult.Success -> {
                    _isError.value = false
                    _status.value = result.message
                }
                is SyncResult.Error -> {
                    _isError.value = true
                    _status.value = result.message
                }
                else -> {
                    _isError.value = false
                    _status.value = ""
                }
            }
            _loading.value = false
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloudSyncScreen(
    navController: NavController,
    vm: CloudSyncViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val status by vm.status.collectAsState()
    val isError by vm.isError.collectAsState()
    val loading by vm.loading.collectAsState()

    var email by remember { mutableStateOf(FreeSyncClient.getSyncEmail(context)) }
    var password by remember { mutableStateOf("") }
    var server by remember { mutableStateOf(FreeSyncClient.getServer(context)) }
    var enabled by remember { mutableStateOf(FreeSyncClient.isEnabled(context)) }
    val lastSync = FreeSyncClient.getLastSyncTime(context)
    val lastSyncStr = if (lastSync > 0) {
        SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()).format(Date(lastSync))
    } else {
        "Never"
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SettingsTopBar(
                title = "Cloud Sync",
                subtitle = if (enabled) "Last sync: $lastSyncStr" else "Self-hosted PHP sync",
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
            SettingsSectionHeader("How Cloud Sync Works")
            SettingsSectionCard {
                Text(
                    "• Upload sync.php to any free PHP host (InfinityFree, ezyro, etc.)\n" +
                        "• Enter your email, a password, and the server URL below\n" +
                        "• Push to upload or Pull to download on another device\n" +
                        "• Server auto-deletes data after 7 days to save space\n" +
                        "• All data is tied to your email and password only",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }

            SettingsSectionHeader("Account & Server")
            SettingsSectionCard {
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )

                OutlinedTextField(
                    value = server,
                    onValueChange = { server = it },
                    label = { Text("Server URL (e.g. https://mysite.epizy.com)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )

                Button(
                    onClick = {
                        FreeSyncClient.saveConfig(context, email, password, server)
                        enabled = FreeSyncClient.isEnabled(context)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Save Configuration")
                }

                if (enabled) {
                    Text(
                        text = "Last sync: $lastSyncStr",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }

            if (enabled) {
                SettingsSectionHeader("Sync Actions")
                SettingsSectionCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { vm.push(context) },
                            enabled = !loading,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Push")
                        }
                        OutlinedButton(
                            onClick = { vm.pull(context) },
                            enabled = !loading,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Pull")
                        }
                    }
                    OutlinedButton(
                        onClick = { vm.deleteRemote(context) },
                        enabled = !loading,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Delete from Server", color = colors.error)
                    }
                }
            }

            if (loading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (status.isNotEmpty()) {
                val statusColor = if (isError) colors.error else Color(0xFF4CAF50)
                SettingsSectionCard(accentBorder = statusColor.copy(alpha = 0.45f)) {
                    Text(
                        text = status,
                        style = MaterialTheme.typography.bodySmall,
                        color = statusColor
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}
