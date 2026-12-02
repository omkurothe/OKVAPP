package com.example

import android.app.Application
import android.util.Log
import com.google.firebase.FirebaseApp

class OkVisionApplication : Application() {

    @Volatile
    var isFirebaseInitialized: Boolean = false
        private set

    @Volatile
    var firebaseInitError: String? = null
        private set

    override fun onCreate() {
        super.onCreate()
        Log.i(TAG, "OkVisionApplication.onCreate started (package=$packageName)")

        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            Log.e(TAG, "Uncaught exception on thread ${thread.name}", throwable)
            defaultHandler?.uncaughtException(thread, throwable)
        }

        ensureFirebaseInitialized()
    }

    fun ensureFirebaseInitialized(): Boolean {
        return try {
            val existing = FirebaseApp.getApps(this)
            if (existing.isNotEmpty()) {
                isFirebaseInitialized = true
                firebaseInitError = null
                Log.i(TAG, "FirebaseApp already initialized (${existing.size} app instance(s))")
                true
            } else {
                val initialized = FirebaseApp.initializeApp(this)
                if (initialized != null) {
                    isFirebaseInitialized = true
                    firebaseInitError = null
                    Log.i(TAG, "FirebaseApp initialized successfully: ${initialized.name}")
                    true
                } else {
                    isFirebaseInitialized = false
                    firebaseInitError = "Firebase configuration (app/google-services.json) is missing in this APK build."
                    Log.e(TAG, "FirebaseApp.initializeApp returned null — google-services.json resources are missing.")
                    false
                }
            }
        } catch (t: Throwable) {
            isFirebaseInitialized = false
            firebaseInitError = t.localizedMessage ?: t.javaClass.simpleName
            Log.e(TAG, "Firebase initialization failed during application startup", t)
            false
        }
    }

    companion object {
        private const val TAG = "OkVisionStartup"
    }
}
