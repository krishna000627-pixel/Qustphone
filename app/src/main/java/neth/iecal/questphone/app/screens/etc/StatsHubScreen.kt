package neth.iecal.questphone.app.screens.etc

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import neth.iecal.questphone.R
import neth.iecal.questphone.app.navigation.RootRoute
import neth.iecal.questphone.app.theme.LocalCustomTheme

private data class StatsEntry(
    @DrawableRes val iconRes: Int,
    val title: String,
    val subtitle: String,
    val accentColor: Color,
    val route: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsHubScreen(navController: NavController) {
    val customTheme = LocalCustomTheme.current
    val labels = customTheme.labels
    val colors = MaterialTheme.colorScheme

    val entries = listOf(
        StatsEntry(
            iconRes = R.drawable.ic_qp_ascension,
            title = labels.ascension,
            subtitle = "Battle power, study mastery, arena & realm rank",
            accentColor = colors.primary,
            route = RootRoute.AscensionHall.route
        ),
        StatsEntry(
            iconRes = R.drawable.ic_qp_analytics,
            title = "Screen Time",
            subtitle = "Daily app usage, 7-day trend & top apps",
            accentColor = colors.secondary,
            route = RootRoute.ShowScreentimeStats.route
        ),
        StatsEntry(
            iconRes = R.drawable.ic_qp_focus,
            title = labels.focus,
            subtitle = "Session history & earned ${labels.currency.lowercase()}",
            accentColor = colors.tertiary,
            route = RootRoute.FocusSessionHistory.route
        ),
        StatsEntry(
            iconRes = R.drawable.ic_qp_store,
            title = "${labels.currency} Ledger",
            subtitle = "Every earn and spend transaction with source",
            accentColor = colors.primary,
            route = RootRoute.CoinTransactionLog.route
        ),
        StatsEntry(
            iconRes = R.drawable.ic_qp_settings,
            title = "Backup & Restore",
            subtitle = "Export or import all launcher data as JSON",
            accentColor = colors.onSurfaceVariant,
            route = RootRoute.BackupRestore.route
        ),
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = labels.analytics,
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.onBackground
                        )
                        Text(
                            text = "Performance, telemetry & records",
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
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.background),
                windowInsets = WindowInsets(0)
            )
        },
        containerColor = colors.background,
        contentWindowInsets = WindowInsets(0)
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 16.dp)
        ) {
            items(entries) { e ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surface)
                        .border(
                            width = 1.dp,
                            color = e.accentColor.copy(alpha = 0.28f),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .clickable { navController.navigate(e.route) }
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(e.accentColor.copy(alpha = 0.14f))
                                    .border(1.dp, e.accentColor.copy(alpha = 0.32f), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(e.iconRes),
                                    contentDescription = e.title,
                                    tint = e.accentColor,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = e.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onSurface
                                )
                                Text(
                                    text = e.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Open",
                            tint = e.accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
