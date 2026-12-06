package com.example.tabs

import com.example.database.BrowserTabDao
import com.example.database.BrowserTabEntity
import com.example.privacy.ConnectionSecurityState
import com.example.privacy.UrlNavigationPolicy

interface TabPersistenceRepository {
    suspend fun restoreStandardTabs(): List<BrowserTab>
    suspend fun persistStandardTabs(tabs: List<BrowserTab>)
}

/**
 * Persists only standard (non-private) tabs in Room.
 * Private tabs are strictly excluded so private browsing sessions never touch persistent storage.
 */
class RoomTabPersistenceRepository(
    private val browserTabDao: BrowserTabDao,
    private val navigationPolicy: UrlNavigationPolicy
) : TabPersistenceRepository {

    override suspend fun restoreStandardTabs(): List<BrowserTab> {
        val saved = browserTabDao.getAllTabsOnce()
        if (saved.isEmpty()) return emptyList()
        return saved.map { entity ->
            val isHome = entity.isHome || entity.url == UrlNavigationPolicy.HOME_URL
            BrowserTab(
                id = entity.id,
                title = entity.title,
                url = entity.url,
                isHome = isHome,
                isPrivate = false,
                isDesktopMode = entity.isDesktopMode,
                hasLoadedWebPage = !isHome,
                securityState = if (isHome) {
                    ConnectionSecurityState.HOME
                } else {
                    navigationPolicy.securityStateForUrl(
                        url = entity.url,
                        isHome = false,
                        hasSslError = false
                    )
                }
            )
        }
    }

    override suspend fun persistStandardTabs(tabs: List<BrowserTab>) {
        val standardEntities = tabs
            .filterNot { it.isPrivate }
            .mapIndexed { index, tab ->
                BrowserTabEntity(
                    id = tab.id,
                    title = tab.title,
                    url = tab.url,
                    isHome = tab.isHome,
                    isDesktopMode = tab.isDesktopMode,
                    sortOrder = index,
                    updatedAt = System.currentTimeMillis()
                )
            }
        browserTabDao.replaceAll(standardEntities)
    }
}
