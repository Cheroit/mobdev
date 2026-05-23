package io.github.mobdev

import android.content.Context
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject

class ChatCacheStore(context: Context) {
    private val preferences = context.getSharedPreferences("chat_cache", Context.MODE_PRIVATE)

    fun readChannels(): List<String> {
        return runCatching {
            val raw = preferences.getString(KEY_CHANNELS, null) ?: return emptyList()
            val array = JSONArray(raw)
            List(array.length()) { index -> array.getString(index) }
        }.getOrDefault(emptyList())
    }

    fun saveChannels(channels: List<String>) {
        preferences.edit {
            putString(KEY_CHANNELS, JSONArray(channels).toString())
        }
    }

    fun readMessages(): Map<String, List<ChatMessage>> {
        return runCatching {
            val raw = preferences.getString(KEY_MESSAGES, null) ?: return emptyMap()
            val root = JSONObject(raw)
            root.keys().asSequence().associateWith { chat ->
                val array = root.getJSONArray(chat)
                List(array.length()) { index ->
                    array.getJSONObject(index).toChatMessage()
                }.distinctBy { it.id }.sortedBy { it.id }
            }
        }.getOrDefault(emptyMap())
    }

    fun saveMessages(chat: String, messages: List<ChatMessage>) {
        val current = readMessages().toMutableMap()
        current[chat] = messages.distinctBy { it.id }.sortedBy { it.id }
        preferences.edit {
            putString(KEY_MESSAGES, current.toJson().toString())
        }
    }

    private fun Map<String, List<ChatMessage>>.toJson(): JSONObject {
        val root = JSONObject()
        forEach { (chat, messages) ->
            val array = JSONArray()
            messages.forEach { message -> array.put(message.toJson()) }
            root.put(chat, array)
        }
        return root
    }

    private fun ChatMessage.toJson(): JSONObject {
        return JSONObject()
            .put("id", id)
            .put("from", from)
            .put("to", to)
            .put("text", text)
            .put("imagePath", imagePath)
            .put("time", time)
    }

    private fun JSONObject.toChatMessage(): ChatMessage {
        return ChatMessage(
            id = optLong("id"),
            from = optString("from"),
            to = optString("to"),
            text = optStringOrNull("text"),
            imagePath = optStringOrNull("imagePath"),
            time = optLong("time")
        )
    }

    private fun JSONObject.optStringOrNull(name: String): String? {
        return if (isNull(name)) null else optString(name)
    }

    private companion object {
        const val KEY_CHANNELS = "channels"
        const val KEY_MESSAGES = "messages"
    }
}
