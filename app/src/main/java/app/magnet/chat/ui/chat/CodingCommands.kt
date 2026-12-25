package app.magnet.chat.ui.chat

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoMode
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.ui.graphics.vector.ImageVector
import app.magnet.chat.R

internal data class CodingAction(
    val command: String,
    val title: Int,
    val hint: Int,
    val example: Int,
    val icon: ImageVector,
)

internal object CodingCommands {
    private val actions = listOf(
        CodingAction("/implement", R.string.work_make, R.string.work_make_hint, R.string.work_make_example, Icons.Outlined.Code),
        CodingAction("/debug", R.string.work_debug, R.string.work_debug_hint, R.string.work_debug_example, Icons.Outlined.BugReport),
        CodingAction("/explain", R.string.work_explain, R.string.work_explain_hint, R.string.work_explain_example, Icons.Outlined.Description),
        CodingAction("/tests", R.string.work_tests, R.string.work_tests_hint, R.string.work_tests_example, Icons.Outlined.Checklist),
        CodingAction("/refactor", R.string.work_refactor, R.string.work_refactor_hint, R.string.work_refactor_example, Icons.Outlined.AutoMode),
        CodingAction("/check", R.string.work_check, R.string.work_check_hint, R.string.work_check_example, Icons.Outlined.Verified),
    )

    fun find(command: String): CodingAction? = actions.firstOrNull { it.command == command }

    fun available(state: ChatUiState): List<CodingAction> = actions.filter { action ->
        val name = action.command.drop(1)
        state.skills.none { it.enabled && it.name == name } &&
            state.snippets.none { it.name.equals(name, ignoreCase = true) }
    }
}
