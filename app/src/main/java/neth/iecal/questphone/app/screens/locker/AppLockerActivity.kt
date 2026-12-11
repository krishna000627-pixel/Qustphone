package neth.iecal.questphone.app.screens.locker

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import neth.iecal.questphone.core.locker.AppLockerManager

class AppLockerActivity : ComponentActivity() {

    companion object {
        const val EXTRA_PACKAGE = "locked_pkg"
        const val EXTRA_APP_NAME = "locked_app_name"

        fun launch(ctx: Context, pkg: String, appName: String) {
            val intent = Intent(ctx, AppLockerActivity::class.java).apply {
                putExtra(EXTRA_PACKAGE, pkg)
                putExtra(EXTRA_APP_NAME, appName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            ctx.startActivity(intent)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pkg = intent.getStringExtra(EXTRA_PACKAGE) ?: return finish()
        val appName = intent.getStringExtra(EXTRA_APP_NAME) ?: pkg

        setContent {
            val scheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()
            MaterialTheme(colorScheme = scheme) {
                AppLockerPinScreen(
                    appName = appName,
                    onCorrectPin = {
                        AppLockerManager.setLockerLaunch(applicationContext)
                        val launchIntent = packageManager.getLaunchIntentForPackage(pkg)
                        if (launchIntent != null) {
                            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            startActivity(launchIntent)
                        }
                        finish()
                    },
                    onDismiss = { finish() }
                )
            }
        }
    }
}

@Composable
fun AppLockerPinScreen(
    appName: String,
    onCorrectPin: () -> Unit,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    val correctPin = AppLockerManager.getPin(ctx)
    PinGateScreen(
        correctPin = correctPin,
        title = appName,
        onUnlocked = onCorrectPin,
        onCancel = onDismiss
    )
}
