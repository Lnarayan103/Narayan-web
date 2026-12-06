package com.example.browser

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.common.ThemeMode
import com.example.design.LocalNarayanColors
import com.example.design.NarayanMonoFamily
import com.example.privacy.ConnectionSecurityState
import com.example.search.SearchSuggestion
import com.example.search.SearchSuggestionsList
import com.example.tabs.BrowserTab
import com.example.tabs.FindInPageState

@Composable
fun AddressBarHeader(
    activeTab: BrowserTab,
    displayHost: String,
    isBookmarked: Boolean,
    suggestions: List<SearchSuggestion>,
    onInputChanged: (String) -> Unit,
    onSelectSuggestion: (SearchSuggestion) -> Unit,
    onClearSuggestions: () -> Unit,
    onSubmitUrl: (String) -> Unit,
    onReloadOrStop: () -> Unit,
    onToggleBookmark: () -> Unit,
    onSecurityIconClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val extendedColors = LocalNarayanColors.current
    val isPrivate = activeTab.isPrivate

    var isFocused by remember { mutableStateOf(false) }
    val unfocusedText = if (activeTab.isHome) "" else displayHost.ifBlank { activeTab.url }
    var fieldValue by remember(activeTab.id) {
        mutableStateOf(TextFieldValue(unfocusedText))
    }

    LaunchedEffect(activeTab.id, activeTab.url, activeTab.isHome, isFocused) {
        if (!isFocused) {
            fieldValue = TextFieldValue(unfocusedText)
        }
    }

    val barContainerColor = if (isPrivate) {
        extendedColors.privateSurface
    } else {
        MaterialTheme.colorScheme.surface
    }
    val pillContainerColor = if (isPrivate) {
        extendedColors.privateAccent.copy(alpha = 0.14f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val pillTextColor = if (isPrivate) {
        extendedColors.privateOnSurface
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val pillHintColor = if (isPrivate) {
        extendedColors.privateOnSurface.copy(alpha = 0.65f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = barContainerColor,
        tonalElevation = 2.dp
    ) {
        Column(modifier = Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(24.dp),
                    color = pillContainerColor,
                    border = BorderStroke(
                        width = if (isFocused) 1.5.dp else 1.dp,
                        color = when {
                            isFocused && isPrivate -> extendedColors.privateAccent
                            isFocused -> MaterialTheme.colorScheme.primary
                            isPrivate -> extendedColors.privateAccent.copy(alpha = 0.35f)
                            else -> MaterialTheme.colorScheme.outlineVariant
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val (securityIcon, securityTint) = when {
                            isPrivate && activeTab.isHome ->
                                Icons.Rounded.Shield to extendedColors.privateAccent
                            activeTab.securityState == ConnectionSecurityState.SECURE_HTTPS ->
                                Icons.Rounded.Lock to extendedColors.secureGreen
                            activeTab.securityState == ConnectionSecurityState.INSECURE_HTTP ->
                                Icons.Rounded.LockOpen to extendedColors.warningAmber
                            activeTab.securityState == ConnectionSecurityState.SSL_ERROR ->
                                Icons.Rounded.GppBad to extendedColors.dangerRed
                            else -> Icons.Rounded.Explore to MaterialTheme.colorScheme.primary
                        }

                        IconButton(
                            onClick = onSecurityIconClick,
                            modifier = Modifier.testTag("security_status_button")
                        ) {
                            Icon(
                                imageVector = securityIcon,
                                contentDescription = stringResource(R.string.cd_security_status),
                                tint = securityTint,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        if (isPrivate && !isFocused) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = extendedColors.privateAccent.copy(alpha = 0.22f),
                                modifier = Modifier.padding(end = 6.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.private_badge_label),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = extendedColors.privateAccent,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (fieldValue.text.isEmpty()) {
                                Text(
                                    text = stringResource(
                                        if (isPrivate) {
                                            R.string.address_bar_private_placeholder
                                        } else {
                                            R.string.address_bar_placeholder
                                        }
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = pillHintColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            BasicTextField(
                                value = fieldValue,
                                onValueChange = {
                                    fieldValue = it
                                    if (isFocused) {
                                        onInputChanged(it.text)
                                    }
                                },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = pillTextColor,
                                    fontFamily = if (!activeTab.isHome) NarayanMonoFamily else MaterialTheme.typography.bodyMedium.fontFamily
                                ),
                                cursorBrush = SolidColor(
                                    if (isPrivate) extendedColors.privateAccent else MaterialTheme.colorScheme.primary
                                ),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Uri,
                                    imeAction = ImeAction.Go
                                ),
                                keyboardActions = KeyboardActions(
                                    onGo = {
                                        val input = fieldValue.text
                                        focusManager.clearFocus()
                                        onClearSuggestions()
                                        onSubmitUrl(input)
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("address_bar_input")
                                    .onFocusChanged { state ->
                                        if (state.isFocused && !isFocused) {
                                            isFocused = true
                                            val editText = if (activeTab.isHome) "" else activeTab.url
                                            fieldValue = TextFieldValue(
                                                text = editText,
                                                selection = TextRange(0, editText.length)
                                            )
                                        } else if (!state.isFocused && isFocused) {
                                            isFocused = false
                                            onClearSuggestions()
                                        }
                                    }
                            )
                        }

                        if (isFocused && fieldValue.text.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    fieldValue = TextFieldValue("")
                                    onClearSuggestions()
                                },
                                modifier = Modifier.testTag("clear_address_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_clear_address),
                                    tint = pillHintColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else if (!activeTab.isHome) {
                            IconButton(
                                onClick = onToggleBookmark,
                                modifier = Modifier.testTag("address_bookmark_button")
                            ) {
                                Icon(
                                    imageVector = if (isBookmarked) {
                                        Icons.Rounded.Bookmark
                                    } else {
                                        Icons.Rounded.BookmarkBorder
                                    },
                                    contentDescription = stringResource(
                                        if (isBookmarked) R.string.cd_remove_bookmark else R.string.cd_bookmark_page
                                    ),
                                    tint = if (isBookmarked) {
                                        MaterialTheme.colorScheme.tertiary
                                    } else {
                                        pillHintColor
                                    },
                                    modifier = Modifier.size(19.dp)
                                )
                            }

                            IconButton(
                                onClick = onReloadOrStop,
                                modifier = Modifier.testTag("reload_stop_button")
                            ) {
                                Icon(
                                    imageVector = if (activeTab.isLoading) {
                                        Icons.Rounded.Close
                                    } else {
                                        Icons.Rounded.Refresh
                                    },
                                    contentDescription = stringResource(
                                        if (activeTab.isLoading) R.string.cd_stop_loading else R.string.cd_reload
                                    ),
                                    tint = pillHintColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Smooth page loading progress bar along the bottom edge of the chrome
            val showProgress = activeTab.isLoading && activeTab.progress in 1..99
            val animatedProgress by animateFloatAsState(
                targetValue = (activeTab.progress.coerceIn(0, 100)) / 100f,
                label = "page_load_progress"
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(
                        if (isPrivate) {
                            extendedColors.privateAccent.copy(alpha = 0.22f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                        }
                    )
            ) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = showProgress,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp)
                            .testTag("page_progress_indicator"),
                        color = if (isPrivate) extendedColors.privateAccent else MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                    )
                }
            }
            if (isFocused && suggestions.isNotEmpty()) {
                SearchSuggestionsList(
                    suggestions = suggestions,
                    onSelectSuggestion = { suggestion ->
                        focusManager.clearFocus()
                        onSelectSuggestion(suggestion)
                    },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
fun FindInPageBar(
    state: FindInPageState,
    onQueryChange: (String) -> Unit,
    onFindNext: (Boolean) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.secondaryContainer,
        tonalElevation = 4.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (state.query.isEmpty()) {
                    Text(
                        text = stringResource(R.string.find_in_page_placeholder),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.65f)
                    )
                }
                BasicTextField(
                    value = state.query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onFindNext(true) }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("find_in_page_input")
                )
            }

            if (state.query.isNotEmpty()) {
                Text(
                    text = "${state.activeMatchOrdinal}/${state.totalMatches}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
            }

            IconButton(
                onClick = { onFindNext(false) },
                enabled = state.totalMatches > 0,
                modifier = Modifier.testTag("find_previous_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowUp,
                    contentDescription = stringResource(R.string.cd_find_previous)
                )
            }
            IconButton(
                onClick = { onFindNext(true) },
                enabled = state.totalMatches > 0,
                modifier = Modifier.testTag("find_next_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.cd_find_next)
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("find_close_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_close_find)
                )
            }
        }
    }
}

@Composable
fun BrowserBottomBar(
    activeTab: BrowserTab,
    tabCount: Int,
    isBookmarked: Boolean,
    themeMode: ThemeMode,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onHome: () -> Unit,
    onOpenTabSwitcher: () -> Unit,
    onNewTab: () -> Unit,
    onNewPrivateTab: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleBookmark: () -> Unit,
    onToggleDesktopSite: () -> Unit,
    onOpenFindInPage: () -> Unit,
    onShareUrl: () -> Unit,
    onCopyUrl: () -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val extendedColors = LocalNarayanColors.current
    val isPrivate = activeTab.isPrivate

    val barColor = if (isPrivate) extendedColors.privateSurface else MaterialTheme.colorScheme.surface
    val iconColor = if (isPrivate) extendedColors.privateOnSurface else MaterialTheme.colorScheme.onSurface
    val disabledIconColor = iconColor.copy(alpha = 0.36f)

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = barColor,
        tonalElevation = 4.dp
    ) {
        Column {
            HorizontalDivider(
                thickness = 0.5.dp,
                color = if (isPrivate) {
                    extendedColors.privateAccent.copy(alpha = 0.3f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                }
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    enabled = activeTab.canNavigateBack,
                    modifier = Modifier.testTag("nav_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = if (activeTab.canNavigateBack) iconColor else disabledIconColor
                    )
                }

                IconButton(
                    onClick = onForward,
                    enabled = activeTab.canNavigateForward,
                    modifier = Modifier.testTag("nav_forward_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = stringResource(R.string.cd_forward),
                        tint = if (activeTab.canNavigateForward) iconColor else disabledIconColor
                    )
                }

                IconButton(
                    onClick = onHome,
                    modifier = Modifier.testTag("nav_home_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Home,
                        contentDescription = stringResource(R.string.cd_home),
                        tint = when {
                            activeTab.isHome && isPrivate -> extendedColors.privateAccent
                            activeTab.isHome -> MaterialTheme.colorScheme.primary
                            else -> iconColor
                        }
                    )
                }

                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable(onClick = onOpenTabSwitcher)
                        .testTag("nav_tabs_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .border(
                                width = 1.8.dp,
                                color = if (isPrivate) extendedColors.privateAccent else iconColor,
                                shape = RoundedCornerShape(6.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (tabCount > 99) "99+" else tabCount.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (isPrivate) extendedColors.privateAccent else iconColor
                        )
                    }
                }

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("nav_more_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = stringResource(R.string.cd_more_options),
                            tint = iconColor
                        )
                    }

                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_new_tab)) },
                            leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onNewTab()
                            },
                            modifier = Modifier.testTag("menu_new_tab_item")
                        )

                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_new_private_tab)) },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = extendedColors.privateAccent
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onNewPrivateTab()
                            },
                            modifier = Modifier.testTag("menu_new_private_tab_item")
                        )

                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_bookmarks)) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Bookmarks, contentDescription = null)
                            },
                            onClick = {
                                menuExpanded = false
                                onOpenBookmarks()
                            },
                            modifier = Modifier.testTag("menu_bookmarks_item")
                        )

                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_history)) },
                            leadingIcon = {
                                Icon(Icons.Rounded.History, contentDescription = null)
                            },
                            onClick = {
                                menuExpanded = false
                                onOpenHistory()
                            },
                            modifier = Modifier.testTag("menu_history_item")
                        )

                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_downloads)) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Download, contentDescription = null)
                            },
                            onClick = {
                                menuExpanded = false
                                onOpenDownloads()
                            },
                            modifier = Modifier.testTag("menu_downloads_item")
                        )

                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_settings)) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Settings, contentDescription = null)
                            },
                            onClick = {
                                menuExpanded = false
                                onOpenSettings()
                            },
                            modifier = Modifier.testTag("menu_settings_item")
                        )

                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                        if (!activeTab.isHome) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        stringResource(
                                            if (isBookmarked) {
                                                R.string.menu_remove_bookmark
                                            } else {
                                                R.string.menu_add_bookmark
                                            }
                                        )
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (isBookmarked) {
                                            Icons.Rounded.Bookmark
                                        } else {
                                            Icons.Rounded.BookmarkBorder
                                        },
                                        contentDescription = null,
                                        tint = if (isBookmarked) {
                                            MaterialTheme.colorScheme.tertiary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onToggleBookmark()
                                },
                                modifier = Modifier.testTag("menu_toggle_bookmark_item")
                            )
                        }

                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_desktop_site)) },
                            leadingIcon = {
                                Icon(Icons.Rounded.DesktopWindows, contentDescription = null)
                            },
                            trailingIcon = {
                                Switch(
                                    checked = activeTab.isDesktopMode,
                                    onCheckedChange = null
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onToggleDesktopSite()
                            },
                            modifier = Modifier.testTag("menu_desktop_site_item")
                        )

                        if (!activeTab.isHome) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.menu_find_in_page)) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Search, contentDescription = null)
                                },
                                onClick = {
                                    menuExpanded = false
                                    onOpenFindInPage()
                                },
                                modifier = Modifier.testTag("menu_find_in_page_item")
                            )

                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.menu_copy_url)) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                                },
                                onClick = {
                                    menuExpanded = false
                                    onCopyUrl()
                                },
                                modifier = Modifier.testTag("menu_copy_url_item")
                            )

                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.menu_share_url)) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Share, contentDescription = null)
                                },
                                onClick = {
                                    menuExpanded = false
                                    onShareUrl()
                                },
                                modifier = Modifier.testTag("menu_share_url_item")
                            )
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                        Text(
                            text = stringResource(R.string.menu_theme_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )

                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ThemeModeChip(
                                label = stringResource(R.string.theme_system),
                                icon = Icons.Rounded.SettingsBrightness,
                                selected = themeMode == ThemeMode.SYSTEM,
                                onClick = {
                                    onSelectThemeMode(ThemeMode.SYSTEM)
                                    menuExpanded = false
                                },
                                testTag = "theme_chip_system"
                            )
                            ThemeModeChip(
                                label = stringResource(R.string.theme_light),
                                icon = Icons.Rounded.LightMode,
                                selected = themeMode == ThemeMode.LIGHT,
                                onClick = {
                                    onSelectThemeMode(ThemeMode.LIGHT)
                                    menuExpanded = false
                                },
                                testTag = "theme_chip_light"
                            )
                            ThemeModeChip(
                                label = stringResource(R.string.theme_dark),
                                icon = Icons.Rounded.DarkMode,
                                selected = themeMode == ThemeMode.DARK,
                                onClick = {
                                    onSelectThemeMode(ThemeMode.DARK)
                                    menuExpanded = false
                                },
                                testTag = "theme_chip_dark"
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeModeChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}
