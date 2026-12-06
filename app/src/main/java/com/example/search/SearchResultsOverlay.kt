package com.example.search

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.AiAnswerHeroCard
import com.example.ai.AiSourceCard

@Composable
fun SearchResultsOverlay(
    query: String,
    selectedCategory: SearchCategory,
    searchResult: SearchUiResult,
    suggestions: List<SearchSuggestion>,
    bookmarkedUrls: Set<String>,
    fallbackProvider: FallbackSearchProvider,
    onQueryInputChange: (String) -> Unit,
    onSubmitSearch: (String) -> Unit,
    onSelectSuggestion: (SearchSuggestion) -> Unit,
    onSelectCategory: (SearchCategory) -> Unit,
    onOpenResult: (SearchResultItem) -> Unit,
    onOpenResultInNewTab: (SearchResultItem) -> Unit,
    onOpenVerifiedUrl: (String) -> Unit,
    onDownloadResult: (SearchResultItem) -> Unit,
    onToggleBookmark: (SearchResultItem) -> Unit,
    onCopyAiAnswer: (String) -> Unit,
    onAskAiFollowUp: (String) -> Unit,
    onLoadMore: () -> Unit,
    onOpenFallbackSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    var editableQuery by remember { mutableStateOf(query) }
    var showSuggestions by remember { mutableStateOf(false) }
    var previewImageItem by remember { mutableStateOf<SearchResultItem?>(null) }

    BackHandler {
        if (previewImageItem != null) {
            previewImageItem = null
        } else {
            onDismiss()
        }
    }

    LaunchedEffect(query) {
        editableQuery = query
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("search_results_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("search_results_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back)
                            )
                        }

                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            shape = RoundedCornerShape(23.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(modifier = Modifier.weight(1f)) {
                                    if (editableQuery.isEmpty()) {
                                        Text(
                                            text = stringResource(R.string.search_narayan_placeholder),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    BasicTextField(
                                        value = editableQuery,
                                        onValueChange = {
                                            editableQuery = it
                                            showSuggestions = it.isNotBlank()
                                            onQueryInputChange(it)
                                        },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                        keyboardActions = KeyboardActions(
                                            onSearch = {
                                                val trimmed = editableQuery.trim()
                                                if (trimmed.isNotEmpty()) {
                                                    showSuggestions = false
                                                    focusManager.clearFocus()
                                                    onSubmitSearch(trimmed)
                                                }
                                            }
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("search_results_input")
                                    )
                                }
                                if (editableQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            editableQuery = ""
                                            showSuggestions = false
                                            onQueryInputChange("")
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.cd_clear_address),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("search_results_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = stringResource(R.string.menu_settings)
                            )
                        }
                    }

                    SearchCategoryStrip(
                        selectedCategory = selectedCategory,
                        onSelectCategory = {
                            showSuggestions = false
                            previewImageItem = null
                            onSelectCategory(it)
                        },
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
        ) {
            when (searchResult) {
                SearchUiResult.Idle -> Unit

                is SearchUiResult.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(modifier = Modifier.size(36.dp))
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = stringResource(
                                    R.string.search_loading_category,
                                    searchResult.category.label
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                is SearchUiResult.ServerNotConfigured -> {
                    BackendFallbackStateCard(
                        icon = Icons.Rounded.Dns,
                        title = stringResource(R.string.search_server_not_configured_title),
                        description = stringResource(R.string.search_server_not_configured_desc),
                        fallbackProviderName = fallbackProvider.displayName,
                        showRetry = false,
                        onOpenFallback = onOpenFallbackSearch,
                        onConfigureServer = onOpenSettings,
                        onRetry = onRetry
                    )
                }

                is SearchUiResult.Error -> {
                    BackendFallbackStateCard(
                        icon = Icons.Rounded.CloudOff,
                        title = stringResource(R.string.search_backend_error_title),
                        description = searchResult.reason,
                        fallbackProviderName = fallbackProvider.displayName,
                        showRetry = true,
                        onOpenFallback = onOpenFallbackSearch,
                        onConfigureServer = onOpenSettings,
                        onRetry = onRetry
                    )
                }

                is SearchUiResult.Success -> {
                    val hasAiContent = searchResult.aiPayload != null || !searchResult.aiSummary.isNullOrBlank()
                    if (searchResult.items.isEmpty() && !hasAiContent) {
                        BackendFallbackStateCard(
                            icon = Icons.Rounded.Search,
                            title = stringResource(R.string.search_no_results_title),
                            description = stringResource(
                                R.string.search_no_results_desc,
                                searchResult.query,
                                searchResult.category.label
                            ),
                            fallbackProviderName = fallbackProvider.displayName,
                            showRetry = false,
                            onOpenFallback = onOpenFallbackSearch,
                            onConfigureServer = onOpenSettings,
                            onRetry = onRetry
                        )
                    } else {
                        SearchSuccessContent(
                            result = searchResult,
                            bookmarkedUrls = bookmarkedUrls,
                            fallbackProvider = fallbackProvider,
                            onOpenResult = onOpenResult,
                            onOpenResultInNewTab = onOpenResultInNewTab,
                            onOpenVerifiedUrl = onOpenVerifiedUrl,
                            onSelectImageForPreview = { previewImageItem = it },
                            onDownloadResult = onDownloadResult,
                            onToggleBookmark = onToggleBookmark,
                            onCopyAiAnswer = onCopyAiAnswer,
                            onAskAiFollowUp = onAskAiFollowUp,
                            onLoadMore = onLoadMore,
                            onOpenFallbackSearch = onOpenFallbackSearch
                        )
                    }
                }
            }

            if (showSuggestions && suggestions.isNotEmpty()) {
                SearchSuggestionsList(
                    suggestions = suggestions,
                    onSelectSuggestion = {
                        showSuggestions = false
                        focusManager.clearFocus()
                        onSelectSuggestion(it)
                    },
                    modifier = Modifier
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .align(Alignment.TopCenter)
                )
            }
        }
    }

    val preview = previewImageItem
    if (preview != null) {
        ImageResultLightboxDialog(
            item = preview,
            isBookmarked = bookmarkedUrls.contains(preview.url),
            onOpenSource = {
                previewImageItem = null
                onOpenResult(preview)
            },
            onOpenInNewTab = {
                previewImageItem = null
                onOpenResultInNewTab(preview)
            },
            onDownloadImage = {
                previewImageItem = null
                onDownloadResult(preview)
            },
            onToggleBookmark = { onToggleBookmark(preview) },
            onDismiss = { previewImageItem = null }
        )
    }
}

@Composable
private fun SearchSuccessContent(
    result: SearchUiResult.Success,
    bookmarkedUrls: Set<String>,
    fallbackProvider: FallbackSearchProvider,
    onOpenResult: (SearchResultItem) -> Unit,
    onOpenResultInNewTab: (SearchResultItem) -> Unit,
    onOpenVerifiedUrl: (String) -> Unit,
    onSelectImageForPreview: (SearchResultItem) -> Unit,
    onDownloadResult: (SearchResultItem) -> Unit,
    onToggleBookmark: (SearchResultItem) -> Unit,
    onCopyAiAnswer: (String) -> Unit,
    onAskAiFollowUp: (String) -> Unit,
    onLoadMore: () -> Unit,
    onOpenFallbackSearch: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("search_results_list_${result.category.apiSegment}")
    ) {
        item(key = "meta") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(
                        R.string.search_results_meta,
                        result.totalResults,
                        result.elapsedMs
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FilledTonalButton(
                    onClick = onOpenFallbackSearch,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("search_open_fallback_inline")
                ) {
                    Text(
                        text = fallbackProvider.displayName,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }

        val aiPayload = result.aiPayload
        if (aiPayload != null) {
            item(key = "ai_hero") {
                AiAnswerHeroCard(
                    payload = aiPayload,
                    elapsedMs = result.elapsedMs,
                    onCopyAnswer = onCopyAiAnswer,
                    onOpenCitationUrl = onOpenVerifiedUrl,
                    onFollowUpClick = onAskAiFollowUp
                )
            }
        }

        when (result.category) {
            SearchCategory.AI -> {
                if (result.items.isNotEmpty()) {
                    item(key = "ai_sources_header") {
                        Text(
                            text = stringResource(R.string.ai_related_sources_header),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    itemsIndexed(items = result.items, key = { _, item -> item.id }) { idx, item ->
                        AiSourceCard(
                            index = idx + 1,
                            item = item,
                            isBookmarked = bookmarkedUrls.contains(item.url),
                            onOpen = { onOpenResult(item) },
                            onOpenInNewTab = { onOpenResultInNewTab(item) },
                            onToggleBookmark = { onToggleBookmark(item) }
                        )
                    }
                }
            }

            SearchCategory.IMAGES -> {
                item(key = "images_grid") {
                    ImageSearchGridBlock(
                        items = result.items,
                        onSelectImage = onSelectImageForPreview
                    )
                }
            }

            SearchCategory.PDFS -> {
                itemsIndexed(items = result.items, key = { _, item -> item.id }) { _, item ->
                    PdfSearchResultCard(
                        item = item,
                        isBookmarked = bookmarkedUrls.contains(item.url),
                        onOpen = { onOpenResult(item) },
                        onDownload = { onDownloadResult(item) },
                        onOpenInNewTab = { onOpenResultInNewTab(item) },
                        onToggleBookmark = { onToggleBookmark(item) }
                    )
                }
            }

            SearchCategory.NEWS -> {
                itemsIndexed(items = result.items, key = { _, item -> item.id }) { index, item ->
                    NewsSearchResultCard(
                        item = item,
                        isHero = index == 0,
                        isBookmarked = bookmarkedUrls.contains(item.url),
                        onOpen = { onOpenResult(item) },
                        onOpenInNewTab = { onOpenResultInNewTab(item) },
                        onToggleBookmark = { onToggleBookmark(item) }
                    )
                }
            }

            SearchCategory.VIDEOS -> {
                itemsIndexed(items = result.items, key = { _, item -> item.id }) { _, item ->
                    VideoSearchResultCard(
                        item = item,
                        isBookmarked = bookmarkedUrls.contains(item.url),
                        onOpen = { onOpenResult(item) },
                        onOpenInNewTab = { onOpenResultInNewTab(item) },
                        onToggleBookmark = { onToggleBookmark(item) }
                    )
                }
            }

            SearchCategory.WEB -> {
                itemsIndexed(items = result.items, key = { _, item -> item.id }) { _, item ->
                    WebSearchResultCard(
                        item = item,
                        isBookmarked = bookmarkedUrls.contains(item.url),
                        onOpen = { onOpenResult(item) },
                        onOpenInNewTab = { onOpenResultInNewTab(item) },
                        onToggleBookmark = { onToggleBookmark(item) }
                    )
                }
            }
        }

        if (result.hasMore || result.isLoadingMore) {
            item(key = "load_more") {
                LoadMoreResultsFooter(
                    isLoadingMore = result.isLoadingMore,
                    onLoadMore = onLoadMore
                )
            }
        }
    }
}

@Composable
private fun BackendFallbackStateCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    fallbackProviderName: String,
    showRetry: Boolean,
    onOpenFallback: () -> Unit,
    onConfigureServer: () -> Unit,
    onRetry: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.widthIn(max = 460.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(22.dp))

                Button(
                    onClick = onOpenFallback,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_fallback_provider_button")
                ) {
                    Text(
                        stringResource(
                            R.string.search_open_on_fallback,
                            fallbackProviderName
                        )
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onConfigureServer,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("search_configure_server_button")
                    ) {
                        Text(stringResource(R.string.search_configure_server))
                    }
                    if (showRetry) {
                        FilledTonalButton(
                            onClick = onRetry,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("search_retry_button")
                        ) {
                            Text(stringResource(R.string.action_retry))
                        }
                    }
                }
            }
        }
    }
}
