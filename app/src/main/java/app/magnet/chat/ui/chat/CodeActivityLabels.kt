package app.magnet.chat.ui.chat

import android.content.Context
import app.magnet.chat.R
import app.magnet.chat.agent.ToolActivityKind
import app.magnet.chat.agent.ToolPresentation
import app.magnet.chat.core.ToolCallData

/** Keep file paths and commands intact while translating the action itself. */
internal fun Context.codeActivityTitle(call: ToolCallData, presentation: ToolPresentation): String? {
    val label = when (call.name) {
        "read_file" -> R.string.work_read
        "file_info" -> R.string.work_info
        "list_dir" -> R.string.work_list
        "search_files" -> R.string.work_find
        "grep" -> R.string.work_grep
        "codegraph_explore", "codegraph_node" -> R.string.work_graph
        "codegraph_impact", "codegraph_affected" -> R.string.work_impact
        "write_file" -> R.string.work_write
        "edit_file", "multi_edit" -> R.string.work_edit
        "apply_patch" -> R.string.work_patch
        "git_status" -> R.string.work_status
        "git_diff" -> R.string.work_diff
        "git_log", "git_show" -> R.string.work_log
        "todo_write" -> R.string.work_todo
        "shell" -> if (presentation.kind == ToolActivityKind.VERIFY) R.string.work_verify else R.string.work_command
        "shell_background" -> R.string.work_job
        "skill_view" -> R.string.work_load
        else -> return null
    }
    return getString(label)
}

internal fun Context.codeActivityStep(call: ToolCallData, info: ToolPresentation): String? {
    val title = codeActivityTitle(call, info) ?: return null
    val detail = info.detail?.substringBefore('\n')?.take(64)
    return listOfNotNull(title, detail).joinToString(" · ") + "…"
}
