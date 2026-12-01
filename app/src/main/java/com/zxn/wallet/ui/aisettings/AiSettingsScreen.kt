package com.zxn.wallet.ui.aisettings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.ui.graphics.Color
import com.zxn.wallet.R
import com.zxn.wallet.ai.cloud.AiProvider
import com.zxn.wallet.ai.cloud.isCloud
import com.zxn.wallet.ai.local.DeviceSupport
import com.zxn.wallet.ai.local.ModelState
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.LinearProgressIndicator
import com.zxn.wallet.ui.components.BlackButton
import com.zxn.wallet.ui.components.ScreenHeader
import com.zxn.wallet.ui.theme.WalletTheme

private const val GEMINI_KEY_PAGE = "https://aistudio.google.com/apikey"
private const val GROQ_KEY_PAGE = "https://console.groq.com/keys"

@Composable
fun AiSettingsScreen(onBack: () -> Unit, vm: AiSettingsViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var keyInput by remember(s.provider) { mutableStateOf("") }
    var pendingCloud by remember { mutableStateOf<AiProvider?>(null) }

    fun open(url: String) = runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    var confirmDelete by remember { mutableStateOf(false) }
    // The picked file is copied into private storage and only installed if its SHA-256 matches the pinned model.
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(vm::importModel) }

    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text(stringResource(R.string.ai_model_delete_title)) },
        text = { Text(stringResource(R.string.ai_model_delete_body)) },
        confirmButton = { TextButton(onClick = { vm.deleteModel(); confirmDelete = false }) { Text(stringResource(R.string.ai_model_delete)) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
    )

    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenHeader(stringResource(R.string.ai_settings_title), onBack)
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp)) {
            item {
                Text(stringResource(R.string.ai_settings_intro), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(16.dp))
            }
            AiProvider.entries.forEach { p ->
                item(key = p.name) {
                    ProviderCard(
                        provider = p,
                        selected = s.provider == p,
                        hasKey = p in s.savedKeys,
                        onClick = { if (p.isCloud && s.provider != p) pendingCloud = p else vm.choose(p) },
                    )
                    Spacer(Modifier.height(10.dp))
                }
            }

            if (!s.provider.isCloud) item {
                OfflineModelSection(
                    s,
                    onDownload = vm::downloadModel,
                    onCancel = vm::cancelModel,
                    onImport = { importer.launch(arrayOf("*/*")) },
                    onDelete = { confirmDelete = true },
                    onTerms = { open(com.zxn.wallet.ui.assistant.MODEL_LICENSE_URL) },
                )
            }

            if (s.provider.isCloud) item {
                val p = s.provider
                val hasKey = p in s.savedKeys
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.ai_key_title), style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(if (p == AiProvider.GEMINI) R.string.ai_key_steps_gemini else R.string.ai_key_steps_groq),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = { open(if (p == AiProvider.GEMINI) GEMINI_KEY_PAGE else GROQ_KEY_PAGE) }, contentPadding = PaddingValues(0.dp)) {
                    Text(stringResource(R.string.ai_key_get))
                }
                if (hasKey) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
                        Icon(Icons.Rounded.Key, null, Modifier.size(18.dp), tint = WalletTheme.colors.income)
                        Spacer(Modifier.size(8.dp))
                        Text(stringResource(R.string.ai_key_saved), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { vm.test(p) }, enabled = !s.testing) { Text(stringResource(R.string.ai_test)) }
                        OutlinedButton(onClick = { vm.removeKey(p) }) { Text(stringResource(R.string.ai_key_remove)) }
                    }
                } else {
                    TextField(
                        value = keyInput,
                        onValueChange = { keyInput = it.take(200) },
                        placeholder = { Text(stringResource(R.string.ai_key_hint)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        // No autocorrect/suggestions so the keyboard never learns the key.
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                        shape = MaterialTheme.shapes.medium,
                        colors = TextFieldDefaults.colors(
                            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer, unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        ),
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                    Spacer(Modifier.height(12.dp))
                    BlackButton(stringResource(R.string.ai_key_save), { vm.saveKey(p, keyInput); keyInput = "" }, enabled = keyInput.isNotBlank())
                }
                if (s.testing) Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.size(8.dp))
                    Text(stringResource(R.string.ai_testing), style = MaterialTheme.typography.bodyMedium)
                }
                s.message?.let {
                    Text(
                        stringResource(it), style = MaterialTheme.typography.bodyMedium,
                        color = if (s.messageIsError) MaterialTheme.colorScheme.error else WalletTheme.colors.income,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
                Spacer(Modifier.height(20.dp))
                Text(stringResource(R.string.ai_key_security), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item {
                Spacer(Modifier.height(20.dp))
                Text(stringResource(R.string.ai_what_is_sent), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.ai_what_is_sent_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    pendingCloud?.let { p ->
        AlertDialog(
            onDismissRequest = { pendingCloud = null },
            title = { Text(stringResource(R.string.ai_consent_title)) },
            text = { Text(stringResource(R.string.ai_consent_body, providerLabel(p))) },
            confirmButton = { TextButton(onClick = { vm.choose(p); pendingCloud = null }) { Text(stringResource(R.string.ai_consent_ok)) } },
            dismissButton = { TextButton(onClick = { pendingCloud = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun OfflineModelSection(
    s: AiSettingsUiState,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onImport: () -> Unit,
    onDelete: () -> Unit,
    onTerms: () -> Unit,
) {
    val context = LocalContext.current
    fun size(b: Long) = android.text.format.Formatter.formatShortFileSize(context, b)
    Spacer(Modifier.height(12.dp))
    Text(stringResource(R.string.ai_model_title), style = MaterialTheme.typography.titleLarge)
    Spacer(Modifier.height(4.dp))
    Text(stringResource(R.string.ai_model_desc, size(s.modelBytes)), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(12.dp))
    when (val m = s.model) {
        is ModelState.Installed -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CheckCircle, null, Modifier.size(18.dp), tint = WalletTheme.colors.income)
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.ai_model_installed, size(m.bytes)), style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onDelete) { Text(stringResource(R.string.ai_model_delete)) }
        }
        is ModelState.Downloading, is ModelState.Verifying -> {
            val (done, total) = if (m is ModelState.Downloading) m.done to m.total else (m as ModelState.Verifying).done to m.total
            val pct = if (total > 0) (done * 100 / total).toInt().coerceIn(0, 100) else 0
            Text(
                stringResource(if (m is ModelState.Downloading) R.string.ai_model_downloading else R.string.ai_model_verifying, pct),
                style = MaterialTheme.typography.titleMedium,
            )
            LinearProgressIndicator(progress = { pct / 100f }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
            if (m is ModelState.Downloading) OutlinedButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) }
        }
        else -> {
            if (m is ModelState.Failed) Text(
                stringResource(com.zxn.wallet.ui.assistant.modelErrorText(m.reason)),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(bottom = 8.dp),
            )
            if (s.device == DeviceSupport.UNSUPPORTED_CPU) {
                Text(stringResource(R.string.ai_intro_unsupported), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            } else {
                if (s.device == DeviceSupport.LOW_MEMORY) Text(
                    stringResource(R.string.ai_intro_low_memory), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(bottom = 8.dp),
                )
                if (s.downloadConfigured) BlackButton(stringResource(R.string.ai_model_download, size(s.modelBytes)), onDownload, Modifier.fillMaxWidth())
                OutlinedButton(onClick = onImport, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text(stringResource(R.string.ai_model_import)) }
                Text(stringResource(R.string.ai_model_import_hint), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
    TextButton(onClick = onTerms, contentPadding = PaddingValues(0.dp)) { Text(stringResource(R.string.ai_model_licence)) }
}

@Composable
private fun providerLabel(p: AiProvider) = stringResource(
    when (p) {
        AiProvider.ON_DEVICE -> R.string.ai_provider_on_device
        AiProvider.GEMINI -> R.string.ai_provider_gemini
        AiProvider.GROQ -> R.string.ai_provider_groq
    },
)

@Composable
private fun ProviderCard(provider: AiProvider, selected: Boolean, hasKey: Boolean, onClick: () -> Unit) {
    val sub = when (provider) {
        AiProvider.ON_DEVICE -> R.string.ai_provider_on_device_sub
        AiProvider.GEMINI -> R.string.ai_provider_gemini_sub
        AiProvider.GROQ -> R.string.ai_provider_groq_sub
    }
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .padding(start = 8.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected, onClick = onClick)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(providerLabel(provider), style = MaterialTheme.typography.titleMedium)
                if (hasKey) {
                    Spacer(Modifier.size(8.dp))
                    Icon(Icons.Rounded.Key, stringResource(R.string.ai_key_saved), Modifier.size(16.dp), tint = WalletTheme.colors.income)
                }
            }
            Text(stringResource(sub), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
