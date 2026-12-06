package com.example.search

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.design.LocalNarayanColors
import com.example.design.NarayanMonoFamily

fun SearchCategory.icon(): ImageVector = when (this) {
    SearchCategory.WEB -> Icons.Rounded.Public
    SearchCategory.AI -> Icons.Rounded.AutoAwesome
    SearchCategory.IMAGES -> Icons.Rounded.Image
    SearchCategory.PDFS -> Icons.Rounded.PictureAsPdf
    SearchCategory.NEWS -> Icons.Rounded.Newspaper
    SearchCategory.VIDEOS -> Icons.Rounded.PlayCircle
}

@Composable
fun SearchCategoryStrip(
    selectedCategory: SearchCategory,
    onSelectCategory: (SearchCategory) -> Unit,
    isPrivate: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(horizontal = 0.dp),
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalNarayanColors.current

    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(items = SearchCategory.entries, key = { it.name }) { category ->
            val selected = category == selectedCategory
            val containerColor = when {
                selected && isPrivate -> extendedColors.privateAccent.copy(alpha = 0.28f)
                selected -> MaterialTheme.colorScheme.primaryContainer
                isPrivate -> extendedColors.privateAccent.copy(alpha = 0.1f)
                else -> MaterialTheme.colorScheme.surface
            }
            val contentColor = when {
                selected && isPrivate -> extendedColors.privateAccent
                selected -> MaterialTheme.colorScheme.onPrimaryContainer
                isPrivate -> extendedColors.privateOnSurface.copy(alpha = 0.8f)
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            val borderColor = when {
                selected && isPrivate -> extendedColors.privateAccent
                selected -> MaterialTheme.colorScheme.primary
                isPrivate -> extendedColors.privateAccent.copy(alpha = 0.25f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }

            Surface(
                onClick = { onSelectCategory(category) },
                shape = RoundedCornerShape(20.dp),
                color = containerColor,
                border = BorderStroke(1.dp, borderColor),
                modifier = Modifier.testTag("search_category_${category.apiSegment}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = category.icon(),
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = category.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = contentColor
                    )
                }
            }
        }
    }
}

@Composable
fun SearchSuggestionsList(
    suggestions: List<SearchSuggestion>,
    onSelectSuggestion: (SearchSuggestion) -> Unit,
    modifier: Modifier = Modifier
) {
    if (suggestions.isEmpty()) return

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("search_suggestions_panel"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            suggestions.forEachIndexed { index, suggestion ->
                val icon = when (suggestion.source) {
                    SuggestionSource.BACKEND -> Icons.Rounded.Search
                    SuggestionSource.RECENT_SEARCH -> Icons.Rounded.History
                    SuggestionSource.BOOKMARK -> Icons.Rounded.Bookmark
                }
                val iconTint = when (suggestion.source) {
                    SuggestionSource.BACKEND -> MaterialTheme.colorScheme.primary
                    SuggestionSource.RECENT_SEARCH -> MaterialTheme.colorScheme.onSurfaceVariant
                    SuggestionSource.BOOKMARK -> MaterialTheme.colorScheme.tertiary
                }

                Surface(
                    onClick = { onSelectSuggestion(suggestion) },
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("suggestion_item_$index")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = suggestion.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!suggestion.subtitle.isNullOrBlank()) {
                                Text(
                                    text = suggestion.subtitle,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = NarayanMonoFamily
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                if (index < suggestions.lastIndex) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }
            }
        }
    }
}
