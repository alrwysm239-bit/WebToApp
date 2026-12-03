package com.example.data.repository

import android.content.Context
import com.example.data.local.ProjectDao
import com.example.data.local.ProjectEntity
import com.example.data.local.ProjectHistoryEntity
import com.example.data.model.AppExportConfig
import com.example.data.model.AppOrientation
import com.example.data.model.BackButtonBehavior
import com.example.data.model.HostingProvider
import com.example.data.model.ProjectAsset
import com.example.data.model.ProjectSnapshot
import com.example.data.model.ProjectSummary
import com.example.domain.ProjectThumbnailGenerator
import com.example.domain.RestoredZipProject
import com.example.domain.ZipArchiveManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

data class LoadedProject(
    val id: Long,
    val name: String,
    val htmlContent: String,
    val assets: List<ProjectAsset>,
    val appConfig: AppExportConfig,
    val publishedUrl: String?,
    val lastProvider: HostingProvider?,
    val isFavorite: Boolean,
    val updatedAt: Long,
)

class ProjectRepository(
    private val dao: ProjectDao,
    private val context: Context? = null,
) {

    val allProjects: Flow<List<ProjectSummary>> = dao.observeAllProjects().map { entities ->
        entities.map { entity ->
            val assetStats = summarizeAssets(entity.assetsJson)
            val htmlBytes = entity.htmlContent.toByteArray(Charsets.UTF_8).size
            val createdAt = extractCreatedAt(entity.appConfigJson, entity.updatedAt)
            ProjectSummary(
                id = entity.id,
                name = entity.name,
                updatedAt = entity.updatedAt,
                assetCount = assetStats.count,
                htmlLength = entity.htmlContent.length,
                publishedUrl = entity.publishedUrl,
                lastProvider = HostingProvider.fromKey(entity.lastProviderKey),
                isFavorite = entity.isFavorite,
                htmlSizeBytes = htmlBytes,
                thumbnailPath = ProjectThumbnailGenerator.existingThumbnailPath(context, entity.id),
                createdAt = createdAt,
                totalSizeBytes = htmlBytes + assetStats.totalBytes,
                pdfCount = assetStats.pdfCount,
            )
        }
    }

    fun observeHistory(projectId: Long): Flow<List<ProjectSnapshot>> =
        dao.observeHistoryForProject(projectId).map { rows ->
            rows.map { row ->
                ProjectSnapshot(
                    id = row.id,
                    projectId = row.projectId,
                    label = row.label,
                    createdAt = row.createdAt,
                    htmlSizeBytes = row.htmlContent.toByteArray().size,
                )
            }
        }

    suspend fun loadProject(id: Long): LoadedProject? {
        val entity = dao.getProjectById(id) ?: return null
        return entity.toLoadedProject()
    }

    suspend fun saveProject(
        id: Long,
        name: String,
        htmlContent: String,
        assets: List<ProjectAsset>,
        config: AppExportConfig,
        publishedUrl: String?,
        lastProvider: HostingProvider?,
        isFavorite: Boolean,
    ): Long {
        val now = System.currentTimeMillis()
        val existingCreatedAt = if (id > 0L) {
            dao.getProjectById(id)?.let { existing ->
                extractCreatedAt(existing.appConfigJson, existing.updatedAt)
            } ?: now
        } else {
            now
        }
        val configJson = runCatching {
            JSONObject(encodeConfig(config)).apply {
                put("createdAt", existingCreatedAt)
            }.toString()
        }.getOrElse { encodeConfig(config) }
        val entity = ProjectEntity(
            id = id,
            name = name.ifBlank { "WebForge Project" },
            htmlContent = htmlContent,
            assetsJson = encodeAssets(assets),
            appConfigJson = configJson,
            publishedUrl = publishedUrl,
            lastProviderKey = lastProvider?.key,
            isFavorite = isFavorite,
            updatedAt = now,
        )
        return dao.upsertProject(entity)
    }

    suspend fun toggleFavorite(id: Long, favorite: Boolean) {
        dao.setFavorite(id, favorite)
    }

    suspend fun saveSnapshot(
        projectId: Long,
        label: String,
        htmlContent: String,
        assets: List<ProjectAsset>,
    ) {
        if (projectId <= 0L) return
        dao.insertHistory(
            ProjectHistoryEntity(
                projectId = projectId,
                label = label,
                htmlContent = htmlContent,
                assetsJson = encodeAssets(assets),
                createdAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun restoreSnapshot(snapshotId: Long): Pair<String, List<ProjectAsset>>? {
        val row = dao.getSnapshotById(snapshotId) ?: return null
        return row.htmlContent to decodeAssets(row.assetsJson)
    }

    suspend fun getSnapshotEntity(snapshotId: Long): ProjectHistoryEntity? =
        dao.getSnapshotById(snapshotId)

    suspend fun duplicateProject(projectId: Long): Long? {
        val original = dao.getProjectById(projectId) ?: return null
        val copy = original.copy(
            id = 0L,
            name = "${original.name} (Copy)",
            publishedUrl = null,
            isFavorite = false,
            updatedAt = System.currentTimeMillis(),
        )
        return dao.upsertProject(copy)
    }

    suspend fun deleteProject(projectId: Long) {
        dao.deleteHistoryForProject(projectId)
        dao.deleteProjectById(projectId)
        ProjectThumbnailGenerator.deleteThumbnail(context, projectId)
    }

    suspend fun clearAllProjects() {
        dao.deleteAllHistory()
        dao.deleteAllProjects()
        ProjectThumbnailGenerator.clearAllThumbnails(context)
    }

    suspend fun exportBackupJson(): String {
        val all = dao.getAllProjectsOnce()
        val arr = JSONArray()
        all.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("name", p.name)
                    put("htmlContent", p.htmlContent)
                    put("assetsJson", p.assetsJson)
                    put("appConfigJson", p.appConfigJson)
                    put("publishedUrl", p.publishedUrl ?: "")
                    put("lastProviderKey", p.lastProviderKey ?: "")
                    put("isFavorite", p.isFavorite)
                    put("updatedAt", p.updatedAt)
                },
            )
        }
        return JSONObject().apply {
            put("app", "WebForge")
            put("version", 2)
            put("exportedAt", System.currentTimeMillis())
            put("projects", arr)
        }.toString(2)
    }

    suspend fun importBackupJson(jsonText: String): Int {
        val root = JSONObject(jsonText)
        val arr = root.getJSONArray("projects")
        var imported = 0
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val entity = ProjectEntity(
                id = 0L,
                name = obj.getString("name"),
                htmlContent = obj.getString("htmlContent"),
                assetsJson = obj.optString("assetsJson", "[]"),
                appConfigJson = obj.optString("appConfigJson", "{}"),
                publishedUrl = obj.optString("publishedUrl").takeIf { it.isNotEmpty() },
                lastProviderKey = obj.optString("lastProviderKey").takeIf { it.isNotEmpty() },
                isFavorite = obj.optBoolean("isFavorite", false),
                updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
            )
            dao.upsertProject(entity)
            imported++
        }
        return imported
    }

    suspend fun exportBackupZipBytes(): ByteArray {
        val all = dao.getAllProjectsOnce()
        val historyMap = linkedMapOf<Long, List<ProjectHistoryEntity>>()
        all.forEach { p ->
            val snaps = dao.getHistoryForProjectOnce(p.id)
            if (snaps.isNotEmpty()) historyMap[p.id] = snaps
        }
        return ZipArchiveManager.buildMultiProjectBackupZip(
            projects = all,
            historyByProject = historyMap,
            decodeAssetsFn = ::decodeAssets,
        )
    }

    suspend fun importBackupZipBytes(zipBytes: ByteArray): Int {
        val restored = ZipArchiveManager.parseBackupOrProjectZip(zipBytes)
        var imported = 0
        restored.forEach { item ->
            val assetsJson = encodeAssets(item.assets)
            val newId = dao.upsertProject(
                ProjectEntity(
                    id = 0L,
                    name = item.name,
                    htmlContent = item.htmlContent,
                    assetsJson = assetsJson,
                    appConfigJson = item.appConfigJson,
                    publishedUrl = item.publishedUrl,
                    lastProviderKey = item.lastProviderKey,
                    isFavorite = item.isFavorite,
                    updatedAt = item.updatedAt,
                ),
            )
            item.history.forEach { snap ->
                dao.insertHistory(
                    ProjectHistoryEntity(
                        projectId = newId,
                        label = snap.label,
                        htmlContent = snap.htmlContent,
                        assetsJson = snap.assetsJson,
                        createdAt = snap.createdAt,
                    ),
                )
            }
            imported++
        }
        return imported
    }

    suspend fun exportSingleProjectShareZip(projectId: Long): Pair<String, ByteArray>? {
        val entity = dao.getProjectById(projectId) ?: return null
        val assets = decodeAssets(entity.assetsJson)
        val zipBytes = ZipArchiveManager.buildSingleProjectShareZip(
            name = entity.name,
            htmlContent = entity.htmlContent,
            assets = assets,
            assetsJson = entity.assetsJson,
            appConfigJson = entity.appConfigJson,
            publishedUrl = entity.publishedUrl,
        )
        return entity.name to zipBytes
    }

    suspend fun buildShareLinkForProject(projectId: Long): String? {
        val entity = dao.getProjectById(projectId) ?: return null
        return ZipArchiveManager.encodeProjectShareUri(
            name = entity.name,
            htmlContent = entity.htmlContent,
            appConfigJson = entity.appConfigJson,
        )
    }

    suspend fun importSharedProject(restored: RestoredZipProject): Long {
        val assetsJson = encodeAssets(restored.assets)
        return dao.upsertProject(
            ProjectEntity(
                id = 0L,
                name = restored.name,
                htmlContent = restored.htmlContent,
                assetsJson = assetsJson,
                appConfigJson = restored.appConfigJson,
                publishedUrl = restored.publishedUrl,
                lastProviderKey = restored.lastProviderKey,
                isFavorite = restored.isFavorite,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    private fun ProjectEntity.toLoadedProject(): LoadedProject = LoadedProject(
        id = id,
        name = name,
        htmlContent = htmlContent,
        assets = decodeAssets(assetsJson),
        appConfig = decodeConfig(appConfigJson, name),
        publishedUrl = publishedUrl,
        lastProvider = HostingProvider.fromKey(lastProviderKey),
        isFavorite = isFavorite,
        updatedAt = updatedAt,
    )

    internal fun encodeConfig(config: AppExportConfig): String = JSONObject().apply {
        put("appName", config.appName)
        put("packageName", config.packageName)
        put("versionName", config.versionName)
        put("versionCode", config.versionCode)
        put("sourceMode", config.sourceMode.key)
        put("sourceUrl", config.sourceUrl)
        put("themeColorHex", config.themeColorHex)
        put("statusBarColorHex", config.statusBarColorHex)
        put("navBarColorHex", config.navBarColorHex)
        put("orientation", config.orientation.key)
        put("fullscreen", config.fullscreen)
        put("pullToRefresh", config.pullToRefresh)
        put("keepScreenOn", config.keepScreenOn)
        put("enableZoom", config.enableZoom)
        put("desktopMode", config.desktopMode)
        put("showProgressBar", config.showProgressBar)
        put("showFloatingBar", config.showFloatingBar)
        put("openExternalLinksInBrowser", config.openExternalLinksInBrowser)
        put("customUserAgent", config.customUserAgent)
        put("splashEnabled", config.splashEnabled)
        put("splashDurationMs", config.splashDurationMs)
        put("splashTitle", config.splashTitle)
        put("splashSubtitle", config.splashSubtitle)
        put("splashBgColorHex", config.splashBgColorHex)
        put("backButtonBehavior", config.backButtonBehavior.key)
        put("permissions", JSONArray(config.permissions.toList()))
        if (config.customIconBase64 != null) put("customIconBase64", config.customIconBase64)
        put("seoDescription", config.seoDescription)
        put("customDomain", config.customDomain)
        put("twaHost", config.twaHost)
        put("twaSha256", config.twaSha256)
        put("admobAppId", config.admobAppId)
        put("appLockEnabled", config.appLockEnabled)
        put("appLockPassword", config.appLockPassword)
        put("appLockTitle", config.appLockTitle)
        put("adsEnabled", config.adsEnabled)
        put("admobBannerId", config.admobBannerId)
        put("admobInterstitialId", config.admobInterstitialId)
        put("metaAudienceBannerId", config.metaAudienceBannerId)
        put("unityGameId", config.unityGameId)
        put("appLovinSdkKey", config.appLovinSdkKey)
        put("customHtmlAdScript", config.customHtmlAdScript)
        put("adPlacementBottomBanner", config.adPlacementBottomBanner)
        put("blockAdsTrackers", config.blockAdsTrackers)
        put("preventScreenshots", config.preventScreenshots)
        put("bottomNavBarEnabled", config.bottomNavBarEnabled)
        put("exitDialogEnabled", config.exitDialogEnabled)
        put("deepLinkScheme", config.deepLinkScheme)
        put("aboutAppText", config.aboutAppText)
        put("siteSlug", config.siteSlug)
        put("shareImageUrl", config.shareImageUrl)
        put("siteLang", config.siteLang)
        put("siteDir", config.siteDir)
        put("faviconUrl", config.faviconUrl)
        put("biometricLockEnabled", config.biometricLockEnabled)
        put("localNotificationsEnabled", config.localNotificationsEnabled)
        put("shareTargetEnabled", config.shareTargetEnabled)
        put("printPdfEnabled", config.printPdfEnabled)
        put("offlinePageCacheEnabled", config.offlinePageCacheEnabled)
        put("customOfflineHtml", config.customOfflineHtml)
    }.toString()

    private fun decodeConfig(json: String, fallbackName: String): AppExportConfig {
        if (json.isBlank() || json == "{}") return AppExportConfig(appName = fallbackName)
        return runCatching {
            val obj = JSONObject(json)
            val permsArr = obj.optJSONArray("permissions")
            val perms = if (permsArr != null) {
                buildSet {
                    for (i in 0 until permsArr.length()) add(permsArr.getString(i))
                }
            } else {
                setOf("INTERNET", "ACCESS_NETWORK_STATE")
            }
            AppExportConfig(
                appName = obj.optString("appName", fallbackName),
                packageName = obj.optString("packageName", "com.webforge.app"),
                versionName = obj.optString("versionName", "1.0.0"),
                versionCode = obj.optInt("versionCode", 1),
                sourceMode = com.example.data.model.AppSourceMode.fromKey(obj.optString("sourceMode")),
                sourceUrl = obj.optString("sourceUrl", ""),
                themeColorHex = obj.optString("themeColorHex", "#5B3DF5"),
                statusBarColorHex = obj.optString("statusBarColorHex", "#0C0A20"),
                navBarColorHex = obj.optString("navBarColorHex", "#0C0A20"),
                orientation = AppOrientation.fromKey(obj.optString("orientation")),
                fullscreen = obj.optBoolean("fullscreen", false),
                pullToRefresh = obj.optBoolean("pullToRefresh", true),
                keepScreenOn = obj.optBoolean("keepScreenOn", false),
                enableZoom = obj.optBoolean("enableZoom", false),
                desktopMode = obj.optBoolean("desktopMode", false),
                showProgressBar = obj.optBoolean("showProgressBar", true),
                showFloatingBar = obj.optBoolean("showFloatingBar", false),
                openExternalLinksInBrowser = obj.optBoolean("openExternalLinksInBrowser", false),
                customUserAgent = obj.optString("customUserAgent", ""),
                splashEnabled = obj.optBoolean("splashEnabled", true),
                splashDurationMs = obj.optInt("splashDurationMs", 1600),
                splashTitle = obj.optString("splashTitle", ""),
                splashSubtitle = obj.optString("splashSubtitle", ""),
                splashBgColorHex = obj.optString("splashBgColorHex", "#0C0A20"),
                backButtonBehavior = BackButtonBehavior.fromKey(obj.optString("backButtonBehavior")),
                permissions = perms,
                customIconBase64 = if (obj.has("customIconBase64")) obj.getString("customIconBase64") else null,
                seoDescription = obj.optString("seoDescription", "Built with WebForge Studio"),
                customDomain = obj.optString("customDomain", ""),
                twaHost = obj.optString("twaHost", ""),
                twaSha256 = obj.optString("twaSha256", ""),
                siteSlug = obj.optString("siteSlug", ""),
                shareImageUrl = obj.optString("shareImageUrl", ""),
                siteLang = obj.optString("siteLang", ""),
                siteDir = obj.optString("siteDir", ""),
                faviconUrl = obj.optString("faviconUrl", ""),
                ads = com.example.data.model.AppAdsConfig(
                    adsEnabled = obj.optBoolean("adsEnabled", false),
                    admobAppId = obj.optString("admobAppId", ""),
                    admobBannerId = obj.optString("admobBannerId", ""),
                    admobInterstitialId = obj.optString("admobInterstitialId", ""),
                    metaAudienceBannerId = obj.optString("metaAudienceBannerId", ""),
                    unityGameId = obj.optString("unityGameId", ""),
                    appLovinSdkKey = obj.optString("appLovinSdkKey", ""),
                    customHtmlAdScript = obj.optString("customHtmlAdScript", ""),
                    adPlacementBottomBanner = obj.optBoolean("adPlacementBottomBanner", true),
                ),
                webToApp = com.example.data.model.WebToAppExtrasConfig(
                    appLockEnabled = obj.optBoolean("appLockEnabled", false),
                    appLockPassword = obj.optString("appLockPassword", ""),
                    appLockTitle = obj.optString("appLockTitle", ""),
                    blockAdsTrackers = obj.optBoolean("blockAdsTrackers", false),
                    preventScreenshots = obj.optBoolean("preventScreenshots", false),
                    bottomNavBarEnabled = obj.optBoolean("bottomNavBarEnabled", false),
                    exitDialogEnabled = obj.optBoolean("exitDialogEnabled", false),
                    deepLinkScheme = obj.optString("deepLinkScheme", ""),
                    aboutAppText = obj.optString("aboutAppText", ""),
                    biometricLockEnabled = obj.optBoolean("biometricLockEnabled", false),
                    localNotificationsEnabled = obj.optBoolean("localNotificationsEnabled", false),
                    shareTargetEnabled = obj.optBoolean("shareTargetEnabled", false),
                    printPdfEnabled = obj.optBoolean("printPdfEnabled", false),
                    offlinePageCacheEnabled = obj.optBoolean("offlinePageCacheEnabled", false),
                    customOfflineHtml = obj.optString("customOfflineHtml", ""),
                ),
            )
        }.getOrDefault(AppExportConfig(appName = fallbackName))
    }

    private fun encodeAssets(assets: List<ProjectAsset>): String {
        val array = JSONArray()
        assets.forEach { asset ->
            val obj = JSONObject().apply {
                put("path", asset.path)
                put("mimeType", asset.mimeType)
                if (asset.textContent != null) put("text", asset.textContent)
                if (asset.base64Content != null) put("base64", asset.base64Content)
                put("sizeBytes", asset.sizeBytes)
            }
            array.put(obj)
        }
        return array.toString()
    }

    private fun decodeAssets(json: String): List<ProjectAsset> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(json)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        ProjectAsset(
                            path = obj.getString("path"),
                            mimeType = obj.optString("mimeType", "application/octet-stream"),
                            textContent = if (obj.has("text")) obj.getString("text") else null,
                            base64Content = if (obj.has("base64")) obj.getString("base64") else null,
                            sizeBytes = obj.optInt("sizeBytes", 0),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private data class AssetJsonStats(
        val count: Int,
        val totalBytes: Int,
        val pdfCount: Int,
    )

    private fun summarizeAssets(json: String): AssetJsonStats {
        if (json.isBlank()) return AssetJsonStats(0, 0, 0)
        return runCatching {
            val array = JSONArray(json)
            var totalBytes = 0
            var pdfCount = 0
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val size = obj.optInt("sizeBytes", 0).coerceAtLeast(0)
                totalBytes += if (size > 0) size else obj.optString("text", "").length
                val path = obj.optString("path", "")
                val mime = obj.optString("mimeType", "")
                if (path.endsWith(".pdf", ignoreCase = true) || mime.equals("application/pdf", ignoreCase = true)) {
                    pdfCount++
                }
            }
            AssetJsonStats(array.length(), totalBytes, pdfCount)
        }.getOrDefault(AssetJsonStats(0, 0, 0))
    }

    private fun extractCreatedAt(appConfigJson: String, fallback: Long): Long {
        if (appConfigJson.isBlank() || appConfigJson == "{}") return fallback
        return runCatching {
            val v = JSONObject(appConfigJson).optLong("createdAt", 0L)
            if (v > 0L) v else fallback
        }.getOrDefault(fallback)
    }
}
