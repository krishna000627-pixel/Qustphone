package neth.iecal.questphone.app.screens.mylife

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import neth.iecal.questphone.app.screens.etc.SettingsActionRow
import neth.iecal.questphone.app.screens.etc.SettingsEmptyState
import neth.iecal.questphone.app.screens.etc.SettingsSectionCard
import neth.iecal.questphone.app.screens.etc.SettingsSectionHeader
import neth.iecal.questphone.app.screens.etc.SettingsTopBar
import java.text.SimpleDateFormat
import java.util.*

private sealed class SettingsNav {
    object Passcode : SettingsNav()
    object Home : SettingsNav()
    object Struggles : SettingsNav()
    object Mantras : SettingsNav()
    object Profile : SettingsNav()
}

@Composable
fun MyLifeSettingsScreen(navController: NavController) {
    val ctx = LocalContext.current
    var nav by remember { mutableStateOf<SettingsNav>(SettingsNav.Passcode) }
    var data by remember { mutableStateOf(MyLifeStorage.load(ctx)) }

    fun reload() { data = MyLifeStorage.load(ctx) }

    when (nav) {
        is SettingsNav.Passcode -> SettingsPasscodeGate(
            onBack = { navController.popBackStack() },
            onSuccess = { nav = SettingsNav.Home }
        )
        is SettingsNav.Home -> SettingsHome(
            onBack = { navController.popBackStack() },
            onStruggles = { nav = SettingsNav.Struggles },
            onMantras = { nav = SettingsNav.Mantras },
            onProfile = { nav = SettingsNav.Profile }
        )
        is SettingsNav.Struggles -> StrugglesEditor(
            struggles = data.struggles,
            onBack = { nav = SettingsNav.Home },
            onSave = { list ->
                MyLifeStorage.saveStruggles(ctx, list)
                reload()
                nav = SettingsNav.Home
            }
        )
        is SettingsNav.Mantras -> MantrasEditor(
            mantras = data.mantras,
            onBack = { nav = SettingsNav.Home },
            onSave = { list ->
                MyLifeStorage.saveMantras(ctx, list)
                reload()
                nav = SettingsNav.Home
            }
        )
        is SettingsNav.Profile -> ProfileEditor(
            profile = data.profile,
            onBack = { nav = SettingsNav.Home },
            onSave = { profile ->
                MyLifeStorage.saveProfile(ctx, profile)
                reload()
                nav = SettingsNav.Home
            }
        )
    }
}

@Composable
private fun SettingsPasscodeGate(onBack: () -> Unit, onSuccess: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    var shake by remember { mutableStateOf(false) }

    LaunchedEffect(shake) {
        if (shake) {
            kotlinx.coroutines.delay(600)
            shake = false
            error = false
            input = ""
        }
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SettingsTopBar(
                title = "My Life Settings",
                subtitle = "Passcode protected",
                onBack = onBack
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "Enter Passcode",
                style = MaterialTheme.typography.titleLarge,
                color = colors.onBackground
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Unlock personal struggles, mantras, and profile details",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(28.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                repeat(4) { i ->
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(
                                when {
                                    error -> colors.error
                                    i < input.length -> colors.primary
                                    else -> colors.outline.copy(alpha = 0.3f)
                                }
                            )
                    )
                }
            }
            if (error) {
                Spacer(Modifier.height(8.dp))
                Text("Incorrect passcode", style = MaterialTheme.typography.labelSmall, color = colors.error)
            }
            Spacer(Modifier.height(28.dp))

            listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("Del", "0", "OK")
            ).forEach { row ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(vertical = 6.dp)
                ) {
                    row.forEach { key ->
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.surface)
                                .border(1.dp, colors.outline.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
                                .clickable {
                                    when (key) {
                                        "Del" -> { if (input.isNotEmpty()) input = input.dropLast(1) }
                                        "OK" -> {
                                            if (input == MyLifeStorage.PASSCODE) onSuccess()
                                            else { error = true; shake = true }
                                        }
                                        else -> {
                                            if (input.length < 4) {
                                                input += key
                                                if (input.length == 4) {
                                                    if (input == MyLifeStorage.PASSCODE) onSuccess()
                                                    else { error = true; shake = true }
                                                }
                                            }
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = key,
                                fontSize = if (key.length > 1) 14.sp else 20.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (key == "OK") colors.primary else colors.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsHome(
    onBack: () -> Unit,
    onStruggles: () -> Unit,
    onMantras: () -> Unit,
    onProfile: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Scaffold(
        containerColor = colors.background,
        topBar = {
            SettingsTopBar(
                title = "My Life Settings",
                subtitle = "Personal journal and dharma records",
                onBack = onBack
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
            SettingsSectionHeader("Sections")
            SettingsSectionCard {
                SettingsActionRow(
                    title = "Struggles",
                    subtitle = "Add, edit, or mark personal struggles as overcome",
                    onClick = onStruggles
                )
                HorizontalDivider(color = colors.outline.copy(alpha = 0.14f))
                SettingsActionRow(
                    title = "Mantras & Prayers",
                    subtitle = "Add mantras in Sanskrit, Devanagari, or any script",
                    onClick = onMantras
                )
                HorizontalDivider(color = colors.outline.copy(alpha = 0.14f))
                SettingsActionRow(
                    title = "Profile Details",
                    subtitle = "Edit your name, dharma, 5-year vision, and family",
                    onClick = onProfile
                )
            }
        }
    }
}

@Composable
private fun StrugglesEditor(
    struggles: List<StruggleEntry>,
    onBack: () -> Unit,
    onSave: (List<StruggleEntry>) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var list by remember { mutableStateOf(struggles.toMutableList()) }
    var showAdd by remember { mutableStateOf(false) }
    var newTitle by remember { mutableStateOf("") }
    var newDesc by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<String?>(null) }

    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Remove Struggle?", style = MaterialTheme.typography.titleMedium) },
            text = { Text("This action cannot be undone.", style = MaterialTheme.typography.bodySmall) },
            confirmButton = {
                TextButton(onClick = {
                    list = list.filter { it.id != deleteTarget }.toMutableList()
                    deleteTarget = null
                }) { Text("Remove", color = colors.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SettingsTopBar(
                title = "Struggles",
                subtitle = "${list.size} recorded · auto-saves on back",
                onBack = { onSave(list.filter { it.title.isNotBlank() }) }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (showAdd) {
                    item {
                        SettingsSectionCard(accentBorder = colors.primary.copy(alpha = 0.45f)) {
                            Text("New Struggle", style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                            OutlinedTextField(
                                value = newTitle,
                                onValueChange = { newTitle = it },
                                label = { Text("Title *") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = newDesc,
                                onValueChange = { newDesc = it },
                                label = { Text("Description (optional)") },
                                maxLines = 4,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = {
                                        if (newTitle.isNotBlank()) {
                                            val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                                            list = (list + StruggleEntry(
                                                id = UUID.randomUUID().toString(),
                                                title = newTitle.trim(),
                                                description = newDesc.trim(),
                                                dateAdded = today
                                            )).toMutableList()
                                            newTitle = ""
                                            newDesc = ""
                                            showAdd = false
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) { Text("Add") }
                                OutlinedButton(
                                    onClick = { showAdd = false; newTitle = ""; newDesc = "" },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) { Text("Cancel") }
                            }
                        }
                    }
                }

                itemsIndexed(list, key = { _, s -> s.id }) { idx, struggle ->
                    StruggleEditCard(
                        struggle = struggle,
                        onToggleOvercome = {
                            list = list.toMutableList().also { l ->
                                l[idx] = l[idx].copy(isOvercome = !l[idx].isOvercome)
                            }
                        },
                        onDelete = { deleteTarget = struggle.id },
                        onUpdateTitle = { t ->
                            list = list.toMutableList().also { l -> l[idx] = l[idx].copy(title = t) }
                        },
                        onUpdateDesc = { d ->
                            list = list.toMutableList().also { l -> l[idx] = l[idx].copy(description = d) }
                        }
                    )
                }

                if (list.isEmpty() && !showAdd) {
                    item {
                        SettingsEmptyState(
                            title = "No struggles recorded",
                            subtitle = "Tap Add Struggle below to log something you are working to overcome."
                        )
                    }
                }
            }

            Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Button(
                    onClick = { showAdd = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Add Struggle")
                }
            }
        }
    }
}

@Composable
private fun StruggleEditCard(
    struggle: StruggleEntry,
    onToggleOvercome: () -> Unit,
    onDelete: () -> Unit,
    onUpdateTitle: (String) -> Unit,
    onUpdateDesc: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var editingTitle by remember(struggle.id) { mutableStateOf(struggle.title) }
    var editingDesc by remember(struggle.id) { mutableStateOf(struggle.description) }

    SettingsSectionCard(
        accentBorder = if (struggle.isOvercome) Color(0xFF4CAF50).copy(alpha = 0.4f) else null
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = editingTitle,
                    onValueChange = { editingTitle = it; onUpdateTitle(it) },
                    label = { Text("Title") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = editingDesc,
                    onValueChange = { editingDesc = it; onUpdateDesc(it) },
                    label = { Text("Description") },
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = colors.error, modifier = Modifier.size(18.dp))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = struggle.isOvercome,
                onCheckedChange = { onToggleOvercome() }
            )
            Text(
                text = if (struggle.isOvercome) "Overcome" else "Mark as overcome",
                style = MaterialTheme.typography.bodySmall,
                color = if (struggle.isOvercome) Color(0xFF4CAF50) else colors.onSurfaceVariant
            )
            if (struggle.dateAdded.isNotBlank()) {
                Spacer(Modifier.weight(1f))
                Text(struggle.dateAdded, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun MantrasEditor(
    mantras: List<MantraEntry>,
    onBack: () -> Unit,
    onSave: (List<MantraEntry>) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var list by remember { mutableStateOf(mantras.toMutableList()) }
    var showAdd by remember { mutableStateOf(false) }
    var newTitle by remember { mutableStateOf("") }
    var newText by remember { mutableStateOf("") }
    var newNote by remember { mutableStateOf("") }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SettingsTopBar(
                title = "Mantras & Prayers",
                subtitle = "${list.size} saved · auto-saves on back",
                onBack = { onSave(list.filter { it.title.isNotBlank() && it.text.isNotBlank() }) }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (showAdd) {
                    item {
                        SettingsSectionCard(accentBorder = colors.primary.copy(alpha = 0.45f)) {
                            Text("New Mantra or Prayer", style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                            OutlinedTextField(
                                value = newTitle,
                                onValueChange = { newTitle = it },
                                label = { Text("Title (e.g. Maha Mrityunjaya)") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = newText,
                                onValueChange = { newText = it },
                                label = { Text("Mantra text (Sanskrit / Devanagari)") },
                                maxLines = 6,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = newNote,
                                onValueChange = { newNote = it },
                                label = { Text("Note or meaning (optional)") },
                                maxLines = 3,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = {
                                        if (newTitle.isNotBlank() && newText.isNotBlank()) {
                                            list = (list + MantraEntry(
                                                id = UUID.randomUUID().toString(),
                                                title = newTitle.trim(),
                                                text = newText.trim(),
                                                note = newNote.trim()
                                            )).toMutableList()
                                            newTitle = ""
                                            newText = ""
                                            newNote = ""
                                            showAdd = false
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) { Text("Add") }
                                OutlinedButton(
                                    onClick = { showAdd = false; newTitle = ""; newText = ""; newNote = "" },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) { Text("Cancel") }
                            }
                        }
                    }
                }

                itemsIndexed(list, key = { _, m -> m.id }) { idx, mantra ->
                    MantraEditCard(
                        mantra = mantra,
                        onDelete = { list = list.filter { it.id != mantra.id }.toMutableList() },
                        onUpdateTitle = { t -> list = list.toMutableList().also { l -> l[idx] = l[idx].copy(title = t) } },
                        onUpdateText = { t -> list = list.toMutableList().also { l -> l[idx] = l[idx].copy(text = t) } },
                        onUpdateNote = { n -> list = list.toMutableList().also { l -> l[idx] = l[idx].copy(note = n) } }
                    )
                }

                if (list.isEmpty() && !showAdd) {
                    item {
                        SettingsEmptyState(
                            title = "No mantras yet",
                            subtitle = "Add mantras or prayers in any script to display them in your Spiritual section."
                        )
                    }
                }
            }

            Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Button(
                    onClick = { showAdd = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Add Mantra")
                }
            }
        }
    }
}

@Composable
private fun MantraEditCard(
    mantra: MantraEntry,
    onDelete: () -> Unit,
    onUpdateTitle: (String) -> Unit,
    onUpdateText: (String) -> Unit,
    onUpdateNote: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var title by remember(mantra.id) { mutableStateOf(mantra.title) }
    var text by remember(mantra.id) { mutableStateOf(mantra.text) }
    var note by remember(mantra.id) { mutableStateOf(mantra.note) }

    SettingsSectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it; onUpdateTitle(it) },
                label = { Text("Title") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = colors.error, modifier = Modifier.size(18.dp))
            }
        }
        OutlinedTextField(
            value = text,
            onValueChange = { text = it; onUpdateText(it) },
            label = { Text("Mantra text") },
            maxLines = 6,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = note,
            onValueChange = { note = it; onUpdateNote(it) },
            label = { Text("Note or meaning (optional)") },
            maxLines = 3,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun ProfileEditor(
    profile: MyLifeProfile,
    onBack: () -> Unit,
    onSave: (MyLifeProfile) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var name by remember { mutableStateOf(profile.name) }
    var dharma by remember { mutableStateOf(profile.dharma) }
    var fatherName by remember { mutableStateOf(profile.fatherName) }
    var motherName by remember { mutableStateOf(profile.motherName) }
    var trait by remember { mutableStateOf(profile.dominantTrait) }
    var spiritual by remember { mutableStateOf(profile.spiritualDescription) }
    var goal by remember { mutableStateOf(profile.fiveYearGoal) }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SettingsTopBar(
                title = "Edit Profile",
                subtitle = "Changes save automatically on back",
                onBack = {
                    onSave(
                        profile.copy(
                            name = name.trim(),
                            dharma = dharma.trim(),
                            fatherName = fatherName.trim(),
                            motherName = motherName.trim(),
                            dominantTrait = trait.trim(),
                            spiritualDescription = spiritual.trim(),
                            fiveYearGoal = goal.trim()
                        )
                    )
                }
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
            SettingsSectionHeader("Identity")
            SettingsSectionCard {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Full Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = trait,
                    onValueChange = { trait = it },
                    label = { Text("Dominant Trait") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            SettingsSectionHeader("Family")
            SettingsSectionCard {
                OutlinedTextField(
                    value = fatherName,
                    onValueChange = { fatherName = it },
                    label = { Text("Father's Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = motherName,
                    onValueChange = { motherName = it },
                    label = { Text("Mother's Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            SettingsSectionHeader("Dharma & Vision")
            SettingsSectionCard {
                OutlinedTextField(
                    value = dharma,
                    onValueChange = { dharma = it },
                    label = { Text("Life Purpose / Dharma") },
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = goal,
                    onValueChange = { goal = it },
                    label = { Text("5-Year Vision") },
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            SettingsSectionHeader("Spiritual Description")
            SettingsSectionCard {
                OutlinedTextField(
                    value = spiritual,
                    onValueChange = { spiritual = it },
                    label = { Text("Your spiritual nature (own words)") },
                    maxLines = 5,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}
