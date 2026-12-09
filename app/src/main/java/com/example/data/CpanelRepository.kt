package com.example.data

import android.content.Context
import com.example.data.local.CpanelDao
import com.example.data.local.CpanelDatabase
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class CpanelRepository(private val dao: CpanelDao) {

    constructor(context: Context) : this(
        CpanelDatabase.getInstance(context.applicationContext).cpanelDao()
    )

    private val seedMutex = Mutex()

    fun observeCategories(): Flow<List<AppCategory>> = dao.observeCategories()

    fun observeApps(): Flow<List<ManagedApp>> = dao.observeApps()

    fun observeSettings(): Flow<UserSettings> =
        dao.observeSettings().map { it ?: UserSettings(workspaceSeeded = true) }

    /**
     * Ensures default settings and initial starter categories/apps are seeded once on first launch.
     */
    suspend fun ensureWorkspaceInitialized(): Result<Unit> = runCatchingSuspend {
        seedMutex.withLock {
            val existingSettings = dao.getSettingsOnce()
            if (existingSettings?.workspaceSeeded == true) return@withLock

            val now = System.currentTimeMillis()
            val seedCategories = StarterCatalog.categories.map { cat ->
                AppCategory(
                    id = cat.docId,
                    name = cat.name,
                    slug = cat.slug,
                    colorHex = cat.colorHex,
                    iconKey = cat.iconKey,
                    sortOrder = cat.sortOrder,
                    createdAt = now + cat.sortOrder,
                    updatedAt = now
                )
            }
            val seedApps = StarterCatalog.apps.map { app ->
                ManagedApp(
                    id = app.docId,
                    name = app.name,
                    url = app.url,
                    categoryId = app.categoryId,
                    categoryName = app.categoryName,
                    iconKey = app.iconKey,
                    accentHex = app.accentHex,
                    description = app.description,
                    pinnedQuickAccess = app.pinnedQuickAccess,
                    sortOrder = app.sortOrder,
                    openCount = 0L,
                    createdAt = now + app.sortOrder,
                    updatedAt = now
                )
            }
            val seededSettings = (existingSettings ?: UserSettings()).copy(
                id = UserSettings.DOC_ID,
                workspaceSeeded = true,
                updatedAt = now
            )
            dao.seedInitialWorkspace(seedCategories, seedApps, seededSettings)
        }
    }

    suspend fun restoreStarterApps(
        existingAppIds: Set<String>,
        existingCategoryIds: Set<String>
    ): Result<Int> = runCatchingSuspend {
        val now = System.currentTimeMillis()
        val missingCategories = StarterCatalog.categories
            .filter { it.docId !in existingCategoryIds }
            .map { cat ->
                AppCategory(
                    id = cat.docId,
                    name = cat.name,
                    slug = cat.slug,
                    colorHex = cat.colorHex,
                    iconKey = cat.iconKey,
                    sortOrder = cat.sortOrder,
                    createdAt = now + cat.sortOrder,
                    updatedAt = now
                )
            }
        val missingApps = StarterCatalog.apps
            .filter { it.docId !in existingAppIds }
            .map { app ->
                ManagedApp(
                    id = app.docId,
                    name = app.name,
                    url = app.url,
                    categoryId = app.categoryId,
                    categoryName = app.categoryName,
                    iconKey = app.iconKey,
                    accentHex = app.accentHex,
                    description = app.description,
                    pinnedQuickAccess = app.pinnedQuickAccess,
                    sortOrder = app.sortOrder,
                    openCount = 0L,
                    createdAt = now + app.sortOrder,
                    updatedAt = now
                )
            }
        if (missingCategories.isNotEmpty()) dao.insertCategoriesIgnore(missingCategories)
        if (missingApps.isNotEmpty()) dao.insertAppsIgnore(missingApps)
        missingApps.size
    }

    suspend fun createCategory(
        name: String,
        colorHex: String,
        iconKey: String,
        sortOrder: Long
    ): Result<AppCategory> = runCatchingSuspend {
        val cleanName = name.trim().take(40)
        require(cleanName.isNotEmpty()) { "Category name cannot be empty." }
        val now = System.currentTimeMillis()
        val category = AppCategory(
            id = "cat_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            name = cleanName,
            slug = UrlValidator.toSlug(cleanName),
            colorHex = sanitizeHex(colorHex, "#10B981"),
            iconKey = iconKey.trim().take(40).ifEmpty { "folder" },
            sortOrder = sortOrder.coerceIn(0L, 10000L),
            createdAt = now,
            updatedAt = now
        )
        dao.insertCategory(category)
        category
    }

    suspend fun updateCategory(
        categoryId: String,
        name: String,
        colorHex: String,
        iconKey: String,
        sortOrder: Long
    ): Result<Unit> = runCatchingSuspend {
        require(categoryId.isNotBlank()) { "Category ID required." }
        val cleanName = name.trim().take(40)
        require(cleanName.isNotEmpty()) { "Category name cannot be empty." }
        dao.updateCategoryAndApps(
            categoryId = categoryId,
            name = cleanName,
            slug = UrlValidator.toSlug(cleanName),
            colorHex = sanitizeHex(colorHex, "#10B981"),
            iconKey = iconKey.trim().take(40).ifEmpty { "folder" },
            sortOrder = sortOrder.coerceIn(0L, 10000L),
            updatedAt = System.currentTimeMillis()
        )
    }

    suspend fun deleteCategory(
        categoryId: String,
        fallbackCategory: AppCategory?
    ): Result<Unit> = runCatchingSuspend {
        dao.deleteCategoryAndReassign(
            categoryId = categoryId,
            fallbackCategoryId = fallbackCategory?.id,
            fallbackCategoryName = fallbackCategory?.name,
            updatedAt = System.currentTimeMillis()
        )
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
    ): Result<String> = runCatchingSuspend {
        val cleanName = name.trim().take(60)
        require(cleanName.isNotEmpty()) { "App name is required." }
        require(url.startsWith("http://") || url.startsWith("https://")) {
            "URL must start with http:// or https://."
        }
        val now = System.currentTimeMillis()
        val id = "app_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val entity = ManagedApp(
            id = id,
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
            lastOpenedAt = null,
            createdAt = now,
            updatedAt = now
        )
        dao.insertApp(entity)
        id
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
    ): Result<Unit> = runCatchingSuspend {
        require(appId.isNotBlank()) { "App ID is required." }
        val cleanName = name.trim().take(60)
        require(cleanName.isNotEmpty()) { "App name is required." }
        dao.updateAppFields(
            appId = appId,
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
            updatedAt = System.currentTimeMillis()
        )
    }

    suspend fun changeAppCategory(
        appId: String,
        categoryId: String,
        categoryName: String
    ): Result<Unit> = runCatchingSuspend {
        dao.updateAppCategory(
            appId = appId,
            newCategoryId = categoryId.trim(),
            newCategoryName = categoryName.trim().take(40),
            updatedAt = System.currentTimeMillis()
        )
    }

    suspend fun toggleQuickAccess(appId: String, pinned: Boolean): Result<Unit> = runCatchingSuspend {
        dao.updateQuickAccess(appId, pinned, System.currentTimeMillis())
    }

    suspend fun reorderApps(orderedAppIds: List<String>): Result<Unit> = runCatchingSuspend {
        dao.reorderAppsTransaction(orderedAppIds, System.currentTimeMillis())
    }

    suspend fun recordAppOpen(appId: String): Result<Unit> = runCatchingSuspend {
        dao.incrementAppOpenCount(appId, System.currentTimeMillis())
    }

    suspend fun deleteApp(appId: String): Result<Unit> = runCatchingSuspend {
        dao.deleteAppById(appId)
    }

    suspend fun updateSettings(transform: (UserSettings) -> UserSettings): Result<Unit> =
        runCatchingSuspend {
            val current = dao.getSettingsOnce() ?: UserSettings(workspaceSeeded = true)
            val updated = transform(current).copy(
                id = UserSettings.DOC_ID,
                workspaceSeeded = true,
                updatedAt = System.currentTimeMillis()
            )
            dao.upsertSettings(updated)
        }

    suspend fun exportBackupJson(): Result<String> = runCatchingSuspend {
        val categories = dao.getCategoriesOnce()
        val apps = dao.getAppsOnce()
        val settings = dao.getSettingsOnce() ?: UserSettings(workspaceSeeded = true)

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
                        put("createdAt", cat.createdAt)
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
                        put("openCount", app.openCount)
                        put("createdAt", app.createdAt)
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
                put("httpsOnlyEnabled", settings.httpsOnlyEnabled)
                put("safeBrowsingEnabled", settings.safeBrowsingEnabled)
                put("autoReloadEnabled", settings.autoReloadEnabled)
                put("fullScreenBrowserDefault", settings.fullScreenBrowserDefault)
            })
        }
        root.toString(2)
    }

    suspend fun importBackupJson(rawJson: String): Result<Pair<Int, Int>> = runCatchingSuspend {
        val root = JSONObject(rawJson)
        val now = System.currentTimeMillis()
        val categoriesArr = root.optJSONArray("categories") ?: JSONArray()
        val appsArr = root.optJSONArray("apps") ?: JSONArray()

        val parsedCategories = mutableListOf<AppCategory>()
        for (i in 0 until categoriesArr.length()) {
            val obj = categoriesArr.optJSONObject(i) ?: continue
            val name = obj.optString("name").trim().take(40)
            if (name.isEmpty()) continue
            val id = obj.optString("id").trim().ifEmpty {
                "cat_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            }
            parsedCategories += AppCategory(
                id = id,
                name = name,
                slug = obj.optString("slug").trim().ifEmpty { UrlValidator.toSlug(name) },
                colorHex = sanitizeHex(obj.optString("colorHex"), "#10B981"),
                iconKey = obj.optString("iconKey").trim().take(40).ifEmpty { "folder" },
                sortOrder = obj.optLong("sortOrder", i.toLong()).coerceIn(0L, 10000L),
                createdAt = obj.optLong("createdAt", now),
                updatedAt = now
            )
        }

        if (parsedCategories.isEmpty()) {
            parsedCategories += StarterCatalog.categories.first().let {
                AppCategory(
                    id = it.docId,
                    name = it.name,
                    slug = it.slug,
                    colorHex = it.colorHex,
                    iconKey = it.iconKey,
                    sortOrder = 0L,
                    createdAt = now,
                    updatedAt = now
                )
            }
        }
        val categoryMap = parsedCategories.associateBy { it.id }
        val fallbackCat = parsedCategories.first()

        val parsedApps = mutableListOf<ManagedApp>()
        for (i in 0 until appsArr.length()) {
            val obj = appsArr.optJSONObject(i) ?: continue
            val name = obj.optString("name").trim().take(60)
            if (name.isEmpty()) continue
            val validatedUrl = UrlValidator.validateAndNormalize(obj.optString("url"))
            if (validatedUrl !is UrlValidationResult.Valid) continue
            val rawIconUrl = obj.optString("iconUrl").trim()
            val iconUrl = (UrlValidator.validateAndNormalize(rawIconUrl, allowEmpty = true) as? UrlValidationResult.Valid)
                ?.normalizedUrl?.ifEmpty { null }
            val catId = obj.optString("categoryId").trim()
            val resolvedCat = categoryMap[catId] ?: fallbackCat
            val id = obj.optString("id").trim().ifEmpty {
                "app_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            }
            parsedApps += ManagedApp(
                id = id,
                name = name,
                url = validatedUrl.normalizedUrl,
                categoryId = resolvedCat.id,
                categoryName = resolvedCat.name,
                iconUrl = iconUrl,
                localIconPath = null,
                iconKey = obj.optString("iconKey").trim().take(40).ifEmpty { "globe" },
                accentHex = sanitizeHex(obj.optString("accentHex"), "#FF5E0E"),
                description = obj.optString("description").trim().take(500).ifEmpty { null },
                pinnedQuickAccess = obj.optBoolean("pinnedQuickAccess", false),
                sortOrder = obj.optLong("sortOrder", i.toLong()).coerceIn(0L, 10000L),
                openCount = obj.optLong("openCount", 0L).coerceAtLeast(0L),
                lastOpenedAt = null,
                createdAt = obj.optLong("createdAt", now),
                updatedAt = now
            )
        }

        val currentSettings = dao.getSettingsOnce() ?: UserSettings(workspaceSeeded = true)
        val sObj = root.optJSONObject("settings")
        val restoredHomeUrl = sObj?.optString("defaultHomeUrl")
            ?.let { UrlValidator.validateAndNormalize(it) as? UrlValidationResult.Valid }
            ?.normalizedUrl
            ?: currentSettings.defaultHomeUrl

        val restoredSettings = if (sObj != null) {
            currentSettings.copy(
                id = UserSettings.DOC_ID,
                darkModeEnabled = sObj.optBoolean("darkModeEnabled", currentSettings.darkModeEnabled),
                accentPreset = AccentPreset.fromRaw(sObj.optString("accentPreset")).name,
                layoutMode = LayoutMode.fromRaw(sObj.optString("layoutMode")).name,
                defaultHomeUrl = restoredHomeUrl,
                javascriptEnabled = sObj.optBoolean("javascriptEnabled", currentSettings.javascriptEnabled),
                domStorageEnabled = sObj.optBoolean("domStorageEnabled", currentSettings.domStorageEnabled),
                desktopModeEnabled = sObj.optBoolean("desktopModeEnabled", currentSettings.desktopModeEnabled),
                blockPopupsEnabled = sObj.optBoolean("blockPopupsEnabled", currentSettings.blockPopupsEnabled),
                httpsOnlyEnabled = sObj.optBoolean("httpsOnlyEnabled", currentSettings.httpsOnlyEnabled),
                safeBrowsingEnabled = sObj.optBoolean("safeBrowsingEnabled", currentSettings.safeBrowsingEnabled),
                autoReloadEnabled = sObj.optBoolean("autoReloadEnabled", currentSettings.autoReloadEnabled),
                fullScreenBrowserDefault = sObj.optBoolean("fullScreenBrowserDefault", currentSettings.fullScreenBrowserDefault),
                workspaceSeeded = true,
                updatedAt = now
            )
        } else {
            currentSettings.copy(workspaceSeeded = true, updatedAt = now)
        }

        dao.restoreBackupTransaction(parsedCategories, parsedApps, restoredSettings)
        parsedApps.size to parsedCategories.size
    }

    private suspend inline fun <T> runCatchingSuspend(block: () -> T): Result<T> {
        return try {
            Result.success(block())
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
