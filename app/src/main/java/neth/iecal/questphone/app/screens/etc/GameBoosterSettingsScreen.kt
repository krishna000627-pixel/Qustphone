package neth.iecal.questphone.app.screens.etc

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
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import nethical.questphone.core.core.utils.managers.reloadApps
import nethical.questphone.data.AppInfo

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameBoosterSettingsScreen(
    navController: NavController,
    settingsVm: LauncherSettingsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme

    var allApps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    var gameBoosterPackage by remember { mutableStateOf(settingsVm.getGameBoosterPackage()) }
    var showBoosterPicker by remember { mutableStateOf(false) }

    var gameApps by remember { mutableStateOf(settingsVm.getGameApps().toSet()) }
    var gameAppsSearchQuery by remember { mutableStateOf("") }
    var showGameAppPicker by remember { mutableStateOf(false) }
    var pickerSearchQuery by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        try {
            reloadApps(context.packageManager, context)
                .onSuccess { apps -> allApps = apps.distinctBy { it.packageName }.sortedBy { it.name } }
        } catch (_: Exception) {}
        isLoading = false
    }

    val filteredForPicker = remember(allApps, pickerSearchQuery) {
        if (pickerSearchQuery.isBlank()) allApps
        else allApps.filter { it.name.contains(pickerSearchQuery, ignoreCase = true) }
    }

    if (showBoosterPicker) {
        var boosterSearch by remember { mutableStateOf("") }
        val boosterFiltered = remember(allApps, boosterSearch) {
            if (boosterSearch.isBlank()) allApps
            else allApps.filter { it.name.contains(boosterSearch, ignoreCase = true) }
        }
        AlertDialog(
            onDismissRequest = { showBoosterPicker = false },
            title = { Text("Select Game Booster App", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column {
                    OutlinedTextField(
                        value = boosterSearch,
                        onValueChange = { boosterSearch = it },
                        label = { Text("Search") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        shape = RoundedCornerShape(12.dp)
                    )
                    LazyColumn(modifier = Modifier.heightIn(max = 340.dp)) {
                        if (gameBoosterPackage.isNotEmpty()) {
                            item {
                                TextButton(
                                    onClick = {
                                        settingsVm.setGameBoosterPackage("")
                                        gameBoosterPackage = ""
                                        showBoosterPicker = false
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Remove Game Booster", color = colors.error) }
                                HorizontalDivider(color = colors.outline.copy(alpha = 0.2f))
                            }
                        }
                        items(boosterFiltered, key = { it.packageName }) { app ->
                            val selected = app.packageName == gameBoosterPackage
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) colors.primary.copy(alpha = 0.12f) else colors.surface)
                                    .border(
                                        1.dp,
                                        if (selected) colors.primary else colors.outline.copy(alpha = 0.2f),
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable {
                                        settingsVm.setGameBoosterPackage(app.packageName, app.name)
                                        gameBoosterPackage = app.packageName
                                        showBoosterPicker = false
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = app.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (selected) colors.primary else colors.onSurface,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    modifier = Modifier.weight(1f)
                                )
                                if (selected) {
                                    SettingsBadge(text = "Active")
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBoosterPicker = false }) { Text("Cancel") }
            }
        )
    }

    if (showGameAppPicker) {
        AlertDialog(
            onDismissRequest = { showGameAppPicker = false; pickerSearchQuery = "" },
            title = { Text("Add Game Apps", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column {
                    OutlinedTextField(
                        value = pickerSearchQuery,
                        onValueChange = { pickerSearchQuery = it },
                        label = { Text("Search apps") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Text(
                        "${gameApps.size} selected · hidden from main drawer, grouped under Game Booster",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.primary,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                        items(filteredForPicker, key = { it.packageName }) { app ->
                            val inGame = app.packageName in gameApps
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (inGame) colors.primary.copy(alpha = 0.1f) else colors.surface)
                                    .border(
                                        1.dp,
                                        if (inGame) colors.primary else colors.outline.copy(alpha = 0.2f),
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable {
                                        if (inGame) settingsVm.removeGameApp(app.packageName)
                                        else settingsVm.addGameApp(app.packageName)
                                        gameApps = settingsVm.getGameApps().toSet()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = app.name,
                                    color = if (inGame) colors.primary else colors.onSurface,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (inGame) FontWeight.SemiBold else FontWeight.Normal,
                                    modifier = Modifier.weight(1f)
                                )
                                Checkbox(
                                    checked = inGame,
                                    onCheckedChange = { checked ->
                                        if (checked) settingsVm.addGameApp(app.packageName)
                                        else settingsVm.removeGameApp(app.packageName)
                                        gameApps = settingsVm.getGameApps().toSet()
                                    }
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showGameAppPicker = false; pickerSearchQuery = "" }) {
                    Text("Done")
                }
            }
        )
    }

    val boosterName = remember(gameBoosterPackage) {
        if (gameBoosterPackage.isEmpty()) {
            "Not set — tap to select"
        } else {
            try {
                context.packageManager.getApplicationLabel(
                    context.packageManager.getApplicationInfo(gameBoosterPackage, 0)
                ).toString()
            } catch (_: Exception) { gameBoosterPackage }
        }
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SettingsTopBar(
                title = "Game Booster",
                subtitle = "${gameApps.size} game apps grouped",
                onBack = { try { navController.popBackStack() } catch (_: Exception) {} }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SettingsSectionHeader("Game Booster App")
            SettingsSectionCard(
                accentBorder = if (gameBoosterPackage.isNotEmpty()) colors.primary.copy(alpha = 0.45f) else null
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showBoosterPicker = true },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = boosterName,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (gameBoosterPackage.isEmpty()) colors.onSurfaceVariant else colors.primary
                        )
                        if (gameBoosterPackage.isNotEmpty()) {
                            Text(
                                text = gameBoosterPackage,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                    TextButton(onClick = { showBoosterPicker = true }) {
                        Text(if (gameBoosterPackage.isEmpty()) "Select" else "Change")
                    }
                }
                Text(
                    "Surfaces your chosen booster as a dedicated entry and hides it from the regular app list.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SettingsSectionHeader("Game Apps (${gameApps.size})")
                TextButton(onClick = { showGameAppPicker = true }) {
                    Text("+ Add Apps", fontWeight = FontWeight.SemiBold)
                }
            }

            if (gameApps.isNotEmpty()) {
                OutlinedTextField(
                    value = gameAppsSearchQuery,
                    onValueChange = { gameAppsSearchQuery = it },
                    label = { Text("Search game apps") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            }

            if (isLoading && gameApps.isNotEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (gameApps.isEmpty()) {
                SettingsEmptyState(
                    title = "No game apps added",
                    subtitle = "Tap + Add Apps to choose which games to hide from the main drawer."
                )
            } else {
                val sortedGameApps = remember(gameApps, allApps, gameAppsSearchQuery) {
                    gameApps
                        .map { pkg ->
                            val name = try {
                                context.packageManager.getApplicationLabel(
                                    context.packageManager.getApplicationInfo(pkg, 0)
                                ).toString()
                            } catch (_: Exception) { pkg }
                            Pair(pkg, name)
                        }
                        .filter { (_, name) ->
                            gameAppsSearchQuery.isBlank() || name.contains(gameAppsSearchQuery, ignoreCase = true)
                        }
                        .sortedBy { (_, name) -> name }
                }

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 32.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(sortedGameApps, key = { it.first }) { (pkg, appName) ->
                        SettingsSectionCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                    Text(appName, style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                                    Text(pkg, fontSize = 11.sp, color = colors.onSurfaceVariant)
                                }
                                Switch(
                                    checked = true,
                                    onCheckedChange = {
                                        settingsVm.removeGameApp(pkg)
                                        gameApps = settingsVm.getGameApps().toSet()
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
