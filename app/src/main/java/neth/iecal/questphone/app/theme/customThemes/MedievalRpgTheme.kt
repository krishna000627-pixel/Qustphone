package neth.iecal.questphone.app.theme.customThemes

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import neth.iecal.questphone.app.theme.data.CustomColor

class MedievalRpgTheme : BaseTheme {
    override val name: String = "Medieval RPG"
    override val price: Int = 0
    override val description: String = "Obsidian stone, burnished gold, crimson seals, and crisp citadel contrast."
    override val expandQuestsText: String = "View All Scrolls"
    override val isSerifDisplay: Boolean = false
    override val useCitadelBanner: Boolean = true

    override val labels: ThemeLabels = ThemeLabels(
        customize = "Heraldry",
        ascension = "Citadel",
        store = "Grand Bazaar",
        addQuest = "Inscribe Scroll",
        profile = "Knight Crest",
        analytics = "Chronicle",
        focus = "Sands of Focus",
        settings = "The Forge",
        questsHeader = "Active Scrolls",
        currency = "Gold"
    )

    override fun getRootColorScheme(): ColorScheme = darkColorScheme(
        primary = Color(0xFFE0B45A),
        onPrimary = Color(0xFF171104),
        primaryContainer = Color(0xFF2E2311),
        onPrimaryContainer = Color(0xFFF7E4B9),
        secondary = Color(0xFFC94A4A),
        onSecondary = Color(0xFFFFF0EC),
        secondaryContainer = Color(0xFF361515),
        onSecondaryContainer = Color(0xFFFFDAD6),
        tertiary = Color(0xFF6DA67A),
        onTertiary = Color(0xFF0C1A10),
        background = Color(0xFF0B0A09),
        onBackground = Color(0xFFF5EFE6),
        surface = Color(0xFF151311),
        onSurface = Color(0xFFF5EFE6),
        surfaceVariant = Color(0xFF211E1A),
        onSurfaceVariant = Color(0xFFB5AA9A),
        outline = Color(0xFF473C2D),
        error = Color(0xFFE05A55),
        onError = Color(0xFF1F0908)
    )

    override fun getExtraColorScheme(): CustomColor = CustomColor(
        toolBoxContainer = Color(0xFF181512),
        dialogText = Color(0xFFF5EFE6),
        heatMapCells = Color(0xFFE0B45A)
    )

    @Composable
    override fun ThemeObjects(innerPadding: PaddingValues) {
        // Subtle, clean obsidian top vignette without muddying the background or heatmap
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0x12E0B45A),
                        Color(0x06C94A4A),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.2f, size.height * 0.1f),
                    radius = size.maxDimension * 0.55f
                )
            )
        }
    }
}
