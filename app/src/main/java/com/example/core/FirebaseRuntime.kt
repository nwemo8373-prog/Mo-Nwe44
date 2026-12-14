package com.example.core

import android.content.Context
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

object FirebaseRuntime {
    private const val TAG = "FirebaseRuntime"

    fun hasGoogleServicesConfig(context: Context): Boolean {
        val appIdRes = context.resources.getIdentifier("google_app_id", "string", context.packageName)
        return appIdRes != 0 && context.getString(appIdRes).isNotBlank()
    }

    fun isFirebaseReady(context: Context): Boolean {
        return try {
            if (FirebaseApp.getApps(context).isNotEmpty()) {
                true
            } else if (hasGoogleServicesConfig(context)) {
                FirebaseApp.initializeApp(context) != null && FirebaseApp.getApps(context).isNotEmpty()
            } else {
                false
            }
        } catch (e: Exception) {
            Log.w(TAG, "Firebase not initialized: ${e.message}")
            false
        }
    }

    fun getWebClientId(context: Context): String? {
        val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        if (resId == 0) return null
        return context.getString(resId).takeIf { it.isNotBlank() }
    }

    fun getDatabaseId(context: Context): String? {
        val resId = context.resources.getIdentifier("firestore_database_id", "string", context.packageName)
        if (resId == 0) return null
        return context.getString(resId).takeIf { it.isNotBlank() }
    }

    fun getAuthOrNull(context: Context): FirebaseAuth? {
        return if (isFirebaseReady(context)) {
            runCatching { Firebase.auth }.getOrNull()
        } else {
            null
        }
    }

    fun getFirestoreOrNull(context: Context): FirebaseFirestore? {
        if (!isFirebaseReady(context)) return null
        val dbId = getDatabaseId(context) ?: return null
        return runCatching { FirebaseFirestore.getInstance(dbId) }.getOrNull()
    }
}
