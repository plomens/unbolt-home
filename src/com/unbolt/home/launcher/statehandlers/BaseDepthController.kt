/*
 * Copyright (C) 2025 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.unbolt.home.launcher.statehandlers

import android.content.Context
import com.unbolt.home.launcher.anim.AnimatedFloat
import com.unbolt.home.launcher.statemanager.BaseState
import com.unbolt.home.launcher.statemanager.StatefulContainer
import com.unbolt.home.launcher.util.MultiPropertyFactory

/**
 * Base interface for controlling depth effects from Launcher3.
 */
interface BaseDepthController {

    /**
     * Property for state transitions depth.
     */
    val stateDepth: MultiPropertyFactory<*>.MultiProperty?

    /**
     * Property for the widget picker depth.
     */
    val widgetDepth: MultiPropertyFactory<*>.MultiProperty?

    /**
     * Property for folder expansion wallpaper zoom.
     */
    val folderZoom: MultiPropertyFactory<*>.MultiProperty?
}