package app.magnet.chat.artifacts

import android.content.Context

object PreviewPreferences {
    private const val STORE = "aether_preview_options"
    fun automatic(context: Context): Boolean = context.getSharedPreferences(STORE, Context.MODE_PRIVATE).getBoolean("automatic", true)
    fun setAutomatic(context: Context, enabled: Boolean) {
        context.getSharedPreferences(STORE, Context.MODE_PRIVATE).edit().putBoolean("automatic", enabled).apply()
    }
}
