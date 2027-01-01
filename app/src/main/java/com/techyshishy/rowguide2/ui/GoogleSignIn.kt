package com.techyshishy.rowguide2.ui

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.techyshishy.rowguide2.BuildConfig

/** Asks the user for a Google account and returns its ID token. */
suspend fun googleIdToken(context: Context): String {
    // The auth emulator accepts an unsigned token, and has no account picker.
    if (BuildConfig.FIREBASE_EMULATOR) {
        return """{"sub":"tester","email":"tester@example.com","email_verified":true}"""
    }
    // Generated from google-services.json.
    val clientIdResource =
        context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
    check(clientIdResource != 0) { "This build has no Google sign-in configuration." }
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(GetSignInWithGoogleOption.Builder(context.getString(clientIdResource)).build())
        .build()
    val credential = CredentialManager.create(context).getCredential(context, request).credential
    return GoogleIdTokenCredential.createFrom(credential.data).idToken
}
