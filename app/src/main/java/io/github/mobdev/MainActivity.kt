package io.github.mobdev

import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.setPadding
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton

class MainActivity : AppCompatActivity() {
    private lateinit var viewModel: ChatViewModel
    private val imageLoader = ImageLoader()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        viewModel = ViewModelProvider(this)[ChatViewModel::class.java]
        viewModel.onStateChanged = ::render
        viewModel.onEvent = ::showEvent
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (!viewModel.handleBack(isLandscape())) {
                        finish()
                    }
                }
            }
        )
    }

    private fun render(state: AppState) {
        supportActionBar?.title = when {
            state.showLogin || state.isLoggingIn -> getString(R.string.login_title)
            state.selectedChat != null -> state.selectedChat
            else -> getString(R.string.chats_title)
        }

        val content = when {
            state.isLoggingIn -> createLoadingScreen()
            state.showLogin -> createLoginScreen(state)
            state.imagePath != null -> createImageScreen(state.imagePath)
            isLandscape() -> createLandscapeScreen(state)
            state.selectedChat != null -> createMessagesPanel(state, fullScreen = true)
            else -> createChatsPanel(state, fullScreen = true)
        }
        setContentView(content)
    }

    private fun createLoginScreen(state: AppState): View {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24))
            layoutParams = fullMatchParams()
        }

        val title = TextView(this).apply {
            text = getString(R.string.login_title)
            textSize = 28f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }
        val name = EditText(this).apply {
            hint = getString(R.string.login_name_hint)
            setSingleLine(true)
            setText(state.loginName)
        }
        val password = EditText(this).apply {
            hint = getString(R.string.login_password_hint)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setSingleLine(true)
            setText(state.loginPassword)
        }
        val watcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                viewModel.updateLoginDraft(name.text.toString(), password.text.toString())
            }

            override fun afterTextChanged(s: Editable?) = Unit
        }
        name.addTextChangedListener(watcher)
        password.addTextChangedListener(watcher)

        val button = MaterialButton(this).apply {
            text = getString(R.string.login_button)
            setOnClickListener {
                viewModel.login(name.text.toString(), password.text.toString())
            }
        }

        container.addView(title, marginParams(top = 0, bottom = 24))
        container.addView(name, matchWrapParams())
        container.addView(password, matchWrapParams())
        container.addView(button, matchWrapParams(top = 16))
        return container
    }

    private fun createLoadingScreen(): View {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24))
            addView(ProgressBar(this@MainActivity))
            addView(
                TextView(this@MainActivity).apply {
                    text = getString(R.string.login_progress)
                    gravity = Gravity.CENTER
                    textSize = 18f
                },
                marginParams(top = 16)
            )
        }
    }

    private fun createLandscapeScreen(state: AppState): View {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = fullMatchParams()
            addView(
                createChatsPanel(state, fullScreen = false),
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.38f)
            )
            addView(View(this@MainActivity).apply {
                setBackgroundColor(ContextCompat.getColor(this@MainActivity, android.R.color.darker_gray))
            }, LinearLayout.LayoutParams(dp(1), ViewGroup.LayoutParams.MATCH_PARENT))
            addView(
                state.selectedChat?.let { createMessagesPanel(state, fullScreen = false) }
                    ?: createChooseChatScreen(),
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.62f)
            )
        }
    }

    private fun createChatsPanel(state: AppState, fullScreen: Boolean): View {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16))
            if (fullScreen) {
                layoutParams = fullMatchParams()
            }

            val header = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(
                    TextView(this@MainActivity).apply {
                        text = getString(R.string.chats_title)
                        textSize = 24f
                        typeface = Typeface.DEFAULT_BOLD
                    },
                    LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                )
                addView(
                    MaterialButton(this@MainActivity).apply {
                        text = getString(R.string.logout_button)
                        setOnClickListener { viewModel.logout() }
                    }
                )
            }
            addView(header, matchWrapParams())
            addOfflineBanner(state)

            when {
                state.channelsLoading -> addCenteredStatus(R.string.loading)
                state.channels.isEmpty() -> addCenteredStatus(R.string.empty_chats)
                else -> addView(
                    RecyclerView(this@MainActivity).apply {
                        layoutManager = LinearLayoutManager(this@MainActivity)
                        adapter = ChatAdapter(state.channels, state.selectedChat, viewModel::selectChat)
                    },
                    LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        0,
                        1f
                    )
                )
            }
        }
    }

    private fun createChooseChatScreen(): View {
        return FrameLayout(this).apply {
            addView(
                TextView(this@MainActivity).apply {
                    text = getString(R.string.choose_chat)
                    textSize = 22f
                    gravity = Gravity.CENTER
                },
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
        }
    }

    private fun createMessagesPanel(state: AppState, fullScreen: Boolean): View {
        val chat = state.selectedChat ?: return createChooseChatScreen()
        val messages = state.messages[chat].orEmpty()
        val isLoading = state.messagesLoading.contains(chat)
        val isExhausted = state.exhaustedChats.contains(chat)

        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12))
            if (fullScreen) {
                layoutParams = fullMatchParams()
            }

            val header = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                if (fullScreen) {
                    addView(
                        MaterialButton(this@MainActivity).apply {
                            text = getString(R.string.back_to_chats_button)
                            setOnClickListener { viewModel.closeChat() }
                        }
                    )
                }
                addView(
                    TextView(this@MainActivity).apply {
                        text = chat
                        textSize = 22f
                        typeface = Typeface.DEFAULT_BOLD
                        setPadding(dp(8), 0, 0, 0)
                    },
                    LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                )
            }
            addView(header, matchWrapParams())
            addOfflineBanner(state)

            if (!isExhausted || isLoading) {
                addView(
                    MaterialButton(this@MainActivity).apply {
                        text = if (isLoading) getString(R.string.loading) else getString(R.string.load_more)
                        isEnabled = !isLoading && state.isOnline
                        setOnClickListener { viewModel.loadOlderMessages(chat) }
                    },
                    matchWrapParams(top = 8)
                )
            }

            if (messages.isEmpty() && !isLoading) {
                addCenteredStatus(R.string.empty_messages)
            } else {
                addView(
                    RecyclerView(this@MainActivity).apply {
                        layoutManager = LinearLayoutManager(this@MainActivity)
                        adapter = MessageAdapter(messages, imageLoader, viewModel::imageUrl, viewModel::openImage)
                        if (messages.isNotEmpty()) {
                            post { scrollToPosition(messages.lastIndex) }
                        }
                    },
                    LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        0,
                        1f
                    )
                )
            }

            val input = EditText(this@MainActivity).apply {
                hint = getString(R.string.message_hint)
                minLines = 1
                maxLines = 4
            }
            val sendButton = MaterialButton(this@MainActivity).apply {
                text = getString(R.string.send_button)
                isEnabled = !state.sending && state.isOnline
                setOnClickListener {
                    viewModel.sendText(input.text.toString())
                    input.text.clear()
                }
            }
            addView(
                LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    addView(input, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                    addView(sendButton, marginParams(left = 8))
                },
                matchWrapParams(top = 8)
            )
        }
    }

    private fun createImageScreen(path: String): View {
        val url = viewModel.imageUrl("img", path)
        return FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            layoutParams = fullMatchParams()
            addView(
                ImageView(this@MainActivity).apply {
                    contentDescription = getString(R.string.image_content_description)
                    adjustViewBounds = true
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    imageLoader.load(url, this)
                },
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
            addView(
                MaterialButton(this@MainActivity).apply {
                    text = getString(R.string.close_image)
                    setOnClickListener { viewModel.closeImage() }
                },
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP or Gravity.END
                ).apply {
                    setMargins(dp(16), dp(16), dp(16), dp(16))
                }
            )
        }
    }

    private fun showEvent(event: UiEvent) {
        when (event) {
            UiEvent.Unauthorized -> AlertDialog.Builder(this)
                .setTitle(R.string.unauthorized_title)
                .setMessage(R.string.unauthorized_message)
                .setPositiveButton(android.R.string.ok, null)
                .show()

            is UiEvent.LoginFailed -> AlertDialog.Builder(this)
                .setTitle(R.string.login_error_title)
                .setMessage(
                    if (event.unauthorized) {
                        R.string.login_error_bad_credentials
                    } else {
                        R.string.login_error_network
                    }
                )
                .setPositiveButton(android.R.string.ok, null)
                .show()

            UiEvent.LoadingFailed -> AlertDialog.Builder(this)
                .setMessage(R.string.connection_error)
                .setPositiveButton(android.R.string.ok, null)
                .show()

            UiEvent.OfflineSendingBlocked -> AlertDialog.Builder(this)
                .setMessage(R.string.offline_send_blocked)
                .setPositiveButton(android.R.string.ok, null)
                .show()
        }
    }

    private fun LinearLayout.addOfflineBanner(state: AppState) {
        if (state.isOnline) return
        addView(
            TextView(this@MainActivity).apply {
                text = getString(R.string.offline_status)
                setTextColor(Color.WHITE)
                setBackgroundColor(ContextCompat.getColor(this@MainActivity, android.R.color.darker_gray))
                setPadding(dp(12), dp(8), dp(12), dp(8))
            },
            matchWrapParams(top = 8, bottom = 8)
        )
    }

    private fun LinearLayout.addCenteredStatus(textRes: Int) {
        addView(
            TextView(this@MainActivity).apply {
                text = getString(textRes)
                gravity = Gravity.CENTER
                textSize = 18f
            },
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )
    }

    private fun isLandscape(): Boolean {
        return resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun fullMatchParams(): ViewGroup.LayoutParams {
        return ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
    }

    private fun matchWrapParams(
        left: Int = 0,
        top: Int = 0,
        right: Int = 0,
        bottom: Int = 0
    ): LinearLayout.LayoutParams {
        return marginParams(left, top, right, bottom).apply {
            width = ViewGroup.LayoutParams.MATCH_PARENT
        }
    }

    private fun marginParams(
        left: Int = 0,
        top: Int = 0,
        right: Int = 0,
        bottom: Int = 0
    ): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            setMargins(dp(left), dp(top), dp(right), dp(bottom))
        }
    }

    private class ChatAdapter(
        private val chats: List<String>,
        private val selectedChat: String?,
        private val onClick: (String) -> Unit
    ) : RecyclerView.Adapter<TextViewHolder>() {
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TextViewHolder {
            val view = TextView(parent.context).apply {
                textSize = 18f
                setPadding(24)
                minHeight = 56
                gravity = Gravity.CENTER_VERTICAL
            }
            return TextViewHolder(view)
        }

        override fun onBindViewHolder(holder: TextViewHolder, position: Int) {
            val chat = chats[position]
            val isSelected = chat == selectedChat
            holder.textView.text = chat
            holder.textView.contentDescription = if (isSelected) {
                holder.textView.context.getString(R.string.selected_chat_format, chat)
            } else {
                chat
            }
            holder.textView.typeface = if (isSelected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            holder.textView.setBackgroundColor(
                if (isSelected) {
                    ContextCompat.getColor(holder.textView.context, android.R.color.holo_blue_light)
                } else {
                    Color.TRANSPARENT
                }
            )
            holder.textView.setOnClickListener { onClick(chat) }
        }

        override fun getItemCount(): Int = chats.size
    }

    private class MessageAdapter(
        private val messages: List<ChatMessage>,
        private val imageLoader: ImageLoader,
        private val imageUrl: (String, String) -> String,
        private val onImageClick: (String) -> Unit
    ) : RecyclerView.Adapter<MessageViewHolder>() {
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MessageViewHolder {
            val container = LinearLayout(parent.context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(16)
            }
            val author = TextView(parent.context).apply {
                typeface = Typeface.DEFAULT_BOLD
                textSize = 14f
            }
            val text = TextView(parent.context).apply {
                textSize = 17f
            }
            val image = ImageView(parent.context).apply {
                adjustViewBounds = true
                maxHeight = (280 * resources.displayMetrics.density).toInt()
                scaleType = ImageView.ScaleType.CENTER_CROP
                contentDescription = context.getString(R.string.image_content_description)
            }
            container.addView(author)
            container.addView(text)
            container.addView(
                image,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    setMargins(0, 8, 0, 8)
                }
            )
            return MessageViewHolder(container, author, text, image)
        }

        override fun onBindViewHolder(holder: MessageViewHolder, position: Int) {
            val message = messages[position]
            val body = message.text
            val imagePath = message.imagePath
            holder.author.text = message.from
            holder.body.text = body.orEmpty()
            holder.body.visibility = if (body.isNullOrBlank()) View.GONE else View.VISIBLE
            holder.image.visibility = if (imagePath.isNullOrBlank()) View.GONE else View.VISIBLE
            if (!imagePath.isNullOrBlank()) {
                imageLoader.load(imageUrl("thumb", imagePath), holder.image)
                holder.image.setOnClickListener { onImageClick(imagePath) }
            } else {
                holder.image.setOnClickListener(null)
            }
        }

        override fun getItemCount(): Int = messages.size
    }

    private class TextViewHolder(val textView: TextView) : RecyclerView.ViewHolder(textView)

    private class MessageViewHolder(
        itemView: View,
        val author: TextView,
        val body: TextView,
        val image: ImageView
    ) : RecyclerView.ViewHolder(itemView)
}
