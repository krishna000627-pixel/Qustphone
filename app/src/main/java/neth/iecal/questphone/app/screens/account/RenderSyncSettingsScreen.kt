package neth.iecal.questphone.app.screens.account

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import neth.iecal.questphone.app.navigation.RootRoute
import neth.iecal.questphone.app.screens.etc.SettingsActionRow
import neth.iecal.questphone.app.screens.etc.SettingsBadge
import neth.iecal.questphone.app.screens.etc.SettingsSectionCard
import neth.iecal.questphone.app.screens.etc.SettingsSectionHeader
import neth.iecal.questphone.app.screens.etc.SettingsToggleRow
import neth.iecal.questphone.app.screens.etc.SettingsTopBar
import neth.iecal.questphone.backed.repositories.QuestRepository
import neth.iecal.questphone.backed.repositories.UserRepository
import neth.iecal.questphone.backed.sync.RenderSyncManager
import neth.iecal.questphone.backed.sync.RenderSyncPrefs
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class RenderSyncViewModel @Inject constructor(
    val userRepository: UserRepository,
    val questRepository: QuestRepository
) : ViewModel() {
    private val _status = MutableStateFlow<String?>(null)
    val status = _status.asStateFlow()
    private val _isError = MutableStateFlow(false)
    val isError = _isError.asStateFlow()
    private val _isWorking = MutableStateFlow(false)
    val isWorking = _isWorking.asStateFlow()

    fun pushNow(ctx: android.content.Context) {
        viewModelScope.launch {
            _isWorking.value = true
            _isError.value = false
            _status.value = "Pushing..."
            when (val r = RenderSyncManager.autoPush(ctx, userRepository, questRepository)) {
                is RenderSyncManager.SyncResult.Success -> {
                    _isError.value = false
                    _status.value = "Pushed successfully"
                }
                is RenderSyncManager.SyncResult.Error -> {
                    _isError.value = true
                    _status.value = r.message
                }
                is RenderSyncManager.SyncResult.Disabled -> {
                    _isError.value = true
                    _status.value = "Sync is disabled"
                }
            }
            _isWorking.value = false
        }
    }

    fun pullNow(ctx: android.content.Context) {
        viewModelScope.launch {
            _isWorking.value = true
            _isError.value = false
            _status.value = "Pulling from server..."
            when (val r = RenderSyncManager.pull(ctx, userRepository, questRepository)) {
                is RenderSyncManager.SyncResult.Success -> {
                    _isError.value = false
                    _status.value = "Restored from server"
                }
                is RenderSyncManager.SyncResult.Error -> {
                    _isError.value = true
                    _status.value = r.message
                }
                is RenderSyncManager.SyncResult.Disabled -> {
                    _isError.value = true
                    _status.value = "Sync is disabled"
                }
            }
            _isWorking.value = false
        }
    }

    fun testConnection(ctx: android.content.Context) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            _isWorking.value = true
            _isError.value = false
            _status.value = "Testing..."
            when (val r = RenderSyncManager.testConnection(RenderSyncPrefs.SERVER_URL, RenderSyncPrefs.SYNC_TOKEN)) {
                is RenderSyncManager.SyncResult.Success -> {
                    _isError.value = false
                    _status.value = "Server reachable"
                }
                is RenderSyncManager.SyncResult.Error -> {
                    _isError.value = true
                    _status.value = r.message
                }
                else -> _status.value = null
            }
            _isWorking.value = false
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RenderSyncSettingsScreen(
    navController: NavController,
    vm: RenderSyncViewModel = hiltViewModel()
) {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val colors = MaterialTheme.colorScheme
    val status by vm.status.collectAsState()
    val isError by vm.isError.collectAsState()
    val isWorking by vm.isWorking.collectAsState()

    var enabled by remember { mutableStateOf(RenderSyncPrefs.isEnabled(ctx)) }
    val ownCode = remember { RenderSyncPrefs.getOwnId(ctx) }
    var activeCode by remember { mutableStateOf(RenderSyncPrefs.getUserId(ctx)) }
    var isLinked by remember { mutableStateOf(RenderSyncPrefs.isLinked(ctx)) }
    var linkInput by remember { mutableStateOf("") }
    var linkError by remember { mutableStateOf("") }
    var linkSuccess by remember { mutableStateOf(false) }
    var codeCopied by remember { mutableStateOf(false) }
    var showLinkConfirm by remember { mutableStateOf(false) }
    var showUnlinkConfirm by remember { mutableStateOf(false) }
    var showQrCode by remember { mutableStateOf(false) }
    var showQrScanner by remember { mutableStateOf(false) }

    val lastSync = RenderSyncPrefs.getLastSyncAt(ctx)
    val lastSyncStr = if (lastSync == 0L) "Never"
    else SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()).format(Date(lastSync))

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SettingsTopBar(
                title = "Auto-Sync",
                subtitle = "Last sync: $lastSyncStr",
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
            SettingsSectionHeader("Sync Status")
            SettingsSectionCard(
                accentBorder = if (enabled) Color(0xFF4CAF50).copy(alpha = 0.42f) else null
            ) {
                SettingsToggleRow(
                    title = if (enabled) "Auto-Sync Enabled" else "Auto-Sync Disabled",
                    subtitle = "Last sync: $lastSyncStr",
                    checked = enabled,
                    onCheckedChange = {
                        enabled = it
                        RenderSyncPrefs.setEnabled(ctx, it)
                    }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { vm.pushNow(ctx) },
                        enabled = !isWorking,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Push Now") }
                    OutlinedButton(
                        onClick = { vm.pullNow(ctx) },
                        enabled = !isWorking,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Pull Now") }
                }
                OutlinedButton(
                    onClick = { vm.testConnection(ctx) },
                    enabled = !isWorking,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Test Connection") }
            }

            if (isWorking) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            status?.let { msg ->
                val statusColor = if (isError) colors.error else Color(0xFF4CAF50)
                SettingsSectionCard(accentBorder = statusColor.copy(alpha = 0.45f)) {
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = statusColor)
                }
            }

            SettingsSectionHeader("My Sync Code")
            SettingsSectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Share your code with another device to sync together.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    if (isLinked) {
                        Spacer(Modifier.width(8.dp))
                        SettingsBadge(text = "Linked", color = colors.primary)
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surfaceVariant.copy(alpha = 0.55f))
                        .border(1.dp, colors.outline.copy(alpha = 0.22f), RoundedCornerShape(12.dp))
                        .clickable { clipboard.setText(AnnotatedString(ownCode)); codeCopied = true }
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = ownCode,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.primary,
                        letterSpacing = 3.sp
                    )
                    SettingsBadge(
                        text = if (codeCopied) "Copied" else "Tap to copy",
                        color = if (codeCopied) Color(0xFF4CAF50) else colors.onSurfaceVariant
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showQrCode = true },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Show QR") }
                    OutlinedButton(
                        onClick = { showQrScanner = true },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Scan QR") }
                }

                if (isLinked) {
                    Text(
                        "Active Linked Slot",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.primary.copy(alpha = 0.1f))
                            .border(1.dp, colors.primary.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = activeCode,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF4CAF50),
                            letterSpacing = 3.sp
                        )
                        TextButton(onClick = { showUnlinkConfirm = true }) {
                            Text("Unlink", color = colors.error, fontSize = 12.sp)
                        }
                    }
                }
            }

            SettingsSectionHeader("Link Another Device")
            SettingsSectionCard {
                Text(
                    "Enter the sync code from your other device to share the same data slot.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
                OutlinedTextField(
                    value = linkInput,
                    onValueChange = {
                        linkInput = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(12)
                        linkError = ""
                        linkSuccess = false
                    },
                    label = { Text("Sync code") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 18.sp,
                        letterSpacing = 3.sp
                    )
                )
                if (linkError.isNotBlank()) {
                    Text(linkError, color = colors.error, style = MaterialTheme.typography.bodySmall)
                }
                if (linkSuccess) {
                    Text(
                        "Linked. Tap Pull Now to fetch the remote data.",
                        color = Color(0xFF4CAF50),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Button(
                    onClick = {
                        when {
                            linkInput.length < 8 -> linkError = "Code must be at least 8 characters"
                            linkInput == ownCode -> linkError = "That is your own code"
                            linkInput == activeCode -> linkError = "Already linked to this code"
                            else -> showLinkConfirm = true
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Link Device") }
            }

            SettingsSectionHeader("Account")
            SettingsSectionCard {
                SettingsActionRow(
                    title = "Profile Settings",
                    subtitle = "Edit name, class, skills, stats, and more",
                    onClick = { navController.navigate(RootRoute.ProfileSettings.route) }
                )
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (showQrCode) {
        val qrBitmap = remember(ownCode) {
            try {
                val writer = QRCodeWriter()
                val hints = mapOf(EncodeHintType.MARGIN to 1)
                val matrix = writer.encode("QP:$ownCode", BarcodeFormat.QR_CODE, 512, 512, hints)
                val bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.RGB_565)
                for (x in 0 until 512) for (y in 0 until 512) {
                    bmp.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
                }
                bmp
            } catch (_: Exception) { null }
        }
        Dialog(onDismissRequest = { showQrCode = false }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surface,
                modifier = Modifier.padding(8.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text("My Sync QR", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                    qrBitmap?.let {
                        Image(
                            bitmap = it.asImageBitmap(),
                            contentDescription = "QR Code",
                            modifier = Modifier.size(220.dp).clip(RoundedCornerShape(10.dp))
                        )
                    }
                    Text(
                        text = ownCode,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.primary,
                        letterSpacing = 3.sp
                    )
                    Text(
                        "Scan this code from your other device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                    TextButton(onClick = { showQrCode = false }) { Text("Close") }
                }
            }
        }
    }

    if (showQrScanner) {
        Dialog(onDismissRequest = { showQrScanner = false }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.background,
                modifier = Modifier.fillMaxWidth().height(520.dp)
            ) {
                QrScanScreen(
                    onCodeScanned = { code ->
                        showQrScanner = false
                        linkInput = code
                        when {
                            code == ownCode -> {}
                            code == activeCode -> {}
                            else -> {
                                RenderSyncPrefs.linkDevice(ctx, code)
                                activeCode = code
                                isLinked = true
                                linkSuccess = true
                                vm.pullNow(ctx)
                            }
                        }
                    },
                    onBack = { showQrScanner = false }
                )
            }
        }
    }

    if (showLinkConfirm) {
        AlertDialog(
            onDismissRequest = { showLinkConfirm = false },
            title = { Text("Link Device?", style = MaterialTheme.typography.titleMedium) },
            text = {
                Text(
                    "Your sync slot will switch to \"$linkInput\". Pulling will overwrite local data with that slot's data.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(onClick = {
                    RenderSyncPrefs.linkDevice(ctx, linkInput)
                    activeCode = linkInput
                    isLinked = true
                    linkInput = ""
                    linkSuccess = true
                    showLinkConfirm = false
                    vm.pullNow(ctx)
                }) { Text("Link") }
            },
            dismissButton = {
                TextButton(onClick = { showLinkConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (showUnlinkConfirm) {
        AlertDialog(
            onDismissRequest = { showUnlinkConfirm = false },
            title = { Text("Unlink Device?", style = MaterialTheme.typography.titleMedium) },
            text = {
                Text(
                    "You will return to your own sync slot ($ownCode).",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    RenderSyncPrefs.unlink(ctx)
                    activeCode = ownCode
                    isLinked = false
                    showUnlinkConfirm = false
                }) { Text("Unlink", color = colors.error) }
            },
            dismissButton = {
                TextButton(onClick = { showUnlinkConfirm = false }) { Text("Cancel") }
            }
        )
    }
}
