/*
 * Copyright (C) 2016 The Android Open Source Project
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

package com.unbolt.home.launcher.accessibility;

import static com.unbolt.home.launcher.LauncherState.NORMAL;
import static com.unbolt.home.launcher.anim.AnimatorListeners.forSuccessCallback;

import android.view.View;

import com.unbolt.home.launcher.AbstractFloatingView;
import com.unbolt.home.launcher.Launcher;
import com.unbolt.home.launcher.LauncherSettings;
import com.unbolt.home.launcher.model.data.ItemInfo;
import com.unbolt.home.launcher.model.data.WorkspaceItemInfo;
import com.unbolt.home.launcher.shortcuts.DeepShortcutView;

import java.util.List;

/**
 * Extension of {@link LauncherAccessibilityDelegate} with actions specific to shortcuts in
 * deep shortcuts menu.
 */
public class ShortcutMenuAccessibilityDelegate extends LauncherAccessibilityDelegate {

    public ShortcutMenuAccessibilityDelegate(Launcher launcher) {
        super(launcher);
    }

    @Override
    protected void getSupportedActions(View host, ItemInfo item, List<LauncherAction> out) {
        if ((host.getParent() instanceof DeepShortcutView)) {
            out.add(mActions.get(ADD_TO_WORKSPACE));
        }
    }

    @Override
    protected boolean performAction(View host, ItemInfo item, int action, boolean fromKeyboard) {
        if (action == ADD_TO_WORKSPACE) {
            if (!(host.getParent() instanceof DeepShortcutView)) {
                return false;
            }
            final WorkspaceItemInfo info = ((DeepShortcutView) host.getParent()).getFinalInfo();
            final int[] coordinates = new int[2];
            final int screenId = findSpaceOnWorkspace(item, coordinates);
            if (screenId == -1) {
                return false;
            }
            mContext.getStateManager().goToState(NORMAL, true, forSuccessCallback(() -> {
                mContext.getModelWriter().addItemToDatabase(info,
                        LauncherSettings.Favorites.CONTAINER_DESKTOP,
                        screenId, coordinates[0], coordinates[1]);
                mContext.inflateAndBindItemWithAnimation(info);
                AbstractFloatingView.closeAllOpenViews(mContext);
            }));
            return true;
        }
        return false;
    }
}
