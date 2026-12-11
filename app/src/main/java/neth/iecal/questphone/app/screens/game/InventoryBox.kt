package neth.iecal.questphone.app.screens.game

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.navigation.NavController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import neth.iecal.questphone.R
import neth.iecal.questphone.app.screens.etc.SettingsBadge
import neth.iecal.questphone.app.screens.etc.SettingsSectionHeader
import neth.iecal.questphone.backed.repositories.QuestRepository
import neth.iecal.questphone.backed.repositories.StatsRepository
import neth.iecal.questphone.backed.repositories.UserRepository
import neth.iecal.questphone.core.utils.managers.executeItem
import neth.iecal.questphone.data.InventoryExecParams
import nethical.questphone.core.core.utils.formatRemainingTime
import nethical.questphone.data.game.InventoryItem
import nethical.questphone.data.game.StoreCategory
import javax.inject.Inject

@HiltViewModel
class InventoryBoxViewModel @Inject constructor(
    private val userRepository: UserRepository,
    private val questRepository: QuestRepository,
    private val statsRepository: StatsRepository
) : ViewModel() {
    val userInfo = userRepository.userInfo
    val activeBoosts = userRepository.activeBoostsState

    private var _selectedInventoryItem = MutableStateFlow<InventoryItem?>(null)
    val selectedInventoryItem: StateFlow<InventoryItem?> = _selectedInventoryItem.asStateFlow()

    fun isBoosterActive(item: InventoryItem): Boolean {
        return userRepository.isBoosterActive(item)
    }

    fun useSelectedItem(navController: NavController) {
        val current = selectedInventoryItem.value ?: return
        executeItem(
            current,
            InventoryExecParams(
                navController = navController,
                userRepository = userRepository,
                questRepository = questRepository,
                statsRepository = statsRepository
            )
        )
        userRepository.deductFromInventory(current)
        _selectedInventoryItem.value = null
    }

    fun selectedItem(item: InventoryItem?) {
        _selectedInventoryItem.value = item
    }
}

@Composable
private fun ActiveBoostsItem(item: InventoryItem, remainingTime: String) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = cs.surfaceContainerLow,
        border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(item.icon),
                    contentDescription = item.simpleName,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = item.simpleName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface
                )
            }
            SettingsBadge(
                text = remainingTime,
                containerColor = cs.primaryContainer,
                contentColor = cs.onPrimaryContainer
            )
        }
    }
}

@Composable
fun InventoryBox(navController: NavController, viewModel: InventoryBoxViewModel = hiltViewModel()) {
    val selectedInventoryItem by viewModel.selectedInventoryItem.collectAsState()
    val activeBoosts by viewModel.activeBoosts.collectAsState()

    if (selectedInventoryItem != null) {
        InventoryItemInfoDialog(
            reward = selectedInventoryItem!!,
            isBoosterActive = viewModel.isBoosterActive(selectedInventoryItem!!),
            onUseRequest = { viewModel.useSelectedItem(navController) },
            onDismissRequest = { viewModel.selectedItem(null) }
        )
    }

    if (activeBoosts.isNotEmpty()) {
        SettingsSectionHeader("Active Boosts")
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            activeBoosts.forEach { entry ->
                ActiveBoostsItem(entry.key, formatRemainingTime(entry.value))
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    SettingsSectionHeader("Inventory")
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        viewModel.userInfo.inventory.forEach { entry ->
            InventoryItemCard(entry.key, entry.value) { item ->
                viewModel.selectedItem(item)
            }
        }
        Spacer(
            Modifier
                .size(1.dp)
                .padding(
                    bottom = WindowInsets.navigationBars
                        .asPaddingValues()
                        .calculateBottomPadding() + 8.dp
                )
        )
    }
}

@Composable
private fun InventoryItemCard(
    item: InventoryItem,
    quantity: Int,
    onClick: (InventoryItem) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cs.surfaceContainerLow,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick(item) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(52.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(item.icon),
                    contentDescription = item.simpleName,
                    modifier = Modifier.size(44.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.simpleName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface
                )
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(R.drawable.baseline_inventory_24),
                    contentDescription = "Quantity",
                    tint = cs.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "$quantity",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface
                )
            }
        }
    }
}

@Composable
private fun InventoryItemInfoDialog(
    reward: InventoryItem,
    isBoosterActive: Boolean,
    onUseRequest: () -> Unit = {},
    onDismissRequest: () -> Unit = {}
) {
    val cs = MaterialTheme.colorScheme
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(dismissOnClickOutside = true)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = cs.surfaceContainerHigh,
            modifier = Modifier
                .padding(16.dp)
                .wrapContentSize()
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Image(
                    painter = painterResource(reward.icon),
                    contentDescription = reward.simpleName,
                    modifier = Modifier.size(56.dp)
                )
                Text(
                    text = reward.simpleName,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface
                )
                Text(
                    text = reward.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismissRequest) {
                        Text("Close")
                    }
                    if (reward.isDirectlyUsableFromInventory) {
                        if (reward.storeCategory != StoreCategory.BOOSTERS || !isBoosterActive) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                shape = RoundedCornerShape(10.dp),
                                onClick = {
                                    onUseRequest()
                                    onDismissRequest()
                                }
                            ) {
                                Text("Use")
                            }
                        }
                    }
                }
            }
        }
    }
}