package neth.iecal.questphone.app.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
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
    displayLarge = defaultTypography.displayLarge.copy(fontFamily = InterFont, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    displayMedium = defaultTypography.displayMedium.copy(fontFamily = InterFont, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
    displaySmall = defaultTypography.displaySmall.copy(fontFamily = InterFont, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
    headlineLarge = defaultTypography.headlineLarge.copy(fontFamily = InterFont, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
    headlineMedium = defaultTypography.headlineMedium.copy(fontFamily = InterFont, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
    headlineSmall = defaultTypography.headlineSmall.copy(fontFamily = InterFont, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
    titleLarge = defaultTypography.titleLarge.copy(fontFamily = InterFont, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
    titleMedium = defaultTypography.titleMedium.copy(fontFamily = InterFont, fontWeight = FontWeight.SemiBold),
    titleSmall = defaultTypography.titleSmall.copy(fontFamily = InterFont, fontWeight = FontWeight.SemiBold),
    bodyLarge = defaultTypography.bodyLarge.copy(fontFamily = InterFont),
    bodyMedium = defaultTypography.bodyMedium.copy(fontFamily = InterFont),
    bodySmall = defaultTypography.bodySmall.copy(fontFamily = InterFont),
    labelLarge = defaultTypography.labelLarge.copy(fontFamily = InterFont, fontWeight = FontWeight.SemiBold),
    labelMedium = defaultTypography.labelMedium.copy(fontFamily = InterFont, fontWeight = FontWeight.Medium),
    labelSmall = defaultTypography.labelSmall.copy(fontFamily = InterFont, fontWeight = FontWeight.Medium, letterSpacing = 0.4.sp),
)

fun typographyForTheme(customTheme: BaseTheme): Typography {
    // Use crisp Inter across standard/RPG themes (avoiding dated stock Android serif),
    // and JetBrains Mono for terminal/cyber themes.
    val displayFamily = if (customTheme.isMonoDisplay) JetBrainMono else InterFont
    val labelFamily = if (customTheme.isMonoDisplay) JetBrainMono else InterFont

    return Typography(
        displayLarge = defaultTypography.displayLarge.copy(fontFamily = displayFamily, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        displayMedium = defaultTypography.displayMedium.copy(fontFamily = displayFamily, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
        displaySmall = defaultTypography.displaySmall.copy(fontFamily = displayFamily, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
        headlineLarge = defaultTypography.headlineLarge.copy(fontFamily = displayFamily, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
        headlineMedium = defaultTypography.headlineMedium.copy(fontFamily = displayFamily, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
        headlineSmall = defaultTypography.headlineSmall.copy(fontFamily = displayFamily, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
        titleLarge = defaultTypography.titleLarge.copy(fontFamily = displayFamily, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
        titleMedium = defaultTypography.titleMedium.copy(fontFamily = displayFamily, fontWeight = FontWeight.SemiBold),
        titleSmall = defaultTypography.titleSmall.copy(fontFamily = displayFamily, fontWeight = FontWeight.SemiBold),
        bodyLarge = defaultTypography.bodyLarge.copy(fontFamily = InterFont),
        bodyMedium = defaultTypography.bodyMedium.copy(fontFamily = InterFont),
        bodySmall = defaultTypography.bodySmall.copy(fontFamily = InterFont),
        labelLarge = defaultTypography.labelLarge.copy(fontFamily = labelFamily, fontWeight = FontWeight.SemiBold),
        labelMedium = defaultTypography.labelMedium.copy(fontFamily = labelFamily, fontWeight = FontWeight.Medium),
        labelSmall = defaultTypography.labelSmall.copy(fontFamily = labelFamily, fontWeight = FontWeight.Medium, letterSpacing = 0.4.sp),
    )
}
