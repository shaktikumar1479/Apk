package com.example.data.local

import android.content.Context
import com.example.data.model.ChatSettings
import com.example.data.model.PersonaPreset
import com.example.data.model.ResponseLength
import com.example.data.model.ThemeMode

private const val PREFS_NAME = "candid_settings"
private const val KEY_PERSONA = "default_persona"
private const val KEY_LENGTH = "response_length"
private const val KEY_CUSTOM = "custom_instructions"
private const val KEY_THEME = "theme_mode"

class SettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): ChatSettings = ChatSettings(
        defaultPersona = PersonaPreset.fromId(prefs.getString(KEY_PERSONA, null)),
        responseLength = ResponseLength.fromId(prefs.getString(KEY_LENGTH, null)),
        customInstructions = prefs.getString(KEY_CUSTOM, "").orEmpty(),
        themeMode = ThemeMode.fromId(prefs.getString(KEY_THEME, null)),
    )

    fun save(settings: ChatSettings) {
        prefs.edit()
            .putString(KEY_PERSONA, settings.defaultPersona.id)
            .putString(KEY_LENGTH, settings.responseLength.id)
            .putString(KEY_CUSTOM, settings.customInstructions)
            .putString(KEY_THEME, settings.themeMode.id)
            .apply()
    }
}
