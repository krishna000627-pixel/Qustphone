package neth.iecal.questphone.app.screens.etc

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.navigation.NavController
import dagger.hilt.android.lifecycle.HiltViewModel
import neth.iecal.questphone.backed.repositories.UserRepository
import nethical.questphone.data.tracker.Tracker
import nethical.questphone.data.tracker.TrackerType
import javax.inject.Inject

@HiltViewModel
class TrackerSettingsViewModel @Inject constructor(
    private val userRepository: UserRepository
) : ViewModel() {
    val trackers get() = userRepository.getTrackers()
    fun add(t: Tracker) = userRepository.addTracker(t)
    fun update(t: Tracker) = userRepository.updateTracker(t)
    fun delete(id: String) = userRepository.deleteTracker(id)
}

private val PRESETS = listOf(
    Tracker(name = "Lecture Backlog", emoji = "LB", type = TrackerType.BACKLOG, value = 5, note = "Pending lectures"),
    Tracker(name = "Days Until Exam", emoji = "EX", type = TrackerType.COUNTDOWN, value = 30, note = "Keep grinding"),
    Tracker(name = "Chapters Done", emoji = "CH", type = TrackerType.COUNTER, value = 0, target = 20),
    Tracker(name = "Today Done", emoji = "TD", type = TrackerType.CHECKBOX, value = 0)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackerSettingsScreen(
    navController: NavController,
    vm: TrackerSettingsViewModel = hiltViewModel()
) {
    val colors = MaterialTheme.colorScheme
    var trackers by remember { mutableStateOf(vm.trackers.toList()) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingTracker by remember { mutableStateOf<Tracker?>(null) }

    fun refresh() { trackers = vm.trackers.toList() }

    if (showAddDialog || editingTracker != null) {
        TrackerEditDialog(
            existing = editingTracker,
            onDismiss = { showAddDialog = false; editingTracker = null },
            onSave = { t ->
                if (editingTracker != null) vm.update(t) else vm.add(t)
                showAddDialog = false
                editingTracker = null
                refresh()
            }
        )
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SettingsTopBar(
                title = "Trackers",
                subtitle = "${trackers.size} active",
                onBack = { navController.popBackStack() },
                actions = {
                    IconButton(onClick = { showAddDialog = true }) {
                        Icon(Icons.Default.Add, contentDescription = "Add Tracker", tint = colors.onBackground)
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
            item {
                SettingsSectionHeader("Quick Presets")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PRESETS) { preset ->
                        AssistChip(
                            onClick = {
                                vm.add(preset.copy(id = java.util.UUID.randomUUID().toString()))
                                refresh()
                            },
                            label = { Text("+ ${preset.name}", fontSize = 12.sp) }
                        )
                    }
                }
            }

            if (trackers.isEmpty()) {
                item {
                    SettingsEmptyState(
                        title = "No trackers yet",
                        subtitle = "Tap + in the top bar or pick a quick preset above."
                    )
                }
            } else {
                item { SettingsSectionHeader("Your Trackers") }
                items(trackers, key = { it.id }) { tracker ->
                    TrackerSettingsCard(
                        tracker = tracker,
                        onEdit = { editingTracker = tracker },
                        onDelete = { vm.delete(tracker.id); refresh() },
                        onValueChange = { newVal ->
                            vm.update(tracker.copy(value = newVal))
                            refresh()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun TrackerSettingsCard(
    tracker: Tracker,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onValueChange: (Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val accent = Color(tracker.color)
    SettingsSectionCard(accentBorder = accent.copy(alpha = 0.42f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (tracker.emoji.isNotBlank()) {
                    SettingsBadge(text = tracker.emoji, color = accent)
                }
                Column {
                    Text(tracker.name, style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                    if (tracker.note.isNotEmpty()) {
                        Text(tracker.note, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                }
            }
            Row {
                IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit", tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = colors.error, modifier = Modifier.size(18.dp))
                }
            }
        }

        when (tracker.type) {
            TrackerType.COUNTDOWN, TrackerType.BACKLOG -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(tracker.typeLabel(), style = MaterialTheme.typography.labelMedium, color = accent)
                    Spacer(Modifier.weight(1f))
                    OutlinedIconButton(
                        onClick = { if (tracker.value > 0) onValueChange(tracker.value - 1) },
                        modifier = Modifier.size(32.dp)
                    ) { Text("-", color = colors.onSurface, fontSize = 16.sp) }
                    Text(
                        "${tracker.value}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface
                    )
                    OutlinedIconButton(
                        onClick = { onValueChange(tracker.value + 1) },
                        modifier = Modifier.size(32.dp)
                    ) { Text("+", color = colors.onSurface, fontSize = 16.sp) }
                }
            }
            TrackerType.COUNTER -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "${tracker.value}${if (tracker.target > 0) " / ${tracker.target}" else ""}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                    Spacer(Modifier.weight(1f))
                    OutlinedIconButton(
                        onClick = { if (tracker.value > 0) onValueChange(tracker.value - 1) },
                        modifier = Modifier.size(32.dp)
                    ) { Text("-", color = colors.onSurface, fontSize = 16.sp) }
                    OutlinedIconButton(
                        onClick = { onValueChange(tracker.value + 1) },
                        modifier = Modifier.size(32.dp)
                    ) { Text("+", color = colors.onSurface, fontSize = 16.sp) }
                }
            }
            TrackerType.CHECKBOX -> {
                val isDone = tracker.value == 1
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isDone) accent.copy(alpha = 0.16f) else colors.surfaceVariant)
                        .border(1.dp, if (isDone) accent.copy(alpha = 0.45f) else colors.outline.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                        .clickable { onValueChange(if (isDone) 0 else 1) }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isDone) "Completed" else "Pending",
                        color = if (isDone) accent else colors.onSurfaceVariant,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun TrackerEditDialog(
    existing: Tracker?,
    onDismiss: () -> Unit,
    onSave: (Tracker) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var tag by remember { mutableStateOf(existing?.emoji ?: "") }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var value by remember { mutableStateOf(existing?.value ?: 0) }
    var target by remember { mutableStateOf(existing?.target ?: 0) }
    var type by remember { mutableStateOf(existing?.type ?: TrackerType.COUNTDOWN) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing != null) "Edit Tracker" else "New Tracker", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = tag,
                        onValueChange = { tag = it.take(3) },
                        label = { Text("Tag") },
                        modifier = Modifier.width(76.dp),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Name") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )

                Text("Type", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(TrackerType.values().toList()) { t ->
                        val sel = t == type
                        FilterChip(
                            selected = sel,
                            onClick = { type = t },
                            label = { Text(t.name.replace("_", " "), fontSize = 11.sp) }
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Initial Value:", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    OutlinedIconButton(
                        onClick = { if (value > 0) value-- },
                        modifier = Modifier.size(30.dp)
                    ) { Text("-", color = colors.onSurface) }
                    Text("$value", fontWeight = FontWeight.Bold, color = colors.onSurface)
                    OutlinedIconButton(
                        onClick = { value++ },
                        modifier = Modifier.size(30.dp)
                    ) { Text("+", color = colors.onSurface) }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        val t = existing?.copy(name = name, emoji = tag, note = note, value = value, target = target, type = type)
                            ?: Tracker(name = name, emoji = tag, note = note, value = value, target = target, type = type)
                        onSave(t)
                    }
                },
                enabled = name.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

private fun Tracker.typeLabel() = when (type) {
    TrackerType.COUNTDOWN -> "$value days left"
    TrackerType.BACKLOG -> "$value backlog"
    TrackerType.COUNTER -> "$value done"
    TrackerType.CHECKBOX -> if (value == 1) "Done" else "Pending"
}
