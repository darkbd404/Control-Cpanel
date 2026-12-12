package com.example.util

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.fragment.app.FragmentActivity
import com.example.auth.DevicePasskeyAvailability
import com.example.auth.PasskeyBiometricHelper
import com.example.auth.PasskeyBiometricHelper.findFragmentActivity
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.math.BigInteger
import java.nio.ByteBuffer
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.util.Locale

data class StoredWebAuthnCredential(
    val credId: String,
    val rpId: String,
    val rpName: String,
    val userHandle: String,
    val userName: String,
    val keystoreAlias: String,
    val signCount: Long,
    val createdAt: Long
)

data class WebAuthnBridgeOutcome(
    val resultJson: String
)

/**
 * Hardware-backed in-app WebAuthn platform authenticator for WebView.
 * Uses Android BiometricPrompt (Fingerprint / Screen Lock) + AndroidKeyStore ECDSA P-256 (ES256, alg -7)
 * so WebAuthn passkeys & fingerprints work seamlessly inside embedded WebView on both https:// and http:// origins.
 */
object WebAuthnBridgeHelper {

    private const val PREFS_NAME = "cpanel_webauthn_creds"
    private const val KEY_CREDENTIALS_JSON = "credentials_json"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val COSE_ALG_ES256 = -7

    private val mainHandler = Handler(Looper.getMainLooper())
    private val secureRandom = SecureRandom()
    private val storeLock = Any()

    fun hasMatchingCredential(context: Context, rawRpId: String?, allowIdsJson: String?): Boolean {
        val rpId = normalizeRpId(rawRpId, null) ?: return false
        val allowSet = parseAllowIdSet(allowIdsJson)
        val creds = loadCredentials(context.applicationContext)
        return selectMatchingCredential(creds, rpId, allowSet) != null
    }

    fun hasAnyCredentialForHost(context: Context, pageUrl: String?): Boolean {
        val host = extractHost(pageUrl) ?: return false
        val creds = loadCredentials(context.applicationContext)
        return creds.any { rpMatchesHost(it.rpId, host) && hasKeystorePrivateKey(it.keystoreAlias) }
    }

    fun handleCreate(
        context: Context,
        requestJson: String,
        pageOrigin: String?,
        pageUrl: String?,
        onComplete: (WebAuthnBridgeOutcome) -> Unit
    ) {
        val appContext = context.applicationContext
        val activity = context.findFragmentActivity()
        if (activity == null || activity.isFinishing || activity.isDestroyed) {
            onComplete(errorOutcome("NotAllowedError", "Unable to open Fingerprint prompt right now."))
            return
        }

        val parsed = try {
            JSONObject(requestJson)
        } catch (_: Exception) {
            onComplete(errorOutcome("TypeError", "Invalid passkey creation request."))
            return
        }

        val challengeB64 = parsed.optString("challenge", "").let(::normalizeBase64Url)
        if (challengeB64.isEmpty()) {
            onComplete(errorOutcome("TypeError", "Missing WebAuthn challenge."))
            return
        }

        val rpObj = parsed.optJSONObject("rp")
        val resolvedHost = extractHost(pageUrl) ?: extractHost(pageOrigin) ?: "localhost"
        val rpId = normalizeRpId(rpObj?.optString("id"), resolvedHost) ?: resolvedHost
        if (!rpMatchesHost(rpId, resolvedHost)) {
            onComplete(errorOutcome("SecurityError", "RP ID does not match current site."))
            return
        }
        val rpName = rpObj?.optString("name")?.takeIf { it.isNotBlank() } ?: rpId

        val userObj = parsed.optJSONObject("user")
        val userHandleB64 = userObj?.optString("id")?.let(::normalizeBase64Url).orEmpty()
        val userName = userObj?.optString("displayName")?.takeIf { it.isNotBlank() }
            ?: userObj?.optString("name")?.takeIf { it.isNotBlank() }
            ?: "Account"

        val pubKeyCredParams = parsed.optJSONArray("pubKeyCredParams")
        if (pubKeyCredParams != null && pubKeyCredParams.length() > 0) {
            var supportsEs256 = false
            for (i in 0 until pubKeyCredParams.length()) {
                val item = pubKeyCredParams.optJSONObject(i) ?: continue
                if (item.optInt("alg", 0) == COSE_ALG_ES256) {
                    supportsEs256 = true
                    break
                }
            }
            if (!supportsEs256) {
                onComplete(errorOutcome("NotSupportedError", "Site requested unsupported key algorithm."))
                return
            }
        }

        val excludeIds = parseAllowIdSet(parsed.optJSONArray("excludeCredentials")?.toString())
        if (excludeIds.isNotEmpty()) {
            val existing = loadCredentials(appContext)
            if (existing.any { it.rpId == rpId && it.credId in excludeIds && hasKeystorePrivateKey(it.keystoreAlias) }) {
                onComplete(errorOutcome("InvalidStateError", "Passkey already registered on this device."))
                return
            }
        }

        val resolvedOrigin = resolveOrigin(pageOrigin, pageUrl, rpId)
        launchBiometric(
            activity = activity,
            title = "Save Passkey & Fingerprint",
            subtitle = "Register fingerprint for $rpName ($rpId)",
            onSuccess = {
                try {
                    val outcome = createCredentialInKeystore(
                        context = appContext,
                        rpId = rpId,
                        rpName = rpName,
                        origin = resolvedOrigin,
                        challengeB64 = challengeB64,
                        userHandleB64 = userHandleB64,
                        userName = userName
                    )
                    onComplete(outcome)
                } catch (e: Exception) {
                    onComplete(errorOutcome("OperationError", e.localizedMessage ?: "Passkey creation failed."))
                }
            },
            onError = { msg -> onComplete(errorOutcome("NotAllowedError", msg)) },
            onCancelled = { onComplete(errorOutcome("NotAllowedError", "Fingerprint cancelled or timed out.")) }
        )
    }

    fun handleGet(
        context: Context,
        requestJson: String,
        pageOrigin: String?,
        pageUrl: String?,
        onComplete: (WebAuthnBridgeOutcome) -> Unit
    ) {
        val appContext = context.applicationContext
        val activity = context.findFragmentActivity()
        if (activity == null || activity.isFinishing || activity.isDestroyed) {
            onComplete(errorOutcome("NotAllowedError", "Unable to open Fingerprint prompt right now."))
            return
        }

        val parsed = try {
            JSONObject(requestJson)
        } catch (_: Exception) {
            onComplete(errorOutcome("TypeError", "Invalid passkey authentication request."))
            return
        }

        val challengeB64 = parsed.optString("challenge", "").let(::normalizeBase64Url)
        if (challengeB64.isEmpty()) {
            onComplete(errorOutcome("TypeError", "Missing WebAuthn challenge."))
            return
        }

        val resolvedHost = extractHost(pageUrl) ?: extractHost(pageOrigin) ?: "localhost"
        val rpId = normalizeRpId(parsed.optString("rpId"), resolvedHost) ?: resolvedHost
        if (!rpMatchesHost(rpId, resolvedHost)) {
            onComplete(errorOutcome("SecurityError", "RP ID does not match current site."))
            return
        }

        val allowSet = parseAllowIdSet(parsed.optJSONArray("allowCredentials")?.toString())
        val allCreds = loadCredentials(appContext)
        val matched = selectMatchingCredential(allCreds, rpId, allowSet)
        if (matched == null) {
            onComplete(
                errorOutcome(
                    name = "NotAllowedError",
                    message = "No matching Cpanel passkey found for $rpId.",
                    missingLocalCredential = true
                )
            )
            return
        }

        val resolvedOrigin = resolveOrigin(pageOrigin, pageUrl, rpId)
        val subtitleLabel = matched.userName.takeIf { it.isNotBlank() }?.let { "$it • $rpId" } ?: rpId

        launchBiometric(
            activity = activity,
            title = "Fingerprint & Passkey Login",
            subtitle = "Verify identity for $subtitleLabel",
            onSuccess = {
                try {
                    val outcome = signAssertionWithKeystore(
                        context = appContext,
                        credential = matched,
                        origin = resolvedOrigin,
                        challengeB64 = challengeB64
                    )
                    onComplete(outcome)
                } catch (e: Exception) {
                    onComplete(errorOutcome("OperationError", e.localizedMessage ?: "Passkey sign-in failed."))
                }
            },
            onError = { msg -> onComplete(errorOutcome("NotAllowedError", msg)) },
            onCancelled = { onComplete(errorOutcome("NotAllowedError", "Fingerprint cancelled or timed out.")) }
        )
    }

    private fun launchBiometric(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
        onCancelled: () -> Unit
    ) {
        mainHandler.post {
            if (activity.isFinishing || activity.isDestroyed) {
                onError("Screen closed before fingerprint check.")
                return@post
            }
            when (PasskeyBiometricHelper.checkAvailability(activity)) {
                DevicePasskeyAvailability.READY -> {
                    PasskeyBiometricHelper.launchPrompt(
                        activity = activity,
                        title = title,
                        subtitle = subtitle,
                        onSuccess = onSuccess,
                        onError = onError,
                        onCancelled = onCancelled
                    )
                }
                DevicePasskeyAvailability.NEEDS_ENROLLMENT -> {
                    onError("Set up Fingerprint or Screen Lock in Android Settings first.")
                }
                DevicePasskeyAvailability.UNAVAILABLE -> {
                    onError("Biometric / device lock authentication is unavailable on this device.")
                }
            }
        }
    }

    internal fun createCredentialInKeystore(
        context: Context,
        rpId: String,
        rpName: String,
        origin: String,
        challengeB64: String,
        userHandleB64: String,
        userName: String
    ): WebAuthnBridgeOutcome {
        val credIdBytes = ByteArray(32).also { secureRandom.nextBytes(it) }
        val credIdB64 = encodeBase64Url(credIdBytes)
        val alias = "cp_wa_${sha256(credIdBytes).joinToString("") { "%02x".format(it) }.take(24)}"

        val kpg = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN)
            .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
            .setDigests(KeyProperties.DIGEST_SHA256)
            .build()
        kpg.initialize(spec)
        val keyPair = kpg.generateKeyPair()
        val ecPublicKey = keyPair.public as? ECPublicKey
            ?: throw IllegalStateException("Generated key is not EC P-256")

        val x = bigIntToFixed32Bytes(ecPublicKey.w.affineX)
        val y = bigIntToFixed32Bytes(ecPublicKey.w.affineY)
        val spkiDer = ecPublicKey.encoded ?: throw IllegalStateException("Missing SPKI public key")

        val record = StoredWebAuthnCredential(
            credId = credIdB64,
            rpId = rpId,
            rpName = rpName,
            userHandle = userHandleB64,
            userName = userName,
            keystoreAlias = alias,
            signCount = 1L,
            createdAt = System.currentTimeMillis()
        )
        saveNewCredential(context, record)

        val clientDataBytes = buildClientDataJsonBytes("webauthn.create", challengeB64, origin)
        val authDataBytes = buildAttestationAuthData(rpId, credIdBytes, x, y, signCount = 1L)
        val attestationObjBytes = buildAttestationObject(authDataBytes)

        val payload = JSONObject().apply {
            put("ok", true)
            put("kind", "create")
            put("id", credIdB64)
            put("rawId", credIdB64)
            put("clientDataJSON", encodeBase64Url(clientDataBytes))
            put("attestationObject", encodeBase64Url(attestationObjBytes))
            put("authenticatorData", encodeBase64Url(authDataBytes))
            put("publicKey", encodeBase64Url(spkiDer))
            put("publicKeyAlgorithm", COSE_ALG_ES256)
            put("transports", JSONArray().put("internal"))
        }
        return WebAuthnBridgeOutcome(payload.toString())
    }

    private fun signAssertionWithKeystore(
        context: Context,
        credential: StoredWebAuthnCredential,
        origin: String,
        challengeB64: String
    ): WebAuthnBridgeOutcome {
        val privateKey = loadKeystorePrivateKey(credential.keystoreAlias)
            ?: throw IllegalStateException("Stored passkey key is missing; re-register fingerprint in site settings.")

        val nextSignCount = incrementSignCount(context, credential.credId)
        val clientDataBytes = buildClientDataJsonBytes("webauthn.get", challengeB64, origin)
        val authDataBytes = buildAssertionAuthData(credential.rpId, nextSignCount)
        val clientDataHash = sha256(clientDataBytes)

        val signer = Signature.getInstance("SHA256withECDSA")
        signer.initSign(privateKey)
        signer.update(authDataBytes)
        signer.update(clientDataHash)
        val derSignature = signer.sign()

        val payload = JSONObject().apply {
            put("ok", true)
            put("kind", "get")
            put("id", credential.credId)
            put("rawId", credential.credId)
            put("clientDataJSON", encodeBase64Url(clientDataBytes))
            put("authenticatorData", encodeBase64Url(authDataBytes))
            put("signature", encodeBase64Url(derSignature))
            put("userHandle", credential.userHandle)
        }
        return WebAuthnBridgeOutcome(payload.toString())
    }

    internal fun buildClientDataJsonBytes(type: String, challengeB64: String, origin: String): ByteArray {
        val obj = JSONObject().apply {
            put("type", type)
            put("challenge", challengeB64)
            put("origin", origin)
            put("crossOrigin", false)
        }
        return obj.toString().toByteArray(Charsets.UTF_8)
    }

    internal fun buildAssertionAuthData(rpId: String, signCount: Long): ByteArray {
        val out = ByteArrayOutputStream(37)
        out.write(sha256(rpId.toByteArray(Charsets.UTF_8)))
        out.write(0x05) // UP (0x01) | UV (0x04)
        out.write(ByteBuffer.allocate(4).putInt(signCount.toInt()).array())
        return out.toByteArray()
    }

    internal fun buildAttestationAuthData(
        rpId: String,
        credIdBytes: ByteArray,
        x32: ByteArray,
        y32: ByteArray,
        signCount: Long
    ): ByteArray {
        val coseKey = encodeCoseEc2P256Key(x32, y32)
        val out = ByteArrayOutputStream(160)
        out.write(sha256(rpId.toByteArray(Charsets.UTF_8)))
        out.write(0x45) // UP (0x01) | UV (0x04) | AT (0x40)
        out.write(ByteBuffer.allocate(4).putInt(signCount.toInt()).array())
        out.write(ByteArray(16)) // AAGUID = all zeros
        out.write((credIdBytes.size shr 8) and 0xFF)
        out.write(credIdBytes.size and 0xFF)
        out.write(credIdBytes)
        out.write(coseKey)
        return out.toByteArray()
    }

    internal fun encodeCoseEc2P256Key(x32: ByteArray, y32: ByteArray): ByteArray {
        require(x32.size == 32 && y32.size == 32) { "EC P-256 coordinates must be 32 bytes" }
        val out = ByteArrayOutputStream(80)
        writeCborMapHeader(out, 5)
        writeCborInt(out, 1); writeCborInt(out, 2)               // kty: EC2
        writeCborInt(out, 3); writeCborInt(out, -7)              // alg: ES256
        writeCborInt(out, -1); writeCborInt(out, 1)              // crv: P-256
        writeCborInt(out, -2); writeCborBytes(out, x32)          // x
        writeCborInt(out, -3); writeCborBytes(out, y32)          // y
        return out.toByteArray()
    }

    internal fun buildAttestationObject(authDataBytes: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(authDataBytes.size + 32)
        writeCborMapHeader(out, 3)
        writeCborText(out, "fmt"); writeCborText(out, "none")
        writeCborText(out, "attStmt"); writeCborMapHeader(out, 0)
        writeCborText(out, "authData"); writeCborBytes(out, authDataBytes)
        return out.toByteArray()
    }

    private fun writeCborMapHeader(out: ByteArrayOutputStream, count: Int) {
        writeCborUInt(out, 0xA0, count.toLong())
    }

    private fun writeCborText(out: ByteArrayOutputStream, text: String) {
        val bytes = text.toByteArray(Charsets.UTF_8)
        writeCborUInt(out, 0x60, bytes.size.toLong())
        out.write(bytes)
    }

    private fun writeCborBytes(out: ByteArrayOutputStream, bytes: ByteArray) {
        writeCborUInt(out, 0x40, bytes.size.toLong())
        out.write(bytes)
    }

    private fun writeCborInt(out: ByteArrayOutputStream, value: Long) {
        if (value >= 0L) {
            writeCborUInt(out, 0x00, value)
        } else {
            writeCborUInt(out, 0x20, -1L - value)
        }
    }

    private fun writeCborUInt(out: ByteArrayOutputStream, majorShifted: Int, value: Long) {
        when {
            value < 24L -> out.write(majorShifted or value.toInt())
            value <= 0xFFL -> {
                out.write(majorShifted or 24)
                out.write(value.toInt())
            }
            value <= 0xFFFFL -> {
                out.write(majorShifted or 25)
                out.write(((value shr 8) and 0xFF).toInt())
                out.write((value and 0xFF).toInt())
            }
            else -> {
                out.write(majorShifted or 26)
                out.write(((value shr 24) and 0xFF).toInt())
                out.write(((value shr 16) and 0xFF).toInt())
                out.write(((value shr 8) and 0xFF).toInt())
                out.write((value and 0xFF).toInt())
            }
        }
    }

    internal fun bigIntToFixed32Bytes(value: BigInteger): ByteArray {
        val raw = value.toByteArray()
        return when {
            raw.size == 32 -> raw
            raw.size > 32 -> raw.copyOfRange(raw.size - 32, raw.size)
            else -> ByteArray(32).also { dst ->
                System.arraycopy(raw, 0, dst, 32 - raw.size, raw.size)
            }
        }
    }

    private fun sha256(input: ByteArray): ByteArray =
        MessageDigest.getInstance("SHA-256").digest(input)

    internal fun encodeBase64Url(bytes: ByteArray): String =
        Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)

    internal fun normalizeBase64Url(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return raw.trim()
            .replace('+', '-')
            .replace('/', '_')
            .trimEnd('=')
    }

    private fun parseAllowIdSet(rawJson: String?): Set<String> {
        if (rawJson.isNullOrBlank()) return emptySet()
        return try {
            val arr = JSONArray(rawJson)
            val set = LinkedHashSet<String>()
            for (i in 0 until arr.length()) {
                val item = arr.opt(i)
                val rawId = when (item) {
                    is String -> item
                    is JSONObject -> item.optString("id")
                    else -> ""
                }
                val norm = normalizeBase64Url(rawId)
                if (norm.isNotEmpty()) set.add(norm)
            }
            set
        } catch (_: Exception) {
            emptySet()
        }
    }

    private fun selectMatchingCredential(
        allCreds: List<StoredWebAuthnCredential>,
        rpId: String,
        allowSet: Set<String>
    ): StoredWebAuthnCredential? {
        val candidates = allCreds
            .filter { it.rpId == rpId && hasKeystorePrivateKey(it.keystoreAlias) }
            .sortedByDescending { it.createdAt }
        if (candidates.isEmpty()) return null
        if (allowSet.isEmpty()) return candidates.first()
        return candidates.firstOrNull { it.credId in allowSet }
    }

    private fun hasKeystorePrivateKey(alias: String): Boolean {
        return loadKeystorePrivateKey(alias) != null
    }

    private fun loadKeystorePrivateKey(alias: String): PrivateKey? {
        return try {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            ks.getKey(alias, null) as? PrivateKey
        } catch (_: Exception) {
            null
        }
    }

    private fun loadCredentials(context: Context): List<StoredWebAuthnCredential> = synchronized(storeLock) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_CREDENTIALS_JSON, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val credId = o.optString("credId")
                    val rpId = o.optString("rpId")
                    val alias = o.optString("keystoreAlias")
                    if (credId.isNotBlank() && rpId.isNotBlank() && alias.isNotBlank()) {
                        add(
                            StoredWebAuthnCredential(
                                credId = credId,
                                rpId = rpId,
                                rpName = o.optString("rpName", rpId),
                                userHandle = o.optString("userHandle"),
                                userName = o.optString("userName"),
                                keystoreAlias = alias,
                                signCount = o.optLong("signCount", 1L),
                                createdAt = o.optLong("createdAt", 0L)
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveCredentials(context: Context, list: List<StoredWebAuthnCredential>) {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("credId", item.credId)
                    put("rpId", item.rpId)
                    put("rpName", item.rpName)
                    put("userHandle", item.userHandle)
                    put("userName", item.userName)
                    put("keystoreAlias", item.keystoreAlias)
                    put("signCount", item.signCount)
                    put("createdAt", item.createdAt)
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CREDENTIALS_JSON, arr.toString())
            .apply()
    }

    private fun saveNewCredential(context: Context, cred: StoredWebAuthnCredential) = synchronized(storeLock) {
        val current = loadCredentials(context).toMutableList()
        current.add(cred)
        // Keep up to 100 latest passkeys
        val trimmed = if (current.size > 100) current.takeLast(100) else current
        saveCredentials(context, trimmed)
    }

    private fun incrementSignCount(context: Context, credId: String): Long = synchronized(storeLock) {
        val current = loadCredentials(context)
        var updatedCount = 1L
        val updated = current.map { item ->
            if (item.credId == credId) {
                updatedCount = item.signCount + 1L
                item.copy(signCount = updatedCount)
            } else item
        }
        saveCredentials(context, updated)
        updatedCount
    }

    private fun extractHost(url: String?): String? {
        if (url.isNullOrBlank()) return null
        return try {
            Uri.parse(url).host?.lowercase(Locale.ENGLISH)?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    private fun normalizeRpId(candidateRpId: String?, fallbackHost: String?): String? {
        val cleaned = candidateRpId?.trim()?.lowercase(Locale.ENGLISH)?.takeIf { it.isNotBlank() }
        return cleaned ?: fallbackHost?.trim()?.lowercase(Locale.ENGLISH)?.takeIf { it.isNotBlank() }
    }

    private fun rpMatchesHost(rpId: String, host: String): Boolean {
        val cleanRp = rpId.lowercase(Locale.ENGLISH)
        val cleanHost = host.lowercase(Locale.ENGLISH)
        return cleanHost == cleanRp || cleanHost.endsWith(".$cleanRp")
    }

    private fun resolveOrigin(pageOrigin: String?, pageUrl: String?, rpId: String): String {
        val validJsOrigin = pageOrigin?.trim()?.takeIf {
            (it.startsWith("https://", true) || it.startsWith("http://", true)) && !it.equals("null", true)
        }
        if (validJsOrigin != null) return validJsOrigin.trimEnd('/')
        if (!pageUrl.isNullOrBlank()) {
            try {
                val uri = Uri.parse(pageUrl)
                val scheme = uri.scheme?.lowercase(Locale.ENGLISH)
                val authority = uri.authority
                if ((scheme == "https" || scheme == "http") && !authority.isNullOrBlank()) {
                    return "$scheme://$authority"
                }
            } catch (_: Exception) {
            }
        }
        return "https://$rpId"
    }

    private fun errorOutcome(
        name: String,
        message: String,
        missingLocalCredential: Boolean = false
    ): WebAuthnBridgeOutcome {
        val json = JSONObject().apply {
            put("ok", false)
            put("errorName", name)
            put("errorMessage", message)
            put("missingLocalCredential", missingLocalCredential)
        }.toString()
        return WebAuthnBridgeOutcome(json)
    }
}
