package neth.iecal.questphone.app.screens.game

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.navigation.NavController
import dagger.hilt.android.lifecycle.HiltViewModel
import neth.iecal.questphone.HOME_WIDGET_PRICE
import neth.iecal.questphone.R
import neth.iecal.questphone.ThemePreview
import neth.iecal.questphone.app.navigation.RootRoute
import neth.iecal.questphone.app.theme.LocalCustomTheme
import neth.iecal.questphone.app.theme.customThemes.BaseTheme
import neth.iecal.questphone.backed.repositories.UserRepository
import neth.iecal.questphone.homeWidgets
import neth.iecal.questphone.themes
import nethical.questphone.core.core.utils.toHex
import nethical.questphone.data.game.InventoryItem
import nethical.questphone.data.game.StoreCategory
import javax.inject.Inject

@HiltViewModel
class StoreViewModel @Inject constructor(
    private val userRepository: UserRepository
) : ViewModel() {
    var coins = userRepository.coinsState

    var selectedStoreCategory by mutableStateOf<StoreCategory>(StoreCategory.TOOLS)
        private set

    private val _items = InventoryItem.entries

    val items: List<InventoryItem>
        get() = _items.toList()

    var themeList by mutableStateOf(
        themes.keys.toList().filter { !userRepository.userInfo.customization_info.purchasedThemes.contains(it) }
    )
        private set

    var homeWidgetList by mutableStateOf(
        homeWidgets.toList().filter { !userRepository.userInfo.customization_info.purchasedWidgets.contains(it.first) }
    )

    fun hasEnoughCoins(price: Int): Boolean = coins.value >= price
    fun hasEnoughCoinsToPurchaseItem(item: InventoryItem): Boolean = coins.value >= item.price
    fun hasEnoughCoinsToPurchaseItem(item: BaseTheme): Boolean = coins.value >= item.price
    fun getItemInventoryCount(item: InventoryItem): Int = userRepository.getInventoryItemCount(item)
    fun getItemsByCategory(storeCategory: StoreCategory): List<InventoryItem> = items.filter { it.storeCategory == storeCategory }

    fun selectCategory(storeCategory: StoreCategory) {
        selectedStoreCategory = storeCategory
    }

    fun makeItemPurchase(item: InventoryItem): Boolean {
        if (!hasEnoughCoinsToPurchaseItem(item)) return false
        val itemMap = hashMapOf(item to 1)
        userRepository.addItemsToInventory(itemMap)
        userRepository.useCoins(item.price)
        return true
    }

    fun purchaseTheme(item: BaseTheme) {
        if (!hasEnoughCoinsToPurchaseItem(item)) return
        userRepository.userInfo.customization_info.purchasedThemes.add(item.name)
        userRepository.useCoins(item.price)
        themeList = themeList.filter { it != item.name }
    }

    fun purchaseWidget(item: String) {
        if (!hasEnoughCoins(HOME_WIDGET_PRICE)) return
        userRepository.userInfo.customization_info.purchasedWidgets.add(item)
        userRepository.useCoins(HOME_WIDGET_PRICE)
        homeWidgetList = homeWidgetList.filter { item != it.first }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoreScreen(
    navController: NavController,
    viewModel: StoreViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val labels = LocalCustomTheme.current.labels

    var selectedInventoryItem by remember { mutableStateOf<InventoryItem?>(null) }
    var selectedWidgetItem by remember { mutableStateOf<Pair<String, @Composable (Modifier) -> Unit>?>(null) }
    var selectedThemeItem by remember { mutableStateOf<BaseTheme?>(null) }
    var showSuccessMessage by remember { mutableStateOf<Triple<String, String, () -> Unit>?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val coins by viewModel.coins.collectAsState()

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
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = labels.store,
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.onBackground
                        )
                        Text(
                            text = "Tools, Theme Packs & Widgets",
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
                actions = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.primary.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Image(
                            painter = painterResource(R.drawable.coin_icon),
                            contentDescription = labels.currency,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = coins.toString(),
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = colors.onSurface
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.background)
            )
        },
        containerColor = colors.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // Category pills
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 16.dp)
            ) {
                items(StoreCategory.entries.toList()) { category ->
                    val isSelected = category == viewModel.selectedStoreCategory
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) colors.primary else colors.surface,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) colors.primary else colors.outline.copy(alpha = 0.25f)
                        ),
                        onClick = { viewModel.selectCategory(category) },
                        modifier = Modifier.height(38.dp)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = category.simpleName,
                                color = if (isSelected) colors.onPrimary else colors.onSurface,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (viewModel.selectedStoreCategory) {
                    StoreCategory.TOOLS, StoreCategory.BOOSTERS -> {
                        val list = viewModel.getItemsByCategory(viewModel.selectedStoreCategory)
                        items(list) { item ->
                            StoreItemCard(
                                name = item.simpleName,
                                description = item.description,
                                price = item.price,
                                iconRes = item.icon,
                                ownedCount = viewModel.getItemInventoryCount(item),
                                onClick = { selectedInventoryItem = item }
                            )
                        }
                    }

                    StoreCategory.THEMES -> {
                        if (viewModel.themeList.isEmpty()) {
                            item {
                                EmptyStoreNote("All Theme Packs are unlocked. Equip them in ${labels.customize}.")
                            }
                        } else {
                            items(viewModel.themeList) { themeKey ->
                                themes[themeKey]?.let { themeObj ->
                                    StoreThemeCard(
                                        theme = themeObj,
                                        onClick = { selectedThemeItem = themeObj }
                                    )
                                }
                            }
                        }
                    }

                    StoreCategory.HOME_WIDGETS -> {
                        if (viewModel.homeWidgetList.isEmpty()) {
                            item {
                                EmptyStoreNote("All Home Widgets are unlocked.")
                            }
                        } else {
                            items(viewModel.homeWidgetList) { widgetPair ->
                                StoreWidgetCard(
                                    name = widgetPair.first,
                                    price = HOME_WIDGET_PRICE,
                                    onClick = { selectedWidgetItem = widgetPair }
                                )
                            }
                        }
                    }
                }
            }
        }

        selectedInventoryItem?.let { item ->
            PurchaseModal(
                title = item.simpleName,
                description = item.description,
                price = item.price,
                canAfford = viewModel.hasEnoughCoinsToPurchaseItem(item),
                onDismiss = { selectedInventoryItem = null },
                onPurchase = {
                    if (viewModel.makeItemPurchase(item)) {
                        showSuccessMessage = Triple("${item.simpleName} added to inventory", "Profile") {
                            navController.navigate(RootRoute.Profile.route)
                        }
                    }
                },
                preview = {
                    Image(
                        painter = painterResource(item.icon),
                        contentDescription = item.simpleName,
                        modifier = Modifier.size(68.dp)
                    )
                }
            )
        }

        selectedThemeItem?.let { item ->
            val previewScheme = item.getRootColorScheme()
            PurchaseModal(
                title = item.name,
                description = item.description,
                price = item.price,
                canAfford = viewModel.hasEnoughCoinsToPurchaseItem(item),
                onDismiss = { selectedThemeItem = null },
                onPurchase = {
                    viewModel.purchaseTheme(item)
                    showSuccessMessage = Triple("${item.name} unlocked", labels.customize) {
                        navController.navigate(RootRoute.Customize.route)
                    }
                },
                preview = {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StoreSwatchDot(previewScheme.background, 26.dp)
                            StoreSwatchDot(previewScheme.surface, 26.dp)
                            StoreSwatchDot(previewScheme.primary, 26.dp)
                            StoreSwatchDot(previewScheme.secondary, 26.dp)
                        }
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
                }
            )
        }

        selectedWidgetItem?.let { widgetPair ->
            PurchaseModal(
                title = widgetPair.first,
                description = "Display this widget on your Home screen",
                price = HOME_WIDGET_PRICE,
                canAfford = viewModel.hasEnoughCoins(HOME_WIDGET_PRICE),
                onDismiss = { selectedWidgetItem = null },
                onPurchase = {
                    viewModel.purchaseWidget(widgetPair.first)
                    showSuccessMessage = Triple("${widgetPair.first} unlocked", labels.customize) {
                        navController.navigate(RootRoute.Customize.route)
                    }
                },
                preview = { widgetPair.second.invoke(Modifier.size(160.dp)) }
            )
        }
    }
}

@Composable
private fun EmptyStoreNote(text: String) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface)
            .border(1.dp, colors.outline.copy(alpha = 0.22f), RoundedCornerShape(16.dp))
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun StoreSwatchDot(color: Color, size: Dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), CircleShape)
    )
}

@Composable
private fun StorePricePill(price: Int) {
    val colors = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(colors.primary.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp, vertical = 5.dp)
    ) {
        Image(
            painter = painterResource(R.drawable.coin_icon),
            contentDescription = "Price",
            modifier = Modifier.size(15.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = price.toString(),
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = colors.primary
        )
    }
}

@Composable
private fun StoreItemCard(
    name: String,
    description: String,
    price: Int,
    iconRes: Int,
    ownedCount: Int,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.24f)),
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
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(iconRes),
                    contentDescription = name,
                    modifier = Modifier.size(34.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (ownedCount > 0) {
                        Text(
                            text = "x$ownedCount",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.primary
                        )
                    }
                }
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(10.dp))
            StorePricePill(price)
        }
    }
}

@Composable
private fun StoreThemeCard(
    theme: BaseTheme,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val preview = theme.getRootColorScheme()
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.24f)),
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
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(preview.background)
                    .border(1.5.dp, preview.primary.copy(alpha = 0.7f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_qp_customize),
                    contentDescription = theme.name,
                    tint = preview.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = theme.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface
                )
                Text(
                    text = theme.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StoreSwatchDot(preview.background, 11.dp)
                    StoreSwatchDot(preview.primary, 11.dp)
                    StoreSwatchDot(preview.secondary, 11.dp)
                    Text(
                        text = "${theme.labels.customize} · ${theme.labels.ascension}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            StorePricePill(theme.price)
        }
    }
}

@Composable
private fun StoreWidgetCard(
    name: String,
    price: Int,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.24f)),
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
            Spacer(Modifier.width(14.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
                modifier = Modifier.weight(1f)
            )
            StorePricePill(price)
        }
    }
}

@Composable
private fun PurchaseModal(
    title: String,
    description: String,
    price: Int,
    canAfford: Boolean,
    onDismiss: () -> Unit,
    onPurchase: () -> Unit,
    preview: @Composable () -> Unit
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
                Spacer(Modifier.height(16.dp))
                preview()
                Spacer(Modifier.height(14.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(14.dp))
                StorePricePill(price)
                Spacer(Modifier.height(20.dp))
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
                            onPurchase()
                            onDismiss()
                        },
                        enabled = canAfford,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary,
                            disabledContainerColor = colors.surfaceVariant,
                            disabledContentColor = colors.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                    ) {
                        Text(if (canAfford) "Buy" else "Not Enough")
                    }
                }
            }
        }
    }
}
