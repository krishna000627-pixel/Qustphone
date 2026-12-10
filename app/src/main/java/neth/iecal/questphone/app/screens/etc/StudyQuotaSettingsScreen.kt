package neth.iecal.questphone.app.screens.etc

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import nethical.questphone.core.core.utils.getCurrentDate
import nethical.questphone.core.core.utils.managers.reloadApps
import nethical.questphone.data.AppInfo

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyQuotaSettingsScreen(
    navController: NavController,
    settingsVm: LauncherSettingsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme

    var primePkg by remember { mutableStateOf(settingsVm.getPrimeStudyPackage()) }
    var primeName by remember { mutableStateOf("") }
    var quotaInput by remember {
        val h = settingsVm.getDailyStudyQuotaHours()
        val initial: String = if (h == h.toInt().toFloat()) h.toInt().toString() else h.toString()
        mutableStateOf(initial)
    }
    var allApps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    var showAppPicker by remember { mutableStateOf(false) }
    var appSearch by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(true) }
    var saveSuccess by remember { mutableStateOf(false) }

    val isAppSelected = primePkg.isNotBlank()
    val quotaValid = quotaInput.toFloatOrNull()?.let { it > 0f && it <= 24f } ?: false
    val canSave = isAppSelected && quotaValid

    LaunchedEffect(Unit) {
        scope.launch(Dispatchers.IO) {
            reloadApps(context.packageManager, context).onSuccess { apps ->
                allApps = apps.distinctBy { it.packageName }.sortedBy { it.name }
                primeName = apps.firstOrNull { it.packageName == primePkg }?.name
                    ?: if (primePkg.isNotBlank()) primePkg else ""
                isLoading = false
            }.onFailure { isLoading = false }
        }
    }

    if (showAppPicker) {
        AlertDialog(
            onDismissRequest = { showAppPicker = false },
            title = { Text("Select Prime Study App", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column {
                    OutlinedTextField(
                        value = appSearch,
                        onValueChange = { appSearch = it },
                        label = { Text("Search apps") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                        items(allApps.filter {
                            it.name.contains(appSearch, ignoreCase = true) ||
                                it.packageName.contains(appSearch, ignoreCase = true)
                        }) { app ->
                            TextButton(
                                onClick = {
                                    primePkg = app.packageName
                                    primeName = app.name
                                    showAppPicker = false
                                    appSearch = ""
                                    saveSuccess = false
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Text(app.name, color = colors.onSurface, modifier = Modifier.fillMaxWidth())
                                    Text(app.packageName, color = colors.onSurfaceVariant, fontSize = 10.sp)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showAppPicker = false; appSearch = "" }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SettingsTopBar(
                title = "Study Quota",
                subtitle = if (isAppSelected) "$primeName · ${quotaInput}h/day" else "Disabled until app selected",
                onBack = { navController.popBackStack() },
                actions = {
                    TextButton(
                        onClick = {
                            if (canSave) {
                                val h = quotaInput.toFloatOrNull() ?: 4f
                                settingsVm.setPrimeStudyPackage(primePkg)
                                settingsVm.setDailyStudyQuotaHours(h)
                                saveSuccess = true
                            }
                        },
                        enabled = canSave
                    ) {
                        Text("Save")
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
            contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp)
        ) {
            if (saveSuccess) {
                item {
                    val okGreen = Color(0xFF4CAF50)
                    SettingsSectionCard(accentBorder = okGreen.copy(alpha = 0.5f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Quota Saved", style = MaterialTheme.typography.titleSmall, color = okGreen)
                                Text(
                                    "$primeName · ${quotaInput}h daily minimum",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                            SettingsBadge(text = "Active", color = okGreen)
                        }
                    }
                }
            }

            if (!isAppSelected) {
                item {
                    SettingsSectionCard(accentBorder = colors.error.copy(alpha = 0.55f)) {
                        Text(
                            "No Prime Study App Selected",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.error
                        )
                        Text(
                            "Study Quota is currently disabled. Select a prime study app below to activate it. Until then, no blocking occurs.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                SettingsSectionHeader("How It Works")
                SettingsSectionCard {
                    Text(
                        "• At midnight, QuestPhone checks if your prime study app met its daily screen time target\n" +
                            "• If missed, all non-study apps are hard-blocked the next day\n" +
                            "• The block lifts automatically once you complete the quota\n" +
                            "• Clearing the prime app disables this rule completely",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }

            item {
                SettingsSectionHeader("Prime Study App")
                SettingsSectionCard(
                    accentBorder = if (isAppSelected) colors.primary.copy(alpha = 0.45f) else null
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Tracked App",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.onSurface
                        )
                        SettingsBadge(
                            text = if (isAppSelected) "Selected" else "Required",
                            color = if (isAppSelected) colors.primary else colors.error
                        )
                    }
                    Text(
                        "Screen time on this app counts toward your daily quota.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )

                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp).align(Alignment.CenterHorizontally),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Button(
                            onClick = { showAppPicker = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(if (isAppSelected) primeName else "Select Study App")
                        }
                        if (isAppSelected) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    primePkg,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = {
                                    primePkg = ""
                                    primeName = ""
                                    saveSuccess = false
                                }) {
                                    Text("Clear", color = colors.error, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }

            item {
                SettingsSectionHeader("Daily Target")
                SettingsSectionCard {
                    Text(
                        "Minimum screen time on your prime study app per day (0.5 to 24 hours).",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = quotaInput,
                        onValueChange = { v ->
                            quotaInput = v.filter { c -> c.isDigit() || c == '.' }
                            saveSuccess = false
                        },
                        label = { Text("Hours (e.g. 4)") },
                        isError = !quotaValid && quotaInput.isNotBlank(),
                        supportingText = {
                            if (!quotaValid && quotaInput.isNotBlank()) {
                                Text("Enter a number between 0.5 and 24", color = colors.error)
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf(1, 2, 3, 4, 5, 6).forEach { h ->
                            FilterChip(
                                selected = quotaInput == h.toString(),
                                onClick = { quotaInput = h.toString(); saveSuccess = false },
                                label = { Text("${h}h", fontSize = 11.sp) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        if (canSave) {
                            val h = quotaInput.toFloatOrNull() ?: 4f
                            settingsVm.setPrimeStudyPackage(primePkg)
                            settingsVm.setDailyStudyQuotaHours(h)
                            saveSuccess = true
                        }
                    },
                    enabled = canSave,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        when {
                            !isAppSelected -> "Select an app first"
                            !quotaValid -> "Enter a valid hour value"
                            else -> "Save Quota Settings"
                        }
                    )
                }
            }

            item {
                val today = getCurrentDate()
                SettingsSectionHeader("Test Controls")
                SettingsSectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { settingsVm.setStudyQuotaBlockDate(today) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.error)
                        ) { Text("Simulate Block", fontSize = 12.sp) }
                        OutlinedButton(
                            onClick = { settingsVm.setStudyQuotaBlockDate("") },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF4CAF50))
                        ) { Text("Clear Block", fontSize = 12.sp) }
                    }
                }
            }
        }
    }
}
