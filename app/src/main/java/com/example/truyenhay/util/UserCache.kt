package com.example.truyenhay.util

import android.content.Context
import com.example.truyenhay.data.model.UserProfile
import com.google.gson.Gson

object UserCache {
    private const val PREF_NAME = "user_cache"
    private const val KEY_USER_PROFILE = "user_profile"

    fun saveProfile(context: Context, profile: UserProfile) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val json = Gson().toJson(profile)
        prefs.edit().putString(KEY_USER_PROFILE, json).apply()
    }

    fun getProfile(context: Context): UserProfile? {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val json = prefs.getString(KEY_USER_PROFILE, null) ?: return null
        return try {
            Gson().fromJson(json, UserProfile::class.java)
        } catch (e: Exception) {
            null
        }
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit().clear().apply()
    }
}
