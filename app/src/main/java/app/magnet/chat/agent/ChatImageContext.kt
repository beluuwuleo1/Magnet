package app.magnet.chat.agent

import app.magnet.chat.core.ChatMessage
import app.magnet.chat.core.ImageData
import app.magnet.chat.core.Role

/** Attach recent pictures actually shown in assistant messages to the next Chat request. */
internal object ChatImageContext {
    private val markdownImage = Regex("!\\[([^\\]]*)]\\((https?://(?:[^()\\s]|\\([^()\\s]*\\))+)\\)")

    suspend fun attach(history: List<ChatMessage>, resolve: (app.magnet.chat.core.ImageRef) -> ImageData? = { null }, load: suspend (String) -> ImageData?): List<ChatMessage> {
        val userIndex = history.indexOfLast { it.role == Role.USER }
        if (userIndex < 0) return history
        val available = (ContextHygiene.MAX_CONTEXT_IMAGES - history[userIndex].imageData.size).coerceAtLeast(0)
        if (available == 0) return history
        val inventory = app.magnet.chat.tools.ChatImageInventory.from(history)
        val candidates = app.magnet.chat.tools.ChatImageInventory.from(history.take(userIndex))
            .filter { it.displayRole != "user" }.take(available)
        if (candidates.isEmpty()) return history
        val found = candidates.mapNotNull { source ->
            val data = when (source) {
                is app.magnet.chat.tools.ChatImageSource.Remote -> load(source.url)
                is app.magnet.chat.tools.ChatImageSource.Stored -> resolve(source.ref)
            }
            data?.let { source to it }
        }
        val note = if (found.isEmpty()) "[Pictures shown earlier could not be loaded for visual inspection.]"
            else "[Images attached for context are pictures shown earlier in this chat, in this exact attachment order: " + found.joinToString { (source, _) ->
                "image_id=${source.id}, image_number=${inventory.indexOfFirst { it.id == source.id } + 1}, caption=${source.label}, url=" +
                    ((source as? app.magnet.chat.tools.ChatImageSource.Remote)?.url ?: (source as? app.magnet.chat.tools.ChatImageSource.Stored)?.ref?.sourceUrl.orEmpty())
            } + ". They are not new user uploads. Other listed images are not implicitly attached; inspect their image_id if needed.]"
        return history.toMutableList().also { result ->
            val user = result[userIndex]
            result[userIndex] = user.copy(text = user.text + "\n\n" + note, imageData = user.imageData + found.map { it.second })
        }
    }
}
