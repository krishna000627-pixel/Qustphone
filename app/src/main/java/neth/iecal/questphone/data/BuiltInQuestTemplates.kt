package neth.iecal.questphone.data

import nethical.questphone.data.BaseIntegrationId
import nethical.questphone.data.DayOfWeek
import nethical.questphone.data.quest.focus.DeepFocus
import nethical.questphone.data.quest.focus.FocusTimeConfig

/**
 * 32 built-in offline quest templates for QuestPhone, matched 1:1 in count and topics
 * with QuestBlock's 32 starter quest templates (Physics, Chemistry, Maths, Boards, Focus, Habits).
 */
object BuiltInQuestTemplates {

    private data class Spec(
        val id: String,
        val title: String,
        val description: String,
        val category: String,
        val color: String,
        val reward: Int,
        val durationMin: Int,
        val integration: IntegrationId = IntegrationId.SWIFT_MARK,
        val isFeatured: Boolean = true,
    )

    private val SPECS: List<Spec> = listOf(
        // Physics (6)
        Spec("qb_phy_1", "Units & dimensions: learn the 7 base units", "Physics basics · 20 min", "Physics", "#3B82F6", 5, 20),
        Spec("qb_phy_2", "Kinematics: 3 formulas + 10 easy questions", "Physics · 30 min", "Physics", "#3B82F6", 5, 30),
        Spec("qb_phy_3", "Read NCERT Electrostatics, note 5 key points", "Physics (Boards) · 30 min", "Physics", "#3B82F6", 5, 30),
        Spec("qb_phy_4", "Current Electricity: solve 15 circuit numericals", "Physics (JEE + Boards) · 35 min", "Physics", "#2563EB", 10, 35),
        Spec("qb_phy_5", "Optics: draw 5 ray diagrams + mirror formula drill", "Physics · 30 min", "Physics", "#2563EB", 10, 30),
        Spec("qb_phy_6", "Modern Physics: revise photoelectric & nuclear formulas", "Physics · 25 min", "Physics", "#3B82F6", 5, 25),

        // Chemistry (6)
        Spec("qb_chem_1", "Mole concept: understand it, solve 10 problems", "Chemistry basics · 30 min", "Chemistry", "#10B981", 5, 30),
        Spec("qb_chem_2", "Periodic table: write the 3 main trends", "Chemistry · 20 min", "Chemistry", "#10B981", 5, 20),
        Spec("qb_chem_3", "NCERT Chemistry: read one chapter, highlight 5 lines", "Chemistry (Boards) · 30 min", "Chemistry", "#10B981", 5, 30),
        Spec("qb_chem_4", "Organic Chemistry: revise 10 named reactions + mechanisms", "Chemistry (JEE + Boards) · 30 min", "Chemistry", "#059669", 10, 30),
        Spec("qb_chem_5", "Chemical Kinetics: derive rate laws + 10 numericals", "Chemistry · 30 min", "Chemistry", "#059669", 10, 30),
        Spec("qb_chem_6", "Coordination Compounds: IUPAC naming drill (15 compounds)", "Chemistry · 25 min", "Chemistry", "#10B981", 5, 25),

        // Maths (6)
        Spec("qb_math_1", "Quadratic equations: 15 basic problems", "Maths basics · 30 min", "Maths", "#8B5CF6", 5, 30),
        Spec("qb_math_2", "Trigonometry: write all identities on one sheet", "Maths · 20 min", "Maths", "#8B5CF6", 5, 20),
        Spec("qb_math_3", "Functions & graphs: draw 5 basic graphs", "Maths · 25 min", "Maths", "#8B5CF6", 5, 25),
        Spec("qb_math_4", "Limits: read the idea, solve 10 easy ones", "Maths · 30 min", "Maths", "#8B5CF6", 5, 30),
        Spec("qb_math_5", "Calculus: solve 15 differentiation & integration problems", "Maths (JEE + Boards) · 40 min", "Maths", "#7C3AED", 10, 40),
        Spec("qb_math_6", "Vectors & 3D Geometry: 12 board + JEE practice questions", "Maths · 35 min", "Maths", "#7C3AED", 10, 35),

        // Boards (5)
        Spec("qb_brd_1", "Write a 150-word letter or essay", "English (Boards) · 20 min", "Boards", "#F59E0B", 5, 20),
        Spec("qb_brd_2", "Solve one section of a previous-year board paper", "Boards · 45 min", "Boards", "#D97706", 10, 45),
        Spec("qb_brd_3", "NCERT back exercises: complete 10 questions cleanly", "Boards · 35 min", "Boards", "#F59E0B", 5, 35),
        Spec("qb_brd_4", "English literature: summarize one chapter in 10 bullet points", "English (Boards) · 20 min", "Boards", "#F59E0B", 5, 20),
        Spec("qb_brd_5", "Full timed mock section: 60 min strict exam simulation", "Boards + JEE · 60 min", "Boards", "#B45309", 15, 60, IntegrationId.DEEP_FOCUS),

        // Focus (5)
        Spec("qb_foc_1", "Deep Focus sprint: 25 min phone-free study block", "Deep Focus · 25 min", "Focus", "#EF4444", 5, 25, IntegrationId.DEEP_FOCUS),
        Spec("qb_foc_2", "Pomodoro double block: 50 min deep work session", "Deep Focus · 50 min", "Focus", "#DC2626", 10, 50, IntegrationId.DEEP_FOCUS),
        Spec("qb_foc_3", "Do 20 mixed basic questions (PCM)", "JEE warm-up · 30 min", "Focus", "#EF4444", 5, 30, IntegrationId.DEEP_FOCUS),
        Spec("qb_foc_4", "Morning zero-distraction study hour", "Deep Focus · 60 min", "Focus", "#B91C1C", 15, 60, IntegrationId.DEEP_FOCUS),
        Spec("qb_foc_5", "Evening mistake-notebook review: fix 10 wrong questions", "Deep Focus · 25 min", "Focus", "#EF4444", 5, 25, IntegrationId.DEEP_FOCUS),

        // Habits (4)
        Spec("qb_hab_1", "Formula notebook: write 10 formulas", "Any subject · 15 min", "Habits", "#06B6D4", 5, 15),
        Spec("qb_hab_2", "Revise yesterday's notes, no new topic", "Any subject · 15 min", "Habits", "#06B6D4", 5, 15),
        Spec("qb_hab_3", "Make a simple weekly study plan", "Planning · 15 min", "Habits", "#06B6D4", 5, 15),
        Spec("qb_hab_4", "Daily workout or 20-minute brisk walk", "Health & energy · 20 min", "Habits", "#14B8A6", 5, 20),
    )

    val templates: List<Template> = SPECS.map { s ->
        Template(
            name = s.title,
            description = s.description,
            requirements = "none",
            color = s.color,
            integration = s.integration,
            category = s.category,
            id = s.id,
            isFeatured = s.isFeatured,
        )
    }

    fun getContent(id: String): TemplateContent? {
        val s = SPECS.firstOrNull { it.id == id } ?: return null
        val isFocus = s.integration == IntegrationId.DEEP_FOCUS
        val baseIntegration = if (isFocus) BaseIntegrationId.DEEP_FOCUS else BaseIntegrationId.SWIFT_MARK
        val categoryColor = runCatching {
            android.graphics.Color.parseColor(s.color).toLong() and 0xFFFFFFFFL
        }.getOrDefault(0xFF00BCD4L)

        val focusCfg = FocusTimeConfig(
            initialTime = s.durationMin.toString(),
            finalTime = maxOf(1, (s.durationMin + 30) / 60).toString(),
            incrementTime = "5",
            initialUnit = "m",
            finalUnit = "h",
            incrementUnit = "m",
        )

        val bodyText = if (isFocus) {
            "I, #{userName}, commit to \"${s.title}\" (${s.description}).\n\n" +
                "I will complete this Deep Focus session for #{initialFocusGoal} minutes on #{selected_days} " +
                "between #{time_range}, keeping only #{unrestrictedApps} accessible, until #{auto_destruct}."
        } else {
            "I, #{userName}, commit to \"${s.title}\" (${s.description}).\n\n" +
                "I will complete this quest on #{selected_days} between #{time_range} until #{auto_destruct}."
        }

        return TemplateContent(
            content = bodyText,
            requirements = "none",
            basicQuest = CommonQuestInfo(
                title = s.title,
                reward = s.reward,
                integration_id = baseIntegration,
                selected_days = DayOfWeek.entries.toSet(),
                instructions = s.description,
                category = s.category,
                categoryColor = categoryColor,
            ),
            questExtra = AllQuestsWrapper(
                DeepFocus = DeepFocus(
                    focusTimeConfig = focusCfg,
                    nextFocusDurationInMillis = focusCfg.initialTimeInMs,
                )
            ),
        )
    }

    fun defaultVariableOverrides(id: String): Map<String, String> {
        val s = SPECS.firstOrNull { it.id == id } ?: return emptyMap()
        return if (s.integration == IntegrationId.DEEP_FOCUS) {
            mapOf(
                VariableName.initialFocusGoal.name to s.durationMin.toString(),
                VariableName.incrementFocusGoalBy.name to "5",
                VariableName.finalFocusGoal.name to maxOf(1, (s.durationMin + 30) / 60).toString(),
            )
        } else {
            emptyMap()
        }
    }
}
