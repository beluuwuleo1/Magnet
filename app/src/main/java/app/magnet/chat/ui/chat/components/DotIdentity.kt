package app.magnet.chat.ui.chat.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.magnet.chat.R

@Composable
internal fun DotIdentityBar(workspace: String, busy: Boolean, enabled: Boolean, onNew: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Spacer(Modifier.size(48.dp))
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            app.magnet.chat.ui.common.AetherMark(44.dp)
            Text("Aether", style = MaterialTheme.typography.titleMedium)
            if (workspace.isNotBlank()) Text(workspace, style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (busy) LinearProgressIndicator(Modifier.width(64.dp).padding(top = 4.dp))
        }
        Surface(shape = CircleShape, color = scheme.surfaceContainerHigh) {
            IconButton(onClick = onNew, enabled = enabled) {
                Icon(Icons.Default.Add, stringResource(R.string.settings_telegram_new_chat))
            }
        }
    }
}

/** Optional starters only fill the composer; no commands run until the user sends. */
@Composable
internal fun AetherStartPanel(modifier: Modifier, showStarters: Boolean, onPrefill: (String) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val ru = context.resources.configuration.locales[0].language == "ru"
    val scheme = MaterialTheme.colorScheme
    val starters = if (ru) listOf(
        "Разобраться в проекте" to "Изучи текущий проект и кратко объясни его структуру и важные проблемы. Пока ничего не меняй.",
        "Проверить сервер" to "Проверь состояние выбранного сервера или рабочего окружения только командами чтения. Покажи результаты и предложи дальнейшие действия.",
        "Создать интерфейс" to "Помоги создать интерактивный HTML-интерфейс. Сначала уточни назначение, затем покажи рабочее превью в чате."
    ) else listOf(
        "Explore project" to "Inspect the current project and briefly explain its structure and important issues. Do not change files yet.",
        "Check server" to "Inspect the selected server or workspace with read-only commands. Report results and suggest next steps.",
        "Create interface" to "Help me create an interactive HTML interface. Clarify its purpose, then show a working preview in chat."
    )
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        if (showStarters) Column(
            Modifier.widthIn(max = 420.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(if (ru) "С чего начнём?" else "What shall we work on?",
                style = MaterialTheme.typography.titleLarge, color = scheme.onSurface)
            Spacer(Modifier.height(8.dp))
            starters.forEach { (label, prompt) ->
                Surface(onClick = { onPrefill(prompt) }, shape = RoundedCornerShape(22.dp),
                    color = scheme.surfaceContainerHigh, contentColor = scheme.onSurface,
                    modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Icon(Icons.Default.Add, null, Modifier.size(18.dp), tint = scheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
