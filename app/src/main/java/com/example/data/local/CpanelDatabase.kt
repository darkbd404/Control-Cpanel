package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import com.example.data.model.AppCategory
import com.example.data.model.ManagedApp
import com.example.data.model.UserSettings
import kotlinx.coroutines.flow.Flow

@Dao
interface CpanelDao {

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, createdAt ASC")
    fun observeCategories(): Flow<List<AppCategory>>

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getCategoriesOnce(): List<AppCategory>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: AppCategory)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCategoriesIgnore(categories: List<AppCategory>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategoriesReplace(categories: List<AppCategory>)

    @Query(
        """
        UPDATE categories
        SET name = :name, slug = :slug, colorHex = :colorHex, iconKey = :iconKey,
            sortOrder = :sortOrder, updatedAt = :updatedAt
        WHERE id = :categoryId
        """
    )
    suspend fun updateCategoryFields(
        categoryId: String,
        name: String,
        slug: String,
        colorHex: String,
        iconKey: String,
        sortOrder: Long,
        updatedAt: Long
    )

    @Query("DELETE FROM categories WHERE id = :categoryId")
    suspend fun deleteCategoryById(categoryId: String)

    @Query("DELETE FROM categories")
    suspend fun deleteAllCategories()

    @Query("SELECT * FROM apps ORDER BY sortOrder ASC, createdAt ASC")
    fun observeApps(): Flow<List<ManagedApp>>

    @Query("SELECT * FROM apps ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getAppsOnce(): List<ManagedApp>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertApp(app: ManagedApp)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAppsIgnore(apps: List<ManagedApp>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAppsReplace(apps: List<ManagedApp>)

    @Query(
        """
        UPDATE apps
        SET name = :name, url = :url, categoryId = :categoryId, categoryName = :categoryName,
            iconUrl = :iconUrl, localIconPath = :localIconPath, iconKey = :iconKey,
            accentHex = :accentHex, description = :description,
            pinnedQuickAccess = :pinnedQuickAccess, sortOrder = :sortOrder, updatedAt = :updatedAt
        WHERE id = :appId
        """
    )
    suspend fun updateAppFields(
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
        sortOrder: Long,
        updatedAt: Long
    )

    @Query(
        """
        UPDATE apps
        SET categoryId = :newCategoryId, categoryName = :newCategoryName, updatedAt = :updatedAt
        WHERE id = :appId
        """
    )
    suspend fun updateAppCategory(
        appId: String,
        newCategoryId: String,
        newCategoryName: String,
        updatedAt: Long
    )

    @Query(
        """
        UPDATE apps
        SET categoryId = :targetCategoryId, categoryName = :targetCategoryName, updatedAt = :updatedAt
        WHERE categoryId = :sourceCategoryId
        """
    )
    suspend fun reassignAppsCategory(
        sourceCategoryId: String,
        targetCategoryId: String,
        targetCategoryName: String,
        updatedAt: Long
    )

    @Query("UPDATE apps SET pinnedQuickAccess = :pinned, updatedAt = :updatedAt WHERE id = :appId")
    suspend fun updateQuickAccess(appId: String, pinned: Boolean, updatedAt: Long)

    @Query("UPDATE apps SET sortOrder = :sortOrder, updatedAt = :updatedAt WHERE id = :appId")
    suspend fun updateAppSortOrder(appId: String, sortOrder: Long, updatedAt: Long)

    @Query(
        """
        UPDATE apps
        SET openCount = openCount + 1, lastOpenedAt = :now, updatedAt = :now
        WHERE id = :appId
        """
    )
    suspend fun incrementAppOpenCount(appId: String, now: Long)

    @Query("DELETE FROM apps WHERE id = :appId")
    suspend fun deleteAppById(appId: String)

    @Query("DELETE FROM apps")
    suspend fun deleteAllApps()

    @Query("SELECT * FROM settings WHERE id = :docId LIMIT 1")
    fun observeSettings(docId: String = UserSettings.DOC_ID): Flow<UserSettings?>

    @Query("SELECT * FROM settings WHERE id = :docId LIMIT 1")
    suspend fun getSettingsOnce(docId: String = UserSettings.DOC_ID): UserSettings?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: UserSettings)

    @Transaction
    suspend fun seedInitialWorkspace(
        categories: List<AppCategory>,
        apps: List<ManagedApp>,
        settings: UserSettings
    ) {
        insertCategoriesIgnore(categories)
        insertAppsIgnore(apps)
        upsertSettings(settings)
    }

    @Transaction
    suspend fun updateCategoryAndApps(
        categoryId: String,
        name: String,
        slug: String,
        colorHex: String,
        iconKey: String,
        sortOrder: Long,
        updatedAt: Long
    ) {
        updateCategoryFields(categoryId, name, slug, colorHex, iconKey, sortOrder, updatedAt)
        reassignAppsCategory(categoryId, categoryId, name, updatedAt)
    }

    @Transaction
    suspend fun deleteCategoryAndReassign(
        categoryId: String,
        fallbackCategoryId: String?,
        fallbackCategoryName: String?,
        updatedAt: Long
    ) {
        if (fallbackCategoryId != null && fallbackCategoryName != null) {
            reassignAppsCategory(categoryId, fallbackCategoryId, fallbackCategoryName, updatedAt)
        }
        deleteCategoryById(categoryId)
    }

    @Transaction
    suspend fun reorderAppsTransaction(orderedAppIds: List<String>, updatedAt: Long) {
        orderedAppIds.forEachIndexed { index, id ->
            if (id.isNotBlank()) {
                updateAppSortOrder(id, index.toLong().coerceIn(0L, 10000L), updatedAt)
            }
        }
    }

    @Transaction
    suspend fun restoreBackupTransaction(
        categories: List<AppCategory>,
        apps: List<ManagedApp>,
        settings: UserSettings
    ) {
        deleteAllApps()
        deleteAllCategories()
        insertCategoriesReplace(categories)
        insertAppsReplace(apps)
        upsertSettings(settings)
    }
}

@Database(
    entities = [AppCategory::class, ManagedApp::class, UserSettings::class],
    version = 1,
    exportSchema = false
)
abstract class CpanelDatabase : RoomDatabase() {
    abstract fun cpanelDao(): CpanelDao

    companion object {
        private const val DB_NAME = "cpanel_local.db"

        @Volatile
        private var instance: CpanelDatabase? = null

        fun getInstance(context: Context): CpanelDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    CpanelDatabase::class.java,
                    DB_NAME
                ).build().also { instance = it }
            }
        }
    }
}
