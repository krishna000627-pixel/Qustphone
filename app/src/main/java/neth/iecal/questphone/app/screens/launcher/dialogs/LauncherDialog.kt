package neth.iecal.questphone.app.screens.launcher.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import neth.iecal.questphone.app.navigation.LauncherDialogRoutes

@Composable
fun LauncherDialog(
    coins: Int = 0,
    onDismiss: () -> Unit,
    pkgName: String = "",
    rootNavController: NavController?,
    minutesPerFiveCoins: Int = 0,
    unlockApp: (Int) -> Unit = {},
    startDestination: String,
    remainingFreePasses: Int = 0,
    onFreePassUsed: () -> Unit = {},
    areHardLockQuestsPresent: Boolean = false
) {
    val navController = rememberNavController()
    val scrim = MaterialTheme.colorScheme.scrim

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrim.copy(alpha = 0.65f)),
            contentAlignment = Alignment.Center
        ) {
            NavHost(
                navController = navController,
                startDestination = startDestination
            ) {
                composable(LauncherDialogRoutes.ShowAllQuest.route) {
                    AllQuestsDialog(
                        rootNavController = rootNavController,
                        onDismiss = onDismiss,
                        showOnlyHardLockedQuests = areHardLockQuestsPresent
                    )
                }
                composable(LauncherDialogRoutes.FreePassInfo.route) {
                    FreePassInfo(
                        onShowAllQuests = { navController.navigate(LauncherDialogRoutes.ShowAllQuest.route) },
                        pkgName = pkgName,
                        onDismiss = onDismiss,
                        remainingFreePassesToday = remainingFreePasses,
                        onFreePassUsed = onFreePassUsed,
                    )
                }
                composable(LauncherDialogRoutes.MakeAChoice.route) {
                    MakeAChoice(
                        onQuestClick = { navController.navigate(LauncherDialogRoutes.ShowAllQuest.route) },
                        onFreePassClick = { navController.navigate(LauncherDialogRoutes.FreePassInfo.route) }
                    )
                }
                composable(LauncherDialogRoutes.LowCoins.route) {
                    LowCoinsDialog(coins, pkgName, navController)
                }
                composable(LauncherDialogRoutes.UnlockAppDialog.route) {
                    UnlockAppDialog(coins, onDismiss, unlockApp, pkgName, minutesPerFiveCoins)
                }
            }
        }
    }
}
