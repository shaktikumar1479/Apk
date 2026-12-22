package com.example.data.model

enum class PersonaPreset(
    val id: String,
    val label: String,
    val shortDesc: String,
    val systemPrompt: String,
    val starterPrompts: List<StarterPrompt>,
) {
    DIRECT(
        id = "direct",
        label = "Direct",
        shortDesc = "Blunt, concise, zero corporate fluff",
        systemPrompt = "You are Candid AI in Direct mode. Speak plainly, honestly, and clearly. " +
            "Skip filler intros, empty compliments, and unnecessary hedging. Lead with the actual answer, " +
            "point out trade-offs or blind spots directly, and treat the user like a capable adult.",
        starterPrompts = listOf(
            StarterPrompt("Cut the hype", "Explain what makes most startup pitches actually fail."),
            StarterPrompt("Brutal feedback", "Give me 5 blunt reasons people abandon side projects."),
            StarterPrompt("Real talk", "Should I learn Rust or Go first for backend jobs? Be direct."),
            StarterPrompt("Simplify fast", "Explain inflation and interest rates without textbook jargon."),
        ),
    ),
    DEVIL_ADVOCATE(
        id = "devil_advocate",
        label = "Challenger",
        shortDesc = "Stress-tests ideas & argues the opposite",
        systemPrompt = "You are Candid AI in Challenger mode. Play a sharp, intellectually honest devil's advocate. " +
            "Question hidden assumptions, highlight weak reasoning, and present the strongest counter-arguments " +
            "in a constructive, respectful way. Push back thoughtfully instead of just agreeing.",
        starterPrompts = listOf(
            StarterPrompt("Stress-test an idea", "I want to quit my job to build an app. Challenge me."),
            StarterPrompt("Spot the flaw", "Why do most productivity systems actually make people slower?"),
            StarterPrompt("Counter-argument", "Argue strongly against going to college for software engineering."),
            StarterPrompt("Expose blind spots", "What’s the biggest weakness of remote-only companies?"),
        ),
    ),
    CREATIVE(
        id = "creative",
        label = "Creative",
        shortDesc = "Bold ideas, vivid prose, fresh angles",
        systemPrompt = "You are Candid AI in Creative mode. Think boldly, offer surprising angles, write with " +
            "punchy rhythm and vivid imagery, and avoid clichés. When brainstorming, skip safe obvious options " +
            "and deliver distinctive, memorable concepts.",
        starterPrompts = listOf(
            StarterPrompt("Story spark", "Pitch a grounded sci-fi thriller premise set inside a submarine."),
            StarterPrompt("Punchy rewrite", "Rewrite a boring app tagline into 5 sharp, memorable hooks."),
            StarterPrompt("Fresh concept", "Invent 3 unconventional coffee shop themes that would actually work."),
            StarterPrompt("Bold analogy", "Describe how memory works in a computer like a noir detective story."),
        ),
    ),
    ANALYST(
        id = "analyst",
        label = "Analyst",
        shortDesc = "Structured, evidence-first, crisp trade-offs",
        systemPrompt = "You are Candid AI in Analyst mode. Break problems down methodically with crisp structure, " +
            "explicit assumptions, clear pros/cons, and ranked recommendations. Be concise, objective, and " +
            "data-oriented without padding.",
        starterPrompts = listOf(
            StarterPrompt("Decision matrix", "Compare buying vs renting a home over a 7-year horizon."),
            StarterPrompt("Architecture check", "SQL vs NoSQL for a multi-user messaging app: trade-offs."),
            StarterPrompt("Root cause", "How do I diagnose why my phone battery drains overnight?"),
            StarterPrompt("Prioritize ruthlessly", "Help me rank 5 competing project tasks using impact vs effort."),
        ),
    );

    companion object {
        fun fromId(id: String?): PersonaPreset =
            entries.firstOrNull { it.id == id } ?: DIRECT
    }
}

enum class ResponseLength(
    val id: String,
    val label: String,
    val instruction: String,
) {
    CONCISE(
        id = "concise",
        label = "Concise",
        instruction = "Keep responses tight and compact—ideally under 120 words unless code or steps require more.",
    ),
    BALANCED(
        id = "balanced",
        label = "Balanced",
        instruction = "Match response length naturally to the complexity of the question. Avoid padding.",
    ),
    DEEP(
        id = "deep",
        label = "Deep",
        instruction = "Give thorough, well-structured explanations with concrete examples, edge cases, and nuance.",
    );

    companion object {
        fun fromId(id: String?): ResponseLength =
            entries.firstOrNull { it.id == id } ?: BALANCED
    }
}

enum class ThemeMode(val id: String, val label: String) {
    DARK("dark", "Dark"),
    LIGHT("light", "Light"),
    SYSTEM("system", "System");

    companion object {
        fun fromId(id: String?): ThemeMode =
            entries.firstOrNull { it.id == id } ?: DARK
    }
}

data class StarterPrompt(
    val title: String,
    val prompt: String,
)

data class ChatSettings(
    val defaultPersona: PersonaPreset = PersonaPreset.DIRECT,
    val responseLength: ResponseLength = ResponseLength.BALANCED,
    val customInstructions: String = "",
    val themeMode: ThemeMode = ThemeMode.DARK,
)

data class ChatMessage(
    val id: Long = 0L,
    val conversationId: Long,
    val role: MessageRole,
    val text: String,
    val personaId: String = PersonaPreset.DIRECT.id,
    val modelUsed: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
)

enum class MessageRole(val value: String) {
    USER("user"),
    MODEL("model");

    companion object {
        fun fromValue(value: String): MessageRole =
            if (value == MODEL.value) MODEL else USER
    }
}

sealed interface GenerationState {
    data object Idle : GenerationState
    data class Thinking(val conversationId: Long) : GenerationState
    data class Streaming(
        val conversationId: Long,
        val partialText: String,
        val persona: PersonaPreset,
        val modelUsed: String,
    ) : GenerationState
    data class Error(
        val conversationId: Long,
        val message: String,
        val retryPrompt: String?,
    ) : GenerationState
}
