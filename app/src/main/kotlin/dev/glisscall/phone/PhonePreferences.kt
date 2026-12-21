package dev.glisscall.phone

import android.content.Context

internal class PhonePreferences(context: Context) {
    private val prefs = context.getSharedPreferences("phone_prefs", Context.MODE_PRIVATE)

    fun dialpadTones(): Boolean = prefs.getBoolean("dialpad_tones", true)

    fun setDialpadTones(enabled: Boolean) {
        prefs.edit().putBoolean("dialpad_tones", enabled).apply()
    }

    fun keypadHaptics(): Boolean = prefs.getBoolean("keypad_haptics", true)

    fun setKeypadHaptics(enabled: Boolean) {
        prefs.edit().putBoolean("keypad_haptics", enabled).apply()
    }
}
