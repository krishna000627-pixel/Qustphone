package neth.iecal.questphone.app.screens.quest.setup.deep_focus

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import nethical.questphone.core.core.utils.managers.reloadApps
import nethical.questphone.data.AppInfo

@Composable
fun SelectAppsDialog(
    selectedApps: MutableList<String>,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit = {}
) {
    val cs = MaterialTheme.colorScheme
    val apps = remember { mutableStateOf(emptyList<AppInfo>()) }
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        apps.value = (reloadApps(context.packageManager, context).getOrNull() ?: emptyList())
            .distinctBy { it.packageName }
    }
    var searchQuery by remember { mutableStateOf("") }
    val filteredApps = apps.value.filter { it.name.contains(searchQuery, ignoreCase = true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        containerColor = cs.surfaceContainerHigh,
        properties = DialogProperties(dismissOnClickOutside = false),
        title = {
            Text(
                text = "Select Apps (${selectedApps.size})",
                fontWeight = FontWeight.Bold,
                color = cs.onSurface
            )
        },
        text = {
            Column {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search apps...") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filteredApps, key = { it.packageName }) { (appName, packageName) ->
                        val checked = selectedApps.contains(packageName)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (checked) cs.primaryContainer.copy(alpha = 0.4f) else cs.surfaceContainerLow,
                            border = BorderStroke(1.dp, if (checked) cs.primary.copy(alpha = 0.5f) else cs.outlineVariant.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (checked) selectedApps.remove(packageName) else selectedApps.add(packageName)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = {
                                        if (it) {
                                            if (!selectedApps.contains(packageName)) selectedApps.add(packageName)
                                        } else {
                                            selectedApps.remove(packageName)
                                        }
                                    }
                                )
                                Text(
                                    text = appName,
                                    color = cs.onSurface,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(start = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm()
                    onDismiss()
                },
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Done", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
