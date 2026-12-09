package com.example.auth

import android.util.Log
import android.util.Patterns
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

sealed interface FormSubmitResult {
    data class Delivered(val message: String) : FormSubmitResult
    data class NeedsActivation(val message: String) : FormSubmitResult
    data class Failed(val message: String) : FormSubmitResult
}

object FormSubmitClient {
    private const val TAG = "FormSubmitClient"
    const val DEFAULT_RECEIVER_EMAIL = "salam230864@gmail.com"
    private const val APP_DISPLAY_NAME = "Cpanel"
    private const val PORTAL_DOMAIN = "salam864.shop"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private fun formatNow(): String {
        val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm:ss a (z)", Locale.ENGLISH)
        return sdf.format(Date())
    }

    suspend fun sendSignUpEmail(
        receiverEmail: String = DEFAULT_RECEIVER_EMAIL,
        fullName: String,
        phoneNumber: String,
        userGmail: String
    ): FormSubmitResult {
        val payload = JSONObject().apply {
            put("_subject", "$APP_DISPLAY_NAME — New Account Sign Up ($fullName)")
            put("_template", "table")
            put("_captcha", "false")
            put("App_Name", "$APP_DISPLAY_NAME Control Panel")
            put("Portal_Domain", PORTAL_DOMAIN)
            put("Notification_Type", "New User Sign Up")
            put("Full_Name", fullName)
            put("Mobile_Number", phoneNumber)
            put("Gmail_Address", userGmail)
            put("Account_Status", "Registered & Verified")
            put("Submitted_At", formatNow())
        }
        return postForm(receiverEmail, payload)
    }

    suspend fun sendLoginAlertEmail(
        receiverEmail: String = DEFAULT_RECEIVER_EMAIL,
        fullName: String,
        phoneNumber: String,
        userGmail: String
    ): FormSubmitResult {
        val payload = JSONObject().apply {
            put("_subject", "$APP_DISPLAY_NAME — Account Login Alert ($fullName)")
            put("_template", "table")
            put("_captcha", "false")
            put("App_Name", "$APP_DISPLAY_NAME Control Panel")
            put("Portal_Domain", PORTAL_DOMAIN)
            put("Notification_Type", "Member Login Activity")
            put("Full_Name", fullName)
            put("Mobile_Number", phoneNumber)
            put("Gmail_Address", userGmail)
            put("Session_Status", "Logged In Successfully")
            put("Login_Time", formatNow())
        }
        return postForm(receiverEmail, payload)
    }

    suspend fun sendForgotPasswordEmail(
        receiverEmail: String = DEFAULT_RECEIVER_EMAIL,
        fullName: String,
        phoneNumber: String,
        userGmail: String,
        resetCode: String
    ): FormSubmitResult {
        val payload = JSONObject().apply {
            put("_subject", "$APP_DISPLAY_NAME — Password Reset Code ($fullName)")
            put("_template", "table")
            put("_captcha", "false")
            put("App_Name", "$APP_DISPLAY_NAME Control Panel")
            put("Portal_Domain", PORTAL_DOMAIN)
            put("Notification_Type", "Forgot Password Verification")
            put("Full_Name", fullName)
            put("Mobile_Number", phoneNumber)
            put("Gmail_Address", userGmail)
            put("Reset_Verification_Code", resetCode)
            put("Code_Validity", "Valid for 15 minutes (One-Time Use)")
            put("Requested_At", formatNow())
        }
        return postForm(receiverEmail, payload)
    }

    private suspend fun postForm(
        rawTargetEmail: String,
        jsonPayload: JSONObject
    ): FormSubmitResult = withContext(Dispatchers.IO) {
        val targetEmail = rawTargetEmail.trim().lowercase(Locale.ENGLISH)
            .takeIf { Patterns.EMAIL_ADDRESS.matcher(it).matches() }
            ?: DEFAULT_RECEIVER_EMAIL

        val endpoint = "https://formsubmit.co/ajax/$targetEmail"
        val body = jsonPayload.toString()
            .toRequestBody("application/json; charset=utf-8".toMediaType())

        val request = Request.Builder()
            .url(endpoint)
            .post(body)
            .addHeader("Content-Type", "application/json")
            .addHeader("Accept", "application/json")
            .addHeader("Origin", "https://salam864.shop")
            .addHeader("Referer", "https://salam864.shop/")
            .addHeader("User-Agent", "Cpanel-Android/1.0")
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                val parsed = runCatching { JSONObject(rawBody) }.getOrNull()
                val successVal = parsed?.opt("success")?.toString()?.equals("true", ignoreCase = true) == true
                val message = parsed?.optString("message")?.takeIf { it.isNotBlank() }
                    ?: rawBody.take(180)

                when {
                    response.isSuccessful && successVal -> {
                        FormSubmitResult.Delivered("Mail delivered via FormSubmit")
                    }
                    message.contains("activat", ignoreCase = true) ||
                        message.contains("confirm", ignoreCase = true) -> {
                        FormSubmitResult.NeedsActivation(
                            "FormSubmit sent an activation email to $targetEmail. Open it and tap 'Activate Form' once to receive future Cpanel mails."
                        )
                    }
                    else -> {
                        Log.w(TAG, "FormSubmit HTTP ${response.code}: $message")
                        FormSubmitResult.Failed(
                            message.ifBlank { "FormSubmit returned HTTP ${response.code}" }
                        )
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "FormSubmit network error: ${e.message}")
            FormSubmitResult.Failed(e.localizedMessage ?: "Could not reach formsubmit.co")
        }
    }
}
