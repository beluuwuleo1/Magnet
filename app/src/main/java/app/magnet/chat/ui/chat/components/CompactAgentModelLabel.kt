package app.magnet.chat.ui.chat.components

/** Display only: the provider still receives its original model ID. */
private val miniMaxModel = Regex("^minimax[-_ ]?m(\\d+(?:\\.\\d+)?)(?:$|[-_.+ ].*)", RegexOption.IGNORE_CASE)

internal fun compactAgentModelLabel(label: String): String {
    val name = label.substringAfterLast('/').trim()
    return miniMaxModel.matchEntire(name)?.let { "M${it.groupValues[1]}" } ?: name
}
