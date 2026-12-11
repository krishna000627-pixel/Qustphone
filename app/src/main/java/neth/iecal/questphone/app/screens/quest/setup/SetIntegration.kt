package neth.iecal.questphone.app.screens.quest.setup

import android.annotation.SuppressLint
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.navigation.NavHostController
import dagger.hilt.android.lifecycle.HiltViewModel
import neth.iecal.questphone.R
import neth.iecal.questphone.app.screens.etc.DocumentViewerScreen
import neth.iecal.questphone.app.screens.etc.SettingsSectionHeader
import neth.iecal.questphone.app.screens.etc.SettingsTopBar
import neth.iecal.questphone.app.theme.LocalCustomTheme
import neth.iecal.questphone.backed.repositories.UserRepository
import neth.iecal.questphone.data.IntegrationId
import nethical.questphone.core.core.utils.VibrationHelper
import javax.inject.Inject

@HiltViewModel
class SetIntegrationVM @Inject constructor(
    userRepository: UserRepository
) : ViewModel() {
    val isAnonymous = userRepository.userInfo.isAnonymous
}

private val SUPPORTED_QUEST_TYPES = listOf(
    IntegrationId.DAILY,
    IntegrationId.WEEKLY,
    IntegrationId.CHALLENGE,
    IntegrationId.ROUTINE,
    IntegrationId.DEEP_FOCUS,
    IntegrationId.ONE_TIME,
)

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@SuppressLint("UnrememberedMutableState")
@Composable
fun SetIntegration(navController: NavHostController, viewModel: SetIntegrationVM = hiltViewModel()) {
    val currentDocLink = remember { mutableStateOf<String?>(null) }
    val colors = MaterialTheme.colorScheme
    val labels = LocalCustomTheme.current.labels

    BackHandler(currentDocLink.value != null) {
        currentDocLink.value = null
    }

    if (currentDocLink.value != null) {
        DocumentViewerScreen(url = currentDocLink.value!!)
        return
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SettingsTopBar(
                title = labels.addQuest,
                subtitle = "Choose a quest type",
                onBack = { navController.popBackStack() }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SettingsSectionHeader("Quest Types")
            }

            items(SUPPORTED_QUEST_TYPES, key = { it.name }) { item ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = colors.surface),
                    border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.24f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onClick = {
                                navController.navigate("${item.name}/ntg") {
                                    popUpTo(navController.currentDestination?.route ?: "") {
                                        inclusive = true
                                    }
                                }
                            },
                            onLongClick = {
                                VibrationHelper.vibrate(80)
                                currentDocLink.value = item.docLink
                            }
                        )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.surfaceVariant)
                                .border(1.dp, colors.primary.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
                        ) {
                            Image(
                                painter = painterResource(item.icon),
                                contentDescription = item.label,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.matchParentSize()
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = item.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.primary.copy(alpha = 0.14f))
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                        ) {
                            Image(
                                painter = painterResource(R.drawable.coin_icon),
                                contentDescription = labels.currency,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "+${item.rewardCoins}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = colors.primary
                            )
                        }
                    }
                }
            }
        }
    }
}
