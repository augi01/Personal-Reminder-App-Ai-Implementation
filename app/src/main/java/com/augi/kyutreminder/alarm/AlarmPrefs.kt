package com.augi.kyutreminder.alarm

import android.content.Context

// Small settings storage for the alarm.
// SharedPreferences is enough here, no database needed yet.
object AlarmPrefs {

    // Sound choices. The string is what gets saved.
    const val SOUND_JARVIS = "jarvis"
    const val SOUND_BELL = "bell"
    const val SOUND_CHIME = "chime"
    const val SOUND_CUSTOM = "custom"

    private const val FILE = "alarm_prefs"
    private const val KEY_SOUND = "sound"
    private const val KEY_CUSTOM_NAME = "custom_name"
    private const val KEY_CUSTOM_PATH = "custom_path"
    private const val KEY_ESCALATING = "escalating"
    private const val KEY_VIBRATION = "vibration"
    private const val KEY_NEXT_TRIGGER = "next_trigger"
    private const val KEY_NEXT_TITLE = "next_title"

    private fun prefs(context: Context) =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun sound(context: Context): String =
        prefs(context).getString(KEY_SOUND, SOUND_JARVIS) ?: SOUND_JARVIS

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

    // Remember the next alarm so it can be restored after a reboot.
    fun saveNextAlarm(context: Context, triggerAtMillis: Long, title: String) {
        prefs(context).edit()
            .putLong(KEY_NEXT_TRIGGER, triggerAtMillis)
            .putString(KEY_NEXT_TITLE, title)
            .apply()
    }

    fun nextTrigger(context: Context): Long =
        prefs(context).getLong(KEY_NEXT_TRIGGER, 0L)

    fun nextTitle(context: Context): String =
        prefs(context).getString(KEY_NEXT_TITLE, "Reminder") ?: "Reminder"

    fun clearNextAlarm(context: Context) {
        prefs(context).edit()
            .remove(KEY_NEXT_TRIGGER)
            .remove(KEY_NEXT_TITLE)
            .apply()
    }
}
