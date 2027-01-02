package com.augi.kyutreminder.sync

import android.accounts.Account
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.identity.RevokeAccessRequest
import com.google.android.gms.common.api.Scope
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

// Google sign in for the app, through the Google Identity
// authorization API. No client ID is written in code. Google
// identifies the app by its package name and signing
// fingerprint, which I register once in Google Cloud Console.
// See docs/google-signin-setup.md.
//
// Only my personal account signs in here, because the Kyut
// Reminders calendar lives there. My school and business
// accounts stay connected to kyut on the server side. Kyut
// reads those, judges what is important, and writes the
// finished reminder into Kyut Reminders for this app.
object GoogleAuth {

    // Full calendar read and write. Write is needed so
    // removing a synced task can delete its calendar event.
    const val CALENDAR_SCOPE = "https://www.googleapis.com/auth/calendar"

    private const val PREFS = "kyut_google_auth"
    private const val KEY_EMAIL = "signed_in_email"

    // Result of asking Google for an access token.
    sealed class TokenResult {
        // Token ready. Email can be null if Google did not
        // return account info with the token.
        data class Ready(val accessToken: String, val email: String?) : TokenResult()

        // The user must pick an account or approve access
        // first. Settings launches this pending intent.
        data class NeedsResolution(val pendingIntent: PendingIntent) : TokenResult()

        // Sign in is not set up yet, Play services is
        // missing, or the user said no.
        data class Failed(val message: String) : TokenResult()
    }

    fun signedInEmail(context: Context): String? {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_EMAIL, null)
    }

    fun isSignedIn(context: Context): Boolean {
        return signedInEmail(context) != null
    }

    fun saveSignedInEmail(context: Context, email: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_EMAIL, email)
            .apply()
    }

    fun clearSignedIn(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_EMAIL)
            .apply()
    }

    // Asks Google for a calendar access token. If access was
    // already approved, this returns a token with no screen
    // shown. That is how background sync gets its token.
    // If approval is still needed, the result carries a
    // pending intent for Settings to launch.
    suspend fun authorize(context: Context): TokenResult {
        val appContext = context.applicationContext
        val builder = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope(CALENDAR_SCOPE)))
        // Pin the account after first sign in, so sync never
        // quietly switches to my school account.
        val knownEmail = signedInEmail(appContext)
        if (knownEmail != null && knownEmail.contains("@")) {
            builder.setAccount(Account(knownEmail, "com.google"))
        }
        val request = builder.build()
        return suspendCancellableCoroutine { continuation ->
            Identity.getAuthorizationClient(appContext)
                .authorize(request)
                .addOnSuccessListener { result ->
                    if (continuation.isActive) {
                        continuation.resume(readResult(result))
                    }
                }
                .addOnFailureListener { error ->
                    if (continuation.isActive) {
                        continuation.resume(
                            TokenResult.Failed(error.message ?: "Google sign in failed.")
                        )
                    }
                }
        }
    }

    // Reads the result after the approval screen closes.
    // Settings calls this with the returned intent.
    fun resultFromIntent(context: Context, data: Intent?): TokenResult {
        return try {
            val result = Identity.getAuthorizationClient(context.applicationContext)
                .getAuthorizationResultFromIntent(data)
            readResult(result)
        } catch (e: Exception) {
            TokenResult.Failed(e.message ?: "Google sign in was cancelled.")
        }
    }

    // Turns a Google result into my TokenResult, and saves
    // the email when Google returns account info.
    @Suppress("DEPRECATION")
    private fun readResult(result: AuthorizationResult): TokenResult {
        val pendingIntent = result.pendingIntent
        if (result.hasResolution() && pendingIntent != null) {
            return TokenResult.NeedsResolution(pendingIntent)
        }
        val token = result.accessToken
        if (token.isNullOrEmpty()) {
            return TokenResult.Failed("Google did not return an access token.")
        }
        // Deprecated in the library, but it is still the way
        // this result carries the account email.
        val email = try {
            result.toGoogleSignInAccount()?.email
        } catch (e: Exception) {
            null
        }
        return TokenResult.Ready(token, email)
    }

    // A 401 from the Calendar API means the cached token is
    // dead. Clear it so the next authorize asks Google for
    // a fresh one instead of reusing the bad token.
    fun clearToken(context: Context, accessToken: String) {
        try {
            val request = ClearTokenRequest.builder()
                .setToken(accessToken)
                .build()
            Identity.getAuthorizationClient(context.applicationContext)
                .clearToken(request)
        } catch (e: Exception) {
            // Best effort only. Sign in again still works.
        }
    }

    // Sign out. Revokes the calendar access grant, then
    // forgets the email. The app falls back to reading the
    // phone calendar provider after this.
    fun signOut(context: Context) {
        val appContext = context.applicationContext
        val email = signedInEmail(appContext)
        clearSignedIn(appContext)
        if (email == null) return
        try {
            val request = RevokeAccessRequest.builder()
                .setAccount(Account(email, "com.google"))
                .setScopes(listOf(Scope(CALENDAR_SCOPE)))
                .build()
            Identity.getAuthorizationClient(appContext).revokeAccess(request)
        } catch (e: Exception) {
            // Local sign out already happened above.
        }
    }
}
