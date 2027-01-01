package com.techyshishy.rowguide2

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage

private const val DEMO_PROJECT = "demo-rowguide"
private const val EMULATOR_HOST = "10.0.2.2"

/** Which Firebase project this build talks to. */
object FirebaseSetup {
    private fun demoOptions() = FirebaseOptions.Builder()
        .setProjectId(DEMO_PROJECT)
        .setApplicationId("1:1:android:1")
        .setApiKey("demo-key")
        .setStorageBucket("$DEMO_PROJECT.appspot.com")
        .build()

    /** False when the build has no `google-services.json` and is not using the emulators. */
    fun isConfigured(context: Context): Boolean =
        BuildConfig.FIREBASE_EMULATOR ||
            context.resources.getIdentifier("google_app_id", "string", context.packageName) != 0

    fun app(context: Context): FirebaseApp {
        if (!BuildConfig.FIREBASE_EMULATOR) {
            return FirebaseApp.getApps(context).firstOrNull { it.name == FirebaseApp.DEFAULT_APP_NAME }
                ?: FirebaseApp.initializeApp(context, demoOptions())
        }
        // A separately named app, so an emulator build never touches the live project.
        FirebaseApp.getApps(context).firstOrNull { it.name == "emulator" }?.let { return it }
        return FirebaseApp.initializeApp(context, demoOptions(), "emulator").also {
            FirebaseFirestore.getInstance(it).useEmulator(EMULATOR_HOST, 8080)
            FirebaseAuth.getInstance(it).useEmulator(EMULATOR_HOST, 9099)
            FirebaseStorage.getInstance(it).useEmulator(EMULATOR_HOST, 9199)
        }
    }
}
