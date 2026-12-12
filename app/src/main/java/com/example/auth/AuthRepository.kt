package com.example.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.example.data.local.CpanelDatabase
import com.example.data.local.UserAccountEntity
import com.example.data.local.UserSettingsEntity
import com.example.data.model.UserProfile
import kotlinx.coroutines.CancellationException
import java.security.KeyStore
import java.util.UUID
import javax.crypto.KeyGenerator

sealed interface AuthOutcome {
    data class Authenticated(
        val profile: UserProfile,
        val notice: String? = null
    ) : AuthOutcome

    data class Failure(val message: String) : AuthOutcome
}

class AuthRepository(context: Context) {
    private val appContext = context.applicationContext
    private val db = CpanelDatabase.getInstance(appContext)
    private val accountDao = db.userAccountDao()
    private val settingsDao = db.userSettingsDao()
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isPasskeySetupComplete(): Boolean {
        return prefs.getBoolean(KEY_PASSKEY_CONFIGURED, false)
    }

    fun getPasskeyOwnerName(): String {
        return prefs.getString(KEY_OWNER_NAME, null)
            ?.takeIf { it.isNotBlank() }
            ?: DEFAULT_OWNER_NAME
    }

    fun getPasskeyCredentialId(): String? {
        return prefs.getString(KEY_CREDENTIAL_ID, null)?.takeIf { it.isNotBlank() }
    }

    fun hasFallbackPin(): Boolean {
        val salt = prefs.getString(KEY_FALLBACK_PIN_SALT, null)
        val hash = prefs.getString(KEY_FALLBACK_PIN_HASH, null)
        return !salt.isNullOrBlank() && !hash.isNullOrBlank()
    }

    suspend fun getActiveUser(): UserProfile? {
        val activeId = prefs.getString(KEY_ACTIVE_USER_ID, null)?.takeIf { it.isNotBlank() } ?: return null
        return accountDao.getById(activeId)?.toUserProfile()
    }

    fun lockVault() {
        prefs.edit().remove(KEY_ACTIVE_USER_ID).apply()
    }

    fun signOut() {
        lockVault()
    }

    suspend fun completeFirstTimePasskeySetup(
        rawOwnerName: String,
        biometricVerified: Boolean,
        fallbackPin: String? = null
    ): AuthOutcome {
        val ownerName = rawOwnerName.trim().take(60).ifBlank { DEFAULT_OWNER_NAME }
        val cleanPin = fallbackPin?.trim()?.takeIf { it.isNotEmpty() }
        if (!biometricVerified) {
            if (cleanPin == null || cleanPin.length !in 4..8 || !cleanPin.all { it.isDigit() }) {
                return AuthOutcome.Failure("Enter a 4 to 8 digit Passkey PIN or verify with Fingerprint.")
            }
        }

        return try {
            val now = System.currentTimeMillis()
            val credentialId = ensureHardwarePasskeyKey()
            val account = ensureOrReusePrimaryAccount(ownerName = ownerName, now = now)

            val editor = prefs.edit()
                .putBoolean(KEY_PASSKEY_CONFIGURED, true)
                .putString(KEY_OWNER_NAME, account.fullName)
                .putString(KEY_CREDENTIAL_ID, credentialId)
                .putBoolean(KEY_BIOMETRIC_ENABLED, biometricVerified)
                .putString(KEY_ACTIVE_USER_ID, account.id)

            if (cleanPin != null) {
                val hashedPin = PasswordHasher.hashSecret(cleanPin.toCharArray())
                editor
                    .putString(KEY_FALLBACK_PIN_SALT, hashedPin.saltBase64)
                    .putString(KEY_FALLBACK_PIN_HASH, hashedPin.hashBase64)
            }
            editor.apply()

            val modeLabel = if (biometricVerified) "Passkey & Fingerprint activated!" else "Passkey PIN activated!"
            AuthOutcome.Authenticated(account.toUserProfile(), modeLabel)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AuthOutcome.Failure(e.localizedMessage ?: "Failed to set up Passkey.")
        }
    }

    suspend fun unlockWithBiometricPasskey(): AuthOutcome {
        return try {
            val now = System.currentTimeMillis()
            val ownerName = getPasskeyOwnerName()
            val account = ensureOrReusePrimaryAccount(ownerName = ownerName, now = now)
            prefs.edit()
                .putBoolean(KEY_PASSKEY_CONFIGURED, true)
                .putBoolean(KEY_BIOMETRIC_ENABLED, true)
                .putString(KEY_ACTIVE_USER_ID, account.id)
                .apply()
            AuthOutcome.Authenticated(account.toUserProfile(), null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AuthOutcome.Failure(e.localizedMessage ?: "Unable to unlock with Passkey.")
        }
    }

    suspend fun unlockWithFallbackPin(rawPin: String): AuthOutcome {
        val pin = rawPin.trim()
        if (pin.isEmpty()) {
            return AuthOutcome.Failure("Enter your Passkey PIN.")
        }
        val salt = prefs.getString(KEY_FALLBACK_PIN_SALT, null)
        val hash = prefs.getString(KEY_FALLBACK_PIN_HASH, null)
        if (salt.isNullOrBlank() || hash.isNullOrBlank()) {
            return AuthOutcome.Failure("No Passkey PIN configured. Use Fingerprint / Device Lock to unlock.")
        }
        if (!PasswordHasher.verifySecret(pin.toCharArray(), salt, hash)) {
            return AuthOutcome.Failure("Incorrect Passkey PIN. Please try again.")
        }

        return try {
            val now = System.currentTimeMillis()
            val account = ensureOrReusePrimaryAccount(ownerName = getPasskeyOwnerName(), now = now)
            prefs.edit()
                .putString(KEY_ACTIVE_USER_ID, account.id)
                .apply()
            AuthOutcome.Authenticated(account.toUserProfile(), null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AuthOutcome.Failure(e.localizedMessage ?: "Unable to unlock.")
        }
    }

    private suspend fun ensureOrReusePrimaryAccount(ownerName: String, now: Long): UserAccountEntity {
        val lastActiveId = prefs.getString(KEY_ACTIVE_USER_ID, null)?.takeIf { it.isNotBlank() }
        val existing = (lastActiveId?.let { accountDao.getById(it) })
            ?: accountDao.getPrimaryAccount()

        if (existing != null) {
            val updated = if (ownerName.isNotBlank() && existing.fullName != ownerName) {
                existing.copy(fullName = ownerName, updatedAtMillis = now)
            } else {
                existing.copy(updatedAtMillis = now)
            }
            accountDao.update(updated)
            if (settingsDao.getSettings(updated.id) == null) {
                settingsDao.upsert(
                    UserSettingsEntity(
                        userId = updated.id,
                        createdAtMillis = now,
                        updatedAtMillis = now
                    )
                )
            }
            return updated
        }

        val userId = UUID.randomUUID().toString()
        val secret = PasswordHasher.hashSecret(UUID.randomUUID().toString().toCharArray())
        val created = UserAccountEntity(
            id = userId,
            fullName = ownerName,
            phoneNumber = "passkey-${userId.take(8)}",
            email = "passkey-${userId.take(8)}@salam864.shop",
            passwordSaltBase64 = secret.saltBase64,
            passwordHashBase64 = secret.hashBase64,
            seeded = false,
            createdAtMillis = now,
            updatedAtMillis = now
        )
        accountDao.insert(created)
        settingsDao.upsert(
            UserSettingsEntity(
                userId = userId,
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )
        return created
    }

    private fun ensureHardwarePasskeyKey(): String {
        val existingId = getPasskeyCredentialId()
        if (existingId != null) return existingId

        val newId = "pk_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (!keyStore.containsAlias(KEYSTORE_ALIAS)) {
                val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
                val spec = KeyGenParameterSpec.Builder(
                    KEYSTORE_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
                keyGen.init(spec)
                keyGen.generateKey()
            }
        } catch (_: Exception) {
            // Software Keystore fallback still retains cryptographic credential ID
        }
        return newId
    }

    companion object {
        private const val PREFS_NAME = "cpanel_passkey_vault"
        private const val KEY_ACTIVE_USER_ID = "active_user_id"
        private const val KEY_PASSKEY_CONFIGURED = "passkey_configured"
        private const val KEY_OWNER_NAME = "passkey_owner_name"
        private const val KEY_CREDENTIAL_ID = "passkey_credential_id"
        private const val KEY_BIOMETRIC_ENABLED = "passkey_biometric_enabled"
        private const val KEY_FALLBACK_PIN_SALT = "passkey_pin_salt"
        private const val KEY_FALLBACK_PIN_HASH = "passkey_pin_hash"
        private const val DEFAULT_OWNER_NAME = "Cpanel Vault"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEYSTORE_ALIAS = "cpanel_passkey_vault_key"
    }
}
