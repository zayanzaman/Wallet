package com.zxn.wallet.ui.aisettings

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zxn.wallet.R
import com.zxn.wallet.ai.assistant.RoutingLanguageModel
import com.zxn.wallet.ai.cloud.AiProvider
import com.zxn.wallet.ai.cloud.CloudApi
import com.zxn.wallet.ai.cloud.CloudClient
import com.zxn.wallet.ai.cloud.CloudResult
import com.zxn.wallet.ai.cloud.isCloud
import com.zxn.wallet.ai.cloud.secretName
import com.zxn.wallet.ai.local.DeviceCheck
import com.zxn.wallet.ai.local.DeviceSupport
import com.zxn.wallet.ai.local.ModelManager
import com.zxn.wallet.ai.local.ModelState
import com.zxn.wallet.data.settings.SettingsRepository
import com.zxn.wallet.security.SecretStore
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AiSettingsUiState(
    val provider: AiProvider = AiProvider.ON_DEVICE,
    /** Which providers already have a saved key (the key itself is never shown again). */
    val savedKeys: Set<AiProvider> = emptySet(),
    val testing: Boolean = false,
    @StringRes val message: Int? = null,
    val messageIsError: Boolean = false,
    val model: ModelState = ModelState.NotInstalled,
    val modelBytes: Long = 0,
    val downloadConfigured: Boolean = false,
    val device: DeviceSupport = DeviceSupport.SUPPORTED,
)

@HiltViewModel
class AiSettingsViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val secrets: SecretStore,
    private val client: CloudClient,
    private val models: ModelManager,
    app: android.app.Application,
) : ViewModel() {
    private val _state = MutableStateFlow(AiSettingsUiState())
    val state: StateFlow<AiSettingsUiState> = _state

    init {
        viewModelScope.launch {
            val p = settings.current().aiProvider
            _state.update { it.copy(provider = p, savedKeys = savedKeys()) }
        }
        _state.update { it.copy(modelBytes = models.spec.bytes, downloadConfigured = models.spec.downloadConfigured, device = DeviceCheck.check(app)) }
        viewModelScope.launch { models.state.collect { m -> _state.update { it.copy(model = m) } } }
    }

    private suspend fun savedKeys(): Set<AiProvider> = withContext(Dispatchers.IO) {
        AiProvider.entries.filter { it.isCloud && secrets.has(it.secretName) }.toSet()
    }

    fun choose(p: AiProvider) {
        viewModelScope.launch {
            settings.setAiProvider(p)
            _state.update { it.copy(provider = p, message = null) }
        }
    }

    /** Validates the format, stores the key encrypted, then makes one tiny test request. */
    fun saveKey(p: AiProvider, raw: String) {
        val key = raw.trim()
        if (!CloudApi.looksLikeKey(key)) {
            _state.update { it.copy(message = R.string.ai_key_invalid_format, messageIsError = true) }
            return
        }
        viewModelScope.launch {
            withContext(Dispatchers.IO) { secrets.put(p.secretName, key) }
            settings.setAiProvider(p)
            _state.update { it.copy(provider = p, savedKeys = savedKeys(), message = null) }
            test(p)
        }
    }

    fun removeKey(p: AiProvider) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { secrets.remove(p.secretName) }
            _state.update { it.copy(savedKeys = savedKeys(), message = R.string.ai_key_removed, messageIsError = false) }
        }
    }

    fun test(p: AiProvider = _state.value.provider) {
        if (!p.isCloud) return
        viewModelScope.launch {
            _state.update { it.copy(testing = true, message = null) }
            val key = withContext(Dispatchers.IO) { secrets.get(p.secretName) }
            val result = if (key == null) null else client.complete(p, key, "Reply with the single word OK.", "Connection test", 16)
            _state.update {
                when (result) {
                    null -> it.copy(testing = false, message = R.string.ai_err_key, messageIsError = true)
                    is CloudResult.Ok -> it.copy(testing = false, message = R.string.ai_test_ok, messageIsError = false)
                    is CloudResult.Failed -> it.copy(testing = false, message = RoutingLanguageModel.messageFor(result.error), messageIsError = true)
                }
            }
        }
    }

    // Offline model (Qwen 2.5 0.5B). Opting in here also counts as having seen the intro on the Ask AI tab.
    fun downloadModel() { viewModelScope.launch { settings.setAiIntroSeen(); settings.setAiProvider(AiProvider.ON_DEVICE) }; _state.update { it.copy(provider = AiProvider.ON_DEVICE) }; models.download() }
    fun cancelModel() = models.cancel()
    fun deleteModel() = models.delete()
    fun importModel(uri: android.net.Uri) { viewModelScope.launch { settings.setAiIntroSeen(); settings.setAiProvider(AiProvider.ON_DEVICE) }; _state.update { it.copy(provider = AiProvider.ON_DEVICE) }; models.import(uri) }
}
