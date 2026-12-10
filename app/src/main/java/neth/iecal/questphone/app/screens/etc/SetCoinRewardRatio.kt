package neth.iecal.questphone.app.screens.etc

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import neth.iecal.questphone.app.theme.LocalCustomTheme

@Composable
fun SetCoinRewardRatio() {
    val context = LocalContext.current
    val hapticFeedback = LocalHapticFeedback.current
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val colors = MaterialTheme.colorScheme
    val currency = LocalCustomTheme.current.labels.currency
    var minutesPerFiveCoins by remember { mutableIntStateOf(10) }

    LaunchedEffect(Unit) {
        val sp = context.getSharedPreferences("minutes_per_5", Context.MODE_PRIVATE)
        minutesPerFiveCoins = sp.getInt("minutes_per_5", minutesPerFiveCoins)
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SettingsTopBar(
                title = "Reward Ratio",
                subtitle = "Screen time granted per 5 ${currency.lowercase()}",
                onBack = { backDispatcher?.onBackPressed() }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SettingsSectionCard(accentBorder = colors.primary.copy(alpha = 0.35f)) {
                Text(
                    text = "UNLOCK EXCHANGE RATE",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.primary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = "$minutesPerFiveCoins min",
                        style = MaterialTheme.typography.displaySmall,
                        color = colors.onSurface
                    )
                    SettingsBadge(text = "per 5 $currency")
                }
                Text(
                    text = "Effective ratio: ${minutesPerFiveCoins * 20}:1",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
                Slider(
                    value = minutesPerFiveCoins.toFloat(),
                    onValueChange = {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        minutesPerFiveCoins = it.toInt()
                    },
                    valueRange = 5f..60f,
                    steps = 10,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            Button(
                onClick = {
                    val sp = context.getSharedPreferences("minutes_per_5", Context.MODE_PRIVATE)
                    sp.edit { putInt("minutes_per_5", minutesPerFiveCoins) }
                    Toast.makeText(context, "Saved reward ratio", Toast.LENGTH_SHORT).show()
                    backDispatcher?.onBackPressed()
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Save Preference", fontWeight = FontWeight.Bold)
            }
        }
    }
}
