package neth.iecal.questphone.app.screens.launcher

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.navigation.NavController
import dagger.hilt.android.lifecycle.HiltViewModel
import neth.iecal.questphone.R
import neth.iecal.questphone.ThemePreview
import neth.iecal.questphone.app.navigation.RootRoute
import neth.iecal.questphone.app.theme.LocalCustomTheme
import neth.iecal.questphone.app.theme.customThemes.BaseTheme
import neth.iecal.questphone.backed.repositories.UserRepository
import neth.iecal.questphone.homeWidgets
import neth.iecal.questphone.themes
import nethical.questphone.core.core.utils.toHex
import javax.inject.Inject

enum class CustomizeCategory(val simpleName: String) {
    THEME("Theme Packs"),
    HOME_WIDGET("Home Widgets"),
}

@HiltViewModel
class CustomizeViewModel @Inject constructor(
    private val userRepository: UserRepository
) : ViewModel() {
    var selectedCategory by mutableStateOf<CustomizeCategory>(CustomizeCategory.THEME)
        private set

    var purchasedThemes by mutableStateOf(userRepository.userInfo.customization_info.purchasedThemes.toList())
    var purchasedWidgets by mutableStateOf(userRepository.userInfo.customization_info.purchasedWidgets.toList())
    var equippedTheme by mutableStateOf(userRepository.userInfo.customization_info.equippedTheme)
    var equippedWidget by mutableStateOf(userRepository.userInfo.customization_info.equippedWidget)

    fun equipTheme(theme: String) {
        equippedTheme = theme
        userRepository.userInfo.customization_info.equippedTheme = theme
        userRepository.saveUserInfo()
    }

    fun selectCategory(category: CustomizeCategory) {
        selectedCategory = category
    }

    fun equipWidget(key: String) {
        equippedWidget = key
        userRepository.userInfo.customization_info.equippedWidget = key
        userRepository.saveUserInfo()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomizeScreen(
    navController: NavController,
    viewModel: CustomizeViewModel = hiltViewModel(),
    currentTheme: MutableState<BaseTheme>,
    homeViewModel: HomeScreenViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val activeTheme = LocalCustomTheme.current
    val labels = activeTheme.labels
    val colors = MaterialTheme.colorScheme

    var selectedThemeItem by remember { mutableStateOf<BaseTheme?>(null) }
    var selectedWidgetItem by remember { mutableStateOf<String?>(null) }
    var showSuccessMessage by remember { mutableStateOf<Triple<String, String, () -> Unit>?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val homeQuestCount by homeViewModel.homeQuestCount.collectAsState()

    showSuccessMessage?.let { message ->
        LaunchedEffect(message) {
            val result = snackbarHostState.showSnackbar(
                message = message.first,
                actionLabel = message.second,
            )
            if (result == SnackbarResult.ActionPerformed) {
                message.third.invoke()
            }
        }
    }

    Scaffold(
        containerColor = colors.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = labels.customize,
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.onBackground
                        )
                        Text(
                            text = "Active: ${activeTheme.name} · Custom palette, fonts & naming",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.onBackground
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.background)
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            QuestCountSelector(
                selected = homeQuestCount,
                onSelect = { homeViewModel.setHomeQuestCount(it) }
            )
            CategorySelector(
                selectedCategory = viewModel.selectedCategory,
                onCategorySelected = { viewModel.selectCategory(it) }
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    BuyFromStoreBtn(
                        onClick = { navController.navigate(RootRoute.Store.route) },
                        text = "Browse ${labels.store}",
                        description = "Unlock additional theme packs and widgets"
                    )
                }
                when (viewModel.selectedCategory) {
                    CustomizeCategory.THEME -> {
                        items(viewModel.purchasedThemes) { themeKey ->
                            themes[themeKey]?.let { themeObj ->
                                ThemePackCard(
                                    theme = themeObj,
                                    isEquipped = themeKey == viewModel.equippedTheme,
                                    onClick = { selectedThemeItem = themeObj }
                                )
                            }
                        }
                    }

                    CustomizeCategory.HOME_WIDGET -> {
                        items(viewModel.purchasedWidgets) { widgetKey ->
                            homeWidgets[widgetKey]?.let {
                                WidgetItemCard(
                                    name = widgetKey,
                                    isItemEquipped = widgetKey == viewModel.equippedWidget,
                                    onClick = { selectedWidgetItem = widgetKey }
                                )
                            }
                        }
                    }
                }
            }
        }

        selectedThemeItem?.let { item ->
            val previewScheme = item.getRootColorScheme()
            EquipThemeDialog(
                onDismiss = { selectedThemeItem = null },
                onEquip = {
                    viewModel.equipTheme(item.name)
                    showSuccessMessage = Triple("${item.name} equipped", "Home", {
                        navController.popBackStack()
                    })
                    currentTheme.value = item
                },
                equippedItem = viewModel.equippedTheme,
                title = item.name,
                description = item.description,
                center = {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ColorSwatchDot(previewScheme.background, 28.dp)
                            ColorSwatchDot(previewScheme.surface, 28.dp)
                            ColorSwatchDot(previewScheme.primary, 28.dp)
                            ColorSwatchDot(previewScheme.secondary, 28.dp)
                        }
                        Text(
                            text = "${item.labels.customize} · ${item.labels.ascension} · ${item.labels.store}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val intent = Intent(context, ThemePreview::class.java)
                                    intent.putExtra("themeId", item.name)
                                    context.startActivity(intent)
                                },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.primary),
                                border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.5f))
                            ) {
                                Text("Live Preview")
                            }
                            if (item.docLink != null) {
                                OutlinedButton(
                                    onClick = {
                                        navController.navigate("${RootRoute.DocViewer.route}${item.docLink!!.toHex()}")
                                    },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.primary),
                                    border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.5f))
                                ) {
                                    Text("Perks")
                                }
                            }
                        }
                    }
                },
            )
        }

        selectedWidgetItem?.let { widgetKey ->
            EquipThemeDialog(
                onDismiss = { selectedWidgetItem = null },
                onEquip = {
                    viewModel.equipWidget(widgetKey)
                    showSuccessMessage = Triple("$widgetKey equipped", "Home", {
                        navController.popBackStack()
                    })
                },
                equippedItem = viewModel.equippedWidget,
                title = widgetKey,
                description = "Displayed above the clock on your Home screen",
                center = {
                    homeWidgets[widgetKey]?.invoke(Modifier.size(180.dp))
                },
            )
        }
    }
}

@Composable
private fun ColorSwatchDot(color: Color, size: androidx.compose.ui.unit.Dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), CircleShape)
    )
}

@Composable
private fun ThemePackCard(
    theme: BaseTheme,
    isEquipped: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val preview = theme.getRootColorScheme()
    val fontTag = when {
        theme.isSerifDisplay -> "SERIF"
        theme.isMonoDisplay -> "MONO"
        else -> "SANS"
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        border = BorderStroke(
            width = if (isEquipped) 1.5.dp else 1.dp,
            color = if (isEquipped) colors.primary else colors.outline.copy(alpha = 0.25f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Live mini palette crest
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(preview.background)
                    .border(1.5.dp, preview.primary.copy(alpha = 0.7f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_qp_customize),
                    contentDescription = theme.name,
                    tint = preview.primary,
                    modifier = Modifier.size(26.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = theme.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = fontTag,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = preview.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(preview.primary.copy(alpha = 0.14f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = theme.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    ColorSwatchDot(preview.background, 12.dp)
                    ColorSwatchDot(preview.primary, 12.dp)
                    ColorSwatchDot(preview.secondary, 12.dp)
                    Text(
                        text = "${theme.labels.customize} · ${theme.labels.ascension}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (isEquipped) {
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(colors.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Equipped",
                        tint = colors.onPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CategorySelector(
    selectedCategory: CustomizeCategory,
    onCategorySelected: (CustomizeCategory) -> Unit
) {
    val categories = CustomizeCategory.entries.toList()

    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 16.dp)
    ) {
        items(categories) { category ->
            CategoryItem(
                category = category,
                isSelected = category == selectedCategory,
                onClick = { onCategorySelected(category) }
            )
        }
    }
}

@Composable
private fun CategoryItem(
    category: CustomizeCategory,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val backgroundColor = if (isSelected) colors.primary else colors.surface
    val contentColor = if (isSelected) colors.onPrimary else colors.onSurface

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = backgroundColor,
        border = BorderStroke(1.dp, if (isSelected) colors.primary else colors.outline.copy(alpha = 0.25f)),
        onClick = onClick,
        modifier = Modifier.height(38.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = category.simpleName,
                color = contentColor,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 13.sp
            )
        }
    }
}

@Composable
private fun WidgetItemCard(
    name: String,
    isItemEquipped: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        border = BorderStroke(
            width = if (isItemEquipped) 1.5.dp else 1.dp,
            color = if (isItemEquipped) colors.primary else colors.outline.copy(alpha = 0.25f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_qp_customize),
                    contentDescription = name,
                    tint = colors.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (isItemEquipped) {
                Text(
                    text = "Active",
                    color = colors.primary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
private fun EquipThemeDialog(
    title: String,
    description: String,
    onDismiss: () -> Unit,
    onEquip: () -> Unit,
    center: @Composable () -> Unit,
    equippedItem: String
) {
    val colors = MaterialTheme.colorScheme
    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = colors.surface),
            border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onSurface,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(18.dp))
                center.invoke()
                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(22.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.onSurface),
                        border = BorderStroke(1.dp, colors.outline)
                    ) {
                        Text("Cancel")
                    }

                    Button(
                        onClick = {
                            onEquip()
                            onDismiss()
                        },
                        enabled = equippedItem != title,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary,
                            disabledContainerColor = colors.surfaceVariant,
                            disabledContentColor = colors.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                    ) {
                        Text(if (equippedItem == title) "Equipped" else "Equip")
                    }
                }
            }
        }
    }
}

@Composable
private fun BuyFromStoreBtn(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    text: String,
    description: String
) {
    val colors = MaterialTheme.colorScheme
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.3f)),
        modifier = modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    tint = colors.primary,
                    contentDescription = text,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun QuestCountSelector(
    selected: Int,
    onSelect: (Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "Home Quests Shown",
            style = MaterialTheme.typography.labelLarge,
            color = colors.onSurface
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1, 2, 3).forEach { count ->
                val isSelected = count == selected
                OutlinedButton(
                    onClick = { onSelect(count) },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isSelected) colors.primary else Color.Transparent,
                        contentColor = if (isSelected) colors.onPrimary else colors.onSurface
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) colors.primary else colors.outline.copy(alpha = 0.4f)
                    )
                ) {
                    Text("$count", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
