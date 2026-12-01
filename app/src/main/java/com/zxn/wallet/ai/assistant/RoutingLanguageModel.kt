package com.zxn.wallet.ai.assistant

import androidx.annotation.StringRes
import com.zxn.wallet.R
import com.zxn.wallet.ai.cloud.AiProvider
import com.zxn.wallet.ai.cloud.CloudClient
import com.zxn.wallet.ai.cloud.CloudError
import com.zxn.wallet.ai.cloud.CloudResult
import com.zxn.wallet.ai.cloud.isCloud
import com.zxn.wallet.ai.cloud.secretName
import com.zxn.wallet.ai.local.GemmaLocalModel
import com.zxn.wallet.data.settings.SettingsRepository
import com.zxn.wallet.security.SecretStore
import javax.inject.Inject
import javax.inject.Singleton

/** What the assistant is running on right now (shown in the banner on the AI tab). */
sealed interface AiMode {
    data class Cloud(val provider: AiProvider) : AiMode
    data class CloudNeedsKey(val provider: AiProvider) : AiMode
    /** Gemini Nano (system-managed). UNAVAILABLE here means basic mode. */
    data class OnDevice(val status: ModelStatus) : AiMode
    /** The downloaded offline model (Gemma), used when Gemini Nano isn't ready. */
    data object Offline : AiMode
}

/**
 * Picks the model the user chose in Settings → AI assistant:
 *  - GEMINI / GROQ: free-tier cloud APIs with the user's OWN key (stored encrypted, never bundled in the app).
 *  - ON_DEVICE: Gemini Nano where supported, otherwise the assistant runs in basic (rule-based) mode.
 * Whatever runs, AssistantEngine still applies the same guards (topic gate, output guard, number grounding).
 */
@Singleton
class RoutingLanguageModel @Inject constructor(
    private val nano: GeminiNanoModel,
    private val gemma: GemmaLocalModel,
    private val cloud: CloudClient,
    private val settings: SettingsRepository,
    private val secrets: SecretStore,
) : LanguageModel {
    @Volatile private var lastError: CloudError? = null
    @Volatile private var lastMode: AiMode = AiMode.OnDevice(ModelStatus.UNAVAILABLE)

    suspend fun mode(): AiMode {
        val p = settings.current().aiProvider
        val m = when {
            p.isCloud && secrets.has(p.secretName) -> AiMode.Cloud(p)
            p.isCloud -> AiMode.CloudNeedsKey(p)
            else -> {
                val n = nano.status()
                if (n != ModelStatus.READY && gemma.status() == ModelStatus.READY) AiMode.Offline else AiMode.OnDevice(n)
            }
        }
        lastMode = m
        return m
    }

    override suspend fun status(): ModelStatus = when (val m = mode()) {
        is AiMode.Cloud -> ModelStatus.READY
        is AiMode.CloudNeedsKey -> ModelStatus.UNAVAILABLE
        is AiMode.OnDevice -> m.status
        AiMode.Offline -> ModelStatus.READY
    }

    override suspend fun download() = nano.download()

    /** Follows the mode found by the last [status]/[mode] call (AssistantEngine checks status before building DATA). */
    override val factsBudget: Int get() = if (lastMode == AiMode.Offline) gemma.factsBudget else super.factsBudget

    override suspend fun complete(system: String, user: String, maxTokens: Int): String? {
        lastError = null
        val p = settings.current().aiProvider
        if (!p.isCloud) {
            return if (nano.status() == ModelStatus.READY) nano.complete(system, user, maxTokens)
            else gemma.complete(system, user, maxTokens)
        }
        val key = secrets.get(p.secretName) ?: run { lastError = CloudError.INVALID_KEY; return null }
        return when (val r = cloud.complete(p, key, system, user, maxTokens)) {
            is CloudResult.Ok -> r.text
            is CloudResult.Failed -> { lastError = r.error; null }
        }
    }

    @StringRes
    override fun lastFailure(): Int? = lastError?.let(::messageFor)

    companion object {
        @StringRes
        fun messageFor(e: CloudError): Int = when (e) {
            CloudError.INVALID_KEY -> R.string.ai_err_key
            CloudError.QUOTA -> R.string.ai_err_quota
            CloudError.NETWORK -> R.string.ai_err_network
            CloudError.SERVER -> R.string.ai_err_server
            CloudError.BLOCKED -> R.string.ai_err_blocked
        }
    }
}
