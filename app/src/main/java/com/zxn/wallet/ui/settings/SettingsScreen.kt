package com.zxn.wallet.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zxn.wallet.BuildConfig
import com.zxn.wallet.R
import com.zxn.wallet.data.settings.ThemeMode
import com.zxn.wallet.security.BiometricAuth
import com.zxn.wallet.security.findFragmentActivity
import com.zxn.wallet.ui.components.ScreenHeader
import com.zxn.wallet.ui.components.SettingsRow
import java.time.LocalDate
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onAiSettings: () -> Unit,
    onAccounts: () -> Unit,
    onCategories: () -> Unit,
    onRecurring: () -> Unit,
    onBudgets: () -> Unit,
    vm: SettingsViewModel = hiltViewModel(),
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showTheme by remember { mutableStateOf(false) }
    var showCurrency by remember { mutableStateOf(false) }
    var pendingCurrency by remember { mutableStateOf<String?>(null) }
    var pendingRestore by remember { mutableStateOf<android.net.Uri?>(null) }

    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(context.getString(it.res, *it.args)) } }

    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let(vm::exportBackup) }
    val csvExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { it?.let(vm::exportCsv) }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { pendingRestore = it }
    val csvImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(vm::importCsv) }

    fun toggleLock(want: Boolean) {
        val activity = context.findFragmentActivity()
        if (activity == null || !BiometricAuth.canAuthenticate(context)) {
            scope.launch { snackbar.showSnackbar(context.getString(R.string.msg_lock_unavailable)) }
        } else {
            BiometricAuth.prompt(activity, context.getString(R.string.lock_prompt_title), onSuccess = { vm.setAppLock(want) })
        }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item { ScreenHeader(stringResource(R.string.nav_settings), onBack) }
        item { Section(R.string.settings_section_manage) }
        item { SettingsRow("wallet", stringResource(R.string.settings_accounts), stringResource(R.string.settings_accounts_sub), onAccounts) }
        item { SettingsRow("more", stringResource(R.string.settings_categories), stringResource(R.string.settings_categories_sub), onCategories) }
        item { SettingsRow("repeat", stringResource(R.string.settings_recurring), stringResource(R.string.settings_recurring_sub), onRecurring) }
        item { SettingsRow("budget", stringResource(R.string.settings_budgets), stringResource(R.string.settings_budgets_sub), onBudgets) }

        item { SettingsRow("sparkle", stringResource(R.string.ai_settings_title), stringResource(R.string.settings_ai_sub), onAiSettings) }

        item { Section(R.string.settings_section_general) }
        item {
            val themeName = stringResource(when (s.themeMode) { ThemeMode.SYSTEM -> R.string.theme_system; ThemeMode.LIGHT -> R.string.theme_light; ThemeMode.DARK -> R.string.theme_dark })
            SettingsRow("theme", stringResource(R.string.settings_theme), themeName) { showTheme = true }
        }
        item { SettingsRow("currency", stringResource(R.string.settings_currency), stringResource(R.string.settings_currency_sub, s.currencyCode)) { showCurrency = true } }

        item { Section(R.string.settings_section_security) }
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.settings_lock), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.settings_lock_sub), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(s.appLock, { toggleLock(it) })
            }
        }
        item { SettingsRow("backup", stringResource(R.string.settings_backup), stringResource(R.string.settings_backup_sub)) { backupLauncher.launch("wallet-backup-${LocalDate.now()}.json") } }
        item { SettingsRow("restore", stringResource(R.string.settings_restore), stringResource(R.string.settings_restore_sub)) { restoreLauncher.launch(arrayOf("*/*")) } }
        item { SettingsRow("upload", stringResource(R.string.settings_csv_export), stringResource(R.string.settings_csv_export_sub)) { csvExportLauncher.launch("wallet-transactions-${LocalDate.now()}.csv") } }
        item { SettingsRow("download", stringResource(R.string.settings_csv_import), stringResource(R.string.settings_csv_import_sub)) { csvImportLauncher.launch(arrayOf("*/*")) } }

        item { Section(R.string.settings_section_about) }
        item {
            Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
                Text("Wallet v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.settings_privacy), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    if (showTheme) AlertDialog(
        onDismissRequest = { showTheme = false },
        title = { Text(stringResource(R.string.settings_theme)) },
        text = {
            Column {
                ThemeMode.entries.forEach { m ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RadioButton(s.themeMode == m, onClick = { vm.setTheme(m); showTheme = false })
                        Text(stringResource(when (m) { ThemeMode.SYSTEM -> R.string.theme_system; ThemeMode.LIGHT -> R.string.theme_light; ThemeMode.DARK -> R.string.theme_dark }))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { showTheme = false }) { Text(stringResource(R.string.close)) } },
    )

    if (showCurrency) CurrencySheet(s.currencyCode, onPick = { pendingCurrency = it; showCurrency = false }, onDismiss = { showCurrency = false })

    pendingCurrency?.let { code ->
        AlertDialog(
            onDismissRequest = { pendingCurrency = null },
            title = { Text(stringResource(R.string.currency_change_title, code)) },
            text = { Text(stringResource(R.string.currency_change_body)) },
            confirmButton = { TextButton(onClick = { vm.setCurrency(code); pendingCurrency = null }) { Text(stringResource(R.string.ok)) } },
            dismissButton = { TextButton(onClick = { pendingCurrency = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    pendingRestore?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text(stringResource(R.string.restore_title)) },
            text = { Text(stringResource(R.string.restore_body)) },
            confirmButton = { TextButton(onClick = { vm.restoreBackup(uri); pendingRestore = null }) { Text(stringResource(R.string.restore_confirm), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { pendingRestore = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun Section(res: Int) {
    Text(
        stringResource(res), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 4.dp),
    )
}
