package neth.iecal.questphone.app.screens.game.dialogs

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import neth.iecal.questphone.R
import neth.iecal.questphone.app.screens.etc.SettingsBadge
import nethical.questphone.core.core.utils.VibrationHelper
import nethical.questphone.core.core.utils.managers.SoundManager

@Composable
fun QuestCompletionDialog(coinReward: Int, xpReward: Int, onDismiss: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val bounceAnimation = remember { Animatable(0f) }
    val soundManager = remember { SoundManager(context) }

    DisposableEffect(Unit) {
        onDispose { soundManager.release() }
    }

    LaunchedEffect(Unit) {
        VibrationHelper.vibrate(400)
        soundManager.playSound(R.raw.quest_complete)
        while (true) {
            bounceAnimation.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessLow)
            )
            bounceAnimation.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessLow)
            )
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = cs.surfaceContainerHigh,
            border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.4f))
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Image(
                    painter = painterResource(R.drawable.coin_icon),
                    contentDescription = "Reward",
                    modifier = Modifier
                        .size(56.dp)
                        .scale(1f + (bounceAnimation.value * 0.16f))
                        .offset(y = (-12 * bounceAnimation.value).dp),
                    contentScale = ContentScale.Fit
                )

                AnimatedVisibility(
                    visible = true,
                    enter = fadeIn() + expandVertically(animationSpec = tween(600, easing = LinearEasing))
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Quest Complete",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Black,
                            color = cs.onSurface,
                            textAlign = TextAlign.Center
                        )
                        SettingsBadge(
                            text = "+$coinReward ${if (coinReward == 1) "GC" else "GC"} · +$xpReward XP",
                            color = cs.primary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Button(
                    onClick = {
                        VibrationHelper.vibrate(50)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(0.75f)
                ) {
                    Text("Collect", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
