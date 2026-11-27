package com.example.fakewhatsapp

import android.os.Bundle
import android.os.Build
import android.Manifest
import android.content.pm.PackageManager
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.ScrollView
import android.text.Editable
import android.text.TextWatcher
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    companion object {
        const val EXTRA_CONVERSATION_ID = "com.example.fakewhatsapp.CONVERSATION_ID"
    }

    private val profilesRepository = ProfileRepository()
    private val conversationRepository = ConversationRepository()
    private val messageRepository = MessageRepository()
    private val deviceRepository = DeviceRepository()
    private val realtimeMessages = RealtimeMessages()
    private lateinit var emailInput: EditText
    private lateinit var passwordInput: EditText
    private lateinit var submitButton: Button
    private lateinit var modeButton: Button
    private lateinit var recoveryButton: Button
    private lateinit var logoutButton: Button
    private lateinit var statusText: TextView
    private lateinit var messageText: TextView
    private lateinit var profileSection: View
    private lateinit var nameInput: EditText
    private lateinit var photoUrlInput: EditText
    private lateinit var searchInput: EditText
    private lateinit var selectedProfileText: TextView
    private lateinit var profilesList: RecyclerView
    private lateinit var conversationsList: RecyclerView
    private lateinit var messagesList: RecyclerView
    private lateinit var messageInput: EditText
    private lateinit var sendMessageButton: Button
    private lateinit var typingText: TextView
    private var registrationMode = false
    private var searchJob: Job? = null
    private var selectedProfile: Profile? = null
    private var selectedConversationId: String? = null
    private var pendingConversationId: String? = null
    private var realtimeJob: Job? = null
    private var presenceJob: Job? = null
    private var typingJob: Job? = null
    private val messageAdapter = MessageAdapter()
    private val profileAdapter = ProfileAdapter { profile ->
        selectedProfile = profile
        selectedProfileText.text = getString(R.string.selected_recipient, profile.nombre)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingConversationId = intent.getStringExtra(EXTRA_CONVERSATION_ID)
        setContentView(R.layout.activity_main)
        NotificationChannels.create(this)
        requestNotificationPermission()

        emailInput = findViewById(R.id.email_input)
        passwordInput = findViewById(R.id.password_input)
        submitButton = findViewById(R.id.submit_button)
        modeButton = findViewById(R.id.mode_button)
        recoveryButton = findViewById(R.id.recovery_button)
        logoutButton = findViewById(R.id.logout_button)
        statusText = findViewById(R.id.status_text)
        messageText = findViewById(R.id.message_text)
        profileSection = findViewById(R.id.profile_section)
        nameInput = findViewById(R.id.name_input)
        photoUrlInput = findViewById(R.id.photo_url_input)
        searchInput = findViewById(R.id.search_input)
        selectedProfileText = findViewById(R.id.selected_profile_text)
        profilesList = findViewById(R.id.profiles_list)
        conversationsList = findViewById(R.id.conversations_list)
        messagesList = findViewById(R.id.messages_list)
        messageInput = findViewById(R.id.message_input)
        sendMessageButton = findViewById(R.id.send_message_button)
        typingText = findViewById(R.id.typing_text)

        profilesList.layoutManager = LinearLayoutManager(this)
        profilesList.adapter = profileAdapter
        conversationsList.layoutManager = LinearLayoutManager(this)
        conversationsList.adapter = ConversationAdapter { conversation ->
            selectedConversationId = conversation.id
            loadMessages(conversation.id, markAsRead = true)
            showMessage(getString(R.string.conversation_selected, conversation.participant.nombre))
        }
        messagesList.layoutManager = LinearLayoutManager(this)
        messagesList.adapter = messageAdapter
        submitButton.setOnClickListener { authenticate() }
        modeButton.setOnClickListener {
            registrationMode = !registrationMode
            updateMode()
        }
        recoveryButton.setOnClickListener { sendPasswordRecovery() }
        logoutButton.setOnClickListener { signOut() }
        findViewById<Button>(R.id.save_profile_button).setOnClickListener { saveProfile() }
        findViewById<Button>(R.id.create_conversation_button).setOnClickListener {
            createConversation()
        }
        sendMessageButton.setOnClickListener { sendMessage() }
        messageInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val conversationId = selectedConversationId ?: return
                typingJob?.cancel()
                typingJob = lifecycleScope.launch {
                    realtimeMessages.sendTyping(conversationId, !s.isNullOrBlank())
                    delay(1200)
                    realtimeMessages.sendTyping(conversationId, false)
                }
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })
        searchInput.setOnEditorActionListener { _, _, _ ->
            loadProfiles(searchInput.text.toString())
            true
        }
        searchInput.setOnKeyListener { _, _, _ ->
            searchJob?.cancel()
            searchJob = lifecycleScope.launch {
                delay(300)
                loadProfiles(searchInput.text.toString())
            }
            false
        }

        observeSession()
        updateMode()
    }

    private fun observeSession() {
        lifecycleScope.launch {
            val auth = SupabaseProvider.client.auth
            auth.awaitInitialization()
            auth.sessionStatus.collect { status ->
                val authenticated = status is SessionStatus.Authenticated
                statusText.text = getString(
                    if (authenticated) R.string.session_active else R.string.session_inactive
                )
                findViewById<TextView>(R.id.auth_title).visibility =
                    if (authenticated) View.GONE else View.VISIBLE
                emailInput.visibility = if (authenticated) View.GONE else View.VISIBLE
                passwordInput.visibility = if (authenticated) View.GONE else View.VISIBLE
                submitButton.visibility = if (authenticated) View.GONE else View.VISIBLE
                modeButton.visibility = if (authenticated) View.GONE else View.VISIBLE
                recoveryButton.visibility = if (authenticated) View.GONE else View.VISIBLE
                logoutButton.visibility = if (authenticated) View.VISIBLE else View.GONE
                profileSection.visibility = if (authenticated) View.VISIBLE else View.GONE
                if (authenticated) {
                    updateLastAccess()
                    registerPushToken()
                    loadCurrentProfile()
                    loadProfiles()
                    loadConversations()
                    openPendingConversation()
                    startRealtime()
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingConversationId = intent.getStringExtra(EXTRA_CONVERSATION_ID)
        if (SupabaseProvider.client.auth.currentUserOrNull() != null) {
            openPendingConversation()
        }
    }

    override fun onStart() {
        super.onStart()
        if (presenceJob?.isActive == true) return
        presenceJob = lifecycleScope.launch {
            val auth = SupabaseProvider.client.auth
            auth.awaitInitialization()
            while (true) {
                if (auth.currentUserOrNull() != null) {
                    try {
                        deviceRepository.updateLastAccess()
                        loadProfiles(searchInput.text.toString())
                        loadConversations()
                    } catch (error: Exception) {
                        showMessage(error.message ?: getString(R.string.profile_error))
                    }
                }
                delay(30_000)
            }
        }
    }

    override fun onStop() {
        presenceJob?.cancel()
        presenceJob = null
        super.onStop()
    }

    private fun openPendingConversation() {
        val conversationId = pendingConversationId ?: return
        if (SupabaseProvider.client.auth.currentUserOrNull() == null) return
        selectedConversationId = conversationId
        loadMessages(conversationId, markAsRead = true)
        pendingConversationId = null

        val mainScroll = findViewById<ScrollView>(R.id.main)
        mainScroll.post {
            val targetLocation = IntArray(2)
            val scrollLocation = IntArray(2)
            messagesList.getLocationOnScreen(targetLocation)
            mainScroll.getLocationOnScreen(scrollLocation)
            mainScroll.smoothScrollTo(0, targetLocation[1] - scrollLocation[1])
        }
    }

    private fun registerPushToken() {
        FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
            if (task.isSuccessful) {
                lifecycleScope.launch {
                    runCatching { deviceRepository.registerPushToken(task.result) }
                }
            }
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001)
        }
    }

    private fun updateLastAccess() {
        lifecycleScope.launch {
            try {
                deviceRepository.updateLastAccess()
            } catch (error: Exception) {
                showMessage(error.message ?: getString(R.string.profile_error))
            }
        }
    }

    private fun authenticate() {
        val email = emailInput.text.toString().trim()
        val password = passwordInput.text.toString()
        if (email.isBlank() || password.isBlank()) {
            showMessage(getString(R.string.auth_fields_required))
            return
        }
        setLoading(true)
        lifecycleScope.launch {
            try {
                val auth = SupabaseProvider.client.auth
                if (registrationMode) {
                    auth.signUpWith(Email) {
                        this.email = email
                        this.password = password
                    }
                    showMessage(getString(R.string.registration_sent))
                } else {
                    auth.signInWith(Email) {
                        this.email = email
                        this.password = password
                    }
                    showMessage(getString(R.string.login_success))
                }
            } catch (error: Exception) {
                showMessage(error.message ?: getString(R.string.auth_generic_error))
            } finally {
                setLoading(false)
            }
        }
    }

    private fun saveProfile() {
        val name = nameInput.text.toString().trim()
        if (name.isBlank()) {
            showMessage(getString(R.string.name_required))
            return
        }
        setLoading(true)
        lifecycleScope.launch {
            try {
                profilesRepository.saveCurrentProfile(name, photoUrlInput.text.toString().trim())
                showMessage(getString(R.string.profile_saved))
                loadProfiles()
            } catch (error: Exception) {
                showMessage(error.message ?: getString(R.string.profile_error))
            } finally {
                setLoading(false)
            }
        }
    }

    private fun loadCurrentProfile() {
        lifecycleScope.launch {
            try {
                profilesRepository.getCurrentProfile()?.let {
                    nameInput.setText(it.nombre)
                    photoUrlInput.setText(it.fotoUrl.orEmpty())
                }
            } catch (error: Exception) {
                showMessage(error.message ?: getString(R.string.profile_error))
            }
        }
    }

    private fun loadProfiles(search: String = "") {
        lifecycleScope.launch {
            try {
                profileAdapter.submitList(profilesRepository.getProfiles(search))
            } catch (error: Exception) {
                showMessage(error.message ?: getString(R.string.profile_error))
            }
        }
    }

    private fun createConversation() {
        val profile = selectedProfile
        if (profile == null) {
            showMessage(getString(R.string.select_recipient_first))
            return
        }
        setLoading(true)
        lifecycleScope.launch {
            try {
                conversationRepository.createOrGetPrivateConversation(profile.id)
                showMessage(getString(R.string.conversation_created, profile.nombre))
                loadConversations()
            } catch (error: Exception) {
                showMessage(error.message ?: getString(R.string.conversation_error))
            } finally {
                setLoading(false)
            }
        }
    }

    private fun loadConversations() {
        lifecycleScope.launch {
            try {
                val adapter = conversationsList.adapter as ConversationAdapter
                adapter.submitList(conversationRepository.getConversationPreviews())
            } catch (error: Exception) {
                showMessage(error.message ?: getString(R.string.conversation_error))
            }
        }
    }

    private fun loadMessages(conversationId: String, markAsRead: Boolean = false) {
        lifecycleScope.launch {
            try {
                messageAdapter.currentUserId = SupabaseProvider.client.auth.currentUserOrNull()?.id
                val messages = messageRepository.getMessages(conversationId)
                messageAdapter.submitList(messages)
                if (messageAdapter.itemCount > 0) {
                    messagesList.scrollToPosition(messageAdapter.itemCount - 1)
                }
                if (markAsRead) {
                    messageRepository.markReceived(conversationId)
                    messageRepository.markRead(conversationId)
                }
            } catch (error: Exception) {
                showMessage(error.message ?: getString(R.string.message_error))
            }
        }
    }

    private fun sendMessage() {
        val conversationId = selectedConversationId
        val content = messageInput.text.toString().trim()
        if (conversationId == null) {
            showMessage(getString(R.string.select_chat_first))
            return
        }
        if (content.isBlank()) return
        sendMessageButton.isEnabled = false
        lifecycleScope.launch {
            try {
                messageRepository.sendMessage(conversationId, content)
                messageInput.text.clear()
            } catch (error: Exception) {
                showMessage(error.message ?: getString(R.string.message_error))
            } finally {
                sendMessageButton.isEnabled = true
            }
        }
    }

    private fun startRealtime() {
        if (realtimeJob?.isActive == true) return
        realtimeJob = lifecycleScope.launch {
            try {
                realtimeMessages.subscribe(
                    onMessageChanged = {
                        runOnUiThread {
                            loadConversations()
                            selectedConversationId?.let { conversationId ->
                                loadMessages(conversationId)
                            }
                        }
                    },
                    onTypingChanged = { conversationId, isTyping ->
                        runOnUiThread {
                            if (selectedConversationId == conversationId) {
                                typingText.visibility = if (isTyping) View.VISIBLE else View.GONE
                            }
                        }
                    }
                )
            } catch (error: Exception) {
                showMessage(error.message ?: getString(R.string.realtime_error))
            }
        }
    }

    override fun onDestroy() {
        realtimeJob?.cancel()
        lifecycleScope.launch { realtimeMessages.unsubscribe() }
        super.onDestroy()
    }

    private fun sendPasswordRecovery() {
        val email = emailInput.text.toString().trim()
        if (email.isBlank()) {
            showMessage(getString(R.string.recovery_email_required))
            return
        }
        setLoading(true)
        lifecycleScope.launch {
            try {
                SupabaseProvider.client.auth.resetPasswordForEmail(email)
                showMessage(getString(R.string.recovery_sent))
            } catch (error: Exception) {
                showMessage(error.message ?: getString(R.string.auth_generic_error))
            } finally {
                setLoading(false)
            }
        }
    }

    private fun signOut() {
        setLoading(true)
        lifecycleScope.launch {
            try {
                SupabaseProvider.client.auth.signOut()
                showMessage(getString(R.string.logout_success))
            } catch (error: Exception) {
                showMessage(error.message ?: getString(R.string.auth_generic_error))
            } finally {
                setLoading(false)
            }
        }
    }

    private fun updateMode() {
        submitButton.text = getString(if (registrationMode) R.string.register else R.string.login)
        modeButton.text = getString(
            if (registrationMode) R.string.switch_to_login else R.string.switch_to_register
        )
    }

    private fun setLoading(loading: Boolean) {
        submitButton.isEnabled = !loading
        modeButton.isEnabled = !loading
        recoveryButton.isEnabled = !loading
        logoutButton.isEnabled = !loading
    }

    private fun showMessage(message: String) {
        messageText.text = message
    }
}
