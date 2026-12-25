package app.magnet.chat.agent

import app.magnet.chat.core.ChatMessage
import app.magnet.chat.core.Role
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

internal enum class CheckStatus { PASSED, FAILED, UNKNOWN, STALE }
internal data class VerificationCheck(
    val command: String,
    val status: CheckStatus,
    val diagnostic: String? = null,
)

internal object VerificationEvidence {
    private val unsafeSyntax = Regex("""[|;`\n\r<>]|\$\(|(?<!&)&(?!&)""")
    private val words = Regex("""\s+""")
    private val quotedName = Regex("""['"]([A-Za-z0-9:_-]+)['"]""")
    private val gradleTask = Regex("""(?:^|:)(?:test\w*|check\w*|lint\w*|build|assemble\w*|connected\w*Test|verify\w*|bundle(?:Debug|Release))$""",
        RegexOption.IGNORE_CASE)
    private val scriptTask = Regex("""(?:test|check|lint|build|verify|typecheck|type-check|tsc)(?::[\w-]+)*""")
    private val diagnosticLine = Regex("""(?i)(?:\berror\b|\bfailed\b|exception|assertion|^e: |^FAIL[: ])""")

    /** Recognize the task position. A package named "test" in an install command is not a test. */
    internal fun isCheck(command: String): Boolean {
        if (unsafeSyntax.containsMatchIn(command)) return false
        val chain = command.split("&&").map { it.trim() }
        if (chain.dropLast(1).any { !it.startsWith("cd ") }) return false
        val args = chain.last().replace(quotedName, "$1").split(words)
        if (args.any { it in setOf("--version", "--help", "-h", "--dry-run", "--collect-only") }) return false
        val tool = args.first().removePrefix("./")
        val task = args.getOrNull(1)
        return when (tool) {
            "gradlew", "gradle" -> args.drop(1).any { !it.startsWith("-") && gradleTask.containsMatchIn(it) }
            "mvnw", "mvn" -> args.any { it in setOf("test", "verify", "package", "integration-test") }
            "npm", "pnpm", "yarn", "bun" -> {
                val script = if (task == "run" || task == "run-script") args.getOrNull(2) else task
                script != null && scriptTask.matches(script) &&
                    (tool != "npm" || task == "test" || task == "run" || task == "run-script")
            }
            "pytest", "py.test", "jest", "vitest", "eslint", "ctest" -> true
            "python", "python3" -> task == "-m" && args.getOrNull(2) in setOf("pytest", "unittest")
            "npx" -> task in setOf("jest", "vitest", "eslint", "tsc", "mocha", "ava")
            "cargo", "go", "make", "dotnet", "swift", "flutter", "dart" ->
                task in setOf("test", "check", "lint", "build", "verify", "clippy", "vet", "analyze")
            "ruff" -> task == "check"
            else -> false
        }
    }

    private fun diagnostic(output: String): String? {
        // ShellTool serializes each stream as a JSON string, preserving embedded newlines.
        val streams = output.lineSequence().filter {
            it.startsWith("stderr (JSON string): ") || it.startsWith("stdout (JSON string): ")
        }.mapNotNull { line ->
            runCatching { Json.parseToJsonElement(line.substringAfter(": ")).jsonPrimitive.contentOrNull }.getOrNull()
        }
        return streams.flatMap { it.lineSequence() }.map { it.trim().take(240) }
            .firstOrNull { diagnosticLine.containsMatchIn(it) }
    }

    private val edits = setOf("write_file", "edit_file", "multi_edit", "apply_patch", "move_file", "delete_file", "shell_background", "device_owner_shell", "task", "git_checkout", "git_pull", "create_dir")
    private val exit = Regex("(?m)^exit code: (-?\\d+)\\s*$")

    fun collect(messages: List<ChatMessage>): List<VerificationCheck> {
        val calls = messages.filter { it.role == Role.ASSISTANT && it.toolCallId == null }
            .flatMap { it.toolCalls }.associateBy { it.id }
        val checks = linkedMapOf<String, VerificationCheck>()
        fun invalidate() { checks.replaceAll { _, check -> if (check.status == CheckStatus.PASSED) check.copy(status = CheckStatus.STALE) else check } }
        for (message in messages) {
            if (message.role != Role.TOOL) continue
            val call = calls[message.toolCallId] ?: continue
            if (call.name in edits && !message.isError) invalidate()
            if (call.name != "shell") continue
            val command = runCatching {
                Json.parseToJsonElement(call.argumentsJson).jsonObject["command"]?.jsonPrimitive?.contentOrNull
            }.getOrNull()?.trim() ?: continue
            if (!isCheck(command)) {
                if (!message.isError) invalidate()
                continue
            }
            val code = exit.find(message.text)?.groupValues?.get(1)?.toIntOrNull()
            val status = when {
                message.isError || (code != null && code != 0) -> CheckStatus.FAILED
                code == 0 -> CheckStatus.PASSED
                else -> CheckStatus.UNKNOWN
            }
            checks[command] = VerificationCheck(command, status,
                if (status == CheckStatus.FAILED) diagnostic(message.text) else null)
        }
        return checks.values.toList()
    }
}
