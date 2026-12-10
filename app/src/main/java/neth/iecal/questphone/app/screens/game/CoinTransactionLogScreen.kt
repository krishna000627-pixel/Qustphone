package neth.iecal.questphone.app.screens.game

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.navigation.NavController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import neth.iecal.questphone.app.screens.etc.SettingsEmptyState
import neth.iecal.questphone.app.screens.etc.SettingsSectionCard
import neth.iecal.questphone.app.screens.etc.SettingsSectionHeader
import neth.iecal.questphone.app.screens.etc.SettingsTopBar
import neth.iecal.questphone.app.theme.LocalCustomTheme
import neth.iecal.questphone.backed.repositories.UserRepository
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import kotlin.math.abs

@Serializable
data class CoinTransaction(
    val timestampMs: Long,
    val amount: Int,
    val reason: String
)

private const val TX_PREFS = "coin_transactions"
private const val TX_KEY = "transactions_json"
private val txJson = Json { ignoreUnknownKeys = true }

object CoinTransactionLogger {
    fun record(context: Context, amount: Int, reason: String) {
        val prefs = context.getSharedPreferences(TX_PREFS, Context.MODE_PRIVATE)
        val existing = load(prefs).toMutableList()
        existing.add(0, CoinTransaction(System.currentTimeMillis(), amount, reason))
        val trimmed = existing.take(200)
        prefs.edit().putString(TX_KEY, txJson.encodeToString(trimmed)).apply()
    }

    fun load(context: Context): List<CoinTransaction> =
        load(context.getSharedPreferences(TX_PREFS, Context.MODE_PRIVATE))

    private fun load(prefs: SharedPreferences): List<CoinTransaction> {
        val raw = prefs.getString(TX_KEY, null) ?: return emptyList()
        return try { txJson.decodeFromString(raw) } catch (_: Exception) { emptyList() }
    }
}

@HiltViewModel
class CoinTransactionLogViewModel @Inject constructor(
    val userRepository: UserRepository
) : ViewModel()

@Composable
fun CoinTransactionLogScreen(
    navController: NavController,
    vm: CoinTransactionLogViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val currency = LocalCustomTheme.current.labels.currency

    val transactions = remember { CoinTransactionLogger.load(context) }
    val totalEarned = transactions.filter { it.amount > 0 }.sumOf { it.amount }
    val totalSpent = transactions.filter { it.amount < 0 }.sumOf { -it.amount }

    val byDate = transactions.groupBy {
        SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(it.timestampMs))
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SettingsTopBar(
                title = "$currency Ledger",
                subtitle = "${transactions.size} recorded events",
                onBack = { navController.popBackStack() }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                SettingsSectionCard(accentBorder = colors.primary.copy(alpha = 0.32f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("+$totalEarned", fontWeight = FontWeight.Bold, color = Color(0xFF4CAF50), fontSize = 18.sp)
                            Text("Earned", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                        }
                        VerticalDivider(modifier = Modifier.height(34.dp), color = colors.outline.copy(alpha = 0.25f))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("-$totalSpent", fontWeight = FontWeight.Bold, color = colors.error, fontSize = 18.sp)
                            Text("Spent", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                        }
                        VerticalDivider(modifier = Modifier.height(34.dp), color = colors.outline.copy(alpha = 0.25f))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${vm.userRepository.userInfo.coins}", fontWeight = FontWeight.Bold, color = colors.primary, fontSize = 18.sp)
                            Text("Balance", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                        }
                    }
                }
            }

            if (transactions.isEmpty()) {
                item {
                    SettingsEmptyState(
                        title = "No Transactions Yet",
                        subtitle = "Earn or spend ${currency.lowercase()} to see every ledger entry here."
                    )
                }
            } else {
                byDate.forEach { (date, txs) ->
                    item { SettingsSectionHeader(date) }
                    items(txs, key = { "${it.timestampMs}_${it.reason}" }) { tx ->
                        val isEarn = tx.amount > 0
                        val accent = if (isEarn) Color(0xFF4CAF50) else colors.error
                        SettingsSectionCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = accent.copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = if (isEarn) "+" else "-",
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                            color = accent,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = tx.reason,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = colors.onSurface,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(tx.timestampMs)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.onSurfaceVariant
                                        )
                                    }
                                }
                                Text(
                                    text = "${if (isEarn) "+" else "-"}${abs(tx.amount)}",
                                    fontWeight = FontWeight.Bold,
                                    color = accent
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
