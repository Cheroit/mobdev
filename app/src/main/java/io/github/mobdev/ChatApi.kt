package io.github.mobdev

import android.net.Uri
import android.os.Handler
import android.os.Looper
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class ChatApi {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val baseUrl = "https://faerytea.name/".toHttpUrl()
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    fun login(name: String, password: String, callback: (ApiResult<String>) -> Unit) {
        val body = JSONObject()
            .put("name", name)
            .put("pwd", password)
            .toString()
            .toRequestBody(jsonMediaType)
        val request = Request.Builder()
            .url(baseUrl.newBuilder().addPathSegment("login").build())
            .post(body)
            .build()
        enqueue(request, callback) { response ->
            response.body?.string()?.trim().orEmpty()
        }
    }

    fun channels(token: String, callback: (ApiResult<List<String>>) -> Unit) {
        val request = authorizedBuilder(token)
            .url(baseUrl.newBuilder().addPathSegment("channels").build())
            .get()
            .build()
        enqueue(request, callback) { response ->
            response.body?.string().orEmpty().asStringArray()
        }
    }

    fun messages(
        token: String,
        chat: String,
        beforeId: Long?,
        callback: (ApiResult<List<ChatMessage>>) -> Unit
    ) {
        val url = baseUrl.newBuilder()
            .addPathSegment("channel")
            .addPathSegment(chat)
            .addQueryParameter("limit", PAGE_SIZE.toString())
            .addQueryParameter("lastKnownId", (beforeId ?: INITIAL_LAST_KNOWN_ID).toString())
            .addQueryParameter("reverse", "true")
            .build()
        val request = authorizedBuilder(token).url(url).get().build()
        enqueue(request, callback) { response ->
            response.body?.string().orEmpty()
                .asMessageArray()
                .sortedBy { it.id }
        }
    }

    fun messagesAfter(
        token: String,
        chat: String,
        afterId: Long,
        callback: (ApiResult<List<ChatMessage>>) -> Unit
    ) {
        val url = baseUrl.newBuilder()
            .addPathSegment("channel")
            .addPathSegment(chat)
            .addQueryParameter("limit", PAGE_SIZE.toString())
            .addQueryParameter("lastKnownId", afterId.toString())
            .addQueryParameter("reverse", "false")
            .build()
        val request = authorizedBuilder(token).url(url).get().build()
        enqueue(request, callback) { response ->
            response.body?.string().orEmpty()
                .asMessageArray()
                .sortedBy { it.id }
        }
    }

    fun sendText(
        token: String,
        from: String,
        chat: String,
        text: String,
        callback: (ApiResult<Long>) -> Unit
    ) {
        val body = JSONObject()
            .put("from", from)
            .put("to", chat)
            .put(
                "data",
                JSONObject().put("Text", JSONObject().put("text", text))
            )
            .toString()
            .toRequestBody(jsonMediaType)
        val request = authorizedBuilder(token)
            .url(baseUrl.newBuilder().addPathSegment("messages").build())
            .post(body)
            .build()
        enqueue(request, callback) { response ->
            response.body?.string()?.trim()?.toLongOrNull() ?: 0L
        }
    }

    fun logout(token: String) {
        val request = authorizedBuilder(token)
            .url(baseUrl.newBuilder().addPathSegment("logout").build())
            .post(ByteArray(0).toRequestBody(null))
            .build()
        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) = Unit
            override fun onResponse(call: Call, response: Response) {
                response.close()
            }
        })
    }

    fun connectWebSocket(
        username: String,
        token: String,
        onMessage: (ChatMessage) -> Unit
    ): WebSocket {
        val url = "wss://faerytea.name/ws/${Uri.encode(username)}?token=${Uri.encode(token)}"
        val request = Request.Builder().url(url).build()
        return client.newWebSocket(
            request,
            object : WebSocketListener() {
                override fun onMessage(webSocket: WebSocket, text: String) {
                    val message = runCatching {
                        JSONObject(text)
                            .optJSONObject("NewMessage")
                            ?.optJSONObject("msg")
                            ?.toChatMessage()
                    }.getOrNull()
                    if (message != null) {
                        mainHandler.post { onMessage(message) }
                    }
                }
            }
        )
    }

    fun imageUrl(kind: String, path: String): String {
        return baseUrl.newBuilder()
            .addPathSegment(kind)
            .addEncodedPathSegments(Uri.encode(path, "/"))
            .build()
            .toString()
    }

    private fun authorizedBuilder(token: String): Request.Builder {
        return Request.Builder().header("X-Auth-Token", token)
    }

    private fun <T> enqueue(
        request: Request,
        callback: (ApiResult<T>) -> Unit,
        parser: (Response) -> T
    ) {
        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                post(callback, ApiResult.Failure(e))
            }

            override fun onResponse(call: Call, response: Response) {
                response.use {
                    when {
                        it.code == HTTP_UNAUTHORIZED -> post(callback, ApiResult.Unauthorized)
                        !it.isSuccessful -> post(callback, ApiResult.Failure())
                        else -> {
                            val parsed = runCatching { parser(it) }
                            post(
                                callback,
                                parsed.fold(
                                    onSuccess = { value -> ApiResult.Success(value) },
                                    onFailure = { error -> ApiResult.Failure(error) }
                                )
                            )
                        }
                    }
                }
            }
        })
    }

    private fun <T> post(callback: (ApiResult<T>) -> Unit, result: ApiResult<T>) {
        mainHandler.post { callback(result) }
    }

    private fun String.asStringArray(): List<String> {
        val array = JSONArray(this)
        return List(array.length()) { index -> array.getString(index) }
    }

    private fun String.asMessageArray(): List<ChatMessage> {
        val array = JSONArray(this)
        return List(array.length()) { index -> array.getJSONObject(index).toChatMessage() }
    }

    private fun JSONObject.toChatMessage(): ChatMessage {
        val data = optJSONObject("data")
        val text = data?.optJSONObject("Text")?.takeIf { it.has("text") }?.optString("text")
        val image = data?.optJSONObject("Image")?.takeIf { it.has("link") }?.optString("link")
        return ChatMessage(
            id = optString("id").toLongOrNull() ?: optLong("id", 0L),
            from = optString("from"),
            to = optString("to", DEFAULT_CHANNEL),
            text = text,
            imagePath = image,
            time = optString("time").toLongOrNull() ?: optLong("time", 0L)
        )
    }

    companion object {
        const val PAGE_SIZE = 20
        private const val INITIAL_LAST_KNOWN_ID = Int.MAX_VALUE.toLong()
        private const val HTTP_UNAUTHORIZED = 401
        private const val DEFAULT_CHANNEL = "1@channel"
    }
}
