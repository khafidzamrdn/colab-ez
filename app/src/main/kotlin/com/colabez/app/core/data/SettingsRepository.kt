package com.colabez.app.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.colabez.app.core.domain.model.AppLanguage
import com.colabez.app.core.domain.model.AppSettings
import com.colabez.app.core.domain.model.ColabLocalModel
import com.colabez.app.core.domain.model.ColabSettings
import com.colabez.app.core.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "colabez_settings")

class SettingsRepository(private val context: Context) {

    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            language = AppLanguage.fromCode(prefs[KEY_LANGUAGE]),
            themeMode = ThemeMode.fromCode(prefs[KEY_THEME]),
            onboardingCompleted = prefs[KEY_ONBOARDING_DONE] ?: false,
            colab = ColabSettings(
                enabled = prefs[KEY_COLAB_ENABLED] ?: true,
                sessionName = prefs[KEY_COLAB_SESSION] ?: "colabez-img",
                gpu = prefs[KEY_COLAB_GPU] ?: "T4",
                modelId = prefs[KEY_COLAB_MODEL_ID] ?: "stabilityai/sdxl-turbo",
                modelFamily = prefs[KEY_COLAB_MODEL_FAMILY] ?: "auto",
                localModels = decodeLocalModels(prefs[KEY_COLAB_LOCAL_MODELS]),
                defaultSteps = prefs[KEY_COLAB_STEPS] ?: 4,
                defaultGuidance = prefs[KEY_COLAB_GUIDANCE] ?: 0.0f,
                defaultWidth = prefs[KEY_COLAB_WIDTH] ?: 512,
                defaultHeight = prefs[KEY_COLAB_HEIGHT] ?: 512,
                timeoutSec = prefs[KEY_COLAB_TIMEOUT] ?: 600,
                keepSessionAlive = prefs[KEY_COLAB_KEEP_ALIVE] ?: true,
                showOutputInline = prefs[KEY_COLAB_INLINE] ?: true,
                hfToken = prefs[KEY_COLAB_HF_TOKEN] ?: "",
            ),
            recentCommands = decodeStringList(prefs[KEY_RECENT_COMMANDS]),
        )
    }

    suspend fun current(): AppSettings = settings.first()

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[KEY_LANGUAGE] = language.code }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[KEY_THEME] = mode.code }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { it[KEY_ONBOARDING_DONE] = completed }
    }

    suspend fun setColabSettings(colab: ColabSettings) {
        context.dataStore.edit { prefs ->
            prefs[KEY_COLAB_ENABLED] = colab.enabled
            prefs[KEY_COLAB_SESSION] = colab.sessionName
            prefs[KEY_COLAB_GPU] = colab.gpu
            prefs[KEY_COLAB_MODEL_ID] = colab.modelId
            prefs[KEY_COLAB_MODEL_FAMILY] = colab.modelFamily
            prefs[KEY_COLAB_LOCAL_MODELS] = encodeLocalModels(colab.localModels)
            prefs[KEY_COLAB_STEPS] = colab.defaultSteps
            prefs[KEY_COLAB_GUIDANCE] = colab.defaultGuidance
            prefs[KEY_COLAB_WIDTH] = colab.defaultWidth
            prefs[KEY_COLAB_HEIGHT] = colab.defaultHeight
            prefs[KEY_COLAB_TIMEOUT] = colab.timeoutSec
            prefs[KEY_COLAB_KEEP_ALIVE] = colab.keepSessionAlive
            prefs[KEY_COLAB_INLINE] = colab.showOutputInline
            prefs[KEY_COLAB_HF_TOKEN] = colab.hfToken
        }
    }

    suspend fun addRecentCommand(command: String) {
        val trimmed = command.trim()
        if (trimmed.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = decodeStringList(prefs[KEY_RECENT_COMMANDS]).toMutableList()
            current.removeAll { it == trimmed }
            current.add(0, trimmed)
            prefs[KEY_RECENT_COMMANDS] = encodeStringList(current.take(12))
        }
    }

    private fun encodeLocalModels(models: List<ColabLocalModel>): String {
        val arr = JSONArray()
        models.forEach { m ->
            arr.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("displayName", m.displayName)
                    put("fileName", m.fileName)
                    put("remotePath", m.remotePath)
                    put("sizeBytes", m.sizeBytes)
                    put("sha256", m.sha256)
                    put("family", m.family)
                    put("uploadedAtMs", m.uploadedAtMs)
                },
            )
        }
        return arr.toString()
    }

    private fun decodeLocalModels(raw: String?): List<ColabLocalModel> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        ColabLocalModel(
                            id = o.optString("id"),
                            displayName = o.optString("displayName"),
                            fileName = o.optString("fileName"),
                            remotePath = o.optString("remotePath"),
                            sizeBytes = o.optLong("sizeBytes"),
                            sha256 = o.optString("sha256"),
                            family = o.optString("family", "sdxl"),
                            uploadedAtMs = o.optLong("uploadedAtMs"),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeStringList(items: List<String>): String {
        val arr = JSONArray()
        items.forEach { arr.put(it) }
        return arr.toString()
    }

    private fun decodeStringList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val s = arr.optString(i)
                    if (s.isNotBlank()) add(s)
                }
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        private val KEY_LANGUAGE = stringPreferencesKey("language")
        private val KEY_THEME = stringPreferencesKey("theme_mode")
        private val KEY_ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        private val KEY_COLAB_ENABLED = booleanPreferencesKey("colab_enabled")
        private val KEY_COLAB_SESSION = stringPreferencesKey("colab_session")
        private val KEY_COLAB_GPU = stringPreferencesKey("colab_gpu")
        private val KEY_COLAB_MODEL_ID = stringPreferencesKey("colab_model_id")
        private val KEY_COLAB_MODEL_FAMILY = stringPreferencesKey("colab_model_family")
        private val KEY_COLAB_LOCAL_MODELS = stringPreferencesKey("colab_local_models")
        private val KEY_COLAB_STEPS = intPreferencesKey("colab_steps")
        private val KEY_COLAB_GUIDANCE = floatPreferencesKey("colab_guidance")
        private val KEY_COLAB_WIDTH = intPreferencesKey("colab_width")
        private val KEY_COLAB_HEIGHT = intPreferencesKey("colab_height")
        private val KEY_COLAB_TIMEOUT = intPreferencesKey("colab_timeout")
        private val KEY_COLAB_KEEP_ALIVE = booleanPreferencesKey("colab_keep_alive")
        private val KEY_COLAB_INLINE = booleanPreferencesKey("colab_inline")
        private val KEY_COLAB_HF_TOKEN = stringPreferencesKey("colab_hf_token")
        private val KEY_RECENT_COMMANDS = stringPreferencesKey("recent_commands")
    }
}
