package com.zxn.wallet.ui.assistant

import android.content.Intent
import android.net.Uri
import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zxn.wallet.R
import com.zxn.wallet.ai.local.DeviceSupport
import com.zxn.wallet.ui.components.BlackButton
import com.zxn.wallet.ui.components.IconCircle

/** Model card with the Apache-2.0 licence of the offline model. */
const val MODEL_LICENSE_URL = "https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct/blob/main/LICENSE"

/**
 * First visit to Ask AI: explains the optional offline model before anything is downloaded.
 * Nothing happens until the user taps "Enable AI and download".
 */
@Composable
fun AiIntro(
    s: AssistantUiState,
    onEnable: () -> Unit,
    onNotNow: () -> Unit,
    onUseCloud: () -> Unit,
) {
    val context = LocalContext.current
    val size = Formatter.formatShortFileSize(context, s.modelBytes)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 24.dp),
    ) {
        IconCircle("sparkle", MaterialTheme.colorScheme.onSurface, size = 56.dp)
        Spacer(Modifier.height(20.dp))
        Text(stringResource(R.string.ai_intro_title), style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.ai_intro_body), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(24.dp))

        when {
            s.nanoReady -> {
                Point(Icons.Rounded.Shield, stringResource(R.string.ai_intro_nano))
                Spacer(Modifier.height(24.dp))
                BlackButton(stringResource(R.string.ai_intro_use_nano), onNotNow, Modifier.fillMaxWidth())
            }
            s.device == DeviceSupport.UNSUPPORTED_CPU -> {
                Point(Icons.Rounded.Memory, stringResource(R.string.ai_intro_unsupported))
                Spacer(Modifier.height(24.dp))
                BlackButton(stringResource(R.string.ai_intro_use_cloud), onUseCloud, Modifier.fillMaxWidth())
                TextButton(onClick = onNotNow, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.ai_intro_basic)) }
            }
            else -> {
                Point(Icons.Rounded.Download, stringResource(R.string.ai_intro_point_download, size))
                Point(Icons.Rounded.CloudOff, stringResource(R.string.ai_intro_point_offline))
                Point(Icons.Rounded.Lock, stringResource(R.string.ai_intro_point_storage))
                Point(Icons.Rounded.Memory, stringResource(R.string.ai_intro_point_device))
                Point(Icons.Rounded.DeleteOutline, stringResource(R.string.ai_intro_point_delete))
                Text(
                    stringResource(R.string.ai_intro_model_terms),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
                TextButton(
                    onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(MODEL_LICENSE_URL))) } },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                ) { Text(stringResource(R.string.ai_model_licence)) }
                if (s.device == DeviceSupport.LOW_MEMORY) {
                    Text(
                        stringResource(R.string.ai_intro_low_memory),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
                if (!s.downloadConfigured) {
                    Text(
                        stringResource(R.string.ai_intro_no_download),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
                Spacer(Modifier.height(16.dp))
                BlackButton(stringResource(R.string.ai_intro_enable), onEnable, Modifier.fillMaxWidth(), enabled = s.downloadConfigured)
                Spacer(Modifier.height(4.dp))
                TextButton(onClick = onNotNow, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.ai_intro_not_now)) }
                TextButton(onClick = onUseCloud, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.ai_intro_use_cloud)) }
            }
        }
    }
}

@Composable
private fun Point(icon: ImageVector, text: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Icon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurface)
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
    }
}
