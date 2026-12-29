/*
 * Copyright (C) 2023 The Android Open Source Project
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
package com.unbolt.home.launcher.util;

import static com.unbolt.home.launcher.LauncherState.ALL_APPS;
import static com.unbolt.home.launcher.LauncherState.NORMAL;
import static com.unbolt.home.launcher.LauncherState.OVERVIEW;
import static com.unbolt.home.launcher.accessibility.LauncherAccessibilityDelegate.getSupportedActions;

import android.util.Log;
import android.view.KeyEvent;
import android.view.KeyboardShortcutGroup;
import android.view.KeyboardShortcutInfo;
import android.view.Menu;

import com.unbolt.home.launcher.AbstractFloatingView;
import com.unbolt.home.launcher.Launcher;
import com.unbolt.home.launcher.LauncherState;
import com.unbolt.home.launcher.R;
import com.unbolt.home.launcher.Utilities;
import com.unbolt.home.launcher.Workspace;
import com.unbolt.home.launcher.accessibility.BaseAccessibilityDelegate;
import com.unbolt.home.launcher.allapps.AllAppsRecyclerView;
import com.unbolt.home.launcher.testing.shared.TestProtocol;

import java.util.ArrayList;
import java.util.List;

/**
 * Delegate to define the keyboard shortcuts.
 */
public class KeyboardShortcutsDelegate {

    /** Screens at or below this height are "small" (Rabbit R1 is 320dp tall). */
    private static final int SMALL_SCREEN_HEIGHT_DP = 480;

    /** Distance scrolled in the app list per volume-key repeat, in dp. */
    private static final int SCROLL_STEP_DP = 48;

    /** Minimum time between two scroll steps, so key repeats do not fly through the list. */
    private static final int SCROLL_REPEAT_INTERVAL_MS = 100;

    Launcher mLauncher;

    private long mLastVolumeScrollTime;

    public KeyboardShortcutsDelegate(Launcher launcher) {
        mLauncher = launcher;
    }

    /**
     * Populates the list of shortcuts.
     */
    public void onProvideKeyboardShortcuts(
            List<KeyboardShortcutGroup> data, Menu menu, int deviceId) {
        ArrayList<KeyboardShortcutInfo> shortcutInfos = new ArrayList<>();
        if (mLauncher.isInState(NORMAL)) {
            shortcutInfos.add(
                    new KeyboardShortcutInfo(mLauncher.getString(R.string.all_apps_button_label),
                            KeyEvent.KEYCODE_A, KeyEvent.META_CTRL_ON));
            shortcutInfos.add(
                    new KeyboardShortcutInfo(mLauncher.getString(R.string.widget_button_text),
                            KeyEvent.KEYCODE_W, KeyEvent.META_CTRL_ON));
        }
        getSupportedActions(mLauncher, mLauncher.getCurrentFocus()).forEach(la ->
                shortcutInfos.add(new KeyboardShortcutInfo(
                        la.accessibilityAction.getLabel(), la.keyCode, KeyEvent.META_CTRL_ON)));
        if (!shortcutInfos.isEmpty()) {
            data.add(new KeyboardShortcutGroup(mLauncher.getString(R.string.home_screen),
                    shortcutInfos));
        }
    }

    /**
     * Handles combinations of keys like ctrl+s or ctrl+c and runs before onKeyDown.
     * @param keyCode code of the key being pressed.
     * @see android.view.KeyEvent
     * @return weather the event is already handled and if it should be passed to other components.
     */
    public Boolean onKeyShortcut(int keyCode, KeyEvent event) {
        if (event.hasModifiers(KeyEvent.META_CTRL_ON)) {
            switch (keyCode) {
                case KeyEvent.KEYCODE_A:
                    if (mLauncher.isInState(NORMAL)) {
                        mLauncher.getStateManager().goToState(ALL_APPS);
                        return true;
                    }
                    break;
                case KeyEvent.KEYCODE_W:
                    if (mLauncher.isInState(NORMAL)) {
                        mLauncher.openWidgetPicker();
                        return true;
                    }
                    break;
                default:
                    for (BaseAccessibilityDelegate.LauncherAction la : getSupportedActions(
                            mLauncher, mLauncher.getCurrentFocus())) {
                        if (la.keyCode == keyCode) {
                            return la.invokeFromKeyboard(mLauncher.getCurrentFocus());
                        }
                    }
            }
        }
        return null;
    }

    /**
     * Handle key down event.
     * @param keyCode code of the key being pressed.
     * @see android.view.KeyEvent
     */
    public Boolean onKeyDown(int keyCode, KeyEvent event) {
        Boolean volumeScroll = handleVolumeKeyScroll(keyCode, event);
        if (volumeScroll != null) {
            return volumeScroll;
        }
        // Ignore escape if pressed in conjunction with any modifier keys.
        if (keyCode == KeyEvent.KEYCODE_ESCAPE && event.hasNoModifiers()) {
            AbstractFloatingView topView = AbstractFloatingView.getTopOpenView(mLauncher);
            if (topView != null) {
                // Close each floating view one at a time for each key press.
                topView.close(/* animate= */ true);
                return true;
            } else if (mLauncher.getAppsView().isInAllApps()) {
                // Close all apps if there are no open floating views.
                mLauncher.getStateManager().goToState(NORMAL, true);
                return true;
            } else if (mLauncher.isInState(LauncherState.OVERVIEW)
                    || mLauncher.isInState(LauncherState.OVERVIEW_SPLIT_SELECT)) {
                // Close Overview and return to home.
                mLauncher.getStateManager().goToState(NORMAL, true);
                return true;
            } else if (mLauncher.isInState(LauncherState.OVERVIEW_MODAL_TASK)) {
                // Return to the previous state (Overview) when the modal task is open.
                mLauncher.getStateManager().goToState(OVERVIEW, true);
                return true;
            }
        }
        return null;
    }

    /**
     * Rabbit R1 (240x320dp, no nav bar): the side wheel is mapped to VOLUME_UP/DOWN in
     * /product/usr/keylayout/och1970_holl_key.kl. When the launcher has focus, holding a volume
     * key scrolls the focused surface - workspace pages on home, the app list in the drawer -
     * instead of only raising the volume. The first press is left to the system so short presses
     * keep changing the volume; only the repeats are consumed.
     *
     * @return {@code true} when consumed, {@code null} when the event continues to the system.
     */
    private Boolean handleVolumeKeyScroll(int keyCode, KeyEvent event) {
        if (keyCode != KeyEvent.KEYCODE_VOLUME_UP && keyCode != KeyEvent.KEYCODE_VOLUME_DOWN) {
            return null;
        }
        if (mLauncher.getResources().getConfiguration().screenHeightDp
                > SMALL_SCREEN_HEIGHT_DP) {
            return null;
        }
        if (!mLauncher.isInState(NORMAL) && !mLauncher.isInState(ALL_APPS)) {
            return null;
        }
        if (AbstractFloatingView.getTopOpenView(mLauncher) != null) {
            return null;
        }
        if (event.getRepeatCount() == 0) {
            return null;
        }
        if (event.getEventTime() - mLastVolumeScrollTime < SCROLL_REPEAT_INTERVAL_MS) {
            // Consume the repeats in between so the volume does not climb while scrolling.
            return true;
        }
        mLastVolumeScrollTime = event.getEventTime();
        boolean forward = keyCode == KeyEvent.KEYCODE_VOLUME_DOWN;
        return scrollFocusedSurface(forward) ? Boolean.TRUE : null;
    }

    /** Scrolls the workspace pages or the app list, whichever the launcher shows. */
    private boolean scrollFocusedSurface(boolean forward) {
        if (mLauncher.isInState(ALL_APPS)) {
            AllAppsRecyclerView recyclerView = mLauncher.getAppsView().getActiveRecyclerView();
            if (recyclerView == null
                    || !recyclerView.canScrollVertically(forward ? 1 : -1)) {
                return false;
            }
            int step = Math.round(SCROLL_STEP_DP
                    * mLauncher.getResources().getDisplayMetrics().density);
            recyclerView.scrollBy(0, forward ? step : -step);
            return true;
        }
        Workspace<?> workspace = mLauncher.getWorkspace();
        return forward ? workspace.scrollRight() : workspace.scrollLeft();
    }

    /**
     * Handle key up event.
     * @param keyCode code of the key being pressed.
     * @see android.view.KeyEvent
     */
    public Boolean onKeyUp(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            // KEYCODE_MENU is sent by some tests, for example
            // LauncherJankTests#testWidgetsContainerFling. Don't just remove its handling.
            if (!mLauncher.getDragController().isDragging()
                    && !mLauncher.getWorkspace().isSwitchingState()
                    && mLauncher.isInState(NORMAL)) {
                // Close any open floating views.
                mLauncher.closeOpenViews();

                // Setting the touch point to (-1, -1) will show the options popup in the center of
                // the screen.
                if (Utilities.isRunningInTestHarness()) {
                    Log.d(TestProtocol.PERMANENT_DIAG_TAG, "Opening options popup on key up");
                }
                mLauncher.showDefaultOptions(-1, -1);
            }
            return true;
        }
        return null;
    }
}
