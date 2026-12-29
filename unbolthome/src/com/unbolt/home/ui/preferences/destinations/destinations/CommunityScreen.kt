/*
 * Copyright 2026, Unbolt Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */
package com.unbolt.home.ui.preferences.destinations

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.unbolt.home.ui.preferences.components.layout.PreferenceLayout
import com.unbolt.home.ui.preferences.components.layout.UnboltCard
import com.unbolt.home.ui.preferences.components.layout.UnboltSectionLabel
import com.unbolt.home.ui.theme.UnboltTheme

/**
 * Community, the PolyQon way: one honest card that says it is not here yet
 * instead of an empty screen or a hidden tab.
 */
@Composable
fun CommunityScreen(modifier: Modifier = Modifier) {
    val colors = UnboltTheme.colors()
    PreferenceLayout(
        label = "Community",
        modifier = modifier,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
        brandTitle = false,
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            UnboltSectionLabel(text = "COMING SOON")
            Spacer(Modifier.height(8.dp))
            UnboltCard(
                accent = colors.purple,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Shared looks are on the way",
                    style = UnboltTheme.type.section,
                    color = colors.text,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Soon you will be able to share a layout, colours and icons with one tap, " +
                        "and import someone else's look straight onto your home screen.",
                    style = UnboltTheme.type.small,
                    color = colors.dim,
                )
            }
        }
    }
}
