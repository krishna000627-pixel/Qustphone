package neth.iecal.questphone.app.screens.launcher.dialogs

import android.graphics.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import androidx.navigation.NavController
import neth.iecal.questphone.app.navigation.LauncherDialogRoutes
import neth.iecal.questphone.app.screens.etc.SettingsBadge

@Composable
fun LowCoinsDialog(
    coins: Int,
    pkgName: String,
    navController: NavController
) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val appIconDrawable = context.packageManager.getApplicationIcon(pkgName)
    val bitmap = remember(appIconDrawable) {
        val bitmap = createBitmap(
            appIconDrawable.intrinsicWidth.coerceAtLeast(1),
            appIconDrawable.intrinsicHeight.coerceAtLeast(1)
        )
        val canvas = Canvas(bitmap)
        appIconDrawable.setBounds(0, 0, canvas.width, canvas.height)
        appIconDrawable.draw(canvas)
        bitmap.asImageBitmap()
    }
    val appName = remember(pkgName) {
        runCatching {
            context.packageManager.getApplicationInfo(pkgName, 0)
                .loadLabel(context.packageManager).toString()
        }.getOrDefault(pkgName)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        shape = RoundedCornerShape(24.dp),
        color = cs.surfaceContainerHigh,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                bitmap = bitmap,
                contentDescription = appName,
                modifier = Modifier.size(64.dp)
            )
            SettingsBadge(text = "Balance: $coins GC", color = cs.error)
            Text(
                text = "Not Enough Coins",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = cs.onSurface
            )
            Text(
                text = "Complete a quest to earn coins before unlocking $appName.",
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = { navController.navigate(LauncherDialogRoutes.ShowAllQuest.route) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Start a Quest", fontWeight = FontWeight.SemiBold)
            }
            TextButton(
                onClick = { navController.navigate(LauncherDialogRoutes.MakeAChoice.route) }
            ) {
                Text("Use Free Pass Instead", color = cs.onSurfaceVariant)
            }
        }
    }
}