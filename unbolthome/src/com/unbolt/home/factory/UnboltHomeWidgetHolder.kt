// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.factory

import android.content.Context
import com.android.internal.annotations.Keep
import com.unbolt.home.launcher.widget.LauncherWidgetHolder
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject

class UnboltHomeWidgetHolder @AssistedInject constructor(
    @Assisted("UI_CONTEXT") context: Context,
) : LauncherWidgetHolder(context) {

    @Keep
    @AssistedFactory
    interface Factory : WidgetHolderFactory {
        override fun newInstance(@Assisted("UI_CONTEXT") context: Context): LauncherWidgetHolder
    }
}
