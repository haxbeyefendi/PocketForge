package com.pocketforge.data.provider

import android.content.SharedPreferences

class SharedPreferencesKeyBlobStore(
    private val preferences: SharedPreferences,
) : KeyBlobStore {

    override fun get(key: String): String? = preferences.getString(key, null)

    override fun put(key: String, value: String) {
        check(preferences.edit().putString(key, value).commit()) {
            "Failed to persist encrypted provider key"
        }
    }

    override fun remove(key: String) {
        check(preferences.edit().remove(key).commit()) {
            "Failed to remove encrypted provider key"
        }
    }

    override fun contains(key: String): Boolean = preferences.contains(key)

    companion object {
        const val PREFERENCES_NAME = "pocketforge_provider_keys"
    }
}
