package neth.iecal.questphone.app.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import neth.iecal.questphone.R
import neth.iecal.questphone.app.theme.customThemes.BaseTheme

val defaultTypography = Typography()

val InterFont = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_black, FontWeight.Black),
    Font(R.font.inter_extra_light, FontWeight.ExtraLight),
    Font(R.font.inter_bold, FontWeight.Bold),
)

val JetBrainMono = FontFamily(
    Font(R.font.jetbrains_mono_extra_light, FontWeight.ExtraLight)
)

val customTypography = Typography(
    displayLarge = defaultTypography.displayLarge.copy(fontFamily = InterFont),
    displayMedium = defaultTypography.displayMedium.copy(fontFamily = InterFont),
    displaySmall = defaultTypography.displaySmall.copy(fontFamily = InterFont),
    headlineLarge = defaultTypography.headlineLarge.copy(fontFamily = InterFont, fontWeight = FontWeight.Black),
    headlineMedium = defaultTypography.headlineMedium.copy(fontFamily = InterFont),
    headlineSmall = defaultTypography.headlineSmall.copy(fontFamily = InterFont),
    titleLarge = defaultTypography.titleLarge.copy(fontFamily = InterFont),
    titleMedium = defaultTypography.titleMedium.copy(fontFamily = InterFont),
    titleSmall = defaultTypography.titleSmall.copy(fontFamily = InterFont),
    bodyLarge = defaultTypography.bodyLarge.copy(fontFamily = InterFont),
    bodyMedium = defaultTypography.bodyMedium.copy(fontFamily = InterFont),
    bodySmall = defaultTypography.bodySmall.copy(fontFamily = InterFont),
    labelLarge = defaultTypography.labelLarge.copy(fontFamily = InterFont),
    labelMedium = defaultTypography.labelMedium.copy(fontFamily = InterFont),
    labelSmall = defaultTypography.labelSmall.copy(fontFamily = InterFont),
)

fun typographyForTheme(customTheme: BaseTheme): Typography {
    val displayFamily = when {
        customTheme.isSerifDisplay -> FontFamily.Serif
        customTheme.isMonoDisplay -> JetBrainMono
        else -> InterFont
    }
    val labelFamily = if (customTheme.isMonoDisplay) JetBrainMono else InterFont

    return Typography(
        displayLarge = defaultTypography.displayLarge.copy(fontFamily = displayFamily),
        displayMedium = defaultTypography.displayMedium.copy(fontFamily = displayFamily),
        displaySmall = defaultTypography.displaySmall.copy(fontFamily = displayFamily),
        headlineLarge = defaultTypography.headlineLarge.copy(fontFamily = displayFamily, fontWeight = FontWeight.Black),
        headlineMedium = defaultTypography.headlineMedium.copy(fontFamily = displayFamily, fontWeight = FontWeight.Bold),
        headlineSmall = defaultTypography.headlineSmall.copy(fontFamily = displayFamily, fontWeight = FontWeight.Bold),
        titleLarge = defaultTypography.titleLarge.copy(fontFamily = displayFamily, fontWeight = FontWeight.Bold),
        titleMedium = defaultTypography.titleMedium.copy(fontFamily = displayFamily, fontWeight = FontWeight.SemiBold),
        titleSmall = defaultTypography.titleSmall.copy(fontFamily = displayFamily, fontWeight = FontWeight.SemiBold),
        bodyLarge = defaultTypography.bodyLarge.copy(fontFamily = InterFont),
        bodyMedium = defaultTypography.bodyMedium.copy(fontFamily = InterFont),
        bodySmall = defaultTypography.bodySmall.copy(fontFamily = InterFont),
        labelLarge = defaultTypography.labelLarge.copy(fontFamily = labelFamily),
        labelMedium = defaultTypography.labelMedium.copy(fontFamily = labelFamily),
        labelSmall = defaultTypography.labelSmall.copy(fontFamily = labelFamily),
    )
}
