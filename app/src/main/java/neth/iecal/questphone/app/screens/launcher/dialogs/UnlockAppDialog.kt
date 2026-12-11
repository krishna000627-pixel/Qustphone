package neth.iecal.questphone.app.screens.launcher.dialogs

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
fun UnlockAppDialog(
    coins: Int,
    onDismiss: () -> Unit,
    onConfirm: (coinsSpent: Int) -> Unit,
    pkgName: String,
    minutesPerFiveCoins: Int
) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val maxSpendableCoins = coins - (coins % 5)
    var coinsToSpend by remember { mutableIntStateOf(5) }
    var secsLeft by remember { mutableIntStateOf(10) }

    LaunchedEffect(Unit) {
        while (secsLeft > 0) {
            delay(1000)
            secsLeft--
        }
        onDismiss()
    }

    val appName = remember(pkgName) {
        try {
            context.packageManager.getApplicationInfo(pkgName, 0)
                .loadLabel(context.packageManager).toString()
        } catch (_: Exception) {
            pkgName
        }
    }

    val breath = rememberInfiniteTransition(label = "breath")
    val breathScale by breath.animateFloat(
        initialValue = 0.97f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(tween(3500), RepeatMode.Reverse),
        label = "bs"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background)
            .systemBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = cs.primaryContainer.copy(alpha = 0.35f),
                border = BorderStroke(2.dp, cs.primary.copy(alpha = 0.5f)),
                modifier = Modifier
                    .scale(breathScale)
                    .size(156.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "$secsLeft",
                        fontSize = 56.sp,
                        fontWeight = FontWeight.Light,
                        color = cs.primary
                    )
                }
            }

            Spacer(Modifier.height(28.dp))

            Text(
                text = "PAUSE",
                style = MaterialTheme.typography.labelSmall,
                color = cs.primary,
                fontWeight = FontWeight.Bold,
                letterSpacing = 3.sp
            )

            Spacer(Modifier.height(10.dp))

            Text(
                text = "Do you really want to open\n$appName?",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Medium,
                color = cs.onBackground,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = "Take a breath. Is this worth your time?",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(36.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                FilledTonalButton(
                    onClick = { if (coinsToSpend > 5) coinsToSpend -= 5 },
                    enabled = coinsToSpend > 5,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("-5", fontWeight = FontWeight.Bold)
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 24.dp)
                ) {
                    Text(
                        text = "$coinsToSpend",
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold,
                        color = cs.onBackground
                    )
                    Text(
                        text = "coins -> ${coinsToSpend / 5 * minutesPerFiveCoins} min",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant
                    )
                }

                FilledTonalButton(
                    onClick = { if (coinsToSpend + 5 <= maxSpendableCoins) coinsToSpend += 5 },
                    enabled = coinsToSpend + 5 <= maxSpendableCoins,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("+5", fontWeight = FontWeight.Bold)
                }
            }

            Spacer(Modifier.height(32.dp))

            Button(
                onClick = { onConfirm(coinsToSpend) },
                modifier = Modifier
                    .fillMaxWidth(0.7f)
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Open App", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            }

            Spacer(Modifier.height(10.dp))

            TextButton(onClick = onDismiss) {
                Text("Skip", color = cs.onSurfaceVariant)
            }
        }
    }
}
