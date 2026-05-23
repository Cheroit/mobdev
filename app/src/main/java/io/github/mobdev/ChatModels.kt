package io.github.mobdev

data class ChatMessage(
    val id: Long,
    val from: String,
    val to: String,
    val text: String?,
    val imagePath: String?,
    val time: Long
)

data class SavedSession(
    val name: String,
    val password: String,
    val token: String?
)

sealed interface ApiResult<out T> {
    data class Success<T>(val value: T) : ApiResult<T>
    data object Unauthorized : ApiResult<Nothing>
    data class Failure(val error: Throwable? = null) : ApiResult<Nothing>
}

sealed interface UiEvent {
    data object Unauthorized : UiEvent
    data class LoginFailed(val unauthorized: Boolean) : UiEvent
    data object LoadingFailed : UiEvent
    data object OfflineSendingBlocked : UiEvent
}

data class AppState(
    val showLogin: Boolean = true,
    val loginName: String = "",
    val loginPassword: String = "",
    val isLoggingIn: Boolean = false,
    val username: String? = null,
    val token: String? = null,
    val channels: List<String> = emptyList(),
    val channelsLoading: Boolean = false,
    val isOnline: Boolean = true,
    val selectedChat: String? = null,
    val imagePath: String? = null,
    val messages: Map<String, List<ChatMessage>> = emptyMap(),
    val messagesLoading: Set<String> = emptySet(),
    val exhaustedChats: Set<String> = emptySet(),
    val sending: Boolean = false
)
