package com.example.data

import android.content.Context
import com.example.data.local.AppCategoryEntity
import com.example.data.local.CpanelDatabase
import com.example.data.local.ManagedAppEntity
import com.example.data.local.UserSettingsEntity
import com.example.data.model.AccentPreset
import com.example.data.model.AppCategory
import com.example.data.model.LayoutMode
import com.example.data.model.ManagedApp
import com.example.data.model.StarterCatalog
import com.example.data.model.UserSettings
import com.example.util.UrlValidationResult
import com.example.util.UrlValidator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class CpanelRepository(context: Context) {
    private val db = CpanelDatabase.getInstance(context.applicationContext)
    private val accountDao = db.userAccountDao()
    private val categoryDao = db.categoryDao()
    private val appDao = db.managedAppDao()
    private val settingsDao = db.userSettingsDao()

    fun observeCategories(uid: String): Flow<List<AppCategory>> =
        categoryDao.observeCategories(uid).map { list -> list.map { it.toDomain() } }

    fun observeApps(uid: String): Flow<List<ManagedApp>> =
        appDao.observeApps(uid).map { list -> list.map { it.toDomain() } }

    fun observeSettings(uid: String): Flow<UserSettings> =
        settingsDao.observeSettings(uid).map { it?.toDomain() ?: UserSettings(userId = uid) }

    suspend fun ensureWorkspaceInitialized(
        uid: String,
        displayName: String? = null,
        email: String? = null
    ): Result<Unit> {
        return try {
            val now = System.currentTimeMillis()
            val account = accountDao.getById(uid)
            val alreadySeeded = account?.seeded == true

            if (settingsDao.getSettings(uid) == null) {
                settingsDao.upsert(
                    UserSettingsEntity(
                        userId = uid,
                        createdAtMillis = now,
                        updatedAtMillis = now
                    )
                )
            }

            if (!alreadySeeded) {
                val cats = StarterCatalog.categories.map { cat ->
                    AppCategoryEntity(
                        id = "${uid}_${cat.docId}",
                        userId = uid,
                        name = cat.name,
                        slug = cat.slug,
                        colorHex = cat.colorHex,
                        iconKey = cat.iconKey,
                        sortOrder = cat.sortOrder,
                        createdAtMillis = now,
                        updatedAtMillis = now
                    )
                }
                val apps = StarterCatalog.apps.map { app ->
                    ManagedAppEntity(
                        id = "${uid}_${app.docId}",
                        userId = uid,
                        name = app.name,
                        url = app.url,
                        categoryId = "${uid}_${app.categoryId}",
                        categoryName = app.categoryName,
                        iconKey = app.iconKey,
                        accentHex = app.accentHex,
                        description = app.description,
                        pinnedQuickAccess = app.pinnedQuickAccess,
                        sortOrder = app.sortOrder,
                        openCount = 0L,
                        createdAtMillis = now,
                        updatedAtMillis = now
                    )
                }
                categoryDao.insertAll(cats)
                appDao.insertAll(apps)
                if (account != null) {
                    accountDao.update(
                        account.copy(
                            fullName = displayName?.takeIf { it.isNotBlank() } ?: account.fullName,
                            email = email?.takeIf { it.isNotBlank() } ?: account.email,
                            seeded = true,
                            updatedAtMillis = now
                        )
                    )
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun restoreStarterApps(
        uid: String,
        existingAppIds: Set<String>,
        existingCategoryIds: Set<String>
    ): Result<Int> {
        return try {
            val now = System.currentTimeMillis()
            val missingCats = StarterCatalog.categories
                .filter { "${uid}_${it.docId}" !in existingCategoryIds }
                .map { cat ->
                    AppCategoryEntity(
                        id = "${uid}_${cat.docId}",
                        userId = uid,
                        name = cat.name,
                        slug = cat.slug,
                        colorHex = cat.colorHex,
                        iconKey = cat.iconKey,
                        sortOrder = cat.sortOrder,
                        createdAtMillis = now,
                        updatedAtMillis = now
                    )
                }
            if (missingCats.isNotEmpty()) categoryDao.insertAll(missingCats)

            val missingApps = StarterCatalog.apps
                .filter { "${uid}_${it.docId}" !in existingAppIds }
                .map { app ->
                    ManagedAppEntity(
                        id = "${uid}_${app.docId}",
                        userId = uid,
                        name = app.name,
                        url = app.url,
                        categoryId = "${uid}_${app.categoryId}",
                        categoryName = app.categoryName,
                        iconKey = app.iconKey,
                        accentHex = app.accentHex,
                        description = app.description,
                        pinnedQuickAccess = app.pinnedQuickAccess,
                        sortOrder = app.sortOrder,
                        openCount = 0L,
                        createdAtMillis = now,
                        updatedAtMillis = now
                    )
                }
            if (missingApps.isNotEmpty()) appDao.insertAll(missingApps)
            Result.success(missingApps.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createCategory(
        uid: String,
        name: String,
        colorHex: String,
        iconKey: String,
        sortOrder: Long
    ): Result<AppCategory> {
        return try {
            val cleanName = name.trim().take(40)
            require(cleanName.isNotEmpty()) { "Category name cannot be empty." }
            val cleanHex = sanitizeHex(colorHex, "#10B981")
            val cleanIcon = iconKey.trim().take(40).ifEmpty { "folder" }
            val safeOrder = sortOrder.coerceIn(0L, 10000L)
            val slug = UrlValidator.toSlug(cleanName)
            val now = System.currentTimeMillis()
            val entity = AppCategoryEntity(
                id = UUID.randomUUID().toString(),
                userId = uid,
                name = cleanName,
                slug = slug,
                colorHex = cleanHex,
                iconKey = cleanIcon,
                sortOrder = safeOrder,
                createdAtMillis = now,
                updatedAtMillis = now
            )
            categoryDao.upsert(entity)
            Result.success(entity.toDomain())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateCategory(
        uid: String,
        categoryId: String,
        name: String,
        colorHex: String,
        iconKey: String,
        sortOrder: Long,
        appsInCategory: List<ManagedApp>
    ): Result<Unit> {
        return try {
            require(categoryId.isNotBlank()) { "Category ID required." }
            val cleanName = name.trim().take(40)
            require(cleanName.isNotEmpty()) { "Category name cannot be empty." }
            val cleanHex = sanitizeHex(colorHex, "#10B981")
            val cleanIcon = iconKey.trim().take(40).ifEmpty { "folder" }
            val safeOrder = sortOrder.coerceIn(0L, 10000L)
            val slug = UrlValidator.toSlug(cleanName)
            val now = System.currentTimeMillis()
            val existing = categoryDao.getById(categoryId, uid)
            categoryDao.upsert(
                AppCategoryEntity(
                    id = categoryId,
                    userId = uid,
                    name = cleanName,
                    slug = slug,
                    colorHex = cleanHex,
                    iconKey = cleanIcon,
                    sortOrder = safeOrder,
                    createdAtMillis = existing?.createdAtMillis ?: now,
                    updatedAtMillis = now
                )
            )
            appsInCategory.forEach { app ->
                if (app.id.isNotBlank()) {
                    appDao.updateCategory(app.id, uid, categoryId, cleanName, now)
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteCategory(
        uid: String,
        categoryId: String,
        fallbackCategory: AppCategory?,
        appsInCategory: List<ManagedApp>
    ): Result<Unit> {
        return try {
            val now = System.currentTimeMillis()
            if (fallbackCategory != null) {
                appsInCategory.forEach { app ->
                    if (app.id.isNotBlank()) {
                        appDao.updateCategory(app.id, uid, fallbackCategory.id, fallbackCategory.name, now)
                    }
                }
            }
            categoryDao.deleteById(categoryId, uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun addApp(
        uid: String,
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
        return try {
            val cleanName = name.trim().take(60)
            require(cleanName.isNotEmpty()) { "App name is required." }
            require(url.startsWith("http://") || url.startsWith("https://")) { "URL must start with http:// or https://." }
            val now = System.currentTimeMillis()
            val entity = ManagedAppEntity(
                id = UUID.randomUUID().toString(),
                userId = uid,
                name = cleanName,
                url = url.trim().take(2048),
                categoryId = categoryId.trim(),
                categoryName = categoryName.trim().take(40),
                iconUrl = iconUrl?.trim()?.take(2048)?.ifEmpty { null },
                localIconPath = localIconPath?.trim()?.take(300)?.ifEmpty { null },
                iconKey = iconKey.trim().take(40).ifEmpty { "globe" },
                accentHex = sanitizeHex(accentHex, "#FF5E0E"),
                description = description?.trim()?.take(500)?.ifEmpty { null },
                pinnedQuickAccess = pinnedQuickAccess,
                sortOrder = sortOrder.coerceIn(0L, 10000L),
                openCount = 0L,
                createdAtMillis = now,
                updatedAtMillis = now
            )
            appDao.upsert(entity)
            Result.success(entity.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateApp(
        uid: String,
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
        return try {
            require(appId.isNotBlank()) { "App ID is required." }
            val cleanName = name.trim().take(60)
            require(cleanName.isNotEmpty()) { "App name is required." }
            val existing = appDao.getById(appId, uid)
            val now = System.currentTimeMillis()
            appDao.upsert(
                ManagedAppEntity(
                    id = appId,
                    userId = uid,
                    name = cleanName,
                    url = url.trim().take(2048),
                    categoryId = categoryId.trim(),
                    categoryName = categoryName.trim().take(40),
                    iconUrl = iconUrl?.trim()?.take(2048)?.ifEmpty { null },
                    localIconPath = localIconPath?.trim()?.take(300)?.ifEmpty { null },
                    iconKey = iconKey.trim().take(40).ifEmpty { "globe" },
                    accentHex = sanitizeHex(accentHex, "#FF5E0E"),
                    description = description?.trim()?.take(500)?.ifEmpty { null },
                    pinnedQuickAccess = pinnedQuickAccess,
                    sortOrder = sortOrder.coerceIn(0L, 10000L),
                    openCount = existing?.openCount ?: 0L,
                    lastOpenedAtMillis = existing?.lastOpenedAtMillis,
                    createdAtMillis = existing?.createdAtMillis ?: now,
                    updatedAtMillis = now
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun changeAppCategory(uid: String, appId: String, categoryId: String, categoryName: String): Result<Unit> {
        return try {
            appDao.updateCategory(appId, uid, categoryId.trim(), categoryName.trim().take(40), System.currentTimeMillis())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleQuickAccess(uid: String, appId: String, pinned: Boolean): Result<Unit> {
        return try {
            appDao.updatePinned(appId, uid, pinned, System.currentTimeMillis())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun reorderApps(uid: String, orderedAppIds: List<String>): Result<Unit> {
        return try {
            val now = System.currentTimeMillis()
            orderedAppIds.forEachIndexed { index, appId ->
                if (appId.isNotBlank()) {
                    appDao.updateSortOrder(appId, uid, index.toLong().coerceIn(0L, 10000L), now)
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordAppOpen(uid: String, appId: String): Result<Unit> {
        return try {
            appDao.incrementOpenCount(appId, uid, System.currentTimeMillis())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteApp(uid: String, appId: String): Result<Unit> {
        return try {
            appDao.deleteById(appId, uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateSettings(uid: String, updater: (UserSettingsEntity) -> UserSettingsEntity): Result<Unit> {
        return try {
            val now = System.currentTimeMillis()
            val current = settingsDao.getSettings(uid) ?: UserSettingsEntity(
                userId = uid,
                createdAtMillis = now,
                updatedAtMillis = now
            )
            settingsDao.upsert(updater(current).copy(userId = uid, updatedAtMillis = now))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun exportBackupJson(
        categories: List<AppCategory>,
        apps: List<ManagedApp>,
        settings: UserSettings
    ): String {
        val root = JSONObject().apply {
            put("app", "Cpanel")
            put("schemaVersion", 1)
            put("exportedAt", System.currentTimeMillis())
            put("categories", JSONArray().apply {
                categories.forEach { cat ->
                    put(JSONObject().apply {
                        put("id", cat.id)
                        put("name", cat.name)
                        put("slug", cat.slug)
                        put("colorHex", cat.colorHex)
                        put("iconKey", cat.iconKey)
                        put("sortOrder", cat.sortOrder)
                    })
                }
            })
            put("apps", JSONArray().apply {
                apps.forEach { app ->
                    put(JSONObject().apply {
                        put("id", app.id)
                        put("name", app.name)
                        put("url", app.url)
                        put("categoryId", app.categoryId)
                        put("categoryName", app.categoryName)
                        put("iconUrl", app.iconUrl ?: "")
                        put("iconKey", app.iconKey)
                        put("accentHex", app.accentHex)
                        put("description", app.description ?: "")
                        put("pinnedQuickAccess", app.pinnedQuickAccess)
                        put("sortOrder", app.sortOrder)
                    })
                }
            })
            put("settings", JSONObject().apply {
                put("darkModeEnabled", settings.darkModeEnabled)
                put("accentPreset", settings.accentPreset)
                put("layoutMode", settings.layoutMode)
                put("defaultHomeUrl", settings.defaultHomeUrl)
                put("javascriptEnabled", settings.javascriptEnabled)
                put("domStorageEnabled", settings.domStorageEnabled)
                put("desktopModeEnabled", settings.desktopModeEnabled)
                put("blockPopupsEnabled", settings.blockPopupsEnabled)
                put("adBlockEnabled", settings.adBlockEnabled)
                put("httpsOnlyEnabled", settings.httpsOnlyEnabled)
                put("safeBrowsingEnabled", settings.safeBrowsingEnabled)
                put("autoReloadEnabled", settings.autoReloadEnabled)
                put("fullScreenBrowserDefault", settings.fullScreenBrowserDefault)
            })
        }
        return root.toString(2)
    }

    suspend fun importBackupJson(uid: String, rawJson: String): Result<Pair<Int, Int>> {
        return try {
            val now = System.currentTimeMillis()
            val root = JSONObject(rawJson)
            val categoriesArr = root.optJSONArray("categories") ?: JSONArray()
            val appsArr = root.optJSONArray("apps") ?: JSONArray()

            val validCatIds = mutableMapOf<String, String>()
            val cats = mutableListOf<AppCategoryEntity>()
            for (i in 0 until categoriesArr.length()) {
                val obj = categoriesArr.optJSONObject(i) ?: continue
                val cleanName = obj.optString("name").trim().take(40)
                if (cleanName.isEmpty()) continue
                val rawId = obj.optString("id").trim()
                val catId = if (rawId.isNotBlank()) rawId else UUID.randomUUID().toString()
                cats += AppCategoryEntity(
                    id = catId,
                    userId = uid,
                    name = cleanName,
                    slug = UrlValidator.toSlug(cleanName),
                    colorHex = sanitizeHex(obj.optString("colorHex"), "#10B981"),
                    iconKey = obj.optString("iconKey").trim().take(40).ifEmpty { "folder" },
                    sortOrder = obj.optLong("sortOrder", i.toLong()).coerceIn(0L, 10000L),
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
                validCatIds[catId] = cleanName
            }
            if (cats.isNotEmpty()) categoryDao.insertAll(cats)

            val fallbackCatEntry = validCatIds.entries.firstOrNull()
            val apps = mutableListOf<ManagedAppEntity>()
            for (i in 0 until appsArr.length()) {
                val obj = appsArr.optJSONObject(i) ?: continue
                val cleanName = obj.optString("name").trim().take(60)
                if (cleanName.isEmpty()) continue
                val urlResult = UrlValidator.validateAndNormalize(obj.optString("url"))
                if (urlResult !is UrlValidationResult.Valid) continue
                val rawIcon = obj.optString("iconUrl").trim()
                val iconUrl = (UrlValidator.validateAndNormalize(rawIcon, allowEmpty = true) as? UrlValidationResult.Valid)
                    ?.normalizedUrl?.ifEmpty { null }
                val rawAppId = obj.optString("id").trim()
                val appId = if (rawAppId.isNotBlank()) rawAppId else UUID.randomUUID().toString()
                val reqCatId = obj.optString("categoryId").trim()
                val resolvedCatId = if (reqCatId in validCatIds) reqCatId else (fallbackCatEntry?.key ?: "${uid}_cat_domain")
                val resolvedCatName = validCatIds[resolvedCatId]
                    ?: obj.optString("categoryName").trim().take(40).ifEmpty { "Domain" }

                apps += ManagedAppEntity(
                    id = appId,
                    userId = uid,
                    name = cleanName,
                    url = urlResult.normalizedUrl.take(2048),
                    categoryId = resolvedCatId,
                    categoryName = resolvedCatName,
                    iconUrl = iconUrl?.take(2048),
                    iconKey = obj.optString("iconKey").trim().take(40).ifEmpty { "globe" },
                    accentHex = sanitizeHex(obj.optString("accentHex"), "#FF5E0E"),
                    description = obj.optString("description").trim().take(500).ifEmpty { null },
                    pinnedQuickAccess = obj.optBoolean("pinnedQuickAccess", false),
                    sortOrder = obj.optLong("sortOrder", i.toLong()).coerceIn(0L, 10000L),
                    openCount = 0L,
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            }
            if (apps.isNotEmpty()) appDao.insertAll(apps)

            val sObj = root.optJSONObject("settings")
            if (sObj != null) {
                val cur = settingsDao.getSettings(uid) ?: UserSettingsEntity(userId = uid, createdAtMillis = now, updatedAtMillis = now)
                val homeUrl = sObj.optString("defaultHomeUrl")
                    .let { UrlValidator.validateAndNormalize(it) as? UrlValidationResult.Valid }
                    ?.normalizedUrl ?: cur.defaultHomeUrl
                settingsDao.upsert(
                    cur.copy(
                        darkModeEnabled = sObj.optBoolean("darkModeEnabled", cur.darkModeEnabled),
                        accentPreset = AccentPreset.fromRaw(sObj.optString("accentPreset")).name,
                        layoutMode = LayoutMode.fromRaw(sObj.optString("layoutMode")).name,
                        defaultHomeUrl = homeUrl,
                        javascriptEnabled = sObj.optBoolean("javascriptEnabled", cur.javascriptEnabled),
                        domStorageEnabled = sObj.optBoolean("domStorageEnabled", cur.domStorageEnabled),
                        desktopModeEnabled = sObj.optBoolean("desktopModeEnabled", cur.desktopModeEnabled),
                        blockPopupsEnabled = sObj.optBoolean("blockPopupsEnabled", cur.blockPopupsEnabled),
                        adBlockEnabled = sObj.optBoolean("adBlockEnabled", cur.adBlockEnabled),
                        httpsOnlyEnabled = sObj.optBoolean("httpsOnlyEnabled", cur.httpsOnlyEnabled),
                        safeBrowsingEnabled = sObj.optBoolean("safeBrowsingEnabled", cur.safeBrowsingEnabled),
                        autoReloadEnabled = sObj.optBoolean("autoReloadEnabled", cur.autoReloadEnabled),
                        fullScreenBrowserDefault = sObj.optBoolean("fullScreenBrowserDefault", cur.fullScreenBrowserDefault),
                        updatedAtMillis = now
                    )
                )
            }
            Result.success(apps.size to cats.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun sanitizeHex(raw: String, fallback: String): String {
        val trimmed = raw.trim()
        return if (Regex("^#[0-9A-Fa-f]{6,8}$").matches(trimmed)) trimmed else fallback
    }
}
