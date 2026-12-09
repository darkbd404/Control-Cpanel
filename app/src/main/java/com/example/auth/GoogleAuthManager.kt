@file:Suppress("DEPRECATION")

package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.Credential
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.auth.api.signin.GoogleSignInStatusCodes
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.auth.userProfileChangeRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.security.MessageDigest

private const val AUTH_TAG = "Auth"

private tailrec fun Context.findActivityForAuth(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivityForAuth()
    else -> null
}

/**
 * Computes the installed APK's signing SHA-1 fingerprint for clear runtime diagnostics
 * if Google Play Services reports DEVELOPER_ERROR (10).
 */
fun getInstalledSigningSha1(context: Context): String? {
    return try {
        val pm = context.packageManager
        val pkgName = context.packageName
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNING_CERTIFICATES)
            val signingInfo = info.signingInfo ?: return null
            if (signingInfo.hasMultipleSigners()) signingInfo.apkContentsSigners
            else signingInfo.signingCertificateHistory
        } else {
            val info = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNATURES)
            info.signatures
        }
        val certBytes = signatures?.firstOrNull()?.toByteArray() ?: return null
        val digest = MessageDigest.getInstance("SHA-1").digest(certBytes)
        digest.joinToString(":") { "%02X".format(it) }
    } catch (e: Exception) {
        Log.w(AUTH_TAG, "Could not inspect APK signing SHA-1: ${e.message}")
        null
    }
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
 * Interactive Gmail Sign-Up / Login via Jetpack Credential Manager (GetSignInWithGoogleOption).
 * If Play Services cancels/fails (e.g. ColorOS / HiddenActivity / GMS Credential Manager quirk),
 * automatically hands off to classic GoogleSignInClient intent fallback via [onFallbackIntentNeeded].
 */
fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    preferredDisplayName: String? = null,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: (String?) -> Unit = {},
    onFallbackIntentNeeded: ((Intent) -> Unit)? = null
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
                Log.w(
                    AUTH_TAG,
                    "GetSignInWithGoogleOption cancelled/aborted (${primaryCancel.errorMessage ?: primaryCancel.message})",
                    primaryCancel
                )
                if (onFallbackIntentNeeded != null) {
                    launchLegacyGoogleSignInFallback(
                        context = activity,
                        clientId = clientId,
                        onLaunchIntent = onFallbackIntentNeeded,
                        onError = onAuthError
                    )
                    return@launch
                }
                throw primaryCancel
            } catch (primaryErr: GetCredentialException) {
                Log.w(
                    AUTH_TAG,
                    "Primary GetSignInWithGoogleOption failed (${primaryErr.type}: ${primaryErr.errorMessage})"
                )
                if (onFallbackIntentNeeded != null) {
                    launchLegacyGoogleSignInFallback(
                        context = activity,
                        clientId = clientId,
                        onLaunchIntent = onFallbackIntentNeeded,
                        onError = onAuthError
                    )
                    return@launch
                }
                throw primaryErr
            }

            val googleCred = extractGoogleCredential(cred)
            if (googleCred != null) {
                completeFirebaseSignInWithGoogleToken(
                    idToken = googleCred.idToken,
                    preferredDisplayName = preferredDisplayName
                )
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type received from Google (${cred.type}).")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(AUTH_TAG, "Google Sign-In cancelled or dismissed: ${e.errorMessage ?: e.message}", e)
            onAuthCancelled("Gmail selection was cancelled. Tap again and select your Gmail account.")
        } catch (e: NoCredentialException) {
            Log.w(AUTH_TAG, "No Google account found: ${e.message}", e)
            onAuthError("No Google/Gmail account available on this device. Add a Gmail account in Android Settings and retry.")
        } catch (e: GetCredentialException) {
            Log.e(AUTH_TAG, "Credential Manager error (${e.type}): ${e.errorMessage}", e)
            onAuthError(
                e.errorMessage?.toString()?.takeIf { it.isNotBlank() }
                    ?: e.localizedMessage
                    ?: "Gmail sign-in failed (${e.type})."
            )
        } catch (e: Exception) {
            onAuthError(mapFirebaseAuthExceptionMessage(e))
        }
    }
}

private fun launchLegacyGoogleSignInFallback(
    context: Context,
    clientId: String,
    onLaunchIntent: (Intent) -> Unit,
    onError: (String) -> Unit
) {
    try {
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(clientId)
            .requestEmail()
            .build()
        val client = GoogleSignIn.getClient(context, gso)
        client.signOut().addOnCompleteListener {
            onLaunchIntent(client.signInIntent)
        }
    } catch (e: Exception) {
        Log.e(AUTH_TAG, "Failed to launch GoogleSignInClient fallback", e)
        onError(e.localizedMessage ?: "Could not launch Google account verification.")
    }
}

fun handleLegacyGoogleSignInResult(
    context: Context,
    data: Intent?,
    preferredDisplayName: String?,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: (String) -> Unit,
    scope: CoroutineScope
) {
    scope.launch {
        try {
            val task = GoogleSignIn.getSignedInAccountFromIntent(data)
            val account = task.getResult(ApiException::class.java)
            val idToken = account?.idToken
            if (idToken.isNullOrBlank()) {
                onAuthError("Google account verified without an ID token. Check default_web_client_id in Firebase.")
                return@launch
            }
            completeFirebaseSignInWithGoogleToken(
                idToken = idToken,
                preferredDisplayName = preferredDisplayName
            )
            onAuthSuccess()
        } catch (e: ApiException) {
            Log.w(AUTH_TAG, "GoogleSignInClient fallback ApiException code=${e.statusCode}: ${e.message}", e)
            when (e.statusCode) {
                GoogleSignInStatusCodes.SIGN_IN_CANCELLED,
                CommonStatusCodes.CANCELED -> {
                    onAuthCancelled("Gmail selection was cancelled. Tap again and choose your Gmail account.")
                }
                CommonStatusCodes.DEVELOPER_ERROR -> {
                    val sha1 = getInstalledSigningSha1(context) ?: "Unavailable"
                    onAuthError(
                        "APK signing key mismatch (Error 10). Register this APK's SHA-1 in Firebase Console -> Project Settings -> Your Android App (${context.packageName}): $sha1"
                    )
                }
                GoogleSignInStatusCodes.SIGN_IN_FAILED -> {
                    onAuthError(
                        "Google Sign-In configuration failed (Error 12500). In Firebase Console -> Authentication -> Sign-in method -> Google, ensure Google is enabled and Project Support Email is set."
                    )
                }
                CommonStatusCodes.NETWORK_ERROR -> {
                    onAuthError("Network unavailable. Check your internet connection and retry.")
                }
                else -> {
                    onAuthError("Google Sign-In failed (Error ${e.statusCode}). You can also try Browser Gmail Verification below.")
                }
            }
        } catch (e: Exception) {
            onAuthError(mapFirebaseAuthExceptionMessage(e))
        }
    }
}

/**
 * Browser-backed Firebase OAuth Google sign-in fallback using Firebase Auth's OAuth handler.
 * Works even when Play Services One-Tap / SHA-1 native Android OAuth hits OEM or keystore blockers.
 */
fun launchBrowserGoogleSignIn(
    context: Context,
    preferredDisplayName: String?,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope
) {
    val activity = context.findActivityForAuth()
    if (activity == null) {
        onAuthError("Unable to locate foreground screen for browser verification.")
        return
    }
    val provider = OAuthProvider.newBuilder("google.com")
        .addCustomParameter("prompt", "select_account")
        .build()

    scope.launch {
        try {
            val cleanName = preferredDisplayName?.trim()?.take(80).orEmpty()
            withContext(NonCancellable) {
                val pending = Firebase.auth.pendingAuthResult
                val result = if (pending != null) {
                    pending.await()
                } else {
                    Firebase.auth.startActivityForSignInWithProvider(activity, provider).await()
                }
                val user = result.user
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
        } catch (e: Exception) {
            onAuthError(mapFirebaseAuthExceptionMessage(e))
        }
    }
}

private suspend fun completeFirebaseSignInWithGoogleToken(
    idToken: String,
    preferredDisplayName: String?
) {
    val cleanName = preferredDisplayName?.trim()?.take(80).orEmpty()
    withContext(NonCancellable) {
        val authResult = Firebase.auth
            .signInWithCredential(GoogleAuthProvider.getCredential(idToken, null))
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
}

private fun mapFirebaseAuthExceptionMessage(e: Exception): String {
    return when (e) {
        is FirebaseAuthException -> {
            Log.e(AUTH_TAG, "Firebase Google Sign-In failed [${e.errorCode}]: ${e.message}", e)
            when (e.errorCode) {
                "ERROR_OPERATION_NOT_ALLOWED" ->
                    "Google Sign-In is disabled in Firebase Console. Enable Authentication -> Sign-in method -> Google."
                "ERROR_INVALID_CREDENTIAL" ->
                    "Google token rejected by Firebase. Ensure Web Client ID & SHA-1 match Firebase Console."
                "ERROR_USER_DISABLED" ->
                    "This Google account has been disabled in Firebase Authentication."
                else -> e.localizedMessage ?: "Firebase Gmail authentication failed (${e.errorCode})."
            }
        }
        is FirebaseNetworkException -> {
            Log.e(AUTH_TAG, "Network error during Gmail Sign-In", e)
            "Network unavailable. Check your internet connection and retry."
        }
        else -> {
            Log.e(AUTH_TAG, "Firebase Google Sign-In failed", e)
            e.localizedMessage ?: "Gmail verification failed. Please try again."
        }
    }
}

private fun extractGoogleCredential(credential: Credential): GoogleIdTokenCredential? {
    return when {
        credential is GoogleIdTokenCredential -> credential
        credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL ->
            GoogleIdTokenCredential.createFrom(credential.data)
        else -> null
    }
}

/**
 * Signs out of Firebase Auth, GoogleSignInClient, and Jetpack Credential Manager cleanly.
 */
fun performUnifiedSignOut(
    context: Context,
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
            }
            try {
                val clientId = context.getString(R.string.default_web_client_id)
                val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                    .requestIdToken(clientId)
                    .requestEmail()
                    .build()
                GoogleSignIn.getClient(context, gso).signOut().await()
            } catch (_: Exception) {
            }
            Firebase.auth.signOut()
            onSignOutComplete()
        }
    }
}
