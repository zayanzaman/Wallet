package com.zxn.wallet.ui.settings

import android.content.Context
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zxn.wallet.R
import com.zxn.wallet.data.backup.BackupException
import com.zxn.wallet.data.backup.DataPorter
import com.zxn.wallet.data.repository.WalletRepository
import com.zxn.wallet.data.settings.SettingsRepository
import com.zxn.wallet.data.settings.ThemeMode
import com.zxn.wallet.util.defaultCurrencyCode
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val appLock: Boolean = false,
    val currencyCode: String = defaultCurrencyCode(),
)

class UiMsg(@StringRes val res: Int, vararg val args: Any)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
    private val porter: DataPorter,
    private val repo: WalletRepository,
) : ViewModel() {
    val state: StateFlow<SettingsUiState> = combine(settings.flow, repo.observeAccounts()) { s, accs ->
        SettingsUiState(s.themeMode, s.appLock, accs.firstOrNull()?.account?.currencyCode ?: defaultCurrencyCode())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    private val _messages = Channel<UiMsg>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun setTheme(m: ThemeMode) { viewModelScope.launch { settings.setThemeMode(m) } }
    fun setAppLock(on: Boolean) { viewModelScope.launch { settings.setAppLock(on) } }
    fun setCurrency(code: String) { viewModelScope.launch { repo.setCurrencyForAll(code) } }

    fun exportBackup(uri: Uri) = io { write(uri, porter.exportBackup()); UiMsg(R.string.msg_backup_saved) }
    fun exportCsv(uri: Uri) = io { write(uri, porter.exportCsv()); UiMsg(R.string.msg_csv_saved) }
    fun restoreBackup(uri: Uri) = io { UiMsg(R.string.msg_restored, porter.restoreBackup(read(uri))) }
    fun importCsv(uri: Uri) = io {
        val r = porter.importCsv(read(uri))
        UiMsg(R.string.msg_csv_imported, r.imported, r.skipped, r.errors.firstOrNull()?.let { " $it" } ?: "")
    }

    private fun io(block: suspend () -> UiMsg) {
        viewModelScope.launch(Dispatchers.IO) {
            val msg = try {
                block()
            } catch (e: BackupException) {
                UiMsg(R.string.msg_error, e.message ?: "")
            } catch (e: Exception) {
                UiMsg(R.string.msg_error, e.javaClass.simpleName)
            }
            _messages.send(msg)
        }
    }

    private fun write(uri: Uri, text: String) {
        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
            ?: throw BackupException("Can't write to the chosen location")
    }

    private fun read(uri: Uri): String {
        val stream = context.contentResolver.openInputStream(uri) ?: throw BackupException("Can't open the file")
        stream.use {
            val out = ByteArrayOutputStream()
            val buf = ByteArray(8192)
            var total = 0
            while (true) {
                val n = it.read(buf)
                if (n < 0) break
                total += n
                if (total > MAX_FILE_BYTES) throw BackupException("File is too large")
                out.write(buf, 0, n)
            }
            return out.toString("UTF-8")
        }
    }

    private companion object { const val MAX_FILE_BYTES = 25 * 1024 * 1024 }
}
