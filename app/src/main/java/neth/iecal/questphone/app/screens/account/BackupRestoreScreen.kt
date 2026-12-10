package neth.iecal.questphone.app.screens.account

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import neth.iecal.questphone.app.screens.etc.SettingsSectionCard
import neth.iecal.questphone.app.screens.etc.SettingsSectionHeader
import neth.iecal.questphone.app.screens.etc.SettingsTopBar
import neth.iecal.questphone.app.screens.mylife.MyLifeAllData
import neth.iecal.questphone.app.screens.mylife.MyLifeStorage
import neth.iecal.questphone.app.screens.people.PeopleDatabase
import neth.iecal.questphone.app.screens.people.PersonEntry
import neth.iecal.questphone.backed.repositories.QuestRepository
import neth.iecal.questphone.backed.repositories.UserRepository
import neth.iecal.questphone.data.CommonQuestInfo
import nethical.questphone.data.UserInfo
import nethical.questphone.data.json
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@Serializable
data class QuestPhoneBackup(
    val version: Int = 2,
    val createdAt: Long = System.currentTimeMillis(),
    val userInfo: UserInfo,
    val quests: List<CommonQuestInfo>,
    val myLife: MyLifeAllData = MyLifeAllData(),
    val people: List<PersonEntry> = emptyList()
)

@HiltViewModel
class BackupRestoreViewModel @Inject constructor(
    val userRepository: UserRepository,
    val questRepository: QuestRepository
) : ViewModel() {

    private val _status = MutableStateFlow<String?>(null)
    val status = _status.asStateFlow()

    private val _isWorking = MutableStateFlow(false)
    val isWorking = _isWorking.asStateFlow()

    fun exportBackup(context: Context, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            _isWorking.value = true
            try {
                val quests = questRepository.getAllQuestsAsList()
                val backup = QuestPhoneBackup(
                    userInfo = userRepository.userInfo,
                    quests = quests,
                    myLife = MyLifeStorage.load(context),
                    people = PeopleDatabase.load(context)
                )
                val jsonStr = json.encodeToString(backup)
                val bytes = jsonStr.toByteArray(Charsets.UTF_8)
                context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                    out.write(bytes)
                    out.flush()
                } ?: throw Exception("Could not open output stream")
                _status.value = "Backup saved (${quests.size} quests, profile, My Life, and People)."
            } catch (e: Exception) {
                _status.value = "Export failed: ${e.message}"
            } finally {
                _isWorking.value = false
            }
        }
    }

    fun importBackup(context: Context, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            _isWorking.value = true
            try {
                val raw = context.contentResolver.openInputStream(uri)?.use {
                    it.readBytes().toString(Charsets.UTF_8)
                } ?: throw Exception("Cannot read file")
                val backup = json.decodeFromString<QuestPhoneBackup>(raw)

                questRepository.upsertAll(backup.quests)

                val restored = backup.userInfo.copy(
                    needsSync = true,
                    isAnonymous = userRepository.userInfo.isAnonymous
                )
                userRepository.userInfo = restored
                userRepository.saveUserInfo(isSetLastUpdated = false)

                MyLifeStorage.save(context, backup.myLife)
                PeopleDatabase.save(context, backup.people)
                val count = backup.quests.size
                _status.value = "Restored $count quests, profile, My Life, and People."
            } catch (e: Exception) {
                _status.value = "Restore failed: ${e.message}"
            } finally {
                _isWorking.value = false
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupRestoreScreen(
    navController: NavController,
    vm: BackupRestoreViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val status by vm.status.collectAsState()
    val isWorking by vm.isWorking.collectAsState()

    val dateTag = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
    val defaultFileName = "questphone_backup_$dateTag.json"

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let { vm.exportBackup(context, it) } }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { vm.importBackup(context, it) } }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SettingsTopBar(
                title = "Backup & Restore",
                subtitle = "Local JSON export and import",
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SettingsSectionCard {
                Text(
                    "Back up all your quests, profile, economy, My Life data, and People records to a single JSON file, or restore from any previous backup.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }

            SettingsSectionHeader("Export")
            SettingsSectionCard {
                Text(
                    "Export Backup",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.onSurface
                )
                Text(
                    "Saves quests, profile, My Life, and People to a .json file in your chosen folder.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
                Button(
                    onClick = { exportLauncher.launch(defaultFileName) },
                    enabled = !isWorking,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Export to File")
                }
            }

            SettingsSectionHeader("Restore")
            SettingsSectionCard {
                Text(
                    "Restore Backup",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.onSurface
                )
                Text(
                    "Merges quests from a backup file. Existing quests with the same ID are overwritten while your current account mode is preserved.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                    enabled = !isWorking,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Restore from File")
                }
            }

            if (isWorking) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "Processing backup...",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }

            status?.let { msg ->
                val isError = msg.startsWith("Export failed") || msg.startsWith("Restore failed")
                SettingsSectionCard(
                    accentBorder = if (isError) colors.error.copy(alpha = 0.55f) else colors.primary.copy(alpha = 0.45f)
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isError) colors.error else colors.onSurface
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}
