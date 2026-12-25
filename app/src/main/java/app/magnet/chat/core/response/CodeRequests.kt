package app.magnet.chat.core.response

/** Expanded only in Code mode, using the existing agent, workspace and permission rules. */
internal object CodeRequests {
    private val tasks = mapOf(
        "/debug" to "Reproduce the reported issue with a minimal safe check. Trace the first failing step to its source. Add a regression test when feasible, implement a focused fix and rerun the failing check.",
        "/tests" to "Identify the project test runner and follow nearby conventions. Add focused behavioral tests for normal, boundary and failure cases. Keep production code unchanged and explain any unexpected failures.",
        "/refactor" to "Identify the smallest useful simplification. Check existing behavior before editing, preserve public contracts and compare the same checks after refactoring. Avoid unrelated formatting.",
        "/explain" to "Read only. Trace the relevant code from entry point to observable effect. Cite actual files and symbols, show one example and identify a likely edge case. Do not edit files or execute project code.",
        "/implement" to "Build the requested change end to end using existing project conventions. Trace the entry point, integrate with real data, handle loading, empty and failure states where relevant, and verify the main path and one edge case.",
        "/check" to "Inspect the project scripts and CI definition. Run the smallest relevant existing build, test or lint commands. Avoid deployments, uploads, changes to source, dependencies and snapshots. Report exact commands and their outcomes. If a check fails, identify the first actionable error and explain how to reproduce it.",
    )
    val commands: Set<String> get() = tasks.keys

    private val prefixes = tasks.mapValues { (command, task) ->
        buildString {
            appendLine(task)
            appendLine("Respect project instructions and preserve user changes. Do not commit or publish.")
            appendLine("If the target is unclear from the request and context, ask before editing.")
            if (command != "/explain") appendLine("Run relevant safe checks if possible. Report changed files, actual results and anything unverified.")
            append("User request: ")
        }
    }

    private const val DEFAULT_TARGET = "Use the current task context."

    fun prompt(command: String, argument: String): String? =
        prefixes[command]?.let { it + argument.ifBlank { DEFAULT_TARGET } }

    // Only collapse complete built-in prompts, retaining multiline input and file blocks verbatim.
    private fun match(text: String) = prefixes.entries.firstOrNull { text.startsWith(it.value) }

    fun commandOf(text: String): String? = match(text)?.key

    fun visibleText(text: String): String {
        val (command, prefix) = match(text) ?: return text
        val body = text.substring(prefix.length)
        return when {
            body == DEFAULT_TARGET -> command
            body.startsWith("$DEFAULT_TARGET\n\n[Attached file:") -> command + body.removePrefix(DEFAULT_TARGET)
            else -> "$command $body"
        }
    }

    fun edit(edited: String, original: String): String {
        if (match(original) == null) return edited
        val command = edited.takeWhile { !it.isWhitespace() }
        return prompt(command.lowercase(), edited.drop(command.length).trimStart()) ?: edited
    }
}
