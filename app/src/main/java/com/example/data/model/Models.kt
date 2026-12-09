package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AccentPreset(val label: String, val previewHex: String) {
    ORANGE("Solar Orange", "#FF5E0E"),
    PURPLE("Royal Violet", "#9333EA"),
    BLUE("Cyber Blue", "#2563EB"),
    EMERALD("Matrix Green", "#10B981");

    companion object {
        fun fromRaw(raw: String?): AccentPreset =
            entries.firstOrNull { it.name == raw } ?: ORANGE
    }
}

enum class LayoutMode(val label: String) {
    LIST("List"),
    GRID("Grid");

    companion object {
        fun fromRaw(raw: String?): LayoutMode =
            entries.firstOrNull { it.name == raw } ?: LIST
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String? = null,
    val email: String? = null,
    val photoUrl: String? = null,
    val seeded: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AppCategory(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val slug: String = "",
    val colorHex: String = "#10B981",
    val iconKey: String = "folder",
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ManagedApp(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val url: String = "",
    val categoryId: String = "",
    val categoryName: String = "",
    val iconUrl: String? = null,
    val localIconPath: String? = null,
    val iconKey: String = "globe",
    val accentHex: String = "#FF5E0E",
    val description: String? = null,
    val pinnedQuickAccess: Boolean = false,
    val sortOrder: Long = 0L,
    val openCount: Long = 0L,
    val lastOpenedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UserSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val darkModeEnabled: Boolean = true,
    val accentPreset: String = AccentPreset.ORANGE.name,
    val layoutMode: String = LayoutMode.LIST.name,
    val defaultHomeUrl: String = DEFAULT_MAIN_DOMAIN,
    val javascriptEnabled: Boolean = true,
    val domStorageEnabled: Boolean = true,
    val desktopModeEnabled: Boolean = false,
    val blockPopupsEnabled: Boolean = true,
    val httpsOnlyEnabled: Boolean = false,
    val safeBrowsingEnabled: Boolean = true,
    val autoReloadEnabled: Boolean = true,
    val fullScreenBrowserDefault: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun resolvedAccent(): AccentPreset = AccentPreset.fromRaw(accentPreset)
    fun resolvedLayout(): LayoutMode = LayoutMode.fromRaw(layoutMode)

    companion object {
        const val DEFAULT_MAIN_DOMAIN = "https://salam864.shop/"
        const val DOC_ID = "preferences"
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class StarterCategorySeed(
    val docId: String,
    val name: String,
    val slug: String,
    val colorHex: String,
    val iconKey: String,
    val sortOrder: Long
)

data class StarterAppSeed(
    val docId: String,
    val name: String,
    val url: String,
    val categoryId: String,
    val categoryName: String,
    val iconKey: String,
    val accentHex: String,
    val description: String,
    val pinnedQuickAccess: Boolean,
    val sortOrder: Long
)

object StarterCatalog {
    val categories = listOf(
        StarterCategorySeed("cat_domain", "Domain", "domain", "#10B981", "domain", 0L),
        StarterCategorySeed("cat_hosting", "Hosting", "hosting", "#0EA5E9", "hosting", 1L),
        StarterCategorySeed("cat_social", "Social", "social", "#A855F7", "social", 2L),
        StarterCategorySeed("cat_email", "Email", "email", "#F59E0B", "email", 3L),
        StarterCategorySeed("cat_server", "Server", "server", "#6366F1", "server", 4L),
    )

    val apps = listOf(
        StarterAppSeed(
            docId = "app_my_domain",
            name = "My Domain",
            url = "https://salam864.shop/",
            categoryId = "cat_domain",
            categoryName = "Domain",
            iconKey = "globe",
            accentHex = "#0EA5E9",
            description = "Primary storefront and portal for salam864.shop.",
            pinnedQuickAccess = true,
            sortOrder = 0L
        ),
        StarterAppSeed(
            docId = "app_namecheap",
            name = "Namecheap",
            url = "https://www.namecheap.com/",
            categoryId = "cat_domain",
            categoryName = "Domain",
            iconKey = "namecheap",
            accentHex = "#F95700",
            description = "Register domains, renew DNS records, SSL certificates, and WHOIS privacy.",
            pinnedQuickAccess = true,
            sortOrder = 1L
        ),
        StarterAppSeed(
            docId = "app_web_hosting",
            name = "Web Hosting",
            url = "https://cpanel.salam864.shop/",
            categoryId = "cat_hosting",
            categoryName = "Hosting",
            iconKey = "hosting",
            accentHex = "#2563EB",
            description = "Direct cPanel hosting dashboard for salam864.shop files, databases, and SSL.",
            pinnedQuickAccess = true,
            sortOrder = 2L
        ),
        StarterAppSeed(
            docId = "app_cpanel_whm",
            name = "cPanel WHM",
            url = "https://salam864.shop:2083/",
            categoryId = "cat_hosting",
            categoryName = "Hosting",
            iconKey = "cpanel",
            accentHex = "#FF6C2C",
            description = "Secure port 2083 web host manager and server control endpoint.",
            pinnedQuickAccess = false,
            sortOrder = 3L
        ),
        StarterAppSeed(
            docId = "app_cloudflare",
            name = "Cloudflare DNS",
            url = "https://dash.cloudflare.com/",
            categoryId = "cat_domain",
            categoryName = "Domain",
            iconKey = "cloudflare",
            accentHex = "#F48120",
            description = "Global CDN, DNS routing, firewall rules, and DDoS mitigation.",
            pinnedQuickAccess = false,
            sortOrder = 4L
        ),
        StarterAppSeed(
            docId = "app_hostinger",
            name = "Hosting Panel",
            url = "https://hpanel.hostinger.com/",
            categoryId = "cat_hosting",
            categoryName = "Hosting",
            iconKey = "server",
            accentHex = "#673DE6",
            description = "Cloud hosting dashboard for deployments, backups, and resource monitor.",
            pinnedQuickAccess = false,
            sortOrder = 5L
        ),
        StarterAppSeed(
            docId = "app_facebook",
            name = "Facebook",
            url = "https://www.facebook.com/",
            categoryId = "cat_social",
            categoryName = "Social",
            iconKey = "facebook",
            accentHex = "#1877F2",
            description = "Manage pages, messages, and social campaigns inside Cpanel.",
            pinnedQuickAccess = false,
            sortOrder = 6L
        ),
        StarterAppSeed(
            docId = "app_youtube",
            name = "YouTube",
            url = "https://www.youtube.com/",
            categoryId = "cat_social",
            categoryName = "Social",
            iconKey = "youtube",
            accentHex = "#EF4444",
            description = "Watch channels, studio analytics, and tutorials in-app.",
            pinnedQuickAccess = false,
            sortOrder = 7L
        ),
        StarterAppSeed(
            docId = "app_gmail",
            name = "Gmail",
            url = "https://mail.google.com/",
            categoryId = "cat_email",
            categoryName = "Email",
            iconKey = "gmail",
            accentHex = "#EA4335",
            description = "Check inbox and business correspondence securely.",
            pinnedQuickAccess = false,
            sortOrder = 8L
        ),
        StarterAppSeed(
            docId = "app_whatsapp",
            name = "WhatsApp",
            url = "https://wa.me/",
            categoryId = "cat_social",
            categoryName = "Social",
            iconKey = "whatsapp",
            accentHex = "#22C55E",
            description = "Quick access to WhatsApp direct links and customer chat.",
            pinnedQuickAccess = false,
            sortOrder = 9L
        ),
        StarterAppSeed(
            docId = "app_webmail",
            name = "Domain Webmail",
            url = "https://webmail.salam864.shop/",
            categoryId = "cat_email",
            categoryName = "Email",
            iconKey = "mail",
            accentHex = "#06B6D4",
            description = "Roundcube and business email accounts hosted on salam864.shop.",
            pinnedQuickAccess = false,
            sortOrder = 10L
        ),
        StarterAppSeed(
            docId = "app_github",
            name = "GitHub",
            url = "https://github.com/",
            categoryId = "cat_server",
            categoryName = "Server",
            iconKey = "github",
            accentHex = "#475569",
            description = "Source repositories, Actions workflows, and APK releases.",
            pinnedQuickAccess = false,
            sortOrder = 11L
        ),
    )

    val availableColorHexes = listOf(
        "#FF5E0E", "#0EA5E9", "#2563EB", "#10B981",
        "#A855F7", "#6366F1", "#F59E0B", "#EF4444",
        "#EC4899", "#06B6D4", "#22C55E", "#475569"
    )

    val availableIconKeys = listOf(
        "globe", "namecheap", "hosting", "cpanel",
        "cloudflare", "server", "database", "terminal",
        "shield", "mail", "gmail", "facebook",
        "youtube", "whatsapp", "github", "store",
        "analytics", "code", "cloud", "link", "folder"
    )
}
