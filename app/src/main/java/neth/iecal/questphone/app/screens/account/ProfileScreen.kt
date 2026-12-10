package neth.iecal.questphone.app.screens.account

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.navigation.NavController
import dagger.hilt.android.lifecycle.HiltViewModel
import neth.iecal.questphone.R
import neth.iecal.questphone.app.navigation.RootRoute
import neth.iecal.questphone.app.screens.game.InventoryBox
import neth.iecal.questphone.app.screens.launcher.CultivationCard
import neth.iecal.questphone.app.theme.LocalCustomTheme
import neth.iecal.questphone.backed.repositories.UserRepository
import nethical.questphone.data.xpToLevelUp
import javax.inject.Inject

data class RpgAvatarOption(
    val id: Int,
    val title: String,
    val role: String,
    val drawableRes: Int
)

val MEDIEVAL_AVATARS = listOf(
    RpgAvatarOption(0, "Iron Vanguard", "Armored Knight", R.drawable.avatar_medieval_knight),
    RpgAvatarOption(1, "Arcane Scholar", "Rune Keeper", R.drawable.avatar_medieval_scholar),
    RpgAvatarOption(2, "Shadow Ranger", "Silent Watcher", R.drawable.avatar_medieval_ranger),
    RpgAvatarOption(3, "Golden Paladin", "Crown Champion", R.drawable.avatar_medieval_paladin)
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    val userRepository: UserRepository
) : ViewModel() {
    val coins = userRepository.coinsState
    val streak = userRepository.currentStreakState
    val userInfo get() = userRepository.userInfo
    fun saveUserInfo() = userRepository.saveUserInfo()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(navController: NavController, viewModel: ProfileViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val coins by viewModel.coins.collectAsState()
    val streak by viewModel.streak.collectAsState()
    val userInfo = viewModel.userInfo
    val scheme = MaterialTheme.colorScheme
    val customTheme = LocalCustomTheme.current
    val labels = customTheme.labels
    val displayFont = when {
        customTheme.isSerifDisplay -> FontFamily.Serif
        customTheme.isMonoDisplay -> FontFamily.Monospace
        else -> FontFamily.Default
    }

    val avatarPrefs = remember { context.getSharedPreferences("qp_profile_avatar", Context.MODE_PRIVATE) }
    var selectedAvatarId by remember { mutableIntStateOf(avatarPrefs.getInt("avatar_id", 0).coerceIn(0, MEDIEVAL_AVATARS.lastIndex)) }
    var showAvatarPicker by remember { mutableStateOf(false) }

    val activeAvatar = MEDIEVAL_AVATARS[selectedAvatarId]
    val nextLevelXp = remember(userInfo.level) { xpToLevelUp(userInfo.level + 1).coerceAtLeast(1) }
    val xpProgress = (userInfo.xp.toFloat() / nextLevelXp.toFloat()).coerceIn(0f, 1f)

    Scaffold(
        containerColor = scheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        labels.profile,
                        fontFamily = displayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { navController.navigate(RootRoute.ProfileSettings.route) { launchSingleTop = true } }) {
                        Icon(Icons.Rounded.Tune, contentDescription = "Profile Settings", tint = scheme.primary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = scheme.background)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero Banner + Selectable Nano Banana Avatar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(scheme.surface)
                    .border(1.dp, scheme.primary.copy(alpha = 0.28f), RoundedCornerShape(22.dp))
            ) {
                // Atmospheric Citadel Banner Backdrop
                Image(
                    painter = painterResource(R.drawable.bg_medieval_citadel),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.22f),
                                    scheme.surface.copy(alpha = 0.85f),
                                    scheme.surface
                                )
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 64.dp, start = 18.dp, end = 18.dp, bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Gilded Circular PFP (tap to change)
                        Box(
                            modifier = Modifier
                                .size(82.dp)
                                .clip(CircleShape)
                                .border(2.5.dp, scheme.primary, CircleShape)
                                .clickable { showAvatarPicker = true }
                        ) {
                            Image(
                                painter = painterResource(activeAvatar.drawableRes),
                                contentDescription = activeAvatar.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(3.dp)
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(scheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Edit,
                                    contentDescription = "Change Avatar",
                                    tint = scheme.onPrimary,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = userInfo.full_name.ifBlank { "Adventurer" },
                                fontFamily = displayFont,
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold,
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${activeAvatar.title} • Level ${userInfo.level}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = scheme.primary
                            )
                            Text(
                                text = "Tap portrait to switch class avatar",
                                fontSize = 11.sp,
                                color = scheme.onSurface.copy(alpha = 0.5f)
                            )
                        }
                    }

                    // XP Bar
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Experience", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = scheme.onSurface.copy(alpha = 0.65f))
                            Text("${userInfo.xp} / $nextLevelXp XP", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = scheme.primary)
                        }
                        LinearProgressIndicator(
                            progress = { xpProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = scheme.primary,
                            trackColor = scheme.primary.copy(alpha = 0.16f)
                        )
                    }

                    // Stat Pills Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ProfileStatTile(
                            icon = Icons.Rounded.MonetizationOn,
                            label = labels.currency,
                            value = "$coins",
                            modifier = Modifier.weight(1f)
                        )
                        ProfileStatTile(
                            icon = Icons.Rounded.LocalFireDepartment,
                            label = "Streak",
                            value = "$streak d",
                            modifier = Modifier.weight(1f)
                        )
                        ProfileStatTile(
                            icon = Icons.Rounded.MilitaryTech,
                            label = "Level",
                            value = "${userInfo.level}",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Quick Actions Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledTonalButton(
                    onClick = { navController.navigate(RootRoute.AscensionHall.route) { launchSingleTop = true } },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(labels.ascension, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = { navController.navigate(RootRoute.StatsHub.route) { launchSingleTop = true } },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(labels.analytics, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            // Cultivation Progression Card
            CultivationCard(
                level = userInfo.level,
                currentXp = userInfo.xp,
                streak = streak
            )

            // Inventory
            InventoryBox(navController = navController)

            Spacer(Modifier.height(24.dp))
        }
    }

    // Nano Banana Medieval Avatar Picker Dialog
    if (showAvatarPicker) {
        AlertDialog(
            onDismissRequest = { showAvatarPicker = false },
            containerColor = scheme.surface,
            title = {
                Text(
                    "Choose Class Portrait",
                    fontFamily = displayFont,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    MEDIEVAL_AVATARS.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { option ->
                                val selected = option.id == selectedAvatarId
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(if (selected) scheme.primary.copy(alpha = 0.15f) else scheme.background)
                                        .border(
                                            width = if (selected) 2.dp else 1.dp,
                                            color = if (selected) scheme.primary else scheme.outline.copy(alpha = 0.25f),
                                            shape = RoundedCornerShape(16.dp)
                                        )
                                        .clickable {
                                            selectedAvatarId = option.id
                                            avatarPrefs.edit().putInt("avatar_id", option.id).apply()
                                            showAvatarPicker = false
                                        }
                                        .padding(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Image(
                                        painter = painterResource(option.drawableRes),
                                        contentDescription = option.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(86.dp)
                                            .clip(CircleShape)
                                            .border(1.5.dp, scheme.primary.copy(alpha = 0.6f), CircleShape)
                                    )
                                    Text(
                                        option.title,
                                        fontFamily = displayFont,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        option.role,
                                        fontSize = 10.sp,
                                        color = scheme.onSurface.copy(alpha = 0.55f)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAvatarPicker = false }) {
                    Text("Done", fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}

@Composable
private fun ProfileStatTile(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(scheme.background.copy(alpha = 0.7f))
            .border(1.dp, scheme.outline.copy(alpha = 0.2f), RoundedCornerShape(14.dp))
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(18.dp))
        Text(value, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = scheme.onSurface)
        Text(label, fontSize = 10.sp, color = scheme.onSurface.copy(alpha = 0.55f))
    }
}
