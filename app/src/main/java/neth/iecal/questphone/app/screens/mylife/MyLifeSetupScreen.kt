package neth.iecal.questphone.app.screens.mylife

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Compatibility color tokens referenced by MyLifeScreen
val ML_Parchment      = Color(0xFFF5E6C8)
val ML_ParchmentDark  = Color(0xFFE8D5A3)
val ML_InkBrown       = Color(0xFF2C1810)
val ML_InkMid         = Color(0xFF4A2C0A)
val ML_Gold           = Color(0xFFC09B40)
val ML_GoldLight      = Color(0xFFD4AF70)
val ML_Border         = Color(0xFF8B5E3C)
val ML_BorderLight    = Color(0xFFB08060)
val ML_Vermillion     = Color(0xFF8B1A1A)
val ML_SaffronDeep    = Color(0xFFB06820)
val ML_FadedInk       = Color(0xFF6B4C2A)
val ML_DividerColor   = Color(0xFFCCAA77)

@Composable
fun ScrollSurface(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(cs.background),
        content = content
    )
}

@Composable
fun ScrollDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    )
}

@Composable
fun ScrollCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cs.surfaceContainerLow,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.5f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}

private val setupSteps = listOf(
    "Who are you?",
    "Your roots",
    "Your spirit",
    "Your path",
    "Your essence"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MyLifeSetupScreen(onComplete: () -> Unit) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    var step by remember { mutableIntStateOf(0) }

    var name by remember { mutableStateOf("") }
    var fatherName by remember { mutableStateOf("") }
    var motherName by remember { mutableStateOf("") }
    var spiritualDescription by remember { mutableStateOf("") }
    var dharma by remember { mutableStateOf("") }
    var fiveYearGoal by remember { mutableStateOf("") }
    val traits = listOf("Determined", "Spiritual", "Intellectual", "Creative", "Empathetic", "Resilient")
    var selectedTrait by remember { mutableStateOf("") }

    ScrollSurface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(20.dp))

            Text(
                text = "My Life",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = cs.onBackground
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Personal Chronicle Setup",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant
            )

            Spacer(Modifier.height(20.dp))

            Text(
                text = "Step ${step + 1} of ${setupSteps.size} · ${setupSteps[step]}",
                style = MaterialTheme.typography.labelMedium,
                color = cs.primary,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { (step + 1f) / setupSteps.size },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = cs.primary,
                trackColor = cs.surfaceContainerHighest
            )
            Spacer(Modifier.height(20.dp))

            AnimatedContent(
                targetState = step,
                transitionSpec = { slideInHorizontally { it } togetherWith slideOutHorizontally { -it } },
                label = "setup_step"
            ) { currentStep ->
                when (currentStep) {
                    0 -> SetupStepCard(
                        prompt = "What is your name?",
                        sub = "Your primary identity in this record."
                    ) {
                        ScrollTextField(value = name, onValueChange = { name = it }, label = "Your name")
                    }

                    1 -> SetupStepCard(
                        prompt = "From whom did you come?",
                        sub = "Record your family roots."
                    ) {
                        ScrollTextField(value = fatherName, onValueChange = { fatherName = it }, label = "Father's name")
                        Spacer(Modifier.height(10.dp))
                        ScrollTextField(value = motherName, onValueChange = { motherName = it }, label = "Mother's name")
                    }

                    2 -> SetupStepCard(
                        prompt = "Spiritual & Philosophical Outlook",
                        sub = "Describe your personal values, faith, or guiding philosophy."
                    ) {
                        ScrollTextField(
                            value = spiritualDescription,
                            onValueChange = { spiritualDescription = it },
                            label = "Your guiding philosophy",
                            maxLines = 4
                        )
                    }

                    3 -> SetupStepCard(
                        prompt = "What is your purpose?",
                        sub = "Define your long-term mission and 5-year vision."
                    ) {
                        ScrollTextField(
                            value = dharma,
                            onValueChange = { dharma = it },
                            label = "Core mission / purpose",
                            maxLines = 3
                        )
                        Spacer(Modifier.height(12.dp))
                        ScrollTextField(
                            value = fiveYearGoal,
                            onValueChange = { fiveYearGoal = it },
                            label = "5-year vision",
                            maxLines = 3
                        )
                    }

                    4 -> SetupStepCard(
                        prompt = "What defines you most?",
                        sub = "Choose the trait that best describes your inner drive."
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            traits.forEach { trait ->
                                val selected = selectedTrait == trait
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedTrait = trait },
                                    label = { Text(trait) }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            val canProceed = when (step) {
                0 -> name.isNotBlank()
                1 -> fatherName.isNotBlank() || motherName.isNotBlank()
                4 -> selectedTrait.isNotBlank()
                else -> true
            }
            val isLast = step == setupSteps.lastIndex

            Button(
                onClick = {
                    if (isLast) {
                        MyLifeStorage.saveProfile(
                            ctx,
                            MyLifeProfile(
                                name = name.trim(),
                                dharma = dharma.trim(),
                                fatherName = fatherName.trim(),
                                motherName = motherName.trim(),
                                dominantTrait = selectedTrait,
                                spiritualDescription = spiritualDescription.trim(),
                                fiveYearGoal = fiveYearGoal.trim(),
                                setupComplete = true
                            )
                        )
                        onComplete()
                    } else {
                        step++
                    }
                },
                enabled = canProceed,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text(
                    text = if (isLast) "Finish Setup" else "Continue",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (step > 0) {
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { step-- }) {
                    Text("Back", color = cs.onSurfaceVariant)
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SetupStepCard(prompt: String, sub: String, content: @Composable ColumnScope.() -> Unit) {
    val cs = MaterialTheme.colorScheme
    ScrollCard {
        Text(
            text = prompt,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = cs.onSurface
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = sub,
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))
        content()
    }
}

@Composable
fun ScrollTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    maxLines: Int = 1
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        maxLines = maxLines,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    )
}
