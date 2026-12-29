// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.ui.preferences.components.reorderable

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.unbolt.home.ui.preferences.components.controls.ClickablePreference
import com.unbolt.home.ui.preferences.components.layout.ExpandAndShrink
import com.unbolt.home.ui.preferences.components.layout.PreferenceGroup
import com.unbolt.home.ui.preferences.components.layout.PreferenceGroupHeading
import com.unbolt.home.ui.preferences.components.layout.PreferenceTemplate
import com.unbolt.home.ui.theme.preferenceGroupColor
import com.unbolt.home.launcher.R
import com.unbolt.home.launcher.util.MSDLPlayerWrapper
import com.google.android.msdl.data.model.MSDLToken
import sh.calvin.reorderable.ReorderableColumn
import sh.calvin.reorderable.ReorderableListItemScope

@Composable
fun <T> ReorderablePreferenceGroup(
    label: String?,
    items: List<T>,
    defaultList: List<T>,
    onOrderChange: (List<T>) -> Unit,
    modifier: Modifier = Modifier,
    onSettle: ((List<T>) -> Unit)? = null,
    emptyText: String? = null,
    itemContent: @Composable ReorderableListItemScope.(
        item: T,
        index: Int,
        isDragging: Boolean,
    ) -> Unit,
) {
    val mMSDLPlayerWrapper = MSDLPlayerWrapper.INSTANCE.get(LocalContext.current)
    var localItems by remember { mutableStateOf(items) }

    LaunchedEffect(items) {
        if (localItems != items) {
            localItems = items
        }
    }

    val view = LocalView.current

    Column(modifier) {
        PreferenceGroupHeading(
            label,
        )
        Surface(
            modifier = Modifier.padding(horizontal = 16.dp),
            shape = MaterialTheme.shapes.large,
        ) {
            if (localItems.isEmpty() && emptyText != null) {
                // An empty list used to draw a blank card with no explanation.
                PreferenceTemplate(title = { Text(emptyText) })
            } else {
                ReorderableColumn(
                    list = localItems,
                    onSettle = { fromIndex, toIndex ->
                        val newItems = localItems.toMutableList().apply {
                            add(toIndex, removeAt(fromIndex))
                        }.toList()
                        localItems = newItems
                        onOrderChange(newItems)
                        if (onSettle != null) {
                            onSettle(newItems)
                        }
                    },
                    onMove = {
                        mMSDLPlayerWrapper.playToken(MSDLToken.DRAG_INDICATOR_DISCRETE)
                    },
                ) { index, item, isDragging ->
                    key(item.hashCode()) {
                        ReorderableItem {
                            Column {
                                ReorderablePreferenceItem(
                                    isDragging = isDragging,
                                    modifier = Modifier
                                        .a11yDrag(
                                            index = index,
                                            items = items,
                                            onMoveUp = {
                                                localItems = it
                                                onOrderChange(it)
                                                if (onSettle != null) {
                                                    onSettle(it)
                                                }
                                            },
                                            onMoveDown = {
                                                localItems = it
                                                onOrderChange(it)
                                                if (onSettle != null) {
                                                    onSettle(it)
                                                }
                                            },
                                        ),
                                ) {
                                    itemContent(
                                        item,
                                        index,
                                        isDragging,
                                    )
                                }

                                AnimatedVisibility(index != localItems.lastIndex) {
                                    Box(
                                        Modifier
                                            .background(MaterialTheme.colorScheme.surface)
                                            .height(ListItemDefaults.SegmentedGap),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        ExpandAndShrink(visible = localItems != defaultList) {
            PreferenceGroup {
                ClickablePreference(label = stringResource(id = R.string.action_reset)) {
                    val resetList = defaultList
                    onOrderChange(resetList)
                    if (onSettle != null) {
                        onSettle(resetList)
                    }
                }
            }
        }
    }
}

fun <T> Modifier.a11yDrag(
    index: Int,
    items: List<T>,
    onMoveUp: (List<T>) -> Unit,
    onMoveDown: (List<T>) -> Unit,
) = this.semantics {
    customActions = listOf(
        CustomAccessibilityAction(
            label = "Move up",
            action = {
                if (index > 0) {
                    onMoveUp(
                        items
                            .toMutableList()
                            .apply {
                                add(index - 1, removeAt(index))
                            },
                    )
                    true
                } else {
                    false
                }
            },
        ),
        CustomAccessibilityAction(
            label = "Move down",
            action = {
                if (index < items.size - 1) {
                    onMoveDown(
                        items.toMutableList()
                            .apply {
                                add(index + 1, removeAt(index))
                            },
                    )
                    true
                } else {
                    false
                }
            },
        ),
    )
}
