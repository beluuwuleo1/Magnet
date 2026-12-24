package app.magnet.chat

import android.os.Bundle
import android.util.Base64
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.liquidglass.LiquidGlassView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Bg = Color(0xFF101614)
private val SurfaceA = Color(0xFF1B2421)
private val SurfaceB = Color(0xFF26332F)
private val MainText = Color(0xFFF2F5F3)
private val SoftText = Color(0xFFA5B2AC)
private val Lilac = Color(0xFF8ED8C5)
private val UserBubble = Color(0xFF203B34)

private data class ChatLine(val role: String, val text: String, val id: Long = System.nanoTime())

class MainActivity : ComponentActivity() {
    private val prefs by lazy { getSharedPreferences("magnet_local", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        setContent {
            var configuredPrompt by remember { mutableStateOf(prefs.getString("system_prompt", "") ?: "") }
            val colors = darkColorScheme(
                primary = Lilac, onPrimary = Color(0xFF10231D),
                background = Bg, surface = SurfaceA, surfaceVariant = SurfaceB,
                onBackground = MainText, onSurface = MainText, onSurfaceVariant = SoftText
            )
            MaterialTheme(colorScheme = colors) {
                MagnetScreen(
                    readKey = { readKey() },
                    saveConnection = { key, url, model, prompt ->
                        if (key.isNotBlank()) saveKey(key)
                        configuredPrompt = prompt
                        prefs.edit().putString("endpoint", url.trimEnd('/')).putString("model", model).putString("system_prompt", prompt).apply()
                    },
                    systemPrompt = configuredPrompt, 
                    endpoint = prefs.getString("endpoint", "https://api.openai.com/v1") ?: "https://api.openai.com/v1",
                    model = prefs.getString("model", "gpt-4o-mini") ?: "gpt-4o-mini",
                    history = { readHistory() },
                    persist = { writeHistory(it) },
                    complete = { callApi(it) }
                )
            }
        }
    }

    private fun readHistory(): List<ChatLine> = try {
        val arr = JSONArray(prefs.getString("conversation", "[]"))
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            ChatLine(o.optString("role"), o.optString("content"), i.toLong())
        }
    } catch (_: Exception) { emptyList() }

    private fun writeHistory(lines: List<ChatLine>) {
        val arr = JSONArray()
        lines.forEach { arr.put(JSONObject().put("role", it.role).put("content", it.text)) }
        prefs.edit().putString("conversation", arr.toString()).apply()
    }

    private fun callApi(lines: List<ChatLine>): String {
        val key = readKey() ?: error("Add an API key in Settings first.")
        val base = (prefs.getString("endpoint", "https://api.openai.com/v1") ?: "").trimEnd('/')
        val model = prefs.getString("model", "gpt-4o-mini") ?: "gpt-4o-mini"
        val messages = JSONArray()
        val systemPrompt = prefs.getString("system_prompt", "")?.trim().orEmpty()
        if (systemPrompt.isNotBlank()) messages.put(JSONObject().put("role", "system").put("content", systemPrompt))
        lines.forEach { messages.put(JSONObject().put("role", it.role).put("content", it.text)) }
        val payload = JSONObject().put("model", model).put("messages", messages).put("stream", false)
        val c = URL("$base/chat/completions").openConnection() as HttpURLConnection
        c.requestMethod = "POST"
        c.connectTimeout = 20000
        c.readTimeout = 90000
        c.doOutput = true
        c.setRequestProperty("Authorization", "Bearer $key")
        c.setRequestProperty("Content-Type", "application/json")
        c.outputStream.use { it.write(payload.toString().toByteArray(StandardCharsets.UTF_8)) }
        val code = c.responseCode
        val stream = if (code in 200..299) c.inputStream else c.errorStream
        val body = stream.bufferedReader().use { it.readText() }
        c.disconnect()
        if (code !in 200..299) {
            val detail = try { JSONObject(body).optJSONObject("error")?.optString("message") ?: body } catch (_: Exception) { body }
            error("API $code: $detail")
        }
        return JSONObject(body).getJSONArray("choices").getJSONObject(0)
            .getJSONObject("message").optString("content", "No response returned.")
    }

    private fun keyStoreSecret(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey("magnet_api_key", null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(KeyGenParameterSpec.Builder(
            "magnet_api_key", KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        return gen.generateKey()
    }

    private fun saveKey(value: String) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, keyStoreSecret())
        val encrypted = cipher.doFinal(value.toByteArray(StandardCharsets.UTF_8))
        prefs.edit().putString("key_iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .putString("key_data", Base64.encodeToString(encrypted, Base64.NO_WRAP)).apply()
    }

    private fun readKey(): String? {
        return try {
            val iv = prefs.getString("key_iv", null) ?: return null
            val data = prefs.getString("key_data", null) ?: return null
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, keyStoreSecret(), GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
            String(cipher.doFinal(Base64.decode(data, Base64.NO_WRAP)), StandardCharsets.UTF_8)
        } catch (_: Exception) { null }
    }
}

@Composable
private fun MagnetScreen(
    readKey: () -> String?,
    saveConnection: (String, String, String, String) -> Unit,
    endpoint: String,
    systemPrompt: String,
    model: String,
    history: () -> List<ChatLine>,
    persist: (List<ChatLine>) -> Unit,
    complete: (List<ChatLine>) -> String
) {
    val scope = rememberCoroutineScope()
    val lines = remember { mutableStateListOf<ChatLine>() }
    val listState = rememberLazyListState()
    var prompt by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    var drawer by remember { mutableStateOf(false) }
    var modelMenu by remember { mutableStateOf(false) }
    var selectedModel by remember { mutableStateOf(model) }
    var error by remember { mutableStateOf<String?>(null) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    LaunchedEffect(drawer) {
        if (drawer) drawerState.open() else drawerState.close()
    }
    LaunchedEffect(Unit) { lines.addAll(history()) }
    fun save() = persist(lines.toList())
    fun clearChat() { lines.clear(); save(); error = null; drawer = false }
    fun send(text: String) {
        val msg = text.trim()
        if (msg.isEmpty() || sending) return
        if (readKey().isNullOrBlank()) { settings = true; error = "Add your API key to start chatting."; return }
        lines.add(ChatLine("user", msg))
        save()
        prompt = ""
        sending = true
        error = null
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) { complete(lines.toList()) }
                lines.add(ChatLine("assistant", result))
                save()
            } catch (e: Exception) {
                error = e.message ?: "Something went wrong."
            } finally { sending = false }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = SurfaceA,
                drawerShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp)
            ) {
                Column(Modifier.fillMaxSize().padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("◈", color = Lilac, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(10.dp))
                        Text("Magnet", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(25.dp))
                    DrawerItem("＋", "New chat") { clearChat() }
                    DrawerItem("⚙", "Connection settings") { drawer = false; settings = true }
                    Spacer(Modifier.height(28.dp))
                    Text("RECENTS", color = SoftText, fontSize = 10.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    if (lines.isEmpty()) Text("Your conversations will appear here.", color = SoftText, fontSize = 13.sp)
                    else Text(lines.firstOrNull { it.role == "user" }?.text ?: "Current chat",
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(SurfaceB).padding(14.dp),
                        color = MainText, maxLines = 2, fontSize = 14.sp)
                    Spacer(Modifier.weight(1f))
                    Text("Bring your own AI provider", color = SoftText, fontSize = 12.sp)
                }
            }
        }
    ) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF17211E), Bg, Color(0xFF0D1210))))) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { drawer = true }) { Icon(Icons.Rounded.Menu, "Menu", tint = MainText) }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Row(
                            Modifier.clip(CircleShape).background(SurfaceB).clickable { modelMenu = true }
                                .padding(horizontal = 15.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(selectedModel, color = MainText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Icon(Icons.Rounded.ArrowDropDown, null, tint = SoftText, modifier = Modifier.size(18.dp))
                        }
                        DropdownMenu(expanded = modelMenu, onDismissRequest = { modelMenu = false }) {
                            listOf("gpt-4o-mini", "gpt-4o", "o3-mini").forEach { option ->
                                DropdownMenuItem(text = { Text(option) }, onClick = { selectedModel = option; saveConnection(readKey().orEmpty(), endpoint, option, systemPrompt); modelMenu = false })
                            }
                        }
                    }
                    IconButton(onClick = { clearChat() }) { Icon(Icons.Rounded.Add, "New chat", tint = MainText) }
                    IconButton(onClick = { settings = true }) { Icon(Icons.Rounded.Tune, "Settings", tint = MainText) }
                }

                if (lines.isEmpty()) {
                    Welcome(Modifier.weight(1f).fillMaxWidth(), ::send)
                } else {
                    LazyColumn(
                        Modifier.weight(1f).fillMaxWidth(),
                        state = listState,
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        items(lines, key = { it.id }) { MessageBubble(it) }
                        if (sending) item {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(Modifier.size(17.dp), color = Lilac, strokeWidth = 2.dp)
                                Spacer(Modifier.width(10.dp))
                                Text("Thinking…", color = SoftText, fontSize = 13.sp)
                            }
                        }
                    }
                    LaunchedEffect(lines.size, sending) {
                        if (lines.isNotEmpty()) listState.animateScrollToItem(lines.lastIndex)
                    }
                }
                AnimatedVisibility(error != null) {
                    Text(error.orEmpty(), Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 5.dp),
                        color = Color(0xFFFFB4AB), fontSize = 12.sp)
                }
                Composer(value = prompt, onValue = { prompt = it }, onSend = { send(prompt) }, enabled = !sending)
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    if (settings) {
        ConnectionSheet(
            initialKey = readKey().orEmpty(), initialEndpoint = endpoint, initialModel = selectedModel, initialSystemPrompt = systemPrompt,
            onClose = { settings = false },
            onSave = { k, u, m, p -> saveConnection(k, u, m, p); selectedModel = m; settings = false }
        )
    }
}

@Composable
private fun DrawerItem(icon: String, title: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(icon, color = Lilac, fontSize = 20.sp, modifier = Modifier.width(38.dp))
        Text(title, color = MainText, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun Welcome(modifier: Modifier, onSuggestion: (String) -> Unit) {
    Column(modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.Center) {
        Box(
            Modifier.size(58.dp).clip(RoundedCornerShape(20.dp))
                .background(Brush.linearGradient(listOf(Lilac, Color(0xFF397D6C)))),
            contentAlignment = Alignment.Center
        ) { Text("◈", color = Color(0xFF261E40), fontSize = 30.sp, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(22.dp))
        Text("Good to see you.", color = SoftText, fontSize = 16.sp)
        Text("What can I help\nwith today?", color = MainText, fontSize = 35.sp, fontFamily = FontFamily.Serif,
            lineHeight = 41.sp, fontWeight = FontWeight.Medium, letterSpacing = (-0.7).sp)
        Spacer(Modifier.height(12.dp))
        Text("Ask anything. Explore ideas. Make something useful.",
            color = SoftText, fontSize = 14.sp, lineHeight = 20.sp)
        Spacer(Modifier.height(28.dp))
        Text("GET STARTED", color = SoftText, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(12.dp))
        listOf("Explain a difficult topic simply", "Help me brainstorm an idea", "Write or improve some code")
            .forEachIndexed { i, label ->
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(17.dp))
                        .background(SurfaceA).clickable { onSuggestion(label) }
                        .padding(horizontal = 15.dp, vertical = 15.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(listOf("✳", "⌘", "⌁")[i], color = Lilac, fontSize = 18.sp)
                    Spacer(Modifier.width(13.dp))
                    Text(label, Modifier.weight(1f), color = MainText, fontSize = 13.sp)
                    Text("↗", color = SoftText, fontSize = 16.sp)
                }
            }
    }
}

@Composable
private fun MessageBubble(line: ChatLine) {
    val user = line.role == "user"
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (user) Arrangement.End else Arrangement.Start) {
        if (!user) {
            Box(Modifier.size(30.dp).clip(RoundedCornerShape(11.dp))
                .background(Brush.linearGradient(listOf(Lilac, Color(0xFF397D6C))),
                    CircleShape), contentAlignment = Alignment.Center) {
                Text("◈", color = Color(0xFF261E40), fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(10.dp))
        }
        Column(
            Modifier.widthIn(max = 310.dp)
                .clip(RoundedCornerShape(topStart = if (user) 22.dp else 7.dp,
                    topEnd = if (user) 7.dp else 22.dp, bottomEnd = 22.dp, bottomStart = 22.dp))
                .background(if (user) UserBubble else Color.Transparent)
                .padding(horizontal = if (user) 16.dp else 0.dp, vertical = if (user) 12.dp else 2.dp)
        ) {
            if (!user) Text("MAGNET", color = Lilac, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
            Text(line.text, color = MainText, fontSize = 15.sp, lineHeight = 23.sp)
        }
    }
}

@Composable
private fun Composer(value: String, onValue: (String) -> Unit, onSend: () -> Unit, enabled: Boolean) {
    Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        AndroidView(
            factory = { ctx ->
                LiquidGlassView(ctx).apply {
                    enableDynamicBackground = true
                    cornerRadius = ctx.resources.displayMetrics.density * 27f
                    blurAmount = 0.085f
                    saturation = 145f
                    aberrationIntensity = 1.1f
                    setGlassTint(android.graphics.Color.rgb(27, 36, 33), 0.45f)
                }
            },
            modifier = Modifier.matchParentSize()
        )
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(27.dp))
                .background(Color(0xD91B2421))
                .border(1.dp, Color(0x35FFFFFF), RoundedCornerShape(27.dp))
                .padding(horizontal = 15.dp, vertical = 10.dp)
        ) {
            BasicTextField(
                value = value, onValueChange = onValue,
                modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
                textStyle = TextStyle(color = MainText, fontSize = 15.sp, lineHeight = 21.sp),
                cursorBrush = Brush.verticalGradient(listOf(Lilac, Lilac)),
                minLines = 1, maxLines = 5,
                decorationBox = { inner ->
                    Box {
                        if (value.isEmpty()) Text("Message Magnet…", color = SoftText, fontSize = 15.sp)
                        inner()
                    }
                }
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = {}, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Add, null, tint = SoftText, modifier = Modifier.size(21.dp))
                }
                IconButton(onClick = {}, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Tune, null, tint = SoftText, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = onSend, enabled = enabled && value.isNotBlank(),
                    modifier = Modifier.size(39.dp).clip(CircleShape)
                        .background(if (enabled && value.isNotBlank()) Lilac else Color(0xFF40524B))
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, null, tint = Color(0xFF261E40), modifier = Modifier.size(19.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConnectionSheet(
    initialKey: String, initialEndpoint: String, initialModel: String, initialSystemPrompt: String,
    onClose: () -> Unit, onSave: (String, String, String, String) -> Unit
) {
    var key by remember { mutableStateOf(initialKey) }
    var url by remember { mutableStateOf(initialEndpoint) }
    var model by remember { mutableStateOf(initialModel) }
    var systemPrompt by remember { mutableStateOf(initialSystemPrompt) }
    ModalBottomSheet(onDismissRequest = onClose, containerColor = SurfaceA, contentColor = MainText) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(bottom = 28.dp)) {
            Text("Connection", fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
            Text("Connect Magnet to your preferred AI provider.", color = SoftText, fontSize = 13.sp)
            Spacer(Modifier.height(23.dp))
            Text("API KEY", color = SoftText, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
            Spacer(Modifier.height(7.dp))
            OutlinedTextField(
                value = key, onValueChange = { key = it }, modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Paste your API key") }, visualTransformation = PasswordVisualTransformation(),
                singleLine = true, shape = RoundedCornerShape(17.dp)
            )
            Spacer(Modifier.height(17.dp))
            Text("API BASE URL", color = SoftText, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
            Spacer(Modifier.height(7.dp))
            OutlinedTextField(value = url, onValueChange = { url = it }, modifier = Modifier.fillMaxWidth(),
                singleLine = true, shape = RoundedCornerShape(17.dp))
            Spacer(Modifier.height(17.dp))
            Text("MODEL", color = SoftText, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
            Spacer(Modifier.height(7.dp))
            OutlinedTextField(value = model, onValueChange = { model = it }, modifier = Modifier.fillMaxWidth(),
                singleLine = true, shape = RoundedCornerShape(17.dp))
            Spacer(Modifier.height(17.dp))
            Text("SYSTEM PROMPT", color = SoftText, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
            Spacer(Modifier.height(7.dp))
            OutlinedTextField(value = systemPrompt, onValueChange = { systemPrompt = it }, modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Give the assistant custom instructions (optional)") }, minLines = 3, maxLines = 5,
                shape = RoundedCornerShape(17.dp))
            Spacer(Modifier.height(22.dp))
            Button(
                onClick = { onSave(key, url, model, systemPrompt) }, modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Lilac, contentColor = Color(0xFF261E40))
            ) { Text("Save connection", fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(9.dp))
            Text("Your API key is encrypted on this device. Requests are sent directly to your configured endpoint.",
                color = SoftText, fontSize = 11.sp, lineHeight = 16.sp)
        }
    }
}
