package com.example.browser

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.bookmarks.BookmarkItem
import com.example.common.ThemeMode
import com.example.design.LocalNarayanColors
import com.example.design.NarayanMonoFamily
import com.example.history.SearchHistoryItem
import com.example.privacy.ConnectionSecurityState
import com.example.privacy.SslErrorDetails
import com.example.privacy.WebPageError
import com.example.search.QuickShortcut
import com.example.search.SearchCategory
import com.example.search.SearchCategoryStrip
import com.example.search.SearchSuggestion
import com.example.search.SearchSuggestionsList
import com.example.tabs.BrowserTab

@Composable
fun BrowserHomeView(
    isPrivate: Boolean,
    selectedCategory: SearchCategory,
    suggestions: List<SearchSuggestion>,
    quickShortcuts: List<QuickShortcut>,
    recentSearches: List<SearchHistoryItem>,
    bookmarks: List<BookmarkItem>,
    themeMode: ThemeMode,
    extractDisplayHost: (String) -> String,
    onSelectCategory: (SearchCategory) -> Unit,
    onSearchInputChange: (String) -> Unit,
    onSelectSuggestion: (SearchSuggestion) -> Unit,
    onSubmitQuery: (String) -> Unit,
    onOpenShortcut: (QuickShortcut) -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenAllBookmarks: () -> Unit,
    onClearRecentSearches: () -> Unit,
    onCycleThemeMode: () -> Unit,
    onOpenSecurityInfo: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (isPrivate) {
        PrivateHomeView(
            selectedCategory = selectedCategory,
            suggestions = suggestions,
            onSelectCategory = onSelectCategory,
            onSearchInputChange = onSearchInputChange,
            onSelectSuggestion = onSelectSuggestion,
            onSubmitQuery = onSubmitQuery,
            modifier = modifier
        )
        return
    }

    val focusManager = LocalFocusManager.current
    val extendedColors = LocalNarayanColors.current
    var searchText by remember { mutableStateOf("") }

    val topGlowBrush = Brush.verticalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.background
        )
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(topGlowBrush),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                val (themeIcon, themeLabel) = when (themeMode) {
                    ThemeMode.SYSTEM -> Icons.Rounded.SettingsBrightness to stringResource(R.string.theme_system)
                    ThemeMode.LIGHT -> Icons.Rounded.LightMode to stringResource(R.string.theme_light)
                    ThemeMode.DARK -> Icons.Rounded.DarkMode to stringResource(R.string.theme_dark)
                }
                Surface(
                    onClick = onCycleThemeMode,
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.testTag("home_theme_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = themeIcon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = themeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Brand Crest & Wordmark
            Surface(
                shape = RoundedCornerShape(24.dp),
                shadowElevation = 6.dp,
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                ),
                modifier = Modifier.size(72.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_narayan_logo),
                    contentDescription = stringResource(R.string.cd_narayan_logo),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = stringResource(R.string.brand_title),
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.brand_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Central Rounded Search / URL Bar
            HomeSearchPill(
                query = searchText,
                placeholder = stringResource(R.string.home_search_cta),
                isPrivate = false,
                onQueryChange = {
                    searchText = it
                    onSearchInputChange(it)
                },
                onSubmit = {
                    val trimmed = searchText.trim()
                    if (trimmed.isNotEmpty()) {
                        focusManager.clearFocus()
                        onSubmitQuery(trimmed)
                    }
                }
            )

            if (searchText.isNotBlank() && suggestions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                SearchSuggestionsList(
                    suggestions = suggestions,
                    onSelectSuggestion = { suggestion ->
                        focusManager.clearFocus()
                        searchText = ""
                        onSelectSuggestion(suggestion)
                    }
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Narayan Search Category Selector
            SearchCategoryStrip(
                selectedCategory = selectedCategory,
                onSelectCategory = onSelectCategory,
                isPrivate = false
            )

            // Recent Searches Strip (standard tabs only)
            if (recentSearches.isNotEmpty()) {
                Spacer(modifier = Modifier.height(22.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.home_recent_searches),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(
                        onClick = onClearRecentSearches,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.testTag("home_clear_searches_button")
                    ) {
                        Text(
                            text = stringResource(R.string.home_clear),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(items = recentSearches.take(8), key = { it.id }) { item ->
                        Surface(
                            onClick = { onSubmitQuery(item.query) },
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.testTag("recent_search_${item.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = item.query,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Saved Bookmarks Strip
            if (bookmarks.isNotEmpty()) {
                Spacer(modifier = Modifier.height(22.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.home_saved_bookmarks),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(
                        onClick = onOpenAllBookmarks,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.testTag("home_see_all_bookmarks_button")
                    ) {
                        Text(
                            text = stringResource(R.string.home_see_all),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(items = bookmarks.take(8), key = { it.id }) { bookmark ->
                        val host = extractDisplayHost(bookmark.url).ifBlank { bookmark.url }
                        Surface(
                            onClick = { onOpenUrl(bookmark.url) },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .width(152.dp)
                                .testTag("home_bookmark_${bookmark.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bookmark,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = bookmark.title,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = host,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Quick Access Shortcuts
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.home_quick_access),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(12.dp))

            val rows = quickShortcuts.chunked(3)
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                rows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rowItems.forEach { shortcut ->
                            QuickShortcutTile(
                                shortcut = shortcut,
                                onClick = { onOpenShortcut(shortcut) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(3 - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Hardened WebView Session Banner
            Surface(
                onClick = onOpenSecurityInfo,
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_privacy_status_card")
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(extendedColors.secureGreen.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = extendedColors.secureGreen,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.home_privacy_banner_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.home_privacy_banner_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivateHomeView(
    selectedCategory: SearchCategory,
    suggestions: List<SearchSuggestion>,
    onSelectCategory: (SearchCategory) -> Unit,
    onSearchInputChange: (String) -> Unit,
    onSelectSuggestion: (SearchSuggestion) -> Unit,
    onSubmitQuery: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalNarayanColors.current
    val focusManager = LocalFocusManager.current
    var searchText by remember { mutableStateOf("") }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(extendedColors.privateSurface)
            .testTag("private_home_view"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 580.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(extendedColors.privateAccent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = extendedColors.privateAccent,
                    modifier = Modifier.size(36.dp)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = stringResource(R.string.private_home_title),
                style = MaterialTheme.typography.headlineMedium,
                color = extendedColors.privateOnSurface
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.private_home_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = extendedColors.privateOnSurface.copy(alpha = 0.8f),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(28.dp))

            HomeSearchPill(
                query = searchText,
                placeholder = stringResource(R.string.home_private_search_cta),
                isPrivate = true,
                onQueryChange = {
                    searchText = it
                    onSearchInputChange(it)
                },
                onSubmit = {
                    val trimmed = searchText.trim()
                    if (trimmed.isNotEmpty()) {
                        focusManager.clearFocus()
                        onSubmitQuery(trimmed)
                    }
                }
            )

            if (searchText.isNotBlank() && suggestions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                SearchSuggestionsList(
                    suggestions = suggestions,
                    onSelectSuggestion = { suggestion ->
                        focusManager.clearFocus()
                        searchText = ""
                        onSelectSuggestion(suggestion)
                    }
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            SearchCategoryStrip(
                selectedCategory = selectedCategory,
                onSelectCategory = onSelectCategory,
                isPrivate = true
            )

            Spacer(modifier = Modifier.height(24.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = extendedColors.privateAccent.copy(alpha = 0.1f),
                border = BorderStroke(1.dp, extendedColors.privateAccent.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.private_home_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = extendedColors.privateOnSurface.copy(alpha = 0.78f),
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
    }
}

@Composable
private fun HomeSearchPill(
    query: String,
    placeholder: String,
    isPrivate: Boolean,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit
) {
    val extendedColors = LocalNarayanColors.current
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = if (isPrivate) {
            extendedColors.privateAccent.copy(alpha = 0.14f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        shadowElevation = if (isPrivate) 0.dp else 3.dp,
        border = BorderStroke(
            1.dp,
            if (isPrivate) {
                extendedColors.privateAccent.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 18.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = if (isPrivate) extendedColors.privateAccent else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (isPrivate) {
                            extendedColors.privateOnSurface.copy(alpha = 0.65f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = if (isPrivate) extendedColors.privateOnSurface else MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(
                        if (isPrivate) extendedColors.privateAccent else MaterialTheme.colorScheme.primary
                    ),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Search
                    ),
                    keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_search_input")
                )
            }

            Surface(
                onClick = onSubmit,
                shape = CircleShape,
                color = if (isPrivate) extendedColors.privateAccent else MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("home_search_submit_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = placeholder,
                        tint = if (isPrivate) extendedColors.privateSurface else MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickShortcutTile(
    shortcut: QuickShortcut,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.testTag("shortcut_${shortcut.id}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = shortcut.badgeLetter,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = shortcut.label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = shortcut.domain,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun PageErrorOverlay(
    error: WebPageError,
    onRetry: () -> Unit,
    onGoHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalNarayanColors.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(
                        if (error.isBlockedScheme) {
                            extendedColors.dangerRed.copy(alpha = 0.14f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (error.isBlockedScheme) {
                        Icons.Rounded.GppBad
                    } else {
                        Icons.Rounded.CloudOff
                    },
                    contentDescription = null,
                    tint = if (error.isBlockedScheme) {
                        extendedColors.dangerRed
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.size(32.dp)
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = stringResource(
                    if (error.isBlockedScheme) {
                        R.string.error_scheme_blocked_title
                    } else {
                        R.string.error_page_title
                    }
                ),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (error.isBlockedScheme) {
                    stringResource(R.string.error_scheme_blocked_desc)
                } else {
                    error.description
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (error.url.isNotBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = error.url,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = NarayanMonoFamily
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = onGoHome,
                    modifier = Modifier.testTag("error_go_home_button")
                ) {
                    Text(stringResource(R.string.action_go_home))
                }
                if (!error.isBlockedScheme) {
                    Button(
                        onClick = onRetry,
                        modifier = Modifier.testTag("error_retry_button")
                    ) {
                        Text(stringResource(R.string.action_retry))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecurityInfoBottomSheet(
    activeTab: BrowserTab,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val extendedColors = LocalNarayanColors.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
        ) {
            Text(
                text = stringResource(R.string.security_sheet_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(16.dp))

            val (icon, tint, titleRes, descRes) = when (activeTab.securityState) {
                ConnectionSecurityState.SECURE_HTTPS -> SecurityPresentation(
                    Icons.Rounded.Lock,
                    extendedColors.secureGreen,
                    R.string.security_https_title,
                    R.string.security_https_desc
                )
                ConnectionSecurityState.INSECURE_HTTP -> SecurityPresentation(
                    Icons.Rounded.LockOpen,
                    extendedColors.warningAmber,
                    R.string.security_http_title,
                    R.string.security_http_desc
                )
                ConnectionSecurityState.SSL_ERROR -> SecurityPresentation(
                    Icons.Rounded.GppBad,
                    extendedColors.dangerRed,
                    R.string.security_ssl_error_title,
                    R.string.security_ssl_error_desc
                )
                ConnectionSecurityState.HOME -> SecurityPresentation(
                    if (activeTab.isPrivate) Icons.Rounded.Shield else Icons.Rounded.Explore,
                    if (activeTab.isPrivate) extendedColors.privateAccent else MaterialTheme.colorScheme.primary,
                    if (activeTab.isPrivate) R.string.private_home_title else R.string.security_home_title,
                    if (activeTab.isPrivate) R.string.private_home_subtitle else R.string.security_home_desc
                )
            }

            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(24.dp)
                )
                Column {
                    Text(
                        text = stringResource(titleRes),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(descRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!activeTab.isHome) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = activeTab.url,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = NarayanMonoFamily
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))

            Text(
                text = stringResource(R.string.security_protections_header),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(10.dp))

            val protections = buildList {
                if (activeTab.isPrivate) {
                    add(R.string.security_protection_private)
                }
                add(R.string.security_protection_tls)
                add(R.string.security_protection_file_access)
                add(R.string.security_protection_js)
                add(R.string.security_protection_safe_browsing)
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                protections.forEach { resId ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = extendedColors.secureGreen,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(resId),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            FilledTonalButton(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("security_sheet_close_button")
            ) {
                Text(stringResource(R.string.action_close))
            }
        }
    }
}

private data class SecurityPresentation(
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val tint: androidx.compose.ui.graphics.Color,
    val titleRes: Int,
    val descRes: Int
)

@Composable
fun SslErrorAlertDialog(
    error: SslErrorDetails,
    onReturnSafe: () -> Unit
) {
    val extendedColors = LocalNarayanColors.current
    AlertDialog(
        onDismissRequest = onReturnSafe,
        icon = {
            Icon(
                imageVector = Icons.Rounded.GppBad,
                contentDescription = null,
                tint = extendedColors.dangerRed,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(text = stringResource(R.string.security_ssl_error_title))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.security_ssl_error_desc),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = error.reason,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (error.url.isNotBlank()) {
                    Text(
                        text = error.url,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = NarayanMonoFamily
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onReturnSafe,
                modifier = Modifier.testTag("ssl_back_to_safety_button")
            ) {
                Text(stringResource(R.string.action_back_to_safety))
            }
        }
    )
}
