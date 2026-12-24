package app.magnet.chat

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.*
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import java.util.concurrent.Executors
import com.example.liquidglass.LiquidGlassView

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("magnet_local", MODE_PRIVATE) }
    private val worker = Executors.newSingleThreadExecutor()
    private val conversation = mutableListOf<JSONObject>()
    private lateinit var root: FrameLayout
    private lateinit var transcript: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var composer: EditText
    private lateinit var sendButton: TextView
    private lateinit var status: TextView
    private var busy = false
    private val ink = Color.rgb(244, 246, 255)
    private val muted = Color.rgb(159, 169, 196)
    private val accent = Color.rgb(174, 154, 255)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(10, 12, 25)
        window.navigationBarColor = Color.rgb(10, 12, 25)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        buildInterface()
        restoreConversation()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun rounded(color: Int, radius: Int, stroke: Int = Color.TRANSPARENT) =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
            if (stroke != Color.TRANSPARENT) setStroke(dp(1), stroke)
        }

    private fun label(text: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    private fun buildInterface() {
        root = FrameLayout(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(10, 13, 29), Color.rgb(28, 21, 55), Color.rgb(9, 16, 34))
            )
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(125))
        }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        top.addView(label("◈  Magnet", 23f, ink, true), LinearLayout.LayoutParams(0, dp(48), 1f))
        top.addView(label("⚙", 22f, ink).apply {
            gravity = Gravity.CENTER
            background = rounded(Color.argb(38, 255, 255, 255), 18)
            setOnClickListener { showSettings() }
        }, LinearLayout.LayoutParams(dp(46), dp(46)))
        content.addView(top)

        val welcome = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(4), dp(34), dp(4), dp(24))
        }
        welcome.addView(label("YOUR AI, YOUR RULES", 10f, accent, true))
        welcome.addView(label("What’s on your mind?", 29f, ink, true).apply {
            setPadding(0, dp(8), 0, dp(7))
        })
        welcome.addView(label("Connect your API key and start a conversation.", 14f, muted))
        content.addView(welcome)
        transcript = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(transcript)

        scroll = ScrollView(this).apply {
            isFillViewport = false
            clipToPadding = false
            addView(content)
        }
        root.addView(scroll, FrameLayout.LayoutParams(-1, -1))

        val glass = LiquidGlassView(this).apply {
            enableDynamicBackground = true
            cornerRadius = dp(30).toFloat()
            blurAmount = 0.075f
            saturation = 145f
            aberrationIntensity = 1.4f
            setGlassTint(Color.rgb(35, 38, 64), 0.34f)
            elevation = dp(12).toFloat()
            setPadding(dp(12), dp(8), dp(9), dp(8))
        }
        val dock = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        composer = EditText(this).apply {
            hint = "Message Magnet…"
            setHintTextColor(Color.rgb(178, 181, 205))
            setTextColor(ink)
            textSize = 15f
            maxLines = 5
            minLines = 1
            background = null
            setPadding(dp(8), dp(10), dp(8), dp(10))
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        }
        dock.addView(composer, LinearLayout.LayoutParams(0, -2, 1f))
        sendButton = label("↑", 25f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = rounded(Color.rgb(126, 104, 245), 22)
            setOnClickListener { sendMessage() }
        }
        dock.addView(sendButton, LinearLayout.LayoutParams(dp(46), dp(46)))
        glass.addView(dock, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))
        root.addView(glass, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply {
            setMargins(dp(14), 0, dp(14), dp(18))
        })
        status = label("Bring your own key · OpenAI-compatible API", 11f, muted).apply {
            gravity = Gravity.CENTER
        }
        root.addView(status, FrameLayout.LayoutParams(-1, dp(22), Gravity.BOTTOM).apply {
            bottomMargin = dp(2)
        })
        setContentView(root)
        if (readApiKey().isNullOrBlank()) status.text = "Add your API key in Settings to get started"
    }

    private fun addBubble(text: String, fromUser: Boolean) {
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = if (fromUser) Gravity.END else Gravity.START
            setPadding(0, dp(5), 0, dp(9))
        }
        val bubble = TextView(this).apply {
            this.text = text
            textSize = 15f
            setTextColor(ink)
            setPadding(dp(15), dp(12), dp(15), dp(12))
            background = rounded(
                if (fromUser) Color.rgb(74, 65, 126) else Color.argb(105, 255, 255, 255),
                20,
                if (fromUser) Color.TRANSPARENT else Color.argb(35, 255, 255, 255)
            )
            maxWidth = (resources.displayMetrics.widthPixels * 0.82f).toInt()
        }
        wrap.addView(bubble)
        transcript.addView(wrap)
        scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun restoreConversation() {
        try {
            val saved = prefs.getString("conversation", null) ?: return
            val array = JSONArray(saved)
            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                conversation.add(item)
                addBubble(item.optString("content"), item.optString("role") == "user")
            }
        } catch (_: Exception) { conversation.clear() }
    }

    private fun persistConversation() {
        prefs.edit().putString("conversation", JSONArray(conversation.toList()).toString()).apply()
    }

    private fun sendMessage() {
        if (busy) return
        val prompt = composer.text.toString().trim()
        if (prompt.isEmpty()) return
        val key = readApiKey()
        if (key.isNullOrBlank()) {
            showSettings()
            Toast.makeText(this, "Add your API key first", Toast.LENGTH_SHORT).show()
            return
        }
        composer.setText("")
        addBubble(prompt, true)
        conversation.add(JSONObject().put("role", "user").put("content", prompt))
        persistConversation()
        setBusy(true)
        worker.execute {
            try {
                val endpoint = prefs.getString("endpoint", "https://api.openai.com/v1")!!.trimEnd('/')
                val model = prefs.getString("model", "gpt-4o-mini")!!.trim()
                val payload = JSONObject().put("model", model)
                    .put("messages", JSONArray(conversation.toList())).put("stream", false)
                val connection = URL("$endpoint/chat/completions").openConnection() as HttpURLConnection
                connection.requestMethod = "POST"
                connection.connectTimeout = 20000
                connection.readTimeout = 90000
                connection.doOutput = true
                connection.setRequestProperty("Authorization", "Bearer $key")
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.use { it.write(payload.toString().toByteArray(StandardCharsets.UTF_8)) }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val body = stream.bufferedReader().use { it.readText() }
                connection.disconnect()
                if (code !in 200..299) {
                    val detail = try { JSONObject(body).optJSONObject("error")?.optString("message") ?: body } catch (_: Exception) { body }
                    throw IllegalStateException("API error $code: $detail")
                }
                val answer = JSONObject(body).getJSONArray("choices").getJSONObject(0)
                    .getJSONObject("message").optString("content", "No response returned.")
                runOnUiThread {
                    conversation.add(JSONObject().put("role", "assistant").put("content", answer))
                    persistConversation()
                    addBubble(answer, false)
                    setBusy(false)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    addBubble("Couldn't reach the API: " + (e.message ?: "Unknown error"), false)
                    setBusy(false)
                }
            }
        }
    }

    private fun setBusy(value: Boolean) {
        busy = value
        sendButton.text = if (value) "…" else "↑"
        status.text = if (value) "Magnet is thinking…" else "Connected directly to your API provider"
    }

    private fun showSettings() {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(4))
        }
        fun field(hintText: String, value: String, type: Int = InputType.TYPE_CLASS_TEXT): EditText {
            val edit = EditText(this).apply {
                hint = hintText
                setText(value)
                inputType = type
                textSize = 14f
                setSingleLine(true)
            }
            panel.addView(edit)
            return edit
        }
        panel.addView(label("API connection", 19f, Color.WHITE, true))
        panel.addView(label("Your key is encrypted locally with Android Keystore.", 12f, Color.DKGRAY))
        val keyField = field("API key", readApiKey() ?: "", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        val endpointField = field("Base URL", prefs.getString("endpoint", "https://api.openai.com/v1")!!)
        val modelField = field("Model", prefs.getString("model", "gpt-4o-mini")!!)
        AlertDialog.Builder(this).setTitle("Magnet settings").setView(panel)
            .setNegativeButton("Cancel", null)
            .setNeutralButton("New chat") { _, _ ->
                conversation.clear()
                transcript.removeAllViews()
                persistConversation()
            }
            .setPositiveButton("Save") { _, _ ->
                val newKey = keyField.text.toString().trim()
                if (newKey.isNotEmpty()) saveApiKey(newKey)
                prefs.edit()
                    .putString("endpoint", endpointField.text.toString().trim().trimEnd('/'))
                    .putString("model", modelField.text.toString().trim())
                    .apply()
                status.text = if (!readApiKey().isNullOrBlank()) "API settings saved" else "Add your API key to start chatting"
                Toast.makeText(this, "Settings saved", Toast.LENGTH_SHORT).show()
            }.show()
    }

    private fun secretKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = store.getKey("magnet_api_key", null)
        if (existing is SecretKey) return existing
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(
            "magnet_api_key",
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        return generator.generateKey()
    }

    private fun saveApiKey(value: String) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val encrypted = cipher.doFinal(value.toByteArray(StandardCharsets.UTF_8))
        prefs.edit().putString("key_iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .putString("key_data", Base64.encodeToString(encrypted, Base64.NO_WRAP)).apply()
    }

    private fun readApiKey(): String? {
        return try {
            val iv = prefs.getString("key_iv", null) ?: return null
            val data = prefs.getString("key_data", null) ?: return null
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, secretKey(),
                javax.crypto.spec.GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
            String(cipher.doFinal(Base64.decode(data, Base64.NO_WRAP)), StandardCharsets.UTF_8)
        } catch (_: Exception) { null }
    }

    override fun onDestroy() {
        worker.shutdownNow()
        super.onDestroy()
    }
}
