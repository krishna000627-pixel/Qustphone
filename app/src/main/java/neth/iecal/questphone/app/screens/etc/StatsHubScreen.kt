package neth.iecal.questphone.app.screens.etc

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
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

@Composable
fun StatsHubScreen(navController: NavController) {
    val labels = LocalCustomTheme.current.labels
    val cs = MaterialTheme.colorScheme

    val entries = listOf(
        StatsEntry(
            iconRes = R.drawable.ic_qp_ascension,
            title = labels.ascension,
            subtitle = "Battle power, study mastery, arena & rank",
            accentColor = cs.primary,
            route = RootRoute.AscensionHall.route
        ),
        StatsEntry(
            iconRes = R.drawable.ic_qp_analytics,
            title = "Screen Time",
            subtitle = "Daily app usage, 7-day trend & top apps",
            accentColor = cs.secondary,
            route = RootRoute.ShowScreentimeStats.route
        ),
        StatsEntry(
            iconRes = R.drawable.ic_qp_focus,
            title = labels.focus,
            subtitle = "Session history & earned ${labels.currency.lowercase()}",
            accentColor = cs.tertiary,
            route = RootRoute.FocusSessionHistory.route
        ),
        StatsEntry(
            iconRes = R.drawable.ic_qp_store,
            title = "${labels.currency} Ledger",
            subtitle = "Every earn and spend transaction",
            accentColor = cs.primary,
            route = RootRoute.CoinTransactionLog.route
        ),
        StatsEntry(
            iconRes = R.drawable.ic_qp_settings,
            title = "Backup & Restore",
            subtitle = "Export or import all launcher data as JSON",
            accentColor = cs.onSurfaceVariant,
            route = RootRoute.BackupRestore.route
        ),
    )

    Scaffold(
        containerColor = cs.background,
        topBar = {
            SettingsTopBar(
                title = labels.analytics,
                subtitle = "Performance, telemetry & records",
                onBack = { navController.popBackStack() }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp)
        ) {
            items(entries) { e ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = cs.surfaceContainerLow,
                    border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { navController.navigate(e.route) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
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
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(e.accentColor.copy(alpha = 0.14f)),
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
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = cs.onSurface
                                )
                                Text(
                                    text = e.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Open",
                            tint = cs.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
