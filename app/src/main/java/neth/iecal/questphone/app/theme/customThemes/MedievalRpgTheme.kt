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
    override val description: String = "Obsidian stone, burnished gold, crimson seals, and dark citadel fantasy identity."
    override val expandQuestsText: String = "Unroll All Scrolls"
    override val isSerifDisplay: Boolean = true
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
        primary = Color(0xFFD4A853),
        onPrimary = Color(0xFF1A1205),
        primaryContainer = Color(0xFF332612),
        onPrimaryContainer = Color(0xFFF5DFB0),
        secondary = Color(0xFFB53C3C),
        onSecondary = Color(0xFFFFEDE8),
        secondaryContainer = Color(0xFF381616),
        onSecondaryContainer = Color(0xFFFFDAD6),
        tertiary = Color(0xFF6B8E6E),
        onTertiary = Color(0xFF0E1A10),
        background = Color(0xFF0E0C0A),
        onBackground = Color(0xFFF3EAD8),
        surface = Color(0xFF181411),
        onSurface = Color(0xFFF3EAD8),
        surfaceVariant = Color(0xFF231D17),
        onSurfaceVariant = Color(0xFFA69982),
        outline = Color(0xFF4A3D2A),
        error = Color(0xFFD9534F),
        onError = Color(0xFF1F0908)
    )

    override fun getExtraColorScheme(): CustomColor = CustomColor(
        toolBoxContainer = Color(0xFF1B1612),
        dialogText = Color(0xFFF3EAD8),
        heatMapCells = Color(0xFFD4A853)
    )

    @Composable
    override fun ThemeObjects(innerPadding: PaddingValues) {
        // Subtle warm torchlight vignette at top-left so Home feels like an obsidian sanctum
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0x26D4A853),
                        Color(0x0FB53C3C),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.18f, size.height * 0.14f),
                    radius = size.maxDimension * 0.65f
                )
            )
        }
    }
}
