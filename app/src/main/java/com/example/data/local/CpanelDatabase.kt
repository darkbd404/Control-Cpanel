package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.AccentPreset
import com.example.data.model.AppCategory
import com.example.data.model.LayoutMode
import com.example.data.model.ManagedApp
import com.example.data.model.SavedBrowserTab
import com.example.data.model.UserProfile
import com.example.data.model.UserSettings
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "user_accounts",
    indices = [
        Index(value = ["email"], unique = true),
        Index(value = ["phoneNumber"], unique = true)
    ]
)
data class UserAccountEntity(
    @PrimaryKey val id: String,
    val fullName: String,
    val phoneNumber: String,
    val email: String,
    val passwordSaltBase64: String,
    val passwordHashBase64: String,
    val resetCodeSaltBase64: String? = null,
    val resetCodeHashBase64: String? = null,
    val resetCodeExpiresAtMillis: Long? = null,
    val resetAttempts: Int = 0,
    val seeded: Boolean = false,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toUserProfile(): UserProfile = UserProfile(
        id = id,
        userId = id,
        displayName = fullName,
        phoneNumber = phoneNumber,
        email = email,
        seeded = seeded,
        createdAt = createdAtMillis,
        updatedAt = updatedAtMillis
    )
}

@Entity(
    tableName = "app_categories",
    indices = [Index(value = ["userId"])]
)
data class AppCategoryEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val name: String,
    val slug: String,
    val colorHex: String,
    val iconKey: String,
    val sortOrder: Long,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain(): AppCategory = AppCategory(
        id = id,
        userId = userId,
        name = name,
        slug = slug,
        colorHex = colorHex,
        iconKey = iconKey,
        sortOrder = sortOrder,
        createdAt = createdAtMillis,
        updatedAt = updatedAtMillis
    )
}

@Entity(
    tableName = "managed_apps",
    indices = [Index(value = ["userId"])]
)
data class ManagedAppEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val name: String,
    val url: String,
    val categoryId: String,
    val categoryName: String,
    val iconUrl: String? = null,
    val localIconPath: String? = null,
    val iconKey: String = "globe",
    val accentHex: String = "#FF5E0E",
    val description: String? = null,
    val pinnedQuickAccess: Boolean = false,
    val sortOrder: Long = 0L,
    val openCount: Long = 0L,
    val lastOpenedAtMillis: Long? = null,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain(): ManagedApp = ManagedApp(
        id = id,
        userId = userId,
        name = name,
        url = url,
        categoryId = categoryId,
        categoryName = categoryName,
        iconUrl = iconUrl,
        localIconPath = localIconPath,
        iconKey = iconKey,
        accentHex = accentHex,
        description = description,
        pinnedQuickAccess = pinnedQuickAccess,
        sortOrder = sortOrder,
        openCount = openCount,
        lastOpenedAt = lastOpenedAtMillis,
        createdAt = createdAtMillis,
        updatedAt = updatedAtMillis
    )
}

@Entity(tableName = "user_settings")
data class UserSettingsEntity(
    @PrimaryKey val userId: String,
    val darkModeEnabled: Boolean = true,
    val accentPreset: String = AccentPreset.ORANGE.name,
    val layoutMode: String = LayoutMode.LIST.name,
    val defaultHomeUrl: String = UserSettings.DEFAULT_MAIN_DOMAIN,
    val javascriptEnabled: Boolean = true,
    val domStorageEnabled: Boolean = true,
    val desktopModeEnabled: Boolean = false,
    val blockPopupsEnabled: Boolean = true,
    val adBlockEnabled: Boolean = true,
    val httpsOnlyEnabled: Boolean = false,
    val safeBrowsingEnabled: Boolean = true,
    val autoReloadEnabled: Boolean = true,
    val fullScreenBrowserDefault: Boolean = false,
    val notificationEmail: String = UserSettings.DEFAULT_FORM_RECEIVER_EMAIL,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain(): UserSettings = UserSettings(
        id = UserSettings.DOC_ID,
        userId = userId,
        darkModeEnabled = darkModeEnabled,
        accentPreset = accentPreset,
        layoutMode = layoutMode,
        defaultHomeUrl = defaultHomeUrl,
        javascriptEnabled = javascriptEnabled,
        domStorageEnabled = domStorageEnabled,
        desktopModeEnabled = desktopModeEnabled,
        blockPopupsEnabled = blockPopupsEnabled,
        adBlockEnabled = adBlockEnabled,
        httpsOnlyEnabled = httpsOnlyEnabled,
        safeBrowsingEnabled = safeBrowsingEnabled,
        autoReloadEnabled = autoReloadEnabled,
        fullScreenBrowserDefault = fullScreenBrowserDefault,
        notificationEmail = notificationEmail,
        createdAt = createdAtMillis,
        updatedAt = updatedAtMillis
    )
}

@Entity(
    tableName = "saved_browser_tabs",
    indices = [Index(value = ["userId"])]
)
data class SavedBrowserTabEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val url: String,
    val desktopMode: Boolean = false,
    val sortOrder: Int = 0,
    val isActive: Boolean = false,
    val updatedAtMillis: Long
) {
    fun toDomain(): SavedBrowserTab = SavedBrowserTab(
        id = id,
        userId = userId,
        title = title,
        url = url,
        desktopMode = desktopMode,
        sortOrder = sortOrder,
        isActive = isActive,
        updatedAt = updatedAtMillis
    )
}

@Dao
interface UserAccountDao {
    @Query("SELECT * FROM user_accounts WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): UserAccountEntity?

    @Query("SELECT * FROM user_accounts ORDER BY updatedAtMillis DESC LIMIT 1")
    suspend fun getPrimaryAccount(): UserAccountEntity?

    @Query("SELECT * FROM user_accounts WHERE email = :email LIMIT 1")
    suspend fun getByEmail(email: String): UserAccountEntity?

    @Query("SELECT * FROM user_accounts WHERE phoneNumber = :phoneNumber LIMIT 1")
    suspend fun getByPhone(phoneNumber: String): UserAccountEntity?

    @Query("SELECT * FROM user_accounts WHERE email = :identifier OR phoneNumber = :identifier LIMIT 1")
    suspend fun getByEmailOrPhone(identifier: String): UserAccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(account: UserAccountEntity)

    @Update
    suspend fun update(account: UserAccountEntity)
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM app_categories WHERE userId = :userId ORDER BY sortOrder ASC, createdAtMillis ASC")
    fun observeCategories(userId: String): Flow<List<AppCategoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<AppCategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(category: AppCategoryEntity)

    @Query("SELECT * FROM app_categories WHERE id = :id AND userId = :userId LIMIT 1")
    suspend fun getById(id: String, userId: String): AppCategoryEntity?

    @Query("DELETE FROM app_categories WHERE id = :id AND userId = :userId")
    suspend fun deleteById(id: String, userId: String)

    @Query("DELETE FROM app_categories WHERE userId = :userId")
    suspend fun deleteAllForUser(userId: String)
}

@Dao
interface ManagedAppDao {
    @Query("SELECT * FROM managed_apps WHERE userId = :userId ORDER BY sortOrder ASC, createdAtMillis ASC")
    fun observeApps(userId: String): Flow<List<ManagedAppEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ManagedAppEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(app: ManagedAppEntity)

    @Query("SELECT * FROM managed_apps WHERE id = :id AND userId = :userId LIMIT 1")
    suspend fun getById(id: String, userId: String): ManagedAppEntity?

    @Query("UPDATE managed_apps SET categoryId = :categoryId, categoryName = :categoryName, updatedAtMillis = :now WHERE id = :appId AND userId = :userId")
    suspend fun updateCategory(appId: String, userId: String, categoryId: String, categoryName: String, now: Long)

    @Query("UPDATE managed_apps SET pinnedQuickAccess = :pinned, updatedAtMillis = :now WHERE id = :appId AND userId = :userId")
    suspend fun updatePinned(appId: String, userId: String, pinned: Boolean, now: Long)

    @Query("UPDATE managed_apps SET sortOrder = :sortOrder, updatedAtMillis = :now WHERE id = :appId AND userId = :userId")
    suspend fun updateSortOrder(appId: String, userId: String, sortOrder: Long, now: Long)

    @Query("UPDATE managed_apps SET openCount = openCount + 1, lastOpenedAtMillis = :now, updatedAtMillis = :now WHERE id = :appId AND userId = :userId")
    suspend fun incrementOpenCount(appId: String, userId: String, now: Long)

    @Query("DELETE FROM managed_apps WHERE id = :id AND userId = :userId")
    suspend fun deleteById(id: String, userId: String)

    @Query("DELETE FROM managed_apps WHERE userId = :userId")
    suspend fun deleteAllForUser(userId: String)
}

@Dao
interface SavedBrowserTabDao {
    @Query("SELECT * FROM saved_browser_tabs WHERE userId = :userId ORDER BY sortOrder ASC, updatedAtMillis DESC")
    fun observeTabs(userId: String): Flow<List<SavedBrowserTabEntity>>

    @Query("SELECT * FROM saved_browser_tabs WHERE userId = :userId ORDER BY sortOrder ASC, updatedAtMillis DESC")
    suspend fun getTabsForUser(userId: String): List<SavedBrowserTabEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<SavedBrowserTabEntity>)

    @Query("DELETE FROM saved_browser_tabs WHERE id = :id AND userId = :userId")
    suspend fun deleteById(id: String, userId: String)

    @Query("DELETE FROM saved_browser_tabs WHERE userId = :userId")
    suspend fun deleteAllForUser(userId: String)
}

@Dao
interface UserSettingsDao {
    @Query("SELECT * FROM user_settings WHERE userId = :userId LIMIT 1")
    fun observeSettings(userId: String): Flow<UserSettingsEntity?>

    @Query("SELECT * FROM user_settings WHERE userId = :userId LIMIT 1")
    suspend fun getSettings(userId: String): UserSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(settings: UserSettingsEntity)
}

@Database(
    entities = [
        UserAccountEntity::class,
        AppCategoryEntity::class,
        ManagedAppEntity::class,
        UserSettingsEntity::class,
        SavedBrowserTabEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class CpanelDatabase : RoomDatabase() {
    abstract fun userAccountDao(): UserAccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun managedAppDao(): ManagedAppDao
    abstract fun userSettingsDao(): UserSettingsDao
    abstract fun savedBrowserTabDao(): SavedBrowserTabDao

    companion object {
        @Volatile
        private var INSTANCE: CpanelDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_settings ADD COLUMN adBlockEnabled INTEGER NOT NULL DEFAULT 1")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS saved_browser_tabs (
                        id TEXT NOT NULL PRIMARY KEY,
                        userId TEXT NOT NULL,
                        title TEXT NOT NULL,
                        url TEXT NOT NULL,
                        desktopMode INTEGER NOT NULL DEFAULT 0,
                        sortOrder INTEGER NOT NULL DEFAULT 0,
                        isActive INTEGER NOT NULL DEFAULT 0,
                        updatedAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_saved_browser_tabs_userId ON saved_browser_tabs(userId)")
            }
        }

        fun getInstance(context: Context): CpanelDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CpanelDatabase::class.java,
                    "cpanel_workspace.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
