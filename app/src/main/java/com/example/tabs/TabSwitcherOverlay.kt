package com.example.tabs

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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.design.LocalNarayanColors
import com.example.design.NarayanMonoFamily
import com.example.privacy.ConnectionSecurityState

@Composable
fun TabSwitcherOverlay(
    tabs: List<BrowserTab>,
    activeTabId: String,
    extractDisplayHost: (String) -> String,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewTab: () -> Unit,
    onNewPrivateTab: () -> Unit,
    onCloseAllTabs: () -> Unit,
    onCloseAllPrivateTabs: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)

    val activeIsPrivate = tabs.firstOrNull { it.id == activeTabId }?.isPrivate == true
    var showPrivateGroup by remember { mutableStateOf(activeIsPrivate) }

    val standardTabs = remember(tabs) { tabs.filterNot { it.isPrivate } }
    val privateTabs = remember(tabs) { tabs.filter { it.isPrivate } }
    val displayedTabs = if (showPrivateGroup) privateTabs else standardTabs
    val extendedColors = LocalNarayanColors.current

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("tab_switcher_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Surface(
                color = if (showPrivateGroup) {
                    extendedColors.privateSurface
                } else {
                    MaterialTheme.colorScheme.surface
                },
                tonalElevation = 2.dp
            ) {
                val barContentColor = if (showPrivateGroup) {
                    extendedColors.privateOnSurface
                } else {
                    MaterialTheme.colorScheme.onSurface
                }

                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("tab_switcher_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.cd_close_switcher),
                                tint = barContentColor
                            )
                        }

                        Text(
                            text = if (tabs.size == 1) {
                                stringResource(R.string.tabs_title_single)
                            } else {
                                stringResource(R.string.tabs_title_plural, tabs.size)
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = barContentColor,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp)
                        )

                        if (showPrivateGroup) {
                            if (privateTabs.isNotEmpty()) {
                                TextButton(
                                    onClick = onCloseAllPrivateTabs,
                                    modifier = Modifier.testTag("tab_switcher_close_private_button")
                                ) {
                                    Text(
                                        text = stringResource(R.string.tabs_close_private),
                                        color = extendedColors.privateAccent
                                    )
                                }
                            }
                        } else {
                            TextButton(
                                onClick = onCloseAllTabs,
                                modifier = Modifier.testTag("tab_switcher_close_all_button")
                            ) {
                                Text(text = stringResource(R.string.tabs_close_all))
                            }
                        }
                    }

                    // Standard / Private segmented selector
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TabGroupChip(
                            label = stringResource(R.string.tabs_segment_standard, standardTabs.size),
                            selected = !showPrivateGroup,
                            isPrivateStyle = false,
                            onClick = { showPrivateGroup = false },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tab_group_standard")
                        )
                        TabGroupChip(
                            label = stringResource(R.string.tabs_segment_private, privateTabs.size),
                            selected = showPrivateGroup,
                            isPrivateStyle = true,
                            onClick = { showPrivateGroup = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tab_group_private")
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = if (showPrivateGroup) onNewPrivateTab else onNewTab,
                icon = {
                    Icon(
                        imageVector = if (showPrivateGroup) Icons.Rounded.Shield else Icons.Rounded.Add,
                        contentDescription = stringResource(
                            if (showPrivateGroup) R.string.cd_new_private_tab else R.string.cd_new_tab
                        )
                    )
                },
                text = {
                    Text(
                        stringResource(
                            if (showPrivateGroup) R.string.tabs_new_private_fab else R.string.tabs_new_tab_fab
                        )
                    )
                },
                containerColor = if (showPrivateGroup) {
                    extendedColors.privateSurface
                } else {
                    MaterialTheme.colorScheme.primary
                },
                contentColor = if (showPrivateGroup) {
                    extendedColors.privateOnSurface
                } else {
                    MaterialTheme.colorScheme.onPrimary
                },
                modifier = Modifier
                    .navigationBarsPadding()
                    .testTag(
                        if (showPrivateGroup) "tab_switcher_new_private_fab" else "tab_switcher_new_tab_fab"
                    )
            )
        }
    ) { innerPadding ->
        if (displayedTabs.isEmpty() && showPrivateGroup) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(extendedColors.privateSurface),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = extendedColors.privateAccent,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.tabs_empty_private_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.tabs_empty_private_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 160.dp),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = innerPadding.calculateTopPadding() + 16.dp,
                    bottom = innerPadding.calculateBottomPadding() + 92.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(items = displayedTabs, key = { it.id }) { tab ->
                    TabPreviewCard(
                        tab = tab,
                        isActive = tab.id == activeTabId,
                        hostLabel = if (tab.isHome) {
                            stringResource(
                                if (tab.isPrivate) R.string.home_private_tab_title else R.string.home_new_tab_title
                            )
                        } else {
                            extractDisplayHost(tab.url).ifBlank { tab.url }
                        },
                        onSelect = { onSelectTab(tab.id) },
                        onClose = { onCloseTab(tab.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TabGroupChip(
    label: String,
    selected: Boolean,
    isPrivateStyle: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalNarayanColors.current
    val containerColor = when {
        selected && isPrivateStyle -> extendedColors.privateAccent.copy(alpha = 0.24f)
        selected -> MaterialTheme.colorScheme.primaryContainer
        isPrivateStyle -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
    }
    val contentColor = when {
        selected && isPrivateStyle -> extendedColors.privateAccent
        selected -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = if (selected) {
            BorderStroke(
                1.dp,
                if (isPrivateStyle) extendedColors.privateAccent else MaterialTheme.colorScheme.primary
            )
        } else {
            null
        },
        modifier = modifier.height(40.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isPrivateStyle) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TabPreviewCard(
    tab: BrowserTab,
    isActive: Boolean,
    hostLabel: String,
    onSelect: () -> Unit,
    onClose: () -> Unit
) {
    val extendedColors = LocalNarayanColors.current
    val (securityIcon, securityTint) = when {
        tab.isPrivate && tab.isHome -> Icons.Rounded.Shield to extendedColors.privateAccent
        tab.securityState == ConnectionSecurityState.SECURE_HTTPS ->
            Icons.Rounded.Lock to extendedColors.secureGreen
        tab.securityState == ConnectionSecurityState.INSECURE_HTTP ->
            Icons.Rounded.LockOpen to extendedColors.warningAmber
        tab.securityState == ConnectionSecurityState.SSL_ERROR ->
            Icons.Rounded.GppBad to extendedColors.dangerRed
        else -> Icons.Rounded.Explore to MaterialTheme.colorScheme.primary
    }

    val cardColor = if (tab.isPrivate) extendedColors.privateSurface else MaterialTheme.colorScheme.surface
    val cardTextColor = if (tab.isPrivate) extendedColors.privateOnSurface else MaterialTheme.colorScheme.onSurface
    val cardSubTextColor = if (tab.isPrivate) {
        extendedColors.privateOnSurface.copy(alpha = 0.72f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        onClick = onSelect,
        shape = RoundedCornerShape(18.dp),
        color = cardColor,
        tonalElevation = if (isActive) 4.dp else 1.dp,
        border = BorderStroke(
            width = if (isActive) 2.dp else 1.dp,
            color = when {
                isActive && tab.isPrivate -> extendedColors.privateAccent
                isActive -> MaterialTheme.colorScheme.primary
                tab.isPrivate -> extendedColors.privateAccent.copy(alpha = 0.35f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(164.dp)
            .testTag("tab_card_${tab.id}")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        when {
                            tab.isPrivate -> extendedColors.privateAccent.copy(alpha = 0.16f)
                            isActive -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                        }
                    )
                    .padding(start = 12.dp, end = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = securityIcon,
                    contentDescription = null,
                    tint = securityTint,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = tab.title.ifBlank { hostLabel },
                    style = MaterialTheme.typography.labelLarge,
                    color = cardTextColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                )
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("close_tab_${tab.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close_tab),
                        tint = cardTextColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            if (tab.isPrivate) {
                                extendedColors.privateAccent.copy(alpha = 0.22f)
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (tab.isPrivate) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = extendedColors.privateAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Text(
                            text = (hostLabel.firstOrNull()?.uppercaseChar() ?: 'N').toString(),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                Column {
                    Text(
                        text = tab.title.ifBlank { hostLabel },
                        style = MaterialTheme.typography.titleSmall,
                        color = cardTextColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = hostLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = NarayanMonoFamily
                        ),
                        color = cardSubTextColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
