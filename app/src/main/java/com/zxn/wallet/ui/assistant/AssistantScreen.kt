package com.zxn.wallet.ui.assistant

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zxn.wallet.R
import com.zxn.wallet.ai.assistant.AiMode
import com.zxn.wallet.ai.assistant.ModelStatus
import com.zxn.wallet.ai.cloud.AiProvider
import com.zxn.wallet.ai.guard.InputGuard
import com.zxn.wallet.ai.local.ModelError
import com.zxn.wallet.ai.local.ModelState
import androidx.compose.material3.LinearProgressIndicator
import com.zxn.wallet.ui.components.FlatTextField
import com.zxn.wallet.ui.components.IconCircle

@Composable
fun AssistantScreen(onOpenAiSettings: () -> Unit, vm: AssistantViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    var input by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    LaunchedEffect(s.messages.size, s.busy) {
        val last = s.messages.size + (if (s.busy) 1 else 0)
        if (last > 0) listState.animateScrollToItem(last)
    }
    LifecycleResumeEffect(Unit) {
        vm.refreshModel()
        onPauseOrDispose { }
    }

    fun submit() { vm.send(input); input = "" }

    if (s.showIntro) {
        AiIntro(
            s,
            onEnable = vm::enableOffline,
            onNotNow = vm::dismissIntro,
            onUseCloud = { vm.dismissIntro(); onOpenAiSettings() },
        )
        return
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 8.dp, top = 16.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.assistant_title), style = MaterialTheme.typography.headlineLarge, modifier = Modifier.weight(1f))
            if (s.messages.isNotEmpty()) IconButton(onClick = vm::clear) { Icon(Icons.Rounded.DeleteSweep, stringResource(R.string.assistant_clear)) }
            IconButton(onClick = onOpenAiSettings) { Icon(Icons.Rounded.Tune, stringResource(R.string.ai_settings_title)) }
        }
        when (val m = s.model) {
            is ModelState.Downloading -> ModelProgressBanner(m.done, m.total, R.string.ai_model_downloading, vm::cancelDownload)
            is ModelState.Verifying -> ModelProgressBanner(m.done, m.total, R.string.ai_model_verifying, null)
            is ModelState.Failed -> FailedBanner(m.reason, vm::retryDownload)
            else -> ModeBanner(s.mode, vm::enableOnDeviceModel, onOpenAiSettings, vm::openIntro)
        }

        LazyColumn(
            Modifier.weight(1f), state = listState,
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                if (s.messages.isEmpty()) Column(Modifier.padding(top = 24.dp, bottom = 8.dp)) {
                    IconCircle("sparkle", MaterialTheme.colorScheme.onSurface, size = 48.dp)
                    Spacer(Modifier.height(16.dp))
                    Text(stringResource(R.string.assistant_hello), style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(R.string.assistant_intro), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(s.messages, key = { it.id }) { Bubble(it) }
            if (s.busy) item { TypingBubble() }
        }

        if (s.suggestions.isNotEmpty() && !s.busy) Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            s.suggestions.forEach { SuggestionChip(onClick = { vm.send(it) }, label = { Text(it) }, shape = CircleShape) }
        }
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            FlatTextField(
                value = input,
                onValueChange = { input = it.take(InputGuard.MAX_LEN) },
                placeholder = stringResource(R.string.assistant_hint),
                shape = CircleShape,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { if (input.isNotBlank()) submit() }),
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.size(4.dp))
            val enabled = input.isNotBlank() && !s.busy
            Box(
                Modifier.size(48.dp).clip(CircleShape)
                    .background(if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable(enabled = enabled, onClick = ::submit),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.Send, stringResource(R.string.assistant_send),
                    tint = if (enabled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            stringResource(
                when (s.mode) {
                    is AiMode.Cloud -> R.string.assistant_privacy_cloud
                    AiMode.Offline -> R.string.assistant_privacy_offline
                    else -> R.string.assistant_privacy
                },
            ),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
        )
    }
}

@Composable
private fun providerName(p: AiProvider): String = stringResource(
    when (p) {
        AiProvider.GEMINI -> R.string.ai_provider_gemini
        AiProvider.GROQ -> R.string.ai_provider_groq
        AiProvider.ON_DEVICE -> R.string.ai_provider_on_device
    },
)

@Composable
private fun ModelProgressBanner(done: Long, total: Long, @androidx.annotation.StringRes label: Int, onCancel: (() -> Unit)?) {
    val pct = if (total > 0) (done * 100 / total).toInt().coerceIn(0, 100) else 0
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp).clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainer).padding(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(label, pct), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            if (onCancel != null) TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) }
        }
        LinearProgressIndicator(progress = { pct / 100f }, modifier = Modifier.fillMaxWidth().padding(end = 8.dp, top = 4.dp))
    }
}

@Composable
private fun FailedBanner(reason: ModelError, onRetry: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp).clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainer).padding(start = 16.dp, top = 6.dp, bottom = 6.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(modelErrorText(reason)), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f).padding(vertical = 6.dp))
        if (reason != ModelError.NOT_CONFIGURED) TextButton(onClick = onRetry) { Text(stringResource(R.string.ai_model_retry)) }
    }
}

fun modelErrorText(e: ModelError): Int = when (e) {
    ModelError.NOT_CONFIGURED -> R.string.ai_model_err_not_configured
    ModelError.NETWORK -> R.string.ai_model_err_network
    ModelError.SERVER -> R.string.ai_model_err_server
    ModelError.NO_SPACE -> R.string.ai_model_err_space
    ModelError.HASH_MISMATCH -> R.string.ai_model_err_hash
    ModelError.IMPORT_FAILED -> R.string.ai_model_err_import
}

@Composable
private fun ModeBanner(mode: AiMode, onEnable: () -> Unit, onSetup: () -> Unit, onEnableAi: () -> Unit) {
    val (text, action) = when (mode) {
        is AiMode.Cloud -> stringResource(R.string.assistant_mode_cloud, providerName(mode.provider)) to null
        is AiMode.CloudNeedsKey -> stringResource(R.string.assistant_mode_needs_key, providerName(mode.provider)) to (R.string.assistant_setup to onSetup)
        AiMode.Offline -> stringResource(R.string.assistant_mode_offline) to null
        is AiMode.OnDevice -> when (mode.status) {
            ModelStatus.READY -> stringResource(R.string.assistant_mode_smart) to null
            ModelStatus.DOWNLOADABLE -> stringResource(R.string.assistant_mode_downloadable) to (R.string.assistant_enable to onEnable)
            ModelStatus.DOWNLOADING -> stringResource(R.string.assistant_mode_downloading) to null
            ModelStatus.UNAVAILABLE -> stringResource(R.string.assistant_mode_basic) to (R.string.assistant_enable_ai to onEnableAi)
        }
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp).clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainer).padding(start = 16.dp, top = 6.dp, bottom = 6.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(if (action == null) com.zxn.wallet.ui.theme.WalletTheme.colors.income else MaterialTheme.colorScheme.outline))
        Spacer(Modifier.size(10.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f).padding(vertical = 6.dp))
        if (action != null) TextButton(onClick = action.second) { Text(stringResource(action.first)) }
    }
}

@Composable
private fun Bubble(m: ChatMessage) {
    Box(Modifier.fillMaxWidth(), contentAlignment = if (m.fromUser) Alignment.CenterEnd else Alignment.CenterStart) {
        Text(
            m.text,
            style = MaterialTheme.typography.bodyLarge,
            color = if (m.fromUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.widthIn(max = 320.dp)
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = if (m.fromUser) 20.dp else 6.dp, bottomEnd = if (m.fromUser) 6.dp else 20.dp))
                .background(if (m.fromUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        )
    }
}

@Composable
private fun TypingBubble() {
    Text(
        stringResource(R.string.assistant_thinking),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainer).padding(horizontal = 16.dp, vertical = 12.dp),
    )
}
