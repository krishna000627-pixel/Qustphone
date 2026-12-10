package neth.iecal.questphone.app.theme.customThemes

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import neth.iecal.questphone.app.theme.data.CustomColor

data class ThemeLabels(
    val customize: String = "Customize",
    val ascension: String = "Ascension Hall",
    val store: String = "Store",
    val addQuest: String = "Add Quest",
    val profile: String = "Profile",
    val analytics: String = "Quest Analytics",
    val focus: String = "Focus Timer",
    val settings: String = "Settings",
    val questsHeader: String = "Active Quests",
    val currency: String = "Coins"
)

interface BaseTheme {
    fun getRootColorScheme(): ColorScheme
    fun getExtraColorScheme(): CustomColor
    @Composable fun ThemeObjects(innerPadding: PaddingValues)
    @Composable fun DeepFocusThemeObjects(innerPadding: PaddingValues, progres: Float, uniqueIdentifier: String) {}
    val name: String
    val price: Int
        get() = 50
    val description: String
    val expandQuestsText: String
        get() = "View More"
    val docLink: String?
        get() = null
    val labels: ThemeLabels
        get() = ThemeLabels()
    val isSerifDisplay: Boolean
        get() = false
    val isMonoDisplay: Boolean
        get() = false
    val useCitadelBanner: Boolean
        get() = false
}
