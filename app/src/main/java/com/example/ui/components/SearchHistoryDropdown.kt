package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SkyBlueLight
import com.example.ui.theme.YouTubeRed

/**
 * Reusable inline Search History suggestion dropdown displayed directly under search inputs.
 * Includes single-item removal and a bottom "مسح سجل البحث" clear-all action.
 */
@Composable
fun SearchHistoryDropdown(
    visible: Boolean,
    history: List<String>,
    currentQuery: String = "",
    onSelectQuery: (String) -> Unit,
    onDeleteItem: (String) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "search_history"
) {
    val customTheme = LocalCustomTheme.current
    val accentBlue = if (customTheme.isDark) SkyBlueLight else SkyBlue

    val suggestions = remember(history, currentQuery) {
        val trimmed = currentQuery.trim()
        if (trimmed.isBlank()) {
            history.take(8)
        } else {
            val matched = history.filter { it.contains(trimmed, ignoreCase = true) }
            if (matched.isNotEmpty()) matched.take(8) else history.take(5)
        }
    }

    if (visible && suggestions.isNotEmpty()) {
        Surface(
            color = customTheme.surface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, accentBlue.copy(alpha = 0.45f)),
            shadowElevation = 6.dp,
            tonalElevation = 3.dp,
            modifier = modifier
                .fillMaxWidth()
                .testTag("${testTagPrefix}_dropdown")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                val revealedCount = rememberProgressiveVisibleCount(
                    totalCount = suggestions.size,
                    resetKey = Triple(visible, currentQuery, suggestions.size)
                )
                val progressiveSuggestions = remember(suggestions, revealedCount) {
                    suggestions.take(revealedCount)
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 240.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    progressiveSuggestions.forEachIndexed { index, item ->
                        ProgressiveRevealBox {
                        Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable { onSelectQuery(item) }
                                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                                .testTag("${testTagPrefix}_item_$index"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = null,
                                tint = accentBlue,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = item,
                                color = customTheme.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onDeleteItem(item) },
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("${testTagPrefix}_delete_$index")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "حذف من سجل البحث",
                                    tint = customTheme.textSecondary,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                        if (index < progressiveSuggestions.lastIndex) {
                            HorizontalDivider(
                                color = customTheme.border.copy(alpha = 0.45f),
                                thickness = 0.5.dp
                            )
                        }
                        }
                        }
                    }
                }

                HorizontalDivider(color = customTheme.border, thickness = 0.7.dp)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable { onClearAll() }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("clear_search_history_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteSweep,
                        contentDescription = "مسح سجل البحث",
                        tint = YouTubeRed,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "مسح سجل البحث",
                        color = YouTubeRed,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
