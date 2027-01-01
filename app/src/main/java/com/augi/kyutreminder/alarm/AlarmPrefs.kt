package com.augi.kyutreminder.alarm

import android.content.Context

// Small settings storage for the alarm.
// SharedPreferences is enough here, no database needed yet.
object AlarmPrefs {

    // Sound choices. The string is what gets saved.
    const val SOUND_BELL = "bell"
    const val SOUND_CHIME = "chime"
    const val SOUND_CUSTOM = "custom"

    private const val FILE = "alarm_prefs"
    private const val KEY_SOUND = "sound"
    private const val KEY_CUSTOM_NAME = "custom_name"
    private const val KEY_CUSTOM_PATH = "custom_path"
    private const val KEY_ESCALATING = "escalating"
    private const val KEY_VIBRATION = "vibration"
    private const val KEY_LAST_LAUNCH = "last_alarm_launch"

    private fun prefs(context: Context) =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun sound(context: Context): String =
        prefs(context).getString(KEY_SOUND, SOUND_BELL) ?: SOUND_BELL

    fun setSound(context: Context, sound: String) {
        prefs(context).edit().putString(KEY_SOUND, sound).apply()
    }

    // Name shown in settings, like my-alarm.mp3.
    fun customName(context: Context): String? =
        prefs(context).getString(KEY_CUSTOM_NAME, null)

    // Full path of the copy inside the app storage.
    fun customPath(context: Context): String? =
        prefs(context).getString(KEY_CUSTOM_PATH, null)

    fun setCustom(context: Context, name: String, path: String) {
        prefs(context).edit()
            .putString(KEY_CUSTOM_NAME, name)
            .putString(KEY_CUSTOM_PATH, path)
            .apply()
    }

    fun escalating(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ESCALATING, true)

    fun setEscalating(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_ESCALATING, value).apply()
    }

    fun vibration(context: Context): Boolean =
        prefs(context).getBoolean(KEY_VIBRATION, true)

    fun setVibration(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_VIBRATION, value).apply()
    }

    // Short note about the last alarm screen launch, shown
    // in Settings. Helps check why the alarm did not take
    // the whole screen, for example on Xiaomi phones.
    fun lastLaunch(context: Context): String? =
        prefs(context).getString(KEY_LAST_LAUNCH, null)

    fun setLastLaunch(context: Context, value: String) {
        prefs(context).edit().putString(KEY_LAST_LAUNCH, value).apply()
    }
}
