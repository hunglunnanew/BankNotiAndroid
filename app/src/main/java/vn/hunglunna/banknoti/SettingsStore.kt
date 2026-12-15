package vn.hunglunna.banknoti

import android.content.Context

object SettingsStore {
    private const val PREFS = "bank_noti_settings"
    private const val KEY_BASE_URL = "base_url"
    private const val KEY_API_KEY_ENCRYPTED = "api_key_encrypted"
    private const val KEY_ALLOWED_PACKAGES = "allowed_packages"
    private const val KEY_PAUSED = "capture_paused"

    @Synchronized
    private fun prefs(context: Context): android.content.SharedPreferences {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean("finance_picker_v22", false)) {
            // Require fresh explicit source choice after the old unrestricted picker.
            prefs.edit().putStringSet(KEY_ALLOWED_PACKAGES, emptySet<String>())
                .putBoolean(KEY_PAUSED, true).putBoolean("sync_enabled", false)
                .putBoolean("finance_picker_v22", true).apply()
        }
        if (!prefs.getBoolean("memo_v23_initialized",false)) {
            // New data type: require the user to resume and enable sync again.
            prefs.edit().putBoolean(KEY_PAUSED,true).putBoolean("sync_enabled",false)
                .remove("memo_review_epoch").putBoolean("memo_v23_initialized",true).apply()
        }
        if (!prefs.getBoolean("setup_v24_initialized",false)) {
            // New optional provider field: obtain fresh setup consent, preserve data and credentials.
            prefs.edit().putBoolean(KEY_PAUSED,true).putBoolean("sync_enabled",false)
                .remove("memo_review_epoch").putBoolean("setup_v24_initialized",true).apply()
        }
        return prefs
    }

    fun baseUrl(context: Context): String =
        prefs(context).getString(KEY_BASE_URL, "") ?: ""

    fun saveBaseUrl(context: Context, value: String) {
        prefs(context).edit()
            .putString(KEY_BASE_URL, value.trim().trimEnd('/'))
            .apply()
    }

    fun saveApiKey(context: Context, value: String) {
        prefs(context).edit()
            .putString(KEY_API_KEY_ENCRYPTED, SecureStore.encrypt(value.trim()))
            .apply()
    }

    fun apiKey(context: Context): String {
        val encrypted = prefs(context).getString(KEY_API_KEY_ENCRYPTED, null) ?: return ""
        return runCatching { SecureStore.decrypt(encrypted) }.getOrDefault("")
    }

    fun allowedPackages(context: Context): Set<String> =
        prefs(context).getStringSet(KEY_ALLOWED_PACKAGES, emptySet())?.toSet() ?: emptySet()

    fun saveAllowedPackages(context: Context, packages: Set<String>) {
        prefs(context).edit()
            .putStringSet(KEY_ALLOWED_PACKAGES, packages.toSet())
            .apply()
    }

    fun isPaused(context: Context): Boolean =
        prefs(context).getBoolean(KEY_PAUSED, true)

    fun syncEnabled(context: Context): Boolean = prefs(context).getBoolean("sync_enabled", false)
    fun setSyncEnabled(context: Context, enabled: Boolean) {
        val editor=prefs(context).edit().putBoolean("sync_enabled",enabled)
        if(!enabled) editor.remove("memo_review_epoch")
        editor.apply()
    }
    fun memoEpoch(context:Context):String = prefs(context).getString("memo_review_epoch", "") ?: ""
    fun setMemoReview(context:Context, enabled:Boolean) {
        val editor=prefs(context).edit()
        if(enabled) editor.putString("memo_review_epoch",java.util.UUID.randomUUID().toString()) else editor.remove("memo_review_epoch")
        editor.apply()
    }
    fun setPaused(context: Context, paused: Boolean) {
        prefs(context).edit().putBoolean(KEY_PAUSED, paused).apply()
    }
}
