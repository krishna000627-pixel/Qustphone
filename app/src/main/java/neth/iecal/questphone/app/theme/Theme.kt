package neth.iecal.questphone.app.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import neth.iecal.questphone.app.theme.customThemes.BaseTheme
import neth.iecal.questphone.app.theme.customThemes.MedievalRpgTheme
import neth.iecal.questphone.app.theme.customThemes.PitchBlackTheme

val medievalRpgTheme = MedievalRpgTheme()
val pitchBlackTheme = PitchBlackTheme()
val LocalCustomTheme = staticCompositionLocalOf<BaseTheme> { medievalRpgTheme }

@Composable
fun LauncherTheme(
    customTheme: BaseTheme,
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val themeTypography = remember(customTheme) { typographyForTheme(customTheme) }
    CompositionLocalProvider(
        LocalCustomTheme provides customTheme,
    ) {
        MaterialTheme(
            colorScheme = customTheme.getRootColorScheme(),
            typography = themeTypography,
            content = content
        )
    }
}
