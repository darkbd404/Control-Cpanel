package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Patterns
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CpanelRepository
import com.example.data.local.UserSettingsEntity
import com.example.data.model.AccentPreset
import com.example.data.model.AppCategory
import com.example.data.model.LayoutMode
import com.example.data.model.ManagedApp
import com.example.data.model.SavedBrowserTab
import com.example.data.model.UiState
import com.example.data.model.UserSettings
import com.example.util.LocalIconStorage
import com.example.util.UrlValidationResult
import com.example.util.UrlValidator
import com.example.util.observeNetworkOnline
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

data class BrowserLaunchRequest(
    val title: String,
    val url: String,
    val appId: String? = null,
    val focusTabId: String? = null,
    val openNewTab: Boolean = true
)

class CpanelViewModel(
    val userId: String,
    val userDisplayName: String?,
    val userEmail: String?,
    val userPhoneNumber: String?,
    private val repository: CpanelRepository,
    private val appContext: Context
) : ViewModel() {

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _busyMessage = MutableStateFlow<String?>(null)
    val busyMessage: StateFlow<String?> = _busyMessage.asStateFlow()

    private val _toastMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastMessages: SharedFlow<String> = _toastMessages.asSharedFlow()

    private val _activeBrowserSession = MutableStateFlow<BrowserLaunchRequest?>(null)
    val activeBrowserSession: StateFlow<BrowserLaunchRequest?> = _activeBrowserSession.asStateFlow()

    val isOnline: StateFlow<Boolean> = observeNetworkOnline(appContext)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = true
        )

    val appsState: StateFlow<UiState<List<ManagedApp>>> = repository.observeApps(userId)
        .map<List<ManagedApp>, UiState<List<ManagedApp>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            emit(UiState.Error(error.localizedMessage ?: "Failed to load apps."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val categoriesState: StateFlow<UiState<List<AppCategory>>> = repository.observeCategories(userId)
        .map<List<AppCategory>, UiState<List<AppCategory>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            emit(UiState.Error(error.localizedMessage ?: "Failed to load categories."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val settings: StateFlow<UserSettings> = repository.observeSettings(userId)
        .catch { error ->
            if (error is CancellationException) throw error
            emit(UserSettings(userId = userId))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UserSettings(userId = userId)
        )

    val savedTabs: StateFlow<List<SavedBrowserTab>> = repository.observeSavedTabs(userId)
        .catch { error ->
            if (error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    init {
        initializeWorkspace()
    }

    fun initializeWorkspace() {
        viewModelScope.launch {
            _isRefreshing.value = true
            val result = repository.ensureWorkspaceInitialized(
                uid = userId,
                displayName = userDisplayName?.takeIf { it.isNotBlank() }
                    ?: userEmail?.substringBefore('@'),
                email = userEmail
            )
            result.onFailure { err ->
                notify(err.localizedMessage ?: "Could not initialize workspace.")
            }
            _isRefreshing.value = false
        }
    }

    fun refreshWorkspace() {
        viewModelScope.launch {
            _isRefreshing.value = true
            val res = repository.ensureWorkspaceInitialized(
                uid = userId,
                displayName = userDisplayName?.takeIf { it.isNotBlank() }
                    ?: userEmail?.substringBefore('@'),
                email = userEmail
            )
            if (res.isSuccess) {
                notify("Panel refreshed")
            } else {
                notify(res.exceptionOrNull()?.localizedMessage ?: "Refresh failed")
            }
            _isRefreshing.value = false
        }
    }

    fun notify(message: String) {
        _toastMessages.tryEmit(message)
    }

    fun prepareBrowserLaunch(title: String, rawUrl: String, appId: String? = null): BrowserLaunchRequest? {
        val validation = UrlValidator.validateAndNormalize(rawUrl)
        if (validation is UrlValidationResult.Invalid) {
            notify(validation.reason)
            return null
        }
        val normalized = (validation as UrlValidationResult.Valid).normalizedUrl
        val finalUrl = if (settings.value.httpsOnlyEnabled) {
            UrlValidator.upgradeToHttps(normalized)
        } else {
            normalized
        }
        val request = BrowserLaunchRequest(
            title = title.ifBlank { UrlValidator.displayHost(finalUrl) },
            url = finalUrl,
            appId = appId,
            focusTabId = null,
            openNewTab = true
        )
        _activeBrowserSession.value = request
        if (!appId.isNullOrBlank()) {
            viewModelScope.launch {
                repository.recordAppOpen(userId, appId)
            }
        }
        return request
    }

    fun prepareResumeSavedTab(tab: SavedBrowserTab?): BrowserLaunchRequest? {
        val tabs = savedTabs.value
        val target = tab ?: tabs.firstOrNull { it.isActive } ?: tabs.firstOrNull() ?: return null
        val request = BrowserLaunchRequest(
            title = target.title.ifBlank { UrlValidator.displayHost(target.url) },
            url = target.url,
            appId = null,
            focusTabId = target.id,
            openNewTab = false
        )
        _activeBrowserSession.value = request
        return request
    }

    fun persistBrowserTabs(tabs: List<SavedBrowserTab>) {
        viewModelScope.launch(NonCancellable) {
            repository.replaceSavedTabs(userId, tabs)
        }
    }

    fun removeSavedTab(tabId: String) {
        viewModelScope.launch {
            repository.removeSavedTab(userId, tabId)
        }
    }

    fun clearSavedTabs() {
        viewModelScope.launch {
            repository.clearSavedTabs(userId)
            notify("Cleared recent browser tabs")
        }
    }

    fun currentApps(): List<ManagedApp> = (appsState.value as? UiState.Success)?.data.orEmpty()
    fun currentCategories(): List<AppCategory> = (categoriesState.value as? UiState.Success)?.data.orEmpty()

    suspend fun importPickedIcon(uri: Uri): String? {
        return LocalIconStorage.savePickedIcon(appContext, uri)
    }

    fun saveNewApp(
        name: String,
        rawUrl: String,
        selectedCategoryId: String,
        customCategoryName: String,
        customCategoryColor: String,
        rawIconUrl: String,
        localIconPath: String?,
        iconKey: String,
        accentHex: String,
        description: String,
        pinnedQuickAccess: Boolean,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty() || cleanName.length > 60) {
            onError("App name must be 1 to 60 characters.")
            return
        }
        val urlResult = UrlValidator.validateAndNormalize(rawUrl)
        if (urlResult is UrlValidationResult.Invalid) {
            onError(urlResult.reason)
            return
        }
        val iconUrlResult = UrlValidator.validateAndNormalize(rawIconUrl, allowEmpty = true)
        if (iconUrlResult is UrlValidationResult.Invalid) {
            onError("Icon URL: ${iconUrlResult.reason}")
            return
        }
        if (description.trim().length > 500) {
            onError("Description must be 500 characters or fewer.")
            return
        }

        viewModelScope.launch {
            _busyMessage.value = "Saving app..."
            try {
                val (catId, catName) = resolveOrCreateCategory(
                    selectedCategoryId = selectedCategoryId,
                    customCategoryName = customCategoryName,
                    customCategoryColor = customCategoryColor
                )
                val nextOrder = (currentApps().maxOfOrNull { it.sortOrder } ?: -1L) + 1L
                val res = repository.addApp(
                    uid = userId,
                    name = cleanName,
                    url = (urlResult as UrlValidationResult.Valid).normalizedUrl,
                    categoryId = catId,
                    categoryName = catName,
                    iconUrl = (iconUrlResult as UrlValidationResult.Valid).normalizedUrl.ifEmpty { null },
                    localIconPath = localIconPath,
                    iconKey = iconKey,
                    accentHex = accentHex,
                    description = description.trim().ifEmpty { null },
                    pinnedQuickAccess = pinnedQuickAccess,
                    sortOrder = nextOrder
                )
                res.onSuccess { newId ->
                    notify("$cleanName added to Cpanel")
                    onSuccess(newId)
                }.onFailure { err ->
                    onError(err.localizedMessage ?: "Failed to save app.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onError(e.message ?: "Failed to save app.")
            } finally {
                _busyMessage.value = null
            }
        }
    }

    fun updateExistingApp(
        app: ManagedApp,
        name: String,
        rawUrl: String,
        selectedCategoryId: String,
        customCategoryName: String,
        customCategoryColor: String,
        rawIconUrl: String,
        localIconPath: String?,
        iconKey: String,
        accentHex: String,
        description: String,
        pinnedQuickAccess: Boolean,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty() || cleanName.length > 60) {
            onError("App name must be 1 to 60 characters.")
            return
        }
        val urlResult = UrlValidator.validateAndNormalize(rawUrl)
        if (urlResult is UrlValidationResult.Invalid) {
            onError(urlResult.reason)
            return
        }
        val iconUrlResult = UrlValidator.validateAndNormalize(rawIconUrl, allowEmpty = true)
        if (iconUrlResult is UrlValidationResult.Invalid) {
            onError("Icon URL: ${iconUrlResult.reason}")
            return
        }
        if (description.trim().length > 500) {
            onError("Description must be 500 characters or fewer.")
            return
        }

        viewModelScope.launch {
            _busyMessage.value = "Updating app..."
            try {
                val (catId, catName) = resolveOrCreateCategory(
                    selectedCategoryId = selectedCategoryId,
                    customCategoryName = customCategoryName,
                    customCategoryColor = customCategoryColor
                )
                val res = repository.updateApp(
                    uid = userId,
                    appId = app.id,
                    name = cleanName,
                    url = (urlResult as UrlValidationResult.Valid).normalizedUrl,
                    categoryId = catId,
                    categoryName = catName,
                    iconUrl = (iconUrlResult as UrlValidationResult.Valid).normalizedUrl,
                    localIconPath = localIconPath ?: "",
                    iconKey = iconKey,
                    accentHex = accentHex,
                    description = description.trim(),
                    pinnedQuickAccess = pinnedQuickAccess,
                    sortOrder = app.sortOrder
                )
                res.onSuccess {
                    notify("$cleanName updated")
                    onSuccess()
                }.onFailure { err ->
                    onError(err.localizedMessage ?: "Failed to update app.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onError(e.message ?: "Failed to update app.")
            } finally {
                _busyMessage.value = null
            }
        }
    }

    private suspend fun resolveOrCreateCategory(
        selectedCategoryId: String,
        customCategoryName: String,
        customCategoryColor: String
    ): Pair<String, String> {
        val customTrimmed = customCategoryName.trim()
        if (customTrimmed.isNotEmpty()) {
            val existing = currentCategories().firstOrNull {
                it.name.equals(customTrimmed, ignoreCase = true)
            }
            if (existing != null) return existing.id to existing.name

            val nextOrder = (currentCategories().maxOfOrNull { it.sortOrder } ?: -1L) + 1L
            val created = repository.createCategory(
                uid = userId,
                name = customTrimmed.take(40),
                colorHex = customCategoryColor,
                iconKey = "folder",
                sortOrder = nextOrder
            ).getOrThrow()
            return created.id to created.name
        }

        val chosen = currentCategories().firstOrNull { it.id == selectedCategoryId }
            ?: currentCategories().firstOrNull()
        if (chosen != null) return chosen.id to chosen.name

        val fallback = repository.createCategory(userId, "General", "#0EA5E9", "folder", 0L).getOrThrow()
        return fallback.id to fallback.name
    }

    fun deleteApp(app: ManagedApp, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            val res = repository.deleteApp(userId, app.id)
            res.onSuccess {
                notify("${app.name} removed")
                onDeleted()
            }.onFailure { err ->
                notify(err.localizedMessage ?: "Could not delete app.")
            }
        }
    }

    fun changeAppCategory(app: ManagedApp, category: AppCategory) {
        viewModelScope.launch {
            val res = repository.changeAppCategory(userId, app.id, category.id, category.name)
            res.onSuccess {
                notify("Moved ${app.name} to ${category.name}")
            }.onFailure { err ->
                notify(err.localizedMessage ?: "Could not change category.")
            }
        }
    }

    fun toggleQuickAccess(app: ManagedApp) {
        val next = !app.pinnedQuickAccess
        viewModelScope.launch {
            val res = repository.toggleQuickAccess(userId, app.id, next)
            res.onSuccess {
                notify(if (next) "${app.name} pinned to Quick Access" else "${app.name} unpinned")
            }.onFailure { err ->
                notify(err.localizedMessage ?: "Could not update shortcut.")
            }
        }
    }

    fun moveApp(appId: String, moveUp: Boolean) {
        val list = currentApps().toMutableList()
        val idx = list.indexOfFirst { it.id == appId }
        if (idx == -1) return
        val target = if (moveUp) idx - 1 else idx + 1
        if (target !in list.indices) return
        val item = list.removeAt(idx)
        list.add(target, item)
        viewModelScope.launch {
            val res = repository.reorderApps(userId, list.map { it.id })
            res.onFailure { err ->
                notify(err.localizedMessage ?: "Could not reorder apps.")
            }
        }
    }

    fun addCategory(name: String, colorHex: String, iconKey: String, onDone: () -> Unit = {}) {
        val trimmed = name.trim()
        if (trimmed.isEmpty() || trimmed.length > 40) {
            notify("Category name must be 1–40 characters.")
            return
        }
        val duplicate = currentCategories().any { it.name.equals(trimmed, ignoreCase = true) }
        if (duplicate) {
            notify("Category \"$trimmed\" already exists.")
            return
        }
        viewModelScope.launch {
            val nextOrder = (currentCategories().maxOfOrNull { it.sortOrder } ?: -1L) + 1L
            val res = repository.createCategory(userId, trimmed, colorHex, iconKey, nextOrder)
            res.onSuccess {
                notify("Category \"$trimmed\" created")
                onDone()
            }.onFailure { err ->
                notify(err.localizedMessage ?: "Could not create category.")
            }
        }
    }

    fun editCategory(
        category: AppCategory,
        newName: String,
        colorHex: String,
        iconKey: String,
        onDone: () -> Unit = {}
    ) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty() || trimmed.length > 40) {
            notify("Category name must be 1–40 characters.")
            return
        }
        viewModelScope.launch {
            val linkedApps = currentApps().filter { it.categoryId == category.id }
            val res = repository.updateCategory(
                uid = userId,
                categoryId = category.id,
                name = trimmed,
                colorHex = colorHex,
                iconKey = iconKey,
                sortOrder = category.sortOrder,
                appsInCategory = linkedApps
            )
            res.onSuccess {
                notify("Category updated")
                onDone()
            }.onFailure { err ->
                notify(err.localizedMessage ?: "Could not update category.")
            }
        }
    }

    fun deleteCategory(category: AppCategory) {
        val remaining = currentCategories().filter { it.id != category.id }
        val linkedApps = currentApps().filter { it.categoryId == category.id }
        if (remaining.isEmpty() && linkedApps.isNotEmpty()) {
            notify("Create another category before deleting the last one with apps.")
            return
        }
        viewModelScope.launch {
            val res = repository.deleteCategory(
                uid = userId,
                categoryId = category.id,
                fallbackCategory = remaining.firstOrNull(),
                appsInCategory = linkedApps
            )
            res.onSuccess {
                notify("Deleted category \"${category.name}\"")
            }.onFailure { err ->
                notify(err.localizedMessage ?: "Could not delete category.")
            }
        }
    }

    fun restoreStarterCatalog() {
        viewModelScope.launch {
            val res = repository.restoreStarterApps(
                uid = userId,
                existingAppIds = currentApps().map { it.id }.toSet(),
                existingCategoryIds = currentCategories().map { it.id }.toSet()
            )
            res.onSuccess { count ->
                notify(if (count > 0) "Restored $count starter app(s)" else "All starter apps are already present")
            }.onFailure { err ->
                notify(err.localizedMessage ?: "Could not restore defaults.")
            }
        }
    }

    fun exportBackupToUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val json = repository.exportBackupJson(
                    categories = currentCategories(),
                    apps = currentApps(),
                    settings = settings.value,
                    savedTabs = savedTabs.value
                )
                withContext(Dispatchers.IO) {
                    appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                        out.flush()
                    } ?: throw IllegalStateException("Could not open backup destination.")
                }
                notify("Backup exported (${currentApps().size} apps, ${currentCategories().size} categories)")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                notify(e.localizedMessage ?: "Failed to export backup.")
            }
        }
    }

    fun importBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val raw = withContext(Dispatchers.IO) {
                    appContext.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                        it.readText()
                    } ?: throw IllegalStateException("Could not read selected backup file.")
                }
                repository.importBackupJson(userId, raw)
                    .onSuccess { (appCount, catCount) ->
                        notify("Restored $appCount app(s) and $catCount category(ies)")
                    }
                    .onFailure { err ->
                        notify(err.localizedMessage ?: "Invalid Cpanel backup file.")
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                notify(e.localizedMessage ?: "Failed to import backup.")
            }
        }
    }

    fun setDarkMode(enabled: Boolean) = updateSetting { it.copy(darkModeEnabled = enabled) }
    fun setAccentPreset(preset: AccentPreset) = updateSetting { it.copy(accentPreset = preset.name) }
    fun setLayoutMode(mode: LayoutMode) = updateSetting { it.copy(layoutMode = mode.name) }
    fun setJavascriptEnabled(enabled: Boolean) = updateSetting { it.copy(javascriptEnabled = enabled) }
    fun setDomStorageEnabled(enabled: Boolean) = updateSetting { it.copy(domStorageEnabled = enabled) }
    fun setDesktopModeEnabled(enabled: Boolean) = updateSetting { it.copy(desktopModeEnabled = enabled) }
    fun setBlockPopupsEnabled(enabled: Boolean) = updateSetting { it.copy(blockPopupsEnabled = enabled) }
    fun setAdBlockEnabled(enabled: Boolean) = updateSetting { it.copy(adBlockEnabled = enabled) }
    fun setHttpsOnlyEnabled(enabled: Boolean) = updateSetting { it.copy(httpsOnlyEnabled = enabled) }
    fun setSafeBrowsingEnabled(enabled: Boolean) = updateSetting { it.copy(safeBrowsingEnabled = enabled) }
    fun setAutoReloadEnabled(enabled: Boolean) = updateSetting { it.copy(autoReloadEnabled = enabled) }
    fun setFullScreenBrowserDefault(enabled: Boolean) = updateSetting { it.copy(fullScreenBrowserDefault = enabled) }

    fun setNotificationEmail(rawEmail: String, onDone: () -> Unit = {}) {
        val clean = rawEmail.trim().lowercase(Locale.ENGLISH)
        if (!Patterns.EMAIL_ADDRESS.matcher(clean).matches()) {
            notify("Please enter a valid Gmail or email address.")
            return
        }
        viewModelScope.launch {
            val res = repository.updateSettings(userId) { it.copy(notificationEmail = clean) }
            res.onSuccess {
                notify("FormSubmit mail target saved: $clean")
                onDone()
            }.onFailure { err ->
                notify(err.localizedMessage ?: "Failed to save FormSubmit email.")
            }
        }
    }

    fun setDefaultHomeUrl(rawUrl: String, onDone: () -> Unit = {}) {
        when (val result = UrlValidator.validateAndNormalize(rawUrl)) {
            is UrlValidationResult.Invalid -> notify(result.reason)
            is UrlValidationResult.Valid -> {
                viewModelScope.launch {
                    val res = repository.updateSettings(userId) { it.copy(defaultHomeUrl = result.normalizedUrl) }
                    res.onSuccess {
                        notify("Default homepage saved")
                        onDone()
                    }.onFailure { err ->
                        notify(err.localizedMessage ?: "Failed to save homepage.")
                    }
                }
            }
        }
    }

    private fun updateSetting(updater: (UserSettingsEntity) -> UserSettingsEntity) {
        viewModelScope.launch {
            val res = repository.updateSettings(userId, updater)
            res.onFailure { err ->
                notify(err.localizedMessage ?: "Failed to update setting.")
            }
        }
    }

    fun clearBrowserCache(context: Context) {
        try {
            val tempWebView = WebView(context)
            tempWebView.clearCache(true)
            tempWebView.clearHistory()
            tempWebView.clearFormData()
            tempWebView.destroy()
            WebStorage.getInstance().deleteAllData()
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
            notify("Browser cache, cookies & storage cleared")
        } catch (_: Exception) {
            notify("Browser cache cleared")
        }
    }
}
