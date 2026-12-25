package app.magnet.chat.ui.chat.rich

import app.magnet.chat.ui.theme.AetherGlassSurface as Surface

import app.magnet.chat.R
import app.magnet.chat.ui.common.AppLinearProgressIndicator
import app.magnet.chat.core.response.RichResponse

import android.widget.FrameLayout
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.font.FontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.magnet.chat.artifacts.ArtifactWebView
import app.magnet.chat.artifacts.ChatArtifact
import app.magnet.chat.ui.common.IconButton
import app.magnet.chat.ui.common.TextButton

/** Content-sized conversation surface; artifact versioning/export controls remain in ArtifactCard. */
@Composable
internal fun InlineResponsePreview(node: RichResponse.Node.Preview, onFollowUp: ((RichResponse.FollowUp) -> Unit)?) {
    val uiContext = androidx.compose.ui.platform.LocalContext.current
    val context = LocalContext.current
    val dark = MaterialTheme.colorScheme.surfaceContainerLow.luminance() < .5f
    val lite = app.magnet.chat.ui.theme.LocalLiteEffects.current
    var loadPreview by rememberSaveable(node) { mutableStateOf(!lite && app.magnet.chat.artifacts.PreviewPreferences.automatic(context)) }
    if (!loadPreview) {
        ResponsePanel {
            Text(node.title, style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = { loadPreview = true }) { Text(uiContext.getString(R.string.ui_expand_response_preview)) }
        }
        return
    }
    val theme = rememberArtifactTheme()
    val artifact = remember(node) { ChatArtifact.create(node.title, node.html) }
    var height by remember(node) { mutableIntStateOf(220) }
    var summary by remember(node) { mutableStateOf("") }
    var loading by remember(node) { mutableStateOf(true) }
    var error by remember(node) { mutableStateOf<String?>(null) }
    var unavailable by remember(node) { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    var expanded by rememberSaveable(node) { mutableStateOf(false) }
    var showSource by rememberSaveable(artifact.revision) { mutableStateOf(false) }
    var exportStatus by remember { mutableStateOf<Boolean?>(null) }
    val scope = rememberCoroutineScope()
    val svg = remember(node.html) {
        node.html.removePrefix("<div class=\"hx-svg\">").removeSuffix("</div>")
            .takeIf { node.html.startsWith("<div class=\"hx-svg\">") && it.trim().startsWith("<svg", true) && it.trim().endsWith("</svg>", true) }
    }
    val sourceText = svg ?: node.html
    val exportHtml = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/html")) { uri ->
        if (uri != null) scope.launch {
            exportStatus = withContext(Dispatchers.IO) { runCatching {
                val html = app.magnet.chat.artifacts.ArtifactSandbox.frameDocument(artifact, dark, theme = theme)
                requireNotNull(context.contentResolver.openOutputStream(uri)).use { it.write(html.toByteArray(Charsets.UTF_8)) }
            }.isSuccess }
        }
    }
    val web = remember(artifact.revision, theme, reload) {
        ArtifactWebView(context, onLoading = { loading = it }, onError = { error = it }, onUnavailable = { unavailable = true; error = it },
            onResponseLayout = { measured, state -> height = measured; summary = state })
    }
    DisposableEffect(web) { onDispose { web.release() } }
    LaunchedEffect(web) { error = null; unavailable = false; summary = ""; web.show(artifact, dark, responseLayout = true, theme = theme) }
    val content: @Composable (Modifier) -> Unit = { modifier -> Box(modifier) {
        if (unavailable) Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Text(uiContext.getString(R.string.ui_preview_unavailable), style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = { reload++ }) { Text(uiContext.getString(R.string.ui_reload_preview)) }
        } else AndroidView(factory = { ctx -> FrameLayout(ctx).apply {
            (web.parent as? android.view.ViewGroup)?.removeView(web)
            if (!web.isReleased) addView(web, FrameLayout.LayoutParams(-1, -1))
        } }, modifier = Modifier.fillMaxSize(), update = { host ->
            if (!web.isReleased && web.parent !== host) {
                (web.parent as? android.view.ViewGroup)?.removeView(web); host.removeAllViews()
                host.addView(web, FrameLayout.LayoutParams(-1, -1))
            }
        }, onRelease = { host -> if (web.parent === host) host.removeView(web) })
        if (loading) AppLinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.TopCenter))
    } }
    val controls: @Composable (Boolean) -> Unit = { fullscreen ->
        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(node.title, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
            IconButton(onClick = { expanded = !fullscreen }) { Icon(if (fullscreen) Icons.Filled.Close else Icons.Outlined.Fullscreen,
                if (fullscreen) uiContext.getString(R.string.ui_close_response_preview) else uiContext.getString(R.string.ui_expand_response_preview), Modifier.size(19.dp)) }
        }
    }
    val footer: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = { showSource = !showSource }) { Text(uiContext.getString(R.string.aether_studio_source)) }
            TextButton(onClick = {
                val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                clipboard.setPrimaryClip(android.content.ClipData.newPlainText(node.title, sourceText))
            }) { Text(uiContext.getString(R.string.aether_studio_copy)) }
            TextButton(onClick = { exportStatus = null; exportHtml.launch("aether-preview.html") }) { Text(uiContext.getString(R.string.aether_studio_save)) }
        }
        if (showSource) SelectionContainer {
            Text(sourceText, Modifier.fillMaxWidth().heightIn(max = 240.dp).verticalScroll(rememberScrollState()).padding(12.dp),
                fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
        }
        exportStatus?.let { ok -> Text(uiContext.getString(if (ok) R.string.aether_studio_saved else R.string.aether_studio_save_failed),
            Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.bodySmall) }
        if (error != null) Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(uiContext.getString(R.string.ui_some_preview_content_couldn_t_load), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            IconButton(onClick = { reload++ }) { Icon(Icons.Outlined.Refresh, uiContext.getString(R.string.ui_reload_response_preview), Modifier.size(18.dp)) }
        }
        onFollowUp?.let { follow ->
            TextButton(onClick = { expanded = false; follow(RichResponse.followUp("Help me explore this further.", node.title, summary)) }, Modifier.padding(horizontal = 2.dp)) { Text(uiContext.getString(R.string.ui_ask_about_this)) }
        }
    }
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column {
            controls(false)
            if (!expanded) { content(Modifier.fillMaxWidth().height(height.coerceIn(100, 900).dp)); footer() }
            else Text(uiContext.getString(R.string.ui_preview_expanded), Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
        }
    }
    // A large sheet keeps the conversation/composer visible behind it. Follow-up returns to the same composer.
    if (expanded) Dialog(onDismissRequest = { expanded = false }, properties = app.magnet.chat.ui.common.hostedDialog(DialogProperties(usePlatformDefaultWidth = false))) {
        Surface(Modifier.fillMaxWidth().fillMaxHeight(.92f).safeDrawingPadding(), shape = RoundedCornerShape(18.dp)) {
            Column {
                controls(true)
                content(Modifier.fillMaxWidth().weight(1f))
                footer()
            }
        }
    }
}
