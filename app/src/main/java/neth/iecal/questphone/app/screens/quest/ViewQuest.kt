package neth.iecal.questphone.app.screens.quest

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import kotlinx.coroutines.launch
import neth.iecal.questphone.app.navigation.RootRoute
import neth.iecal.questphone.backed.repositories.QuestRepository
import neth.iecal.questphone.core.utils.managers.QuestHelper
import neth.iecal.questphone.data.CommonQuestInfo
import neth.iecal.questphone.data.toAdv

@Composable
fun ViewQuest(
    navController: NavHostController,
    questRepository: QuestRepository,
    id: String
) {
    val showDestroyQuestDialog = remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var commonQuestInfo by remember { mutableStateOf<CommonQuestInfo?>(null) }

    LaunchedEffect(Unit) {
        commonQuestInfo = questRepository.getQuestById(id)
    }

    Surface(color = MaterialTheme.colorScheme.background) {
        if (commonQuestInfo != null) {
            if (QuestHelper.Companion.isNeedAutoDestruction(commonQuestInfo!!)) {
                showDestroyQuestDialog.value = true
            } else {
                commonQuestInfo!!.integration_id.toAdv().viewScreen.invoke(commonQuestInfo!!)
            }
            if (showDestroyQuestDialog.value) {
                DestroyQuestDialog {
                    commonQuestInfo!!.is_destroyed = true
                    commonQuestInfo!!.synced = false
                    commonQuestInfo!!.last_updated = System.currentTimeMillis()
                    scope.launch {
                        questRepository.upsertQuest(commonQuestInfo!!)
                    }
                    navController.navigate(RootRoute.HomeScreen.route) {
                        popUpTo(RootRoute.ViewQuest.route) { inclusive = true }
                    }
                }
            }
        }
    }
}

@Composable
private fun DestroyQuestDialog(onDismiss: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cs.surfaceContainerHigh,
        title = {
            Text(
                text = "Quest Expired",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = cs.onSurface
            )
        },
        text = {
            Text(
                text = "This quest has reached its auto-destroy date and has been retired.",
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
                textAlign = TextAlign.Start
            )
        },
        confirmButton = {
            Button(onClick = onDismiss, shape = RoundedCornerShape(10.dp)) {
                Text("Close")
            }
        }
    )
}