package neth.iecal.questphone.app.screens.locker

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import neth.iecal.questphone.app.screens.etc.SettingsSectionCard
import neth.iecal.questphone.app.screens.etc.SettingsSectionHeader
import neth.iecal.questphone.app.screens.etc.SettingsTopBar
import neth.iecal.questphone.core.locker.AppLockerManager

@Composable
fun AppLockerSettingsScreen(navController: NavController) {
    val ctx = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val lockerPin = remember { AppLockerManager.getPin(ctx) }
    var unlocked by remember { mutableStateOf(lockerPin.isBlank()) }

    if (!unlocked) {
        PinGateScreen(
            correctPin = lockerPin,
            title = "App Locker",
            onUnlocked = { unlocked = true },
            onCancel = { navController.popBackStack() }
        )
        return
    }

    var lockedApps by remember { mutableStateOf(AppLockerManager.getLockedApps(ctx)) }
    var allApps by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var search by remember { mutableStateOf("") }
    var currentPin by remember { mutableStateOf(lockerPin) }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf("") }
    var pinSuccess by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        allApps = withContext(Dispatchers.IO) {
            val pm = ctx.packageManager
            pm.getInstalledApplications(0)
                .filter { pm.getLaunchIntentForPackage(it.packageName) != null }
                .map { it.packageName to pm.getApplicationLabel(it).toString() }
                .sortedBy { it.second }
        }
    }

    val filtered = allApps.filter {
        search.isBlank() || it.second.contains(search, ignoreCase = true)
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SettingsTopBar(
                title = "App Locker",
                subtitle = "${lockedApps.size} apps PIN-protected",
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
                SettingsSectionHeader("Locker PIN")
                SettingsSectionCard {
                    Text(
                        text = if (currentPin.isBlank()) "Set Locker PIN" else "Change Locker PIN",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.onSurface
                    )
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { if (it.length <= 8 && it.all { c -> c.isDigit() }) newPin = it },
                        label = { Text("New PIN (4–8 digits)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirmPin,
                        onValueChange = { if (it.length <= 8 && it.all { c -> c.isDigit() }) confirmPin = it },
                        label = { Text("Confirm PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (pinError.isNotBlank()) {
                        Text(pinError, color = colors.error, style = MaterialTheme.typography.bodySmall)
                    }
                    if (pinSuccess) {
                        Text("PIN saved", color = Color(0xFF4CAF50), style = MaterialTheme.typography.bodySmall)
                    }
                    Button(
                        onClick = {
                            pinError = ""
                            pinSuccess = false
                            when {
                                newPin.length < 4 -> pinError = "PIN must be at least 4 digits"
                                newPin != confirmPin -> pinError = "PINs do not match"
                                else -> {
                                    AppLockerManager.setPin(ctx, newPin)
                                    currentPin = newPin
                                    newPin = ""
                                    confirmPin = ""
                                    pinSuccess = true
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary
                        )
                    ) {
                        Text("Save PIN", fontWeight = FontWeight.Bold)
                    }
                }
            }

            item { SettingsSectionHeader("Locked Apps") }

            item {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search apps") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = colors.onSurfaceVariant) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            items(filtered) { (pkg, name) ->
                val isLocked = lockedApps.contains(pkg)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surface)
                        .border(
                            width = if (isLocked) 1.5.dp else 1.dp,
                            color = if (isLocked) colors.primary else colors.outline.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable {
                            if (isLocked) AppLockerManager.unlockApp(ctx, pkg)
                            else AppLockerManager.lockApp(ctx, pkg)
                            lockedApps = AppLockerManager.getLockedApps(ctx)
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(name, style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                        Text(pkg, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                    }
                    Switch(
                        checked = isLocked,
                        onCheckedChange = {
                            if (isLocked) AppLockerManager.unlockApp(ctx, pkg)
                            else AppLockerManager.lockApp(ctx, pkg)
                            lockedApps = AppLockerManager.getLockedApps(ctx)
                        }
                    )
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}
