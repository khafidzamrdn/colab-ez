package com.colabez.app.core.domain.model

enum class AppLanguage(val code: String, val displayName: String) {
    INDONESIAN("id", "Bahasa Indonesia"),
    ENGLISH("en", "English");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: INDONESIAN
    }
}

enum class ThemeMode(val code: String) {
    SYSTEM("system"),
    DARK("dark"),
    LIGHT("light");

    companion object {
        fun fromCode(code: String?): ThemeMode =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: DARK
    }
}

data class ColabLocalModel(
    val id: String,
    val displayName: String,
    val fileName: String,
    val remotePath: String,
    val sizeBytes: Long,
    val sha256: String,
    val family: String = "sdxl",
    val uploadedAtMs: Long = System.currentTimeMillis(),
)

data class ColabSettings(
    val enabled: Boolean = true,
    val sessionName: String = "colabez-img",
    val gpu: String = "T4",
    val modelId: String = "stabilityai/sdxl-turbo",
    val modelFamily: String = "auto",
    val localModels: List<ColabLocalModel> = emptyList(),
    val defaultSteps: Int = 4,
    val defaultGuidance: Float = 0.0f,
    val defaultWidth: Int = 512,
    val defaultHeight: Int = 512,
    val timeoutSec: Int = 600,
    val keepSessionAlive: Boolean = true,
    val showOutputInline: Boolean = true,
    val hfToken: String = "",
) {
    companion object {
        val SUPPORTED_GPUS = listOf("T4", "L4", "A100", "V100", "CPU")
    }
}

data class AppSettings(
    val language: AppLanguage = AppLanguage.INDONESIAN,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val onboardingCompleted: Boolean = false,
    val colab: ColabSettings = ColabSettings(),
    val recentCommands: List<String> = emptyList(),
)
