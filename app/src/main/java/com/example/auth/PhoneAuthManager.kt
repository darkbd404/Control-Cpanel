package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.auth.userProfileChangeRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

private const val PHONE_AUTH_TAG = "PhoneAuth"

data class CountryDialOption(
    val code: String,
    val label: String
)

val supportedCountryDialCodes = listOf(
    CountryDialOption("+880", "BD +880"),
    CountryDialOption("+91", "IN +91"),
    CountryDialOption("+1", "US +1"),
    CountryDialOption("+44", "UK +44"),
    CountryDialOption("+966", "SA +966"),
    CountryDialOption("+971", "AE +971"),
)

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

sealed interface PhoneFormatResult {
    data class Valid(val e164Phone: String) : PhoneFormatResult
    data class Invalid(val reason: String) : PhoneFormatResult
}

object PhoneNumberFormatter {
    private val e164Regex = Regex("^\\+[1-9]\\d{7,14}$")
    private val bdNationalRegex = Regex("^1[3-9]\\d{8}$")

    fun normalizeAndValidate(countryCode: String, rawInput: String): PhoneFormatResult {
        val cleanedInput = rawInput.trim().replace(Regex("[\\s\\-().]"), "")
        if (cleanedInput.isEmpty()) {
            return PhoneFormatResult.Invalid("Please enter your mobile number.")
        }

        val cleanCode = countryCode.trim().let {
            val digits = it.filter { ch -> ch.isDigit() }
            if (digits.isEmpty()) "+880" else "+$digits"
        }

        val e164 = if (cleanedInput.startsWith("+")) {
            "+" + cleanedInput.drop(1).filter { it.isDigit() }
        } else if (cleanedInput.startsWith("00")) {
            "+" + cleanedInput.drop(2).filter { it.isDigit() }
        } else {
            var nationalDigits = cleanedInput.filter { it.isDigit() }
            val dialDigits = cleanCode.drop(1)
            if (nationalDigits.startsWith(dialDigits) && nationalDigits.length > dialDigits.length + 6) {
                nationalDigits = nationalDigits.removePrefix(dialDigits)
            }
            if (cleanCode in setOf("+880", "+91", "+44", "+966", "+971") && nationalDigits.startsWith("0")) {
                nationalDigits = nationalDigits.dropWhile { it == '0' }
            }
            if (cleanCode == "+880" && !bdNationalRegex.matches(nationalDigits)) {
                return PhoneFormatResult.Invalid(
                    "Enter a valid Bangladesh number (e.g. 017XXXXXXXX or 17XXXXXXXX)."
                )
            }
            cleanCode + nationalDigits
        }

        if (!e164Regex.matches(e164)) {
            return PhoneFormatResult.Invalid("Enter a valid mobile number with country code.")
        }

        if (e164.startsWith("+880")) {
            val bdBody = e164.removePrefix("+880")
            if (!bdNationalRegex.matches(bdBody)) {
                return PhoneFormatResult.Invalid(
                    "Invalid BD number. Use format +8801XXXXXXXXX (013–019)."
                )
            }
        }

        return PhoneFormatResult.Valid(e164)
    }
}

/**
 * Initiates Firebase Phone OTP verification to the provided E.164 phone number.
 */
fun sendPhoneOtp(
    context: Context,
    e164Phone: String,
    displayName: String?,
    resendToken: PhoneAuthProvider.ForceResendingToken?,
    scope: CoroutineScope,
    onCodeSent: (verificationId: String, token: PhoneAuthProvider.ForceResendingToken?) -> Unit,
    onAutoSignedIn: () -> Unit,
    onError: (String) -> Unit
) {
    val activity = context.findActivity()
    if (activity == null) {
        onError("Unable to locate foreground screen for OTP verification.")
        return
    }

    val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
        override fun onVerificationCompleted(credential: PhoneAuthCredential) {
            scope.launch {
                signInWithPhoneCredential(
                    credential = credential,
                    displayName = displayName,
                    onSuccess = onAutoSignedIn,
                    onError = onError
                )
            }
        }

        override fun onVerificationFailed(e: FirebaseException) {
            Log.e(PHONE_AUTH_TAG, "Phone verification failed", e)
            onError(mapPhoneAuthException(e))
        }

        override fun onCodeSent(
            verificationId: String,
            token: PhoneAuthProvider.ForceResendingToken
        ) {
            onCodeSent(verificationId, token)
        }
    }

    val builder = PhoneAuthOptions.newBuilder(Firebase.auth)
        .setPhoneNumber(e164Phone)
        .setTimeout(60L, TimeUnit.SECONDS)
        .setActivity(activity)
        .setCallbacks(callbacks)

    if (resendToken != null) {
        builder.setForceResendingToken(resendToken)
    }

    PhoneAuthProvider.verifyPhoneNumber(builder.build())
}

/**
 * Verifies the user-entered 6-digit SMS OTP code and signs into Firebase Auth.
 */
fun verifyOtpCode(
    verificationId: String,
    otpCode: String,
    displayName: String?,
    scope: CoroutineScope,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    val cleanOtp = otpCode.trim().filter { it.isDigit() }
    if (cleanOtp.length != 6) {
        onError("Enter the 6-digit OTP code sent to your mobile.")
        return
    }

    val credential = PhoneAuthProvider.getCredential(verificationId, cleanOtp)
    scope.launch {
        signInWithPhoneCredential(
            credential = credential,
            displayName = displayName,
            onSuccess = onSuccess,
            onError = onError
        )
    }
}

private suspend fun signInWithPhoneCredential(
    credential: PhoneAuthCredential,
    displayName: String?,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    try {
        val result = Firebase.auth.signInWithCredential(credential).await()
        val cleanName = displayName?.trim()?.take(80).orEmpty()
        val user = result.user
        if (user != null && cleanName.isNotEmpty() && user.displayName.isNullOrBlank()) {
            try {
                user.updateProfile(
                    userProfileChangeRequest {
                        this.displayName = cleanName
                    }
                ).await()
            } catch (e: Exception) {
                Log.w(PHONE_AUTH_TAG, "Optional profile name update failed: ${e.message}")
            }
        }
        onSuccess()
    } catch (e: Exception) {
        Log.e(PHONE_AUTH_TAG, "Phone sign-in failed", e)
        onError(mapPhoneAuthException(e))
    }
}

fun performSignOut(onSignOutComplete: () -> Unit = {}) {
    Firebase.auth.signOut()
    onSignOutComplete()
}

private fun mapPhoneAuthException(e: Exception): String {
    if (e is FirebaseAuthInvalidCredentialsException) {
        return "Invalid phone number or verification code. Please check and try again."
    }
    if (e is FirebaseTooManyRequestsException) {
        return "Too many OTP requests. Please wait a few minutes before retrying."
    }
    if (e is FirebaseAuthException) {
        if (e.errorCode == "ERROR_OPERATION_NOT_ALLOWED" ||
            e.message?.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) == true
        ) {
            return "Phone OTP is turned off on Firebase project gen-lang-client-0389462710. Open Firebase Console -> Authentication -> Sign-in method -> enable Phone."
        }
        if (e.errorCode == "ERROR_INVALID_VERIFICATION_CODE") {
            return "Incorrect OTP code. Please check your SMS and re-enter the 6 digits."
        }
        if (e.errorCode == "ERROR_SESSION_EXPIRED") {
            return "OTP code expired. Tap Resend OTP to receive a new code."
        }
    }
    val raw = e.localizedMessage ?: return "Verification failed. Please try again."
    return when {
        raw.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) ->
            "Phone OTP is turned off on Firebase project gen-lang-client-0389462710. Open Firebase Console -> Authentication -> Sign-in method -> enable Phone."
        raw.contains("BILLING_NOT_ENABLED", ignoreCase = true) ->
            "Firebase live SMS requires the Blaze plan, or add a test phone number under Firebase Console -> Authentication -> Sign-in method -> Phone."
        raw.contains("MISSING_CLIENT_IDENTIFIER", ignoreCase = true) ||
            raw.contains("APP_NOT_AUTHORIZED", ignoreCase = true) ->
            "App verification failed. Confirm your APK SHA-1/SHA-256 fingerprint is registered in Firebase Console Project Settings."
        raw.contains("CAPTCHA_CHECK_FAILED", ignoreCase = true) ->
            "reCAPTCHA verification did not complete. Please retry and complete the challenge."
        else -> raw
    }
}

