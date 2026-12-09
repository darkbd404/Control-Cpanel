package com.example.data

import android.content.Context
import com.example.R
import com.example.data.model.AccentPreset
import com.example.data.model.AppCategory
import com.example.data.model.LayoutMode
import com.example.data.model.ManagedApp
import com.example.data.model.StarterCatalog
import com.example.data.model.UserProfile
import com.example.data.model.UserSettings
import com.example.util.UrlValidator
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CpanelRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun categoriesCol(uid: String) = userDoc(uid).collection("categories")
    private fun appsCol(uid: String) = userDoc(uid).collection("apps")
    private fun settingsDoc(uid: String) = userDoc(uid).collection("settings").document(UserSettings.DOC_ID)

    private fun <T> Flow<T>.logAndRethrow(uid: String, op: OperationType, path: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    fun observeCategories(expectedUid: String): Flow<List<AppCategory>> = flow {
        val uid = requireUserId()
        require(uid == expectedUid) { "Authenticated user changed." }
        val path = "users/$uid/categories"
        emitAll(
            categoriesCol(uid)
                .orderBy("sortOrder", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AppCategory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    fun observeApps(expectedUid: String): Flow<List<ManagedApp>> = flow {
        val uid = requireUserId()
        require(uid == expectedUid) { "Authenticated user changed." }
        val path = "users/$uid/apps"
        emitAll(
            appsCol(uid)
                .orderBy("sortOrder", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ManagedApp::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    fun observeSettings(expectedUid: String): Flow<UserSettings> = flow {
        val uid = requireUserId()
        require(uid == expectedUid) { "Authenticated user changed." }
        val path = "users/$uid/settings/${UserSettings.DOC_ID}"
        emitAll(
            settingsDoc(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: UserSettings(userId = uid)
                    } else {
                        UserSettings(userId = uid)
                    }
                }
                .logAndRethrow(uid, OperationType.GET, path)
        )
    }

    /**
     * Ensures user profile, default settings, and initial starter categories/apps exist once per user.
     */
    suspend fun ensureWorkspaceInitialized(
        displayName: String?,
        email: String?,
        photoUrl: String?
    ): Result<Unit> {
        var currentPath = "users"
        return try {
            val uid = requireUserId()
            val profileRef = userDoc(uid)
            currentPath = profileRef.path
            val profileSnap = profileRef.get().await()

            val settingsRef = settingsDoc(uid)
            val settingsSnap = settingsRef.get().await()

            val batch = db.batch()
            var needsCommit = false

            val safeName = displayName?.trim()?.take(100)?.takeIf { it.isNotEmpty() }
            val safeEmail = email?.trim()?.take(200)?.takeIf { it.isNotEmpty() }
            val safePhoto = photoUrl?.trim()?.take(1000)?.takeIf { it.isNotEmpty() }

            val alreadySeeded = if (!profileSnap.exists()) {
                val profilePayload = buildMap<String, Any> {
                    put("userId", uid)
                    if (safeName != null) put("displayName", safeName)
                    if (safeEmail != null) put("email", safeEmail)
                    if (safePhoto != null) put("photoUrl", safePhoto)
                    put("seeded", true)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                batch.set(profileRef, profilePayload)
                needsCommit = true
                false
            } else {
                val profile = profileSnap.toObject(UserProfile::class.java)
                val wasSeeded = profile?.seeded == true
                if (!wasSeeded) {
                    batch.update(
                        profileRef,
                        mapOf(
                            "seeded" to true,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    needsCommit = true
                }
                wasSeeded
            }

            if (!settingsSnap.exists()) {
                currentPath = settingsRef.path
                batch.set(settingsRef, defaultSettingsCreateMap(uid))
                needsCommit = true
            }

            if (!alreadySeeded) {
                StarterCatalog.categories.forEach { cat ->
                    val ref = categoriesCol(uid).document(cat.docId)
                    batch.set(
                        ref,
                        mapOf(
                            "userId" to uid,
                            "name" to cat.name,
                            "slug" to cat.slug,
                            "colorHex" to cat.colorHex,
                            "iconKey" to cat.iconKey,
                            "sortOrder" to cat.sortOrder,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                StarterCatalog.apps.forEach { app ->
                    val ref = appsCol(uid).document(app.docId)
                    batch.set(
                        ref,
                        mapOf(
                            "userId" to uid,
                            "name" to app.name,
                            "url" to app.url,
                            "categoryId" to app.categoryId,
                            "categoryName" to app.categoryName,
                            "iconKey" to app.iconKey,
                            "accentHex" to app.accentHex,
                            "description" to app.description,
                            "pinnedQuickAccess" to app.pinnedQuickAccess,
                            "sortOrder" to app.sortOrder,
                            "openCount" to 0L,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                needsCommit = true
            }

            if (needsCommit) {
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun restoreStarterApps(existingAppIds: Set<String>, existingCategoryIds: Set<String>): Result<Int> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid/apps"
            val batch = db.batch()
            var addedCount = 0

            StarterCatalog.categories.forEach { cat ->
                if (cat.docId !in existingCategoryIds) {
                    batch.set(
                        categoriesCol(uid).document(cat.docId),
                        mapOf(
                            "userId" to uid,
                            "name" to cat.name,
                            "slug" to cat.slug,
                            "colorHex" to cat.colorHex,
                            "iconKey" to cat.iconKey,
                            "sortOrder" to cat.sortOrder,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            StarterCatalog.apps.forEach { app ->
                if (app.docId !in existingAppIds) {
                    batch.set(
                        appsCol(uid).document(app.docId),
                        mapOf(
                            "userId" to uid,
                            "name" to app.name,
                            "url" to app.url,
                            "categoryId" to app.categoryId,
                            "categoryName" to app.categoryName,
                            "iconKey" to app.iconKey,
                            "accentHex" to app.accentHex,
                            "description" to app.description,
                            "pinnedQuickAccess" to app.pinnedQuickAccess,
                            "sortOrder" to app.sortOrder,
                            "openCount" to 0L,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    addedCount++
                }
            }

            if (addedCount > 0) {
                batch.commit().await()
            }
            Result.success(addedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun createCategory(
        name: String,
        colorHex: String,
        iconKey: String,
        sortOrder: Long
    ): Result<AppCategory> {
        var docPath = "users/unauthenticated/categories"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(40)
            require(cleanName.isNotEmpty()) { "Category name cannot be empty." }
            val cleanHex = sanitizeHex(colorHex, "#10B981")
            val cleanIcon = iconKey.trim().take(40).ifEmpty { "folder" }
            val safeOrder = sortOrder.coerceIn(0L, 10000L)
            val slug = UrlValidator.toSlug(cleanName)

            val docRef = categoriesCol(uid).document()
            docPath = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "name" to cleanName,
                "slug" to slug,
                "colorHex" to cleanHex,
                "iconKey" to cleanIcon,
                "sortOrder" to safeOrder,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(
                AppCategory(
                    id = docRef.id,
                    userId = uid,
                    name = cleanName,
                    slug = slug,
                    colorHex = cleanHex,
                    iconKey = cleanIcon,
                    sortOrder = safeOrder
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateCategory(
        categoryId: String,
        name: String,
        colorHex: String,
        iconKey: String,
        sortOrder: Long,
        appsInCategory: List<ManagedApp>
    ): Result<Unit> {
        var docPath = "users/unauthenticated/categories/$categoryId"
        return try {
            val uid = requireUserId()
            require(categoryId.isNotBlank()) { "Category ID required." }
            val cleanName = name.trim().take(40)
            require(cleanName.isNotEmpty()) { "Category name cannot be empty." }
            val cleanHex = sanitizeHex(colorHex, "#10B981")
            val cleanIcon = iconKey.trim().take(40).ifEmpty { "folder" }
            val safeOrder = sortOrder.coerceIn(0L, 10000L)
            val slug = UrlValidator.toSlug(cleanName)

            val catRef = categoriesCol(uid).document(categoryId)
            docPath = catRef.path

            val batch = db.batch()
            batch.update(
                catRef,
                mapOf(
                    "name" to cleanName,
                    "slug" to slug,
                    "colorHex" to cleanHex,
                    "iconKey" to cleanIcon,
                    "sortOrder" to safeOrder,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            appsInCategory.forEach { app ->
                if (app.id.isNotBlank()) {
                    batch.update(
                        appsCol(uid).document(app.id),
                        mapOf(
                            "categoryId" to categoryId,
                            "categoryName" to cleanName,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCategory(
        categoryId: String,
        fallbackCategory: AppCategory?,
        appsInCategory: List<ManagedApp>
    ): Result<Unit> {
        var docPath = "users/unauthenticated/categories/$categoryId"
        return try {
            val uid = requireUserId()
            val catRef = categoriesCol(uid).document(categoryId)
            docPath = catRef.path

            val batch = db.batch()
            if (fallbackCategory != null) {
                appsInCategory.forEach { app ->
                    if (app.id.isNotBlank()) {
                        batch.update(
                            appsCol(uid).document(app.id),
                            mapOf(
                                "categoryId" to fallbackCategory.id,
                                "categoryName" to fallbackCategory.name,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }
            batch.delete(catRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addApp(
        name: String,
        url: String,
        categoryId: String,
        categoryName: String,
        iconUrl: String?,
        localIconPath: String?,
        iconKey: String,
        accentHex: String,
        description: String?,
        pinnedQuickAccess: Boolean,
        sortOrder: Long
    ): Result<String> {
        var docPath = "users/unauthenticated/apps"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(60)
            require(cleanName.isNotEmpty()) { "App name is required." }
            require(url.startsWith("http://") || url.startsWith("https://")) { "URL must start with http:// or https://." }
            val docRef = appsCol(uid).document()
            docPath = docRef.path

            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("name", cleanName)
                put("url", url.trim().take(2048))
                put("categoryId", categoryId.trim())
                put("categoryName", categoryName.trim().take(40))
                val cleanIconUrl = iconUrl?.trim()?.take(2048)
                if (!cleanIconUrl.isNullOrEmpty()) put("iconUrl", cleanIconUrl)
                val cleanLocalPath = localIconPath?.trim()?.take(300)
                if (!cleanLocalPath.isNullOrEmpty()) put("localIconPath", cleanLocalPath)
                put("iconKey", iconKey.trim().take(40).ifEmpty { "globe" })
                put("accentHex", sanitizeHex(accentHex, "#FF5E0E"))
                val cleanDesc = description?.trim()?.take(500)
                if (!cleanDesc.isNullOrEmpty()) put("description", cleanDesc)
                put("pinnedQuickAccess", pinnedQuickAccess)
                put("sortOrder", sortOrder.coerceIn(0L, 10000L))
                put("openCount", 0L)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateApp(
        appId: String,
        name: String,
        url: String,
        categoryId: String,
        categoryName: String,
        iconUrl: String?,
        localIconPath: String?,
        iconKey: String,
        accentHex: String,
        description: String?,
        pinnedQuickAccess: Boolean,
        sortOrder: Long
    ): Result<Unit> {
        var docPath = "users/unauthenticated/apps/$appId"
        return try {
            val uid = requireUserId()
            require(appId.isNotBlank()) { "App ID is required." }
            val cleanName = name.trim().take(60)
            require(cleanName.isNotEmpty()) { "App name is required." }
            val docRef = appsCol(uid).document(appId)
            docPath = docRef.path

            val updates = mapOf(
                "name" to cleanName,
                "url" to url.trim().take(2048),
                "categoryId" to categoryId.trim(),
                "categoryName" to categoryName.trim().take(40),
                "iconUrl" to (iconUrl?.trim()?.take(2048) ?: ""),
                "localIconPath" to (localIconPath?.trim()?.take(300) ?: ""),
                "iconKey" to iconKey.trim().take(40).ifEmpty { "globe" },
                "accentHex" to sanitizeHex(accentHex, "#FF5E0E"),
                "description" to (description?.trim()?.take(500) ?: ""),
                "pinnedQuickAccess" to pinnedQuickAccess,
                "sortOrder" to sortOrder.coerceIn(0L, 10000L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun changeAppCategory(appId: String, categoryId: String, categoryName: String): Result<Unit> {
        var docPath = "users/unauthenticated/apps/$appId"
        return try {
            val uid = requireUserId()
            val docRef = appsCol(uid).document(appId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "categoryId" to categoryId.trim(),
                    "categoryName" to categoryName.trim().take(40),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleQuickAccess(appId: String, pinned: Boolean): Result<Unit> {
        var docPath = "users/unauthenticated/apps/$appId"
        return try {
            val uid = requireUserId()
            val docRef = appsCol(uid).document(appId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "pinnedQuickAccess" to pinned,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun reorderApps(orderedAppIds: List<String>): Result<Unit> {
        var path = "users/unauthenticated/apps"
        return try {
            val uid = requireUserId()
            path = "users/$uid/apps"
            val batch = db.batch()
            orderedAppIds.forEachIndexed { index, appId ->
                if (appId.isNotBlank()) {
                    batch.update(
                        appsCol(uid).document(appId),
                        mapOf(
                            "sortOrder" to index.toLong().coerceIn(0L, 10000L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordAppOpen(appId: String): Result<Unit> {
        var docPath = "users/unauthenticated/apps/$appId"
        return try {
            val uid = requireUserId()
            val docRef = appsCol(uid).document(appId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "openCount" to FieldValue.increment(1L),
                    "lastOpenedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteApp(appId: String): Result<Unit> {
        var docPath = "users/unauthenticated/apps/$appId"
        return try {
            val uid = requireUserId()
            val docRef = appsCol(uid).document(appId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateSettings(partialUpdates: Map<String, Any>): Result<Unit> {
        var docPath = "users/unauthenticated/settings/${UserSettings.DOC_ID}"
        return try {
            val uid = requireUserId()
            val docRef = settingsDoc(uid)
            docPath = docRef.path
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val base = defaultSettingsCreateMap(uid).toMutableMap()
                base.putAll(partialUpdates)
                base["updatedAt"] = FieldValue.serverTimestamp()
                docRef.set(base).await()
            } else {
                val merged = partialUpdates.toMutableMap().apply {
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(merged).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    private fun defaultSettingsCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "darkModeEnabled" to true,
        "accentPreset" to AccentPreset.ORANGE.name,
        "layoutMode" to LayoutMode.LIST.name,
        "defaultHomeUrl" to UserSettings.DEFAULT_MAIN_DOMAIN,
        "javascriptEnabled" to true,
        "domStorageEnabled" to true,
        "desktopModeEnabled" to false,
        "blockPopupsEnabled" to true,
        "httpsOnlyEnabled" to false,
        "safeBrowsingEnabled" to true,
        "autoReloadEnabled" to true,
        "fullScreenBrowserDefault" to false,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun sanitizeHex(raw: String, fallback: String): String {
        val trimmed = raw.trim()
        return if (Regex("^#[0-9A-Fa-f]{6,8}$").matches(trimmed)) trimmed else fallback
    }
}
