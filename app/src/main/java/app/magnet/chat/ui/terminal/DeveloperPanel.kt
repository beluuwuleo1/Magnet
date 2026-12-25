package app.magnet.chat.ui.terminal

import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.magnet.chat.R
import app.magnet.chat.ui.common.openOAuthBrowser
import app.magnet.chat.ui.theme.AetherMono

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DeveloperPanel(ready: Boolean, close: () -> Unit, insert: (String) -> Unit) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    ModalBottomSheet(onDismissRequest = close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.deck_tools), style = type.headlineSmall)
            Text(stringResource(R.string.deck_intro), style = type.bodyMedium, color = colors.onSurfaceVariant)
            Surface(shape = MaterialTheme.shapes.extraLarge, color = colors.primaryContainer) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Google Antigravity", style = type.titleLarge)
                    Text(stringResource(R.string.deck_auth), style = type.bodyMedium)
                    Text("agy acp --login", fontFamily = AetherMono, style = type.labelLarge)
                    Button(onClick = { insert("agy acp --login") }, enabled = ready, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.deck_login))
                    }
                    Row {
                        TextButton(onClick = { insert("agy") }, enabled = ready) { Text("agy") }
                        TextButton(onClick = {
                            runCatching { openOAuthBrowser(context, Uri.parse("https://antigravity.google/docs/install/")) }
                                .onFailure { Toast.makeText(context, R.string.deck_browser, Toast.LENGTH_SHORT).show() }
                        }) { Text(stringResource(R.string.deck_docs)) }
                    }
                }
            }
            listOf(
                R.string.deck_check to "ssh -V && sshpass -V",
                R.string.deck_git to "git status --short --branch",
                R.string.deck_diff to "git diff --check",
                R.string.deck_log to "git log -8 --oneline",
            ).forEach { (title, command) ->
                Surface(onClick = { insert(command) }, enabled = ready, shape = MaterialTheme.shapes.large,
                    color = colors.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text(stringResource(title), style = type.titleSmall)
                        Text(command, fontFamily = AetherMono, style = type.bodySmall, color = colors.primary)
                    }
                }
            }
        }
    }
}
