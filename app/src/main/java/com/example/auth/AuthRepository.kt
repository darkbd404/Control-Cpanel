package com.example.auth

import android.content.Context
import android.util.Patterns
import com.example.data.local.CpanelDatabase
import com.example.data.local.UserAccountEntity
import com.example.data.local.UserSettingsEntity
import com.example.data.model.UserProfile
import com.example.data.model.UserSettings
import kotlinx.coroutines.CancellationException
import java.util.Locale
import java.util.UUID

sealed interface AuthOutcome {
    data class Authenticated(
        val profile: UserProfile,
        val formSubmitNotice: String? = null
    ) : AuthOutcome

    data class Failure(val message: String) : AuthOutcome
}

sealed interface ResetCodeOutcome {
    data class Sent(val message: String) : ResetCodeOutcome
    data class NeedsActivation(val message: String) : ResetCodeOutcome
    data class Failure(val message: String) : ResetCodeOutcome
}

class AuthRepository(context: Context) {
    private val appContext = context.applicationContext
    private val db = CpanelDatabase.getInstance(appContext)
    private val accountDao = db.userAccountDao()
    private val settingsDao = db.userSettingsDao()
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    suspend fun getActiveUser(): UserProfile? {
        val activeId = prefs.getString(KEY_ACTIVE_USER_ID, null)?.takeIf { it.isNotBlank() } ?: return null
        return accountDao.getById(activeId)?.toUserProfile()
    }

    fun signOut() {
        prefs.edit().remove(KEY_ACTIVE_USER_ID).apply()
    }

    suspend fun signUp(
        fullName: String,
        rawPhone: String,
        rawEmail: String,
        password: String
    ): AuthOutcome {
        val cleanName = fullName.trim().take(80)
        if (cleanName.length < 2) {
            return AuthOutcome.Failure("Please enter your full name (at least 2 characters).")
        }
        val cleanPhone = normalizePhone(rawPhone)
            ?: return AuthOutcome.Failure("Please enter a valid mobile number (7 to 15 digits).")
        val cleanEmail = rawEmail.trim().lowercase(Locale.ENGLISH)
        if (!Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            return AuthOutcome.Failure("Please enter a valid Gmail address.")
        }
        if (password.length < 6 || password.length > 72) {
            return AuthOutcome.Failure("Password must be between 6 and 72 characters.")
        }

        return try {
            if (accountDao.getByEmail(cleanEmail) != null) {
                return AuthOutcome.Failure("An account with this Gmail already exists. Please Log In or use Forgot Password.")
            }
            if (accountDao.getByPhone(cleanPhone) != null) {
                return AuthOutcome.Failure("An account with this mobile number already exists. Please Log In.")
            }

            val now = System.currentTimeMillis()
            val userId = UUID.randomUUID().toString()
            val hashed = PasswordHasher.hashSecret(password.toCharArray())

            val entity = UserAccountEntity(
                id = userId,
                fullName = cleanName,
                phoneNumber = cleanPhone,
                email = cleanEmail,
                passwordSaltBase64 = hashed.saltBase64,
                passwordHashBase64 = hashed.hashBase64,
                seeded = false,
                createdAtMillis = now,
                updatedAtMillis = now
            )
            accountDao.insert(entity)

            settingsDao.upsert(
                UserSettingsEntity(
                    userId = userId,
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            )

            prefs.edit().putString(KEY_ACTIVE_USER_ID, userId).apply()

            val mailResult = FormSubmitClient.sendSignUpEmail(
                receiverEmail = FormSubmitClient.DEFAULT_RECEIVER_EMAIL,
                fullName = cleanName,
                phoneNumber = cleanPhone,
                userGmail = cleanEmail
            )
            val notice = when (mailResult) {
                is FormSubmitResult.Delivered -> "Sign-up mail sent via FormSubmit (${FormSubmitClient.DEFAULT_RECEIVER_EMAIL})"
                is FormSubmitResult.NeedsActivation -> mailResult.message
                is FormSubmitResult.Failed -> "Signed up! Note: FormSubmit mail pending (${mailResult.message})"
            }
            AuthOutcome.Authenticated(entity.toUserProfile(), notice)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AuthOutcome.Failure(e.localizedMessage ?: "Unable to complete sign up.")
        }
    }

    suspend fun logIn(
        rawIdentifier: String,
        password: String
    ): AuthOutcome {
        val trimmed = rawIdentifier.trim()
        if (trimmed.isEmpty()) {
            return AuthOutcome.Failure("Please enter your registered Gmail or mobile number.")
        }
        if (password.isEmpty()) {
            return AuthOutcome.Failure("Please enter your password.")
        }

        return try {
            val account = findAccountByIdentifier(trimmed)
                ?: return AuthOutcome.Failure("No account found for \"$trimmed\". Please Sign Up first.")

            val valid = PasswordHasher.verifySecret(
                secret = password.toCharArray(),
                saltBase64 = account.passwordSaltBase64,
                expectedHashBase64 = account.passwordHashBase64
            )
            if (!valid) {
                return AuthOutcome.Failure("Incorrect password. Try again or tap Forgot Password.")
            }

            prefs.edit().putString(KEY_ACTIVE_USER_ID, account.id).apply()

            val receiverEmail = settingsDao.getSettings(account.id)?.notificationEmail
                ?.takeIf { it.isNotBlank() }
                ?: UserSettings.DEFAULT_FORM_RECEIVER_EMAIL

            val mailResult = FormSubmitClient.sendLoginAlertEmail(
                receiverEmail = receiverEmail,
                fullName = account.fullName,
                phoneNumber = account.phoneNumber,
                userGmail = account.email
            )
            val notice = when (mailResult) {
                is FormSubmitResult.Delivered -> "Welcome back! Login alert mailed via FormSubmit."
                is FormSubmitResult.NeedsActivation -> mailResult.message
                is FormSubmitResult.Failed -> null
            }
            AuthOutcome.Authenticated(account.toUserProfile(), notice)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AuthOutcome.Failure(e.localizedMessage ?: "Unable to log in.")
        }
    }

    suspend fun requestPasswordReset(rawIdentifier: String): ResetCodeOutcome {
        val trimmed = rawIdentifier.trim()
        if (trimmed.isEmpty()) {
            return ResetCodeOutcome.Failure("Enter your registered Gmail or mobile number.")
        }

        return try {
            val account = findAccountByIdentifier(trimmed)
                ?: return ResetCodeOutcome.Failure("No Cpanel account matches \"$trimmed\".")

            val otp = PasswordHasher.generateSixDigitCode()
            val hashedOtp = PasswordHasher.hashSecret(otp.toCharArray())
            val now = System.currentTimeMillis()

            accountDao.update(
                account.copy(
                    resetCodeSaltBase64 = hashedOtp.saltBase64,
                    resetCodeHashBase64 = hashedOtp.hashBase64,
                    resetCodeExpiresAtMillis = now + RESET_TTL_MS,
                    resetAttempts = 0,
                    updatedAtMillis = now
                )
            )

            val receiverEmail = settingsDao.getSettings(account.id)?.notificationEmail
                ?.takeIf { it.isNotBlank() }
                ?: UserSettings.DEFAULT_FORM_RECEIVER_EMAIL

            when (
                val mailResult = FormSubmitClient.sendForgotPasswordEmail(
                    receiverEmail = receiverEmail,
                    fullName = account.fullName,
                    phoneNumber = account.phoneNumber,
                    userGmail = account.email,
                    resetCode = otp
                )
            ) {
                is FormSubmitResult.Delivered -> ResetCodeOutcome.Sent(
                    "6-digit reset code sent via FormSubmit to $receiverEmail. Enter it below to set a new password."
                )
                is FormSubmitResult.NeedsActivation -> ResetCodeOutcome.NeedsActivation(
                    mailResult.message
                )
                is FormSubmitResult.Failed -> ResetCodeOutcome.Failure(
                    "Could not send reset email (${mailResult.message}). Check internet connection and retry."
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ResetCodeOutcome.Failure(e.localizedMessage ?: "Could not process password reset request.")
        }
    }

    suspend fun confirmPasswordReset(
        rawIdentifier: String,
        rawCode: String,
        newPassword: String
    ): Result<String> {
        val trimmed = rawIdentifier.trim()
        val code = rawCode.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter your registered Gmail or mobile number."))
        }
        if (code.length != 6 || !code.all { it.isDigit() }) {
            return Result.failure(IllegalArgumentException("Enter the 6-digit reset code from your FormSubmit email."))
        }
        if (newPassword.length < 6 || newPassword.length > 72) {
            return Result.failure(IllegalArgumentException("New password must be 6 to 72 characters."))
        }

        return try {
            val account = findAccountByIdentifier(trimmed)
                ?: return Result.failure(IllegalStateException("Account not found."))

            val salt = account.resetCodeSaltBase64
            val hash = account.resetCodeHashBase64
            val expiresAt = account.resetCodeExpiresAtMillis ?: 0L
            val now = System.currentTimeMillis()

            if (salt.isNullOrBlank() || hash.isNullOrBlank()) {
                return Result.failure(IllegalStateException("No active reset code. Tap 'Send Reset Code' first."))
            }
            if (now > expiresAt) {
                return Result.failure(IllegalStateException("Reset code expired. Request a new code."))
            }
            if (account.resetAttempts >= MAX_RESET_ATTEMPTS) {
                return Result.failure(IllegalStateException("Too many wrong code attempts. Request a new reset code."))
            }

            val codeMatches = PasswordHasher.verifySecret(code.toCharArray(), salt, hash)
            if (!codeMatches) {
                val nextAttempts = account.resetAttempts + 1
                val clearCode = nextAttempts >= MAX_RESET_ATTEMPTS
                accountDao.update(
                    account.copy(
                        resetAttempts = nextAttempts,
                        resetCodeSaltBase64 = if (clearCode) null else salt,
                        resetCodeHashBase64 = if (clearCode) null else hash,
                        resetCodeExpiresAtMillis = if (clearCode) null else expiresAt,
                        updatedAtMillis = now
                    )
                )
                return Result.failure(
                    IllegalArgumentException(
                        if (clearCode) "Too many incorrect attempts. Request a new reset code."
                        else "Invalid verification code (${MAX_RESET_ATTEMPTS - nextAttempts} tries left)."
                    )
                )
            }

            val newPasswordHashed = PasswordHasher.hashSecret(newPassword.toCharArray())
            accountDao.update(
                account.copy(
                    passwordSaltBase64 = newPasswordHashed.saltBase64,
                    passwordHashBase64 = newPasswordHashed.hashBase64,
                    resetCodeSaltBase64 = null,
                    resetCodeHashBase64 = null,
                    resetCodeExpiresAtMillis = null,
                    resetAttempts = 0,
                    updatedAtMillis = now
                )
            )
            Result.success("Password updated successfully! You can now Log In.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun findAccountByIdentifier(rawIdentifier: String): UserAccountEntity? {
        val asEmail = rawIdentifier.lowercase(Locale.ENGLISH)
        if (asEmail.contains('@')) {
            return accountDao.getByEmail(asEmail)
        }
        val normalizedPhone = normalizePhone(rawIdentifier)
        if (normalizedPhone != null) {
            accountDao.getByPhone(normalizedPhone)?.let { return it }
        }
        return accountDao.getByEmailOrPhone(asEmail)
    }

    companion object {
        private const val PREFS_NAME = "cpanel_auth_session"
        private const val KEY_ACTIVE_USER_ID = "active_user_id"
        private const val RESET_TTL_MS = 15 * 60_000L
        private const val MAX_RESET_ATTEMPTS = 5

        fun normalizePhone(raw: String): String? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return null
            val hasPlus = trimmed.startsWith("+")
            val digits = trimmed.filter { it.isDigit() }
            if (digits.length !in 7..15) return null
            return when {
                digits.startsWith("01") && digits.length == 11 -> "+88$digits"
                digits.startsWith("880") && digits.length == 13 -> "+$digits"
                hasPlus -> "+$digits"
                else -> digits
            }
        }
    }
}
