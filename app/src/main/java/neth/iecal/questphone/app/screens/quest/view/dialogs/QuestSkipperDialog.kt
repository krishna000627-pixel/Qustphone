package neth.iecal.questphone.app.screens.quest.view.dialogs

import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.delay
import neth.iecal.questphone.app.screens.quest.view.ViewQuestVM
import nethical.questphone.core.core.utils.VibrationHelper
import nethical.questphone.data.game.InventoryItem
import kotlin.math.roundToInt

@Composable
fun QuestSkipperDialog(viewModel: ViewQuestVM) {
    val cs = MaterialTheme.colorScheme
    val isDialogVisible by viewModel.isQuestSkippedDialogVisible.collectAsState()
    val progress by viewModel.progress.collectAsState()
    val context = LocalContext.current

    fun getAntiQuitMessage(context: Context, progress: Int): String {
        val resId = context.resources.getIdentifier("antiquit_$progress", "string", context.packageName)
        if (resId != 0) return context.getString(resId)

        val fallback = listOf(
            99, 98, 97, 96, 93, 90, 85, 80, 75, 70, 65,
            60, 55, 50, 45, 40, 35, 30, 25, 20, 15,
            10, 9, 8, 7, 6, 5, 4, 3, 2, 1
        ).firstOrNull { progress >= it }?.let {
            val id = context.resources.getIdentifier("antiquit_$it", "string", context.packageName)
            if (id != 0) context.getString(id) else null
        }

        return fallback ?: "Stay strong. You are almost there."
    }

    var isPressed by remember { mutableStateOf(false) }
    var pressProgress by remember { mutableFloatStateOf(0f) }

    val animatedProgress by animateFloatAsState(
        targetValue = pressProgress,
        animationSpec = tween(durationMillis = 50),
        label = "pressProgress"
    )

    LaunchedEffect(isPressed) {
        if (isPressed) {
            val holdTime = 1500L
            val startTime = System.currentTimeMillis()
            while (isPressed) {
                val elapsed = System.currentTimeMillis() - startTime
                pressProgress = (elapsed / holdTime.toFloat()).coerceIn(0f, 1f)

                if (pressProgress >= 1f) {
                    VibrationHelper.vibrate(200)
                    viewModel.isQuestSkippedDialogVisible.value = false
                    viewModel.useItem(InventoryItem.QUEST_SKIPPER) {
                        viewModel.saveMarkedQuestToDb()
                    }
                    isPressed = false
                    pressProgress = 0f
                    break
                }
                delay(16)
            }
        } else {
            pressProgress = 0f
        }
    }

    if (isDialogVisible) {
        Dialog(onDismissRequest = {}) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = cs.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .padding(24.dp)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val message = if ((progress * 100).roundToInt() != 0) {
                        getAntiQuitMessage(context, progress.roundToInt())
                    } else {
                        "Are you sure you want to use a Quest Skipper before starting?"
                    }

                    Text(
                        text = message,
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface,
                        style = MaterialTheme.typography.titleMedium
                    )

                    Text(
                        text = "Quest Skippers left: ${viewModel.getInventoryItemCount(InventoryItem.QUEST_SKIPPER)}",
                        color = cs.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodySmall
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(cs.surfaceContainerHighest)
                                .pointerInput(Unit) {
                                    awaitEachGesture {
                                        awaitFirstDown()
                                        isPressed = true
                                        VibrationHelper.vibrate(50)
                                        waitForUpOrCancellation()
                                        isPressed = false
                                    }
                                },
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(animatedProgress)
                                    .fillMaxHeight()
                                    .background(cs.error.copy(alpha = 0.7f))
                            )
                            Text(
                                text = "Hold to Skip",
                                color = cs.onSurface,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }

                        TextButton(
                            onClick = {
                                VibrationHelper.vibrate(100)
                                viewModel.isQuestSkippedDialogVisible.value = false
                            }
                        ) {
                            Text("Cancel", color = cs.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}