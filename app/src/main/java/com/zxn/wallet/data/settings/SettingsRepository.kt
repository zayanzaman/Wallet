package com.zxn.wallet.data.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.zxn.wallet.ai.cloud.AiProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val appLock: Boolean = false,
    val onboardingDone: Boolean = false,
    val aiProvider: AiProvider = AiProvider.ON_DEVICE,
    /** False until the user has seen the "Enable AI" intro on the Ask AI tab. */
    val aiIntroSeen: Boolean = false,
)

private val Context.dataStore by preferencesDataStore(name = "settings")

@Singleton
class SettingsRepository @Inject constructor(@ApplicationContext private val context: Context) {
    private val theme = stringPreferencesKey("theme_mode")
    private val lock = booleanPreferencesKey("app_lock")
    private val onboarded = booleanPreferencesKey("onboarding_done")
    private val ai = stringPreferencesKey("ai_provider")
    private val aiIntro = booleanPreferencesKey("ai_intro_seen")

    val flow: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            themeMode = runCatching { ThemeMode.valueOf(p[theme] ?: "SYSTEM") }.getOrDefault(ThemeMode.SYSTEM),
            appLock = p[lock] ?: false,
            onboardingDone = p[onboarded] ?: false,
            aiProvider = runCatching { AiProvider.valueOf(p[ai] ?: "ON_DEVICE") }.getOrDefault(AiProvider.ON_DEVICE),
            aiIntroSeen = p[aiIntro] ?: false,
        )
    }

    suspend fun current(): AppSettings = flow.first()
    suspend fun setThemeMode(m: ThemeMode) { context.dataStore.edit { it[theme] = m.name } }
    suspend fun setAppLock(enabled: Boolean) { context.dataStore.edit { it[lock] = enabled } }
    suspend fun setAiProvider(p: AiProvider) { context.dataStore.edit { it[ai] = p.name } }
    suspend fun setOnboardingDone() { context.dataStore.edit { it[onboarded] = true } }
    suspend fun setAiIntroSeen(seen: Boolean = true) { context.dataStore.edit { it[aiIntro] = seen } }
}
