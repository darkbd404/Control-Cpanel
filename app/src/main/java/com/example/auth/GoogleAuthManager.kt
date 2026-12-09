package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.auth.userProfileChangeRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val AUTH_TAG = "Auth"

private tailrec fun Context.findActivityForAuth(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivityForAuth()
    else -> null
}

/**
 * Silent startup credential check using GetGoogleIdOption (one option per GetCredentialRequest).
 * Runs during splash before AuthScreen is shown so it never overlaps interactive button taps.
 */
fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            val result = credentialManager.getCredential(context, request)
            val googleCred = extractGoogleCredential(result.credential)
            if (googleCred != null) {
                withContext(NonCancellable) {
                    Firebase.auth
                        .signInWithCredential(GoogleAuthProvider.getCredential(googleCred.idToken, null))
                        .await()
                }
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

/**
 * Interactive Gmail Sign-Up / Login via Jetpack Credential Manager.
 * Uses GetSignInWithGoogleOption as primary request (one option per GetCredentialRequest),
 * with a fallback GetGoogleIdOption(filterByAuthorizedAccounts = false) if needed.
 */
fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    preferredDisplayName: String? = null,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: (String?) -> Unit = {}
) {
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
        return
    }
    val activity = context.findActivityForAuth()
    if (activity == null) {
        onAuthError("Unable to locate foreground screen for Gmail verification.")
        return
    }

    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val primaryRequest = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val cred = try {
                credentialManager.getCredential(activity, primaryRequest).credential
            } catch (primaryCancel: GetCredentialCancellationException) {
                throw primaryCancel
            } catch (primaryErr: GetCredentialException) {
                Log.w(
                    AUTH_TAG,
                    "Primary GetSignInWithGoogleOption failed (${primaryErr.type}: ${primaryErr.errorMessage}), trying GoogleId fallback"
                )
                val fallbackOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(clientId)
                    .setAutoSelectEnabled(false)
                    .build()
                val fallbackRequest = GetCredentialRequest.Builder()
                    .addCredentialOption(fallbackOption)
                    .build()
                credentialManager.getCredential(activity, fallbackRequest).credential
            }

            val googleCred = extractGoogleCredential(cred)
            if (googleCred != null) {
                val token = googleCred.idToken
                val cleanName = preferredDisplayName?.trim()?.take(80).orEmpty()

                withContext(NonCancellable) {
                    val authResult = Firebase.auth
                        .signInWithCredential(GoogleAuthProvider.getCredential(token, null))
                        .await()
                    val user = authResult.user
                    if (user != null && cleanName.isNotEmpty()) {
                        try {
                            user.updateProfile(
                                userProfileChangeRequest {
                                    this.displayName = cleanName
                                }
                            ).await()
                            user.reload().await()
                        } catch (e: Exception) {
                            Log.w(AUTH_TAG, "Optional profile name update failed: ${e.message}")
                        }
                    }
                }
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type received from Google (${cred.type}).")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(AUTH_TAG, "Google Sign-In cancelled or dismissed: ${e.errorMessage ?: e.message}", e)
            val detail = (e.errorMessage ?: e.message)?.toString()?.takeIf { it.isNotBlank() }
            val friendly = if (detail != null &&
                !detail.contains("activity is cancelled", ignoreCase = true) &&
                !detail.contains("user canceled", ignoreCase = true) &&
                !detail.contains("user cancelled", ignoreCase = true)
            ) {
                "Gmail sign-in could not complete ($detail). Verify SHA-1 & Google Sign-In in Firebase Console."
            } else {
                "Gmail selection was cancelled. Tap again and select your Gmail account."
            }
            onAuthCancelled(friendly)
        } catch (e: NoCredentialException) {
            Log.w(AUTH_TAG, "No Google account found: ${e.message}", e)
            onAuthError("No Google/Gmail account available on this device. Add a Gmail account in Android Settings and retry.")
        } catch (e: GetCredentialException) {
            Log.e(AUTH_TAG, "Credential Manager error (${e.type}): ${e.errorMessage}", e)
            onAuthError(
                e.errorMessage?.toString()?.takeIf { it.isNotBlank() }
                    ?: e.localizedMessage
                    ?: "Gmail sign-in failed (${e.type}). Check Play Services & Firebase OAuth settings."
            )
        } catch (e: FirebaseAuthException) {
            Log.e(AUTH_TAG, "Firebase Google Sign-In failed [${e.errorCode}]: ${e.message}", e)
            val msg = when (e.errorCode) {
                "ERROR_OPERATION_NOT_ALLOWED" ->
                    "Google Sign-In is disabled in Firebase Console. Enable Authentication -> Sign-in method -> Google."
                "ERROR_INVALID_CREDENTIAL" ->
                    "Google token rejected by Firebase. Ensure Web Client ID & SHA-1 match Firebase Console."
                "ERROR_USER_DISABLED" ->
                    "This Google account has been disabled in Firebase Authentication."
                else -> e.localizedMessage ?: "Firebase Gmail authentication failed (${e.errorCode})."
            }
            onAuthError(msg)
        } catch (e: FirebaseNetworkException) {
            Log.e(AUTH_TAG, "Network error during Gmail Sign-In", e)
            onAuthError("Network unavailable. Check your internet connection and retry.")
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Firebase Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "Gmail verification failed. Please try again.")
        }
    }
}

private fun extractGoogleCredential(credential: androidx.credentials.Credential): GoogleIdTokenCredential? {
    return when {
        credential is GoogleIdTokenCredential -> credential
        credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL ->
            GoogleIdTokenCredential.createFrom(credential.data)
        else -> null
    }
}

/**
 * Signs out of Firebase Auth and clears Jetpack Credential Manager state cleanly.
 */
fun performUnifiedSignOut(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(AUTH_TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
