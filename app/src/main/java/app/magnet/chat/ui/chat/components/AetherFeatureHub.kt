package app.magnet.chat.ui.chat.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.magnet.chat.R
import app.magnet.chat.ui.settings.SettingsPage
import app.magnet.chat.ui.theme.AetherOpaqueScreen

private data class HubTile(val id: Int, val label: String, val icon: ImageVector, val action: () -> Unit)

/** Actual Aether destinations; no simulated services or placeholder cards. */
@Composable
internal fun AetherFeatureHub(
    onDismiss: () -> Unit,
    onHome: () -> Unit,
    onMenu: () -> Unit,
    onSettings: () -> Unit,
    onAgents: () -> Unit,
    onDot: () -> Unit,
    onCode: () -> Unit,
    onFiles: () -> Unit,
    onTerminal: () -> Unit,
    onPage: (SettingsPage) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val searchLabel = stringResource(R.string.settings_search_placeholder)
    val tiles = listOf(
        HubTile(SettingsPage.WORKSPACE.title, stringResource(SettingsPage.WORKSPACE.title), Icons.Outlined.FolderOpen) { onPage(SettingsPage.WORKSPACE) },
        HubTile(R.string.ui_workspace_files, stringResource(R.string.ui_workspace_files), Icons.Outlined.Folder, onFiles),
        HubTile(R.string.conversation_code, stringResource(R.string.conversation_code), Icons.Outlined.Code, onCode),
        HubTile(SettingsPage.PLUGINS.title, stringResource(SettingsPage.PLUGINS.title), Icons.Outlined.Extension) { onPage(SettingsPage.PLUGINS) },
        HubTile(R.string.chat_agents_title, stringResource(R.string.chat_agents_title), Icons.Outlined.AutoAwesome, onAgents),
        HubTile(SettingsPage.MCP.title, stringResource(SettingsPage.MCP.title), Icons.Outlined.Hub) { onPage(SettingsPage.MCP) },
        HubTile(R.string.ui_terminal, stringResource(R.string.ui_terminal), Icons.Outlined.Terminal, onTerminal),
        HubTile(SettingsPage.APPEARANCE.title, stringResource(SettingsPage.APPEARANCE.title), Icons.Outlined.Tune) { onPage(SettingsPage.APPEARANCE) },
    )
    val needle = query.trim()
    val matches = tiles.filter { it.label.contains(needle, ignoreCase = true) }
    val minTile = 132.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        AetherOpaqueScreen {
        val scheme = MaterialTheme.colorScheme
        Surface(Modifier.fillMaxSize(), color = scheme.surface.copy(alpha = 1f), contentColor = scheme.onSurface) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().padding(horizontal = 16.dp)) {
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    HubRoundButton(Icons.Outlined.Menu, stringResource(R.string.ui_open_navigation), onMenu)
                    Text(stringResource(R.string.work_more), style = MaterialTheme.typography.headlineSmallEmphasized,
                        modifier = Modifier.weight(1f).padding(horizontal = 14.dp).semantics { heading() })
                    HubRoundButton(Icons.Outlined.Settings, stringResource(R.string.settings_page_title), onSettings)
                }
                Surface(shape = CircleShape, color = scheme.surfaceContainerHigh, border = BorderStroke(.75.dp, scheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    BasicTextField(query, { query = it }, singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
                        cursorBrush = SolidColor(scheme.primary),
                        modifier = Modifier.semantics { contentDescription = searchLabel },
                        decorationBox = { field ->
                            Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Icon(Icons.Outlined.Search, null, Modifier.size(24.dp), tint = scheme.onSurfaceVariant)
                                Box(Modifier.weight(1f)) {
                                    if (query.isEmpty()) Text(stringResource(R.string.settings_search_placeholder), color = scheme.onSurfaceVariant)
                                    field()
                                }
                                if (query.isNotEmpty()) IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Outlined.Close, stringResource(R.string.settings_search_clear))
                                }
                            }
                        })
                }
                if (matches.isEmpty()) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.settings_search_empty_title), Modifier.padding(16.dp), color = scheme.onSurfaceVariant)
                    }
                } else {
                    LazyVerticalGrid(columns = GridCells.Adaptive(minTile), modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp)) {
                        items(matches, key = { it.id }, contentType = { "feature" }) { tile ->
                            HubTileCard(tile, Modifier.fillMaxWidth())
                        }
                    }
                }
                LiquidNavigationDock(isChat = false, isDot = false, onChat = onHome,
                    onCode = onCode, onDot = onDot, onMore = null)
            }
        }
        }
    }
}

@Composable
private fun HubTileCard(tile: HubTile, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && !app.magnet.chat.ui.theme.LocalLiteEffects.current) .96f else 1f, spring(dampingRatio = .82f, stiffness = 500f), label = "tile press")
    val shape = RoundedCornerShape(20.dp)
    Surface(modifier.graphicsLayer { scaleX = scale; scaleY = scale },
        shape = shape, color = scheme.surfaceContainerLow, contentColor = scheme.onSurface,
        border = BorderStroke(.75.dp, scheme.outlineVariant)) {
        Column(Modifier.fillMaxWidth().heightIn(min = 94.dp).clip(shape)
            .clickable(interactionSource = interaction, indication = androidx.compose.material3.ripple(), role = Role.Button, onClick = tile.action)
            .padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Surface(shape = RoundedCornerShape(14.dp), color = scheme.primaryContainer) {
                Icon(tile.icon, null, Modifier.padding(9.dp).size(24.dp), tint = scheme.onPrimaryContainer)
            }
            Spacer(Modifier.height(8.dp))
            Text(tile.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun HubRoundButton(icon: ImageVector, label: String, action: () -> Unit) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(.75.dp, MaterialTheme.colorScheme.outlineVariant)) {
        IconButton(onClick = action) { Icon(icon, label, Modifier.size(24.dp)) }
    }
}
