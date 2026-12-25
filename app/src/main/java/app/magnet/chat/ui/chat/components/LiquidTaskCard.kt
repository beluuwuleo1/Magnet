package app.magnet.chat.ui.chat.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.magnet.chat.R
import app.magnet.chat.agent.TodoItem
import app.magnet.chat.ui.theme.AetherGlassSurface
import app.magnet.chat.ui.theme.LocalStatusColors

/** Live agent-owned tasks; never invent completion or progress. */
@Composable
internal fun LiquidTaskCard(sessionId: String?, todos: List<TodoItem>) {
    if (todos.isEmpty()) return
    var expanded by rememberSaveable(sessionId) { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val completed = todos.count { it.status == TodoItem.Status.COMPLETED }
    val active = todos.firstOrNull { it.status == TodoItem.Status.IN_PROGRESS }
    val title = active?.content ?: todos.firstOrNull { it.status == TodoItem.Status.PENDING }?.content
        ?: todos.last().content
    AetherGlassSurface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(24.dp),
        color = colors.surfaceContainerHigh,
        contentColor = colors.onSurface,
        onClick = { expanded = !expanded },
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TaskMark(if (completed == todos.size) TodoItem.Status.COMPLETED else if (active != null) TodoItem.Status.IN_PROGRESS else TodoItem.Status.PENDING)
                Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelLarge,
                    maxLines = if (expanded) 3 else 1, overflow = TextOverflow.Ellipsis)
                Text("$completed / ${todos.size}", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                Icon(Icons.Default.KeyboardArrowDown, stringResource(if (expanded) R.string.ui_collapse else R.string.ui_expand),
                    Modifier.size(20.dp).rotate(if (expanded) 180f else 0f))
            }
            Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(colors.surfaceContainerHighest)) {
                Box(Modifier.fillMaxWidth(completed.toFloat() / todos.size).fillMaxHeight()
                    .background(if (completed == todos.size) LocalStatusColors.current.success else colors.primary, CircleShape))
            }
            if (expanded) {
                androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max = 180.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(todos.size) { index ->
                        val item = todos[index]
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TaskMark(item.status)
                            Text(item.content, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskMark(status: TodoItem.Status) {
    val colors = MaterialTheme.colorScheme
    val tint = when (status) {
        TodoItem.Status.COMPLETED -> LocalStatusColors.current.success
        TodoItem.Status.IN_PROGRESS -> colors.primary
        TodoItem.Status.PENDING -> colors.onSurfaceVariant
    }
    Box(Modifier.size(24.dp).background(tint.copy(alpha = .14f), CircleShape), contentAlignment = Alignment.Center) {
        if (status == TodoItem.Status.COMPLETED) Icon(Icons.Default.Check, null, Modifier.size(15.dp), tint = tint)
        else Box(Modifier.size(if (status == TodoItem.Status.IN_PROGRESS) 10.dp else 6.dp).background(tint, CircleShape))
    }
}
