package com.example.ui.auth

import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.firebase.FirebaseApp

private const val TAG = "FirebaseInit"

fun configureAppCheck(context: Context, intent: Intent?): Boolean {
    return try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        val initialized = FirebaseApp.getApps(context).isNotEmpty()
        if (!initialized) {
            Log.w(TAG, "FirebaseApp is not configured; continuing in local + Gemini API key mode.")
        }
        initialized
    } catch (e: Exception) {
        Log.w(TAG, "Firebase initialization skipped: ${e.message}")
        false
    }
}
