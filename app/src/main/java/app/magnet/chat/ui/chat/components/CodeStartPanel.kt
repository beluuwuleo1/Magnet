package app.magnet.chat.ui.chat.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.magnet.chat.R
import app.magnet.chat.agent.AgentMode
import app.magnet.chat.ui.chat.ChatUiState
import app.magnet.chat.ui.chat.CodingAction
import app.magnet.chat.ui.chat.CodingCommands
import app.magnet.chat.ui.theme.AetherMono

/** Code shortcuts share the same command registry and precedence as the slash picker. */
@Composable
internal fun CodeStartPanel(
    state: ChatUiState,
    canPrefill: Boolean,
    onPrefill: (String) -> Unit,
    onFiles: () -> Unit,
    onTerminal: () -> Unit,
    onSetMode: (AgentMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val plan = state.mode == AgentMode.PLAN
    val actions = remember(state.skills, state.snippets) { CodingCommands.available(state) }
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.widthIn(max = 760.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 4.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (canPrefill) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    app.magnet.chat.ui.common.AetherMark(44.dp)
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.conversation_code), style = type.labelLarge, color = colors.primary)
                        Text(stringResource(R.string.work_start), style = type.headlineSmallEmphasized,
                            modifier = Modifier.semantics { heading() })
                    }
                }
            }
            Surface(shape = RoundedCornerShape(24.dp), color = colors.surfaceContainerLow,
                border = BorderStroke(1.dp, colors.outlineVariant), modifier = Modifier.fillMaxWidth()) {
                Column(
                    Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(if (plan) Icons.Outlined.Checklist else Icons.Outlined.Code, null,
                            Modifier.size(22.dp), tint = colors.primary)
                        Text(stringResource(when {
                            state.dualPlanning -> R.string.work_dual
                            plan -> R.string.work_plan
                            else -> R.string.work_act
                        }), Modifier.weight(1f), style = type.titleMedium, color = colors.onSurface)
                        if (!state.dualPlanning) {
                            Surface(onClick = { onSetMode(if (plan) AgentMode.ACT else AgentMode.PLAN) },
                                enabled = !state.busy && !state.conversationSaving,
                                shape = RoundedCornerShape(16.dp), color = colors.secondaryContainer) {
                                Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.Center) {
                                    Text(stringResource(if (plan) R.string.work_to_act else R.string.work_to_plan),
                                        style = type.labelLarge, color = colors.onSecondaryContainer)
                                }
                            }
                        }
                    }
                    Text(stringResource(when {
                        state.dualPlanning -> R.string.work_dual_detail
                        plan -> R.string.work_plan_detail
                        else -> R.string.work_act_detail
                    }), style = type.bodyMedium, color = colors.onSurfaceVariant)
                }
            }
            if (canPrefill && actions.isNotEmpty()) {
                Text(stringResource(R.string.work_choose_task), style = type.titleMediumEmphasized,
                    modifier = Modifier.semantics { heading() })
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val columns = when {
                        maxWidth >= 570.dp * scale -> 3
                        maxWidth >= 296.dp * scale -> 2
                        else -> 1
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        actions.chunked(columns).forEach { group ->
                            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                group.forEach { action ->
                                    TaskTile(action, Modifier.weight(1f).fillMaxHeight()) {
                                        onPrefill(action.command + " ")
                                    }
                                }
                                repeat(columns - group.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                TextButton(onClick = onFiles) {
                    Icon(Icons.Outlined.FolderOpen, null, Modifier.size(19.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.ui_files))
                }
                TextButton(onClick = onTerminal) {
                    Icon(Icons.Outlined.Terminal, null, Modifier.size(19.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.ui_terminal))
                }
                if (canPrefill) TextButton(onClick = { onPrefill("@") }) {
                    Text(stringResource(R.string.work_mention))
                }
            }
        }
    }
}

@Composable
private fun TaskTile(action: CodingAction, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    Surface(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(20.dp),
        color = colors.surfaceContainerLow, contentColor = colors.onSurface,
        border = BorderStroke(1.dp, colors.outlineVariant)) {
        Column(Modifier.heightIn(min = 112.dp).padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(shape = RoundedCornerShape(10.dp), color = colors.primaryContainer) {
                    Icon(action.icon, null, Modifier.padding(7.dp).size(20.dp), tint = colors.onPrimaryContainer)
                }
                Text(action.command, fontFamily = AetherMono, style = type.labelSmall, color = colors.primary)
            }
            Text(stringResource(action.title), style = type.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(stringResource(action.hint), style = type.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}
