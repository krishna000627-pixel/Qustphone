package neth.iecal.questphone.app.screens.etc

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import neth.iecal.questphone.core.sync.SyncState
import neth.iecal.questphone.core.sync.SyncViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WifiSyncScreen(
    navController: NavController,
    viewModel: SyncViewModel = hiltViewModel()
) {
    val colors = MaterialTheme.colorScheme
    val serverRunning by viewModel.serverRunning.collectAsState()
    val syncState by viewModel.syncState.collectAsState()
    val deviceIp by viewModel.deviceIp.collectAsState()
    val sessionSecret by viewModel.sessionSecret.collectAsState()
    var targetIp by remember { mutableStateOf("") }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SettingsTopBar(
                title = "WiFi Sync",
                subtitle = if (serverRunning) "Server active on $deviceIp:45678" else "Peer-to-peer LAN sync",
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
            SettingsSectionHeader("This Device")
            SettingsSectionCard(
                accentBorder = if (serverRunning) Color(0xFF4CAF50).copy(alpha = 0.45f) else null
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Server Status",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant
                        )
                        SettingsBadge(
                            text = if (serverRunning) "Running" else "Stopped",
                            color = if (serverRunning) Color(0xFF4CAF50) else colors.onSurfaceVariant
                        )
                    }
                    if (serverRunning) {
                        OutlinedButton(
                            onClick = { viewModel.stopServer() },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.error)
                        ) {
                            Text("Stop Server")
                        }
                    } else {
                        Button(
                            onClick = { viewModel.startServer() },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Start Server")
                        }
                    }
                }

                if (serverRunning) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surfaceVariant.copy(alpha = 0.55f))
                            .border(1.dp, colors.outline.copy(alpha = 0.22f), RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Device Address",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant
                        )
                        Text(
                            text = "$deviceIp:45678",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = colors.primary
                        )
                        Text(
                            text = "Enter this IP on your other device.",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant
                        )
                    }

                    if (sessionSecret.isNotBlank()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.surfaceVariant.copy(alpha = 0.55f))
                                .border(1.dp, Color(0xFF4CAF50).copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Session Code",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant
                            )
                            Text(
                                text = sessionSecret,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = Color(0xFF4CAF50),
                                letterSpacing = 6.sp
                            )
                            Text(
                                text = "Fresh code generated for each session.",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            SettingsSectionHeader("Other Device")
            SettingsSectionCard {
                OutlinedTextField(
                    value = targetIp,
                    onValueChange = { targetIp = it },
                    label = { Text("Target IP (e.g. 192.168.1.5)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { viewModel.syncFrom(targetIp.trim()) },
                        enabled = targetIp.isNotBlank() && syncState !is SyncState.Syncing,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Pull")
                    }
                    OutlinedButton(
                        onClick = { viewModel.pushTo(targetIp.trim()) },
                        enabled = targetIp.isNotBlank() && syncState !is SyncState.Syncing,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Push")
                    }
                }
            }

            AnimatedContent(targetState = syncState, label = "sync_status") { state ->
                when (state) {
                    is SyncState.Idle -> {}
                    is SyncState.Syncing -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(vertical = 4.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("Syncing...", style = MaterialTheme.typography.bodySmall, color = colors.onSurface)
                        }
                    }
                    is SyncState.Success -> {
                        val okGreen = Color(0xFF4CAF50)
                        SettingsSectionCard(accentBorder = okGreen.copy(alpha = 0.45f)) {
                            Text(state.message, style = MaterialTheme.typography.bodySmall, color = okGreen)
                        }
                    }
                    is SyncState.Error -> {
                        SettingsSectionCard(accentBorder = colors.error.copy(alpha = 0.45f)) {
                            Text(state.message, style = MaterialTheme.typography.bodySmall, color = colors.error)
                        }
                    }
                }
            }

            SettingsSectionHeader("How to Use")
            SettingsSectionCard {
                HowToStep("1", "Connect both phones to the same WiFi network")
                HowToStep("2", "On the receiving phone, tap Start Server")
                HowToStep("3", "On the sending phone, enter the IP address shown")
                HowToStep("4", "Tap Pull to receive data or Push to send data")
                HowToStep("5", "Newer timestamps take precedence automatically")
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun HowToStep(step: String, text: String) {
    val colors = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(colors.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Text(step, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = colors.primary)
        }
        Text(text, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    }
}
