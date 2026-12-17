package com.example.capstone

import android.content.Context
import android.util.Log
import com.google.firebase.messaging.FirebaseMessaging

/**
 * Stores whether the user wants sensor alert notifications and keeps the
 * FCM "alerts" topic subscription in sync with that choice.
 */
object NotificationPrefs {
    private const val PREFS = "settings"
    private const val KEY_ENABLED = "notifications_enabled"
    private const val TOPIC = "alerts"

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, true)

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_ENABLED, enabled).apply()
        if (enabled) subscribe() else unsubscribe()
    }

    fun subscribe() {
        FirebaseMessaging.getInstance().subscribeToTopic(TOPIC)
            .addOnSuccessListener { Log.d("FCM", "Subscribed to $TOPIC") }
            .addOnFailureListener { Log.e("FCM", "Subscribe failed: ${it.message}") }
    }

    private fun unsubscribe() {
        FirebaseMessaging.getInstance().unsubscribeFromTopic(TOPIC)
            .addOnSuccessListener { Log.d("FCM", "Unsubscribed from $TOPIC") }
            .addOnFailureListener { Log.e("FCM", "Unsubscribe failed: ${it.message}") }
    }
}
