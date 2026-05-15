package io.github.mobdev

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import okhttp3.WebSocket

class ChatViewModel(application: Application) : AndroidViewModel(application) {
    private val api = ChatApi()
    private val store = SessionStore(application)
    private var webSocket: WebSocket? = null

    var state: AppState = AppState()
        private set

    var onStateChanged: ((AppState) -> Unit)? = null
        set(value) {
            field = value
            value?.invoke(state)
        }

    var onEvent: ((UiEvent) -> Unit)? = null

    init {
        val saved = store.read()
        if (saved != null) {
            state = state.copy(
                showLogin = false,
                loginName = saved.name,
                loginPassword = saved.password,
                username = saved.name,
                token = saved.token
            )
            if (saved.token != null) {
                connectWebSocket(saved.name, saved.token)
                loadChannels()
            } else {
                login(saved.name, saved.password)
            }
        }
    }

    fun updateLoginDraft(name: String, password: String) {
        state = state.copy(loginName = name, loginPassword = password)
    }

    fun login(name: String, password: String) {
        if (state.isLoggingIn) return
        state = state.copy(
            showLogin = false,
            isLoggingIn = true,
            loginName = name,
            loginPassword = password
        )
        notifyState()
        api.login(name, password) { result ->
            when (result) {
                is ApiResult.Success -> {
                    val token = result.value
                    store.save(SavedSession(name, password, token))
                    state = state.copy(
                        showLogin = false,
                        isLoggingIn = false,
                        username = name,
                        token = token,
                        selectedChat = null,
                        imagePath = null,
                        messages = emptyMap(),
                        exhaustedChats = emptySet()
                    )
                    connectWebSocket(name, token)
                    notifyState()
                    loadChannels()
                }

                ApiResult.Unauthorized -> {
                    store.clearToken()
                    state = state.copy(showLogin = true, isLoggingIn = false, token = null)
                    notifyState()
                    onEvent?.invoke(UiEvent.LoginFailed(unauthorized = true))
                }

                is ApiResult.Failure -> {
                    state = state.copy(showLogin = true, isLoggingIn = false, token = null)
                    notifyState()
                    onEvent?.invoke(UiEvent.LoginFailed(unauthorized = false))
                }
            }
        }
    }

    fun loadChannels(force: Boolean = false) {
        val token = state.token ?: return
        if (state.channelsLoading || (state.channels.isNotEmpty() && !force)) return
        state = state.copy(channelsLoading = true)
        notifyState()
        api.channels(token) { result ->
            when (result) {
                is ApiResult.Success -> {
                    state = state.copy(channels = result.value, channelsLoading = false)
                    notifyState()
                }

                ApiResult.Unauthorized -> handleUnauthorized()
                is ApiResult.Failure -> {
                    state = state.copy(channelsLoading = false)
                    notifyState()
                    onEvent?.invoke(UiEvent.LoadingFailed)
                }
            }
        }
    }

    fun selectChat(chat: String) {
        state = state.copy(selectedChat = chat, imagePath = null)
        notifyState()
        if (state.messages[chat] == null) {
            loadOlderMessages(chat)
        }
    }

    fun closeChat() {
        state = state.copy(selectedChat = null, imagePath = null)
        notifyState()
    }

    fun openImage(path: String) {
        state = state.copy(imagePath = path)
        notifyState()
    }

    fun closeImage() {
        state = state.copy(imagePath = null)
        notifyState()
    }

    fun loadOlderMessages(chat: String? = state.selectedChat) {
        val selected = chat ?: return
        val token = state.token ?: return
        if (state.messagesLoading.contains(selected) || state.exhaustedChats.contains(selected)) return
        val beforeId = state.messages[selected]?.minOfOrNull { it.id }
        state = state.copy(messagesLoading = state.messagesLoading + selected)
        notifyState()
        api.messages(token, selected, beforeId) { result ->
            when (result) {
                is ApiResult.Success -> {
                    val existing = state.messages[selected].orEmpty()
                    val merged = (result.value + existing)
                        .distinctBy { it.id }
                        .sortedBy { it.id }
                    state = state.copy(
                        messages = state.messages + (selected to merged),
                        messagesLoading = state.messagesLoading - selected,
                        exhaustedChats = if (result.value.size < ChatApi.PAGE_SIZE) {
                            state.exhaustedChats + selected
                        } else {
                            state.exhaustedChats
                        }
                    )
                    notifyState()
                }

                ApiResult.Unauthorized -> handleUnauthorized()
                is ApiResult.Failure -> {
                    state = state.copy(messagesLoading = state.messagesLoading - selected)
                    notifyState()
                    onEvent?.invoke(UiEvent.LoadingFailed)
                }
            }
        }
    }

    fun sendText(text: String) {
        val token = state.token ?: return
        val username = state.username ?: return
        val chat = state.selectedChat ?: return
        val cleaned = text.trim()
        if (cleaned.isEmpty() || state.sending) return

        state = state.copy(sending = true)
        notifyState()
        api.sendText(token, username, chat, cleaned) { result ->
            when (result) {
                is ApiResult.Success -> {
                    val message = ChatMessage(
                        id = result.value.takeIf { it > 0 } ?: System.currentTimeMillis(),
                        from = username,
                        to = chat,
                        text = cleaned,
                        imagePath = null,
                        time = System.currentTimeMillis() / 1000L
                    )
                    state = state.copy(sending = false)
                    mergeMessage(message)
                }

                ApiResult.Unauthorized -> handleUnauthorized()
                is ApiResult.Failure -> {
                    state = state.copy(sending = false)
                    notifyState()
                    onEvent?.invoke(UiEvent.LoadingFailed)
                }
            }
        }
    }

    fun logout() {
        state.token?.let(api::logout)
        webSocket?.cancel()
        webSocket = null
        store.clearAll()
        state = AppState()
        notifyState()
    }

    fun handleBack(isLandscape: Boolean): Boolean {
        return when {
            state.imagePath != null -> {
                closeImage()
                true
            }

            state.selectedChat != null -> {
                if (isLandscape || !state.showLogin) {
                    closeChat()
                    true
                } else {
                    false
                }
            }

            else -> false
        }
    }

    fun imageUrl(kind: String, path: String): String = api.imageUrl(kind, path)

    override fun onCleared() {
        webSocket?.cancel()
        super.onCleared()
    }

    private fun connectWebSocket(username: String, token: String) {
        webSocket?.cancel()
        webSocket = api.connectWebSocket(username, token, ::mergeMessage)
    }

    private fun mergeMessage(message: ChatMessage) {
        val chat = message.to.ifBlank { state.selectedChat.orEmpty() }
        if (chat.isBlank()) return
        val updated = (state.messages[chat].orEmpty() + message)
            .distinctBy { it.id }
            .sortedBy { it.id }
        state = state.copy(messages = state.messages + (chat to updated))
        notifyState()
    }

    private fun handleUnauthorized() {
        webSocket?.cancel()
        webSocket = null
        store.clearToken()
        state = state.copy(
            showLogin = true,
            token = null,
            username = null,
            selectedChat = null,
            imagePath = null,
            isLoggingIn = false,
            channelsLoading = false,
            messagesLoading = emptySet()
        )
        notifyState()
        onEvent?.invoke(UiEvent.Unauthorized)
    }

    private fun notifyState() {
        onStateChanged?.invoke(state)
    }
}
