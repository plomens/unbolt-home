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
package com.unbolt.home.launcher.secondarydisplay;

import static com.unbolt.home.launcher.util.OnboardingPrefs.ALL_APPS_VISITED_COUNT;

import android.content.Context;
import android.window.DesktopExperienceFlags;

import com.unbolt.home.launcher.appprediction.AppsDividerView;
import com.unbolt.home.launcher.appprediction.PredictionRowView;
import com.unbolt.home.launcher.model.data.PredictedContainerInfo;
import com.unbolt.home.launcher.views.ActivityContext;

/**
 * Implementation of {@link SecondaryDisplayQuickstepDelegate}..
 */
@SuppressWarnings("unused")
public final class SecondaryDisplayQuickstepDelegateImpl extends SecondaryDisplayQuickstepDelegate {

    private final ActivityContext mActivityContext;
    private final Context mContext;

    public SecondaryDisplayQuickstepDelegateImpl(Context context) {
        mContext = context;
        mActivityContext = ActivityContext.lookupContext(context);
    }

    @Override
    void updateAppDivider() {
        mActivityContext.getAppsView().getFloatingHeaderView()
                .findFixedRowByType(AppsDividerView.class)
                .setShowAllAppsLabel(!ALL_APPS_VISITED_COUNT.hasReachedMax(mContext));
        ALL_APPS_VISITED_COUNT.increment(mContext);
    }

    @Override
    public void setPredictedApps(PredictedContainerInfo info) {
        mActivityContext.getAppsView().getFloatingHeaderView()
                .findFixedRowByType(PredictionRowView.class)
                .setPredictedApps(info.getContents());
    }

    @Override
    boolean enableTaskbarConnectedDisplays() {
        return DesktopExperienceFlags.ENABLE_TASKBAR_CONNECTED_DISPLAYS.isTrue();
    }
}
