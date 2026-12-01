package com.zxn.wallet.ui.assistant

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zxn.wallet.ai.assistant.AiMode
import com.zxn.wallet.ai.assistant.AssistantEngine
import com.zxn.wallet.ai.assistant.ChatTurn
import com.zxn.wallet.ai.assistant.GeminiNanoModel
import com.zxn.wallet.ai.assistant.ModelStatus
import com.zxn.wallet.ai.assistant.RoutingLanguageModel
import com.zxn.wallet.ai.cloud.AiProvider
import com.zxn.wallet.ai.local.DeviceCheck
import com.zxn.wallet.ai.local.DeviceSupport
import com.zxn.wallet.ai.local.ModelManager
import com.zxn.wallet.ai.local.ModelState
import com.zxn.wallet.data.settings.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChatMessage(val id: Long, val fromUser: Boolean, val text: String, val onTopic: Boolean = true)

data class AssistantUiState(
    val messages: List<ChatMessage> = emptyList(),
    val suggestions: List<String> = emptyList(),
    val busy: Boolean = false,
    val mode: AiMode = AiMode.OnDevice(ModelStatus.UNAVAILABLE),
    /** Full-screen "Enable AI" intro (first visit, or reopened from the banner). */
    val showIntro: Boolean = false,
    val model: ModelState = ModelState.NotInstalled,
    val modelBytes: Long = 0,
    val downloadConfigured: Boolean = false,
    val device: DeviceSupport = DeviceSupport.SUPPORTED,
    val nanoReady: Boolean = false,
)

/** Chat history lives only in memory (not persisted) — it disappears when the app process ends. */
@HiltViewModel
class AssistantViewModel @Inject constructor(
    app: Application,
    private val engine: AssistantEngine,
    private val router: RoutingLanguageModel,
    private val nano: GeminiNanoModel,
    private val models: ModelManager,
    private val settings: SettingsRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(
        AssistantUiState(
            suggestions = engine.examples,
            modelBytes = models.spec.bytes,
            downloadConfigured = models.spec.downloadConfigured,
            device = DeviceCheck.check(app),
        ),
    )
    val state: StateFlow<AssistantUiState> = _state
    private var nextId = 1L

    init {
        refreshModel()
        viewModelScope.launch {
            if (!settings.current().aiIntroSeen) _state.update { it.copy(showIntro = true) }
        }
        viewModelScope.launch {
            models.state.collect { m ->
                val wasInstalled = _state.value.model is ModelState.Installed
                _state.update { it.copy(model = m) }
                if ((m is ModelState.Installed) != wasInstalled) refreshModel()
            }
        }
    }

    fun refreshModel() {
        viewModelScope.launch {
            val nanoReady = nano.status() == ModelStatus.READY
            _state.update { it.copy(mode = router.mode(), nanoReady = nanoReady) }
        }
    }

    fun openIntro() = _state.update { it.copy(showIntro = true) }

    /** "Not now" / "Use Gemini Nano": closes the intro for good (it can be reopened from the banner). */
    fun dismissIntro() {
        _state.update { it.copy(showIntro = false) }
        viewModelScope.launch { settings.setAiIntroSeen() }
    }

    /** "Enable AI and download": on-device mode + start the (resumable, hash-checked) model download. */
    fun enableOffline() {
        dismissIntro()
        viewModelScope.launch {
            settings.setAiProvider(AiProvider.ON_DEVICE)
            models.download()
            refreshModel()
        }
    }

    fun cancelDownload() = models.cancel()
    fun retryDownload() = models.download()

    fun enableOnDeviceModel() {
        viewModelScope.launch {
            _state.update { it.copy(mode = AiMode.OnDevice(ModelStatus.DOWNLOADING)) }
            engine.model.download()
            refreshModel()
        }
    }

    fun clear() = _state.update { it.copy(messages = emptyList(), suggestions = engine.examples) }

    fun send(raw: String) {
        if (_state.value.busy || raw.isBlank()) return
        val history = _state.value.messages.takeLast(6).map { ChatTurn(it.fromUser, it.text, it.onTopic) }
        _state.update { it.copy(busy = true, messages = it.messages + ChatMessage(nextId++, true, raw.trim().take(400)), suggestions = emptyList()) }
        viewModelScope.launch {
            val reply = engine.ask(raw, history)
            _state.update { it.copy(busy = false, messages = it.messages + ChatMessage(nextId++, false, reply.text, reply.onTopic), suggestions = reply.suggestions) }
        }
    }
}
