package app.magnet.chat.ui.chat

/** Explicit presentation requests, not extra model permissions. */
object VisualCommands {
    private val instructions = mapOf(
        "/svg" to "Create a polished, scalable static SVG using a complete aether-svg fenced block. Include viewBox, labels and theme-aware styling. Render it inline, not just as source.",
        "/design" to "Create a mobile-first Android UI concept as a self-contained aether-html visual, with a realistic phone frame, status bar, navigation and working local interactions where relevant. Include light/dark or screen switching only if useful. This is a design preview, not a built APK.",
        "/interactive" to "Create a working, self-contained interactive aether-html preview, with accessible controls, local state and immediate results. Use the existing Aether theme tokens and no external network or native APIs.",
        "/diagram" to "Explain the requested system with a clear aether-svg diagram with labelled nodes, readable arrows and a viewBox. Add a short explanation if useful.",
        "/chart" to "Create an appropriate interactive native aether-ui chart or a self-contained aether-html chart. Use supplied or verified data only; clearly label illustrative data. Include units and readable labels."
    )
    fun instruction(command: String): String? = instructions[command.lowercase()]
}
