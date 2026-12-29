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

package com.unbolt.home.launcher.compose.widgetpicker

import com.unbolt.home.launcher.compose.core.widgetpicker.WidgetPickerComposeWrapper
import com.unbolt.home.launcher.widgetpicker.WidgetPickerComponent
import com.unbolt.home.launcher.widgetpicker.WidgetPickerComposeWrapperImpl
import com.unbolt.home.launcher.widgetpicker.data.repository.WidgetAppIconsRepository
import com.unbolt.home.launcher.widgetpicker.data.repository.WidgetUsersRepository
import com.unbolt.home.launcher.widgetpicker.data.repository.WidgetsRepository
import com.unbolt.home.launcher.widgetpicker.datasource.ConfigResourceFeaturedWidgetsDataSource
import com.unbolt.home.launcher.widgetpicker.datasource.FeaturedWidgetsDataSource
import com.unbolt.home.launcher.widgetpicker.datasource.InMemoryWidgetSearchAlgorithm
import com.unbolt.home.launcher.widgetpicker.datasource.WidgetsSearchAlgorithm
import com.unbolt.home.launcher.widgetpicker.repository.WidgetsRepositoryImpl
import com.unbolt.home.launcher.widgetpicker.repository.WidgetAppIconsRepositoryImpl
import com.unbolt.home.launcher.widgetpicker.repository.WidgetUsersRepositoryImpl
import dagger.Binds
import dagger.Module

/**
 * A module that installs widget picker for launcher.
 */
@Module(subcomponents = [WidgetPickerComponent::class])
interface LauncherWidgetPickerModule {
    @Binds
    fun bindWidgetPickerComposeWrapper(
        impl: WidgetPickerComposeWrapperImpl
    ): WidgetPickerComposeWrapper

    @Binds
    fun bindWidgetUsersRepository(impl: WidgetUsersRepositoryImpl): WidgetUsersRepository

    @Binds
    fun bindWidgetsRepository(impl: WidgetsRepositoryImpl): WidgetsRepository

    @Binds
    fun bindWidgetAppIconsRepository(impl: WidgetAppIconsRepositoryImpl): WidgetAppIconsRepository

    @Binds
    fun bindFeaturedWidgetsDataSource(
        impl: ConfigResourceFeaturedWidgetsDataSource
    ): FeaturedWidgetsDataSource

    @Binds
    fun bindWidgetsSearchAlgorithm(
        impl: InMemoryWidgetSearchAlgorithm
    ): WidgetsSearchAlgorithm
}
