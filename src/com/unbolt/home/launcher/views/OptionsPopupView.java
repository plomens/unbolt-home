/*
 * Copyright (C) 2018 The Android Open Source Project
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
package com.unbolt.home.launcher.views;

import static com.unbolt.home.launcher.BuildConfigs.WIDGETS_ENABLED;
import static com.unbolt.home.launcher.LauncherState.ALL_APPS;
import static com.unbolt.home.launcher.LauncherState.EDIT_MODE;
import static com.unbolt.home.launcher.config.FeatureFlags.MULTI_SELECT_EDIT_MODE;
import static com.unbolt.home.launcher.logging.StatsLogManager.LauncherEvent.IGNORE;
import static com.unbolt.home.launcher.logging.StatsLogManager.LauncherEvent.LAUNCHER_ALL_APPS_TAP_OR_LONGPRESS;
import static com.unbolt.home.launcher.logging.StatsLogManager.LauncherEvent.LAUNCHER_SETTINGS_BUTTON_TAP_OR_LONGPRESS;
import static com.unbolt.home.launcher.logging.StatsLogManager.LauncherEvent.LAUNCHER_WIDGETSTRAY_BUTTON_TAP_OR_LONGPRESS;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.provider.Settings;
import android.util.ArrayMap;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.View.OnClickListener;
import android.view.View.OnLongClickListener;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.unbolt.home.launcher.Launcher;
import com.unbolt.home.launcher.LauncherSettings;
import com.unbolt.home.launcher.R;
import com.unbolt.home.launcher.Utilities;
import com.unbolt.home.launcher.logging.StatsLogManager.EventEnum;
import com.unbolt.home.launcher.model.data.WorkspaceItemInfo;
import com.unbolt.home.launcher.popup.ArrowPopup;
import com.unbolt.home.launcher.shortcuts.DeepShortcutView;
import com.unbolt.home.launcher.testing.TestLogging;
import com.unbolt.home.launcher.testing.shared.TestProtocol;

import com.unbolt.home.launcher.util.MSDLPlayerWrapper;
import com.google.android.msdl.data.model.MSDLToken;
import java.util.ArrayList;
import java.util.List;

import com.unbolt.home.preferences2.PreferenceCacheExtensionsKt;
import com.unbolt.home.preferences2.PreferenceManager2;
import com.unbolt.home.theme.preset.ThemePaletteRole;
import com.unbolt.home.ui.surface.UnboltSurfaces;
import com.unbolt.home.ui.popup.LauncherOptionsPopup;

/**
 * Popup shown on long pressing an empty space in launcher
 *
 * @param <T> The context showing this popup.
 */
public class OptionsPopupView<T extends Context & ActivityContext> extends ArrowPopup<T>
        implements OnClickListener, OnLongClickListener {

    /**
     * Per-row accent in the family dock order: blue -> purple -> cyan -> green ->
     * gold, then round again. Each long-press card gets its own colour so the
     * sheet reads like the dock and the settings destination cards instead of a
     * flat grey list. Uses the same five values as the Compose palette, so dark
     * and light presets both stay in step.
     */
    public static int accentFor(Context context, int index) {
        boolean night = (context.getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        int[] family = com.unbolt.home.theme.preset.ThemeAccents.family(night);
        return family[((index % family.length) + family.length) % family.length];
    }

    // An intent extra to indicate the horizontal scroll of the wallpaper.
    private static final String EXTRA_WALLPAPER_OFFSET = "com.unbolt.home.launcher.WALLPAPER_OFFSET";
    private static final String EXTRA_WALLPAPER_FLAVOR = "com.unbolt.home.launcher.WALLPAPER_FLAVOR";
    // An intent extra to indicate the launch source by launcher.
    private static final String EXTRA_WALLPAPER_LAUNCH_SOURCE =
            "com.android.wallpaper.LAUNCH_SOURCE";

    public final ArrayMap<View, OptionItem> mItemMap = new ArrayMap<>();
    private RectF mTargetRect;
    private boolean mShouldAddArrow;

    public OptionsPopupView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public OptionsPopupView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        // Cards mode: each row paints itself as its own card, so the popup
        // container draws no enclosing sheet behind the list.
        mGlowContainer = false;
    }

    public void setTargetRect(RectF targetRect) {
        mTargetRect = targetRect;
    }

    @Override
    public void onClick(View view) {
        handleViewClick(view);
    }

    @Override
    public boolean onLongClick(View view) {
        return handleViewClick(view);
    }

    private boolean handleViewClick(View view) {
        OptionItem item = mItemMap.get(view);
        if (item == null) {
            return false;
        }
        if (item.eventId.getId() > 0) {
            mActivityContext.getStatsLogManager().logger().log(item.eventId);
        }
        if (item.clickListener.onLongClick(view)) {
            close(true);
            return true;
        }
        return false;
    }

    @Override
    public boolean onControllerInterceptTouchEvent(MotionEvent ev) {
        if (ev.getAction() != MotionEvent.ACTION_DOWN) {
            return false;
        }
        if (getPopupContainer().isEventOverView(this, ev)) {
            return false;
        }
        close(true);
        return true;
    }

    @Override
    protected boolean isOfType(int type) {
        return (type & TYPE_OPTIONS_POPUP) != 0;
    }

    public void setShouldAddArrow(boolean shouldAddArrow) {
        mShouldAddArrow = shouldAddArrow;
    }

    @Override
    protected boolean shouldAddArrow() {
        return mShouldAddArrow;
    }

    @Override
    protected void getTargetObjectLocation(Rect outPos) {
        mTargetRect.roundOut(outPos);
    }

    @Override
    public void assignMarginsAndBackgrounds(ViewGroup viewGroup) {
        assignMarginsAndBackgrounds(viewGroup, mColors[0]);
        // last shortcut doesn't need bottom margin
        final int count = viewGroup.getChildCount() - 1;
        for (int i = 0; i < count; i++) {
            // These are shortcuts and not shortcut containers, but they still need bottom margin
            MarginLayoutParams mlp = (MarginLayoutParams) viewGroup.getChildAt(i).getLayoutParams();
            mlp.bottomMargin = mChildContainerMargin;
        }
        // Cards mode: repaint each row as its own rounded, softly tinted card.
        // The super call above assigns the continuous-sheet backgrounds, so this
        // must run afterwards.
        for (int i = 0; i < viewGroup.getChildCount(); i++) {
            paintRowCard(viewGroup.getChildAt(i), i);
        }
    }

    private static void paintRowCard(View row, int index) {
        Context context = row.getContext();
        int accent = accentFor(context, index);
        float density = context.getResources().getDisplayMetrics().density;
        int surface = com.unbolt.home.theme.LauncherThemeController.INSTANCE.presetSurface(context);
        if (surface == 0) {
            surface = com.unbolt.home.launcher.util.Themes.getAttrColor(context, R.attr.popupColorPrimary);
        }
        int radius = com.unbolt.home.theme.LauncherThemeController.INSTANCE.presetRadiusPx(context);
        int fill = androidx.core.graphics.ColorUtils.blendARGB(surface, accent, 0.45f);
        android.graphics.drawable.GradientDrawable card = new android.graphics.drawable.GradientDrawable();
        card.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
        card.setColor(fill);
        card.setCornerRadius(radius);
        card.setStroke(Math.max(1, Math.round(density)),
                androidx.core.graphics.ColorUtils.setAlphaComponent(accent, 0x66));
        row.setBackground(card);
    }

    public static <T extends Context & ActivityContext> OptionsPopupView<T> show(
            ActivityContext activityContext,
            RectF targetRect,
            List<OptionItem> items,
            boolean shouldAddArrow) {
        return show(activityContext, targetRect, items, shouldAddArrow, 0 /* width */);
    }

    @Nullable
    private static <T extends Context & ActivityContext> OptionsPopupView<T> show(
            @Nullable ActivityContext activityContext,
            RectF targetRect,
            List<OptionItem> items,
            boolean shouldAddArrow,
            int width) {
        if (activityContext == null) {
            return null;
        }
        OptionsPopupView<T> popup = (OptionsPopupView<T>) activityContext.getLayoutInflater()
                .inflate(R.layout.longpress_options_menu, activityContext.getDragLayer(), false);
        popup.mTargetRect = targetRect;
        popup.setShouldAddArrow(shouldAddArrow);

        int rowIndex = 0;
        for (OptionItem item : items) {
            DeepShortcutView view = popup.inflateAndAdd(R.layout.system_shortcut, popup);
            if (width > 0) {
                view.getLayoutParams().width = width;
            }
            view.getIconView().setBackgroundDrawable(item.icon);
            view.getBubbleText().setText(item.label);
            styleOptionRow(view, item, rowIndex);
            view.setOnClickListener(popup);
            view.setOnLongClickListener(popup);
            popup.mItemMap.put(view, item);
            rowIndex++;
        }

        popup.show();
        return popup;
    }

    /**
     * Colours one long-press row with the family accent, matching the other
     * Unbolt apps: a single accent (manual scheme, else the preset primary)
     * tints the glyph, while the label keeps the family text colour.
     */
    public static void styleOptionRow(DeepShortcutView view, OptionItem item, int index) {
        View icon = view.getIconView();
        if (icon == null) {
            return;
        }
        Context context = view.getContext();
        int accent = accentFor(context, index);
        float density = context.getResources().getDisplayMetrics().density;
        int chipSize = Math.round(40 * density);

        ViewGroup.LayoutParams lp = icon.getLayoutParams();
        lp.width = chipSize;
        lp.height = chipSize;
        icon.setLayoutParams(lp);
        icon.setBackgroundTintList(null);

        int surface = com.unbolt.home.theme.LauncherThemeController.INSTANCE.presetSurface(context);
        if (surface == 0) {
            surface = com.unbolt.home.launcher.util.Themes.getAttrColor(context, R.attr.popupColorPrimary);
        }

        // A soft accent chip behind the glyph — the same pale treatment as the
        // settings destination cards, not a solid square — with the glyph in its
        // own accent so every row still reads as its family colour.
        int chipFill = androidx.core.graphics.ColorUtils.blendARGB(surface, accent, 0.32f);
        android.graphics.drawable.GradientDrawable chip = new android.graphics.drawable.GradientDrawable();
        chip.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
        chip.setColor(chipFill);
        float chipRadius = Math.min(chipSize / 2f,
                com.unbolt.home.theme.LauncherThemeController.INSTANCE.presetRadiusPx(context) * 0.6f);
        chip.setCornerRadius(chipRadius);
        chip.setStroke(Math.max(1, Math.round(density)),
                androidx.core.graphics.ColorUtils.setAlphaComponent(accent, 0x66));

        Drawable glyph = item.icon.mutate();
        glyph.setTint(accent);
        glyph.setTintMode(android.graphics.PorterDuff.Mode.SRC_IN);
        int inset = Math.round(8 * density);
        icon.setBackground(new android.graphics.drawable.LayerDrawable(new Drawable[]{
                chip, new android.graphics.drawable.InsetDrawable(glyph, inset, inset, inset, inset)}));

        view.getBubbleText().setPadding(chipSize + Math.round(24 * density), 0, 0, 0);
    }

    /**
     * Returns the list of supported actions
     */
    public static ArrayList<OptionItem> getOptions(Launcher launcher) {
        return LauncherOptionsPopup.INSTANCE.getLauncherOptions(
            launcher,
            OptionsPopupView::toggleHomeScreenLock,
            OptionsPopupView::startSystemSettings,
            OptionsPopupView::enterHomeGardening,
            OptionsPopupView::enterAllApps,
            OptionsPopupView::startWallpaperPicker,
            OptionsPopupView::onWidgetsClicked,
            OptionsPopupView::startSettings
        );
    }

    /**
     * Used by the options to open All Apps.
     */
    public static boolean enterAllApps(View view) {
        Launcher launcher = Launcher.getLauncher(view.getContext());
        launcher.getStatsLogManager().keyboardStateManager().setLaunchedFromA11y(true);
        launcher.getStateManager().goToState(ALL_APPS);
        return true;
    }

    private static boolean enterHomeGardening(View view) {
        Launcher launcher = Launcher.getLauncher(view.getContext());
        launcher.getStateManager().goToState(EDIT_MODE);
        return true;
    }

    private static boolean onWidgetsClicked(View view) {
        return Launcher.getLauncher(view.getContext()).openWidgetPicker();
    }

    private static boolean startSettings(View view) {
        TestLogging.recordEvent(TestProtocol.SEQUENCE_MAIN, "start: startSettings");
        Launcher launcher = Launcher.getLauncher(view.getContext());
        Intent intent = new Intent(Intent.ACTION_APPLICATION_PREFERENCES)
                .setPackage(launcher.getPackageName())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        launcher.startActivitySafely(view, intent, placeholderInfo(intent));
        return true;
    }

    /**
     * Event handler for the wallpaper picker button that appears after a long press
     * on the home screen.
     */
    private static boolean startWallpaperPicker(View v) {
        Launcher launcher = Launcher.getLauncher(v.getContext());
        if (!Utilities.isWallpaperAllowed(launcher)) {
            String message = launcher.getStringCache() != null
                    ? launcher.getStringCache().disabledByAdminMessage
                    : launcher.getString(R.string.msg_disabled_by_admin);
            Toast.makeText(launcher, message, Toast.LENGTH_SHORT).show();
            return false;
        }
        Intent intent = new Intent(Intent.ACTION_SET_WALLPAPER)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .putExtra(EXTRA_WALLPAPER_OFFSET,
                        launcher.getWorkspace().getWallpaperOffsetForCenterPage())
                .putExtra(EXTRA_WALLPAPER_LAUNCH_SOURCE, "app_launched_launcher");
        if (!Utilities.showStyleWallpapers(launcher)) {
            intent.putExtra(EXTRA_WALLPAPER_FLAVOR, "wallpaper_only");
        } else {
            intent.putExtra(EXTRA_WALLPAPER_FLAVOR, "focus_wallpaper");
        }
        return launcher.startActivitySafely(v, intent, placeholderInfo(intent)) != null;
    }

    private static boolean toggleHomeScreenLock(View v) {
        Context context = v.getContext();
        MSDLPlayerWrapper mMSDLPlayerWrapper = MSDLPlayerWrapper.INSTANCE.get(context);
        PreferenceManager2 preferenceManager2 = PreferenceManager2.getInstance(context);
        boolean oldValue = PreferenceCacheExtensionsKt.firstCached(preferenceManager2.getLockHomeScreen());
        com.patrykmichalik.opto.core.PreferenceExtensionsKt.setBlocking(preferenceManager2.getLockHomeScreen(), !oldValue);
        if (oldValue) {
            mMSDLPlayerWrapper.playToken(MSDLToken.UNLOCK);
        } else {
            mMSDLPlayerWrapper.playToken(MSDLToken.LOCK);
        }
        return true;
    }

    private static boolean startSystemSettings(View v) {
        final Launcher launcher = Launcher.getLauncher(v.getContext());
        final Intent intent = new Intent(Settings.ACTION_SETTINGS);
        return launcher.startActivitySafely(v, intent, placeholderInfo(intent)) != null;
    }

    static WorkspaceItemInfo placeholderInfo(Intent intent) {
        WorkspaceItemInfo placeholderInfo = new WorkspaceItemInfo();
        placeholderInfo.intent = intent;
        placeholderInfo.container = LauncherSettings.Favorites.CONTAINER_SETTINGS;
        return placeholderInfo;
    }

    public static class OptionItem {

        // Used to create AccessibilityNodeInfo in AccessibilityActionsView.java.
        public final int labelRes;

        public final CharSequence label;
        public final Drawable icon;
        public final EventEnum eventId;
        public final OnLongClickListener clickListener;

        public OptionItem(Context context, int labelRes, int iconRes, EventEnum eventId,
                OnLongClickListener clickListener) {
            this.labelRes = labelRes;
            this.label = context.getText(labelRes);
            this.icon = ContextCompat.getDrawable(context, iconRes);
            this.eventId = eventId;
            this.clickListener = clickListener;
        }

        public OptionItem(CharSequence label, Drawable icon, EventEnum eventId,
                OnLongClickListener clickListener) {
            this.labelRes = 0;
            this.label = label;
            this.icon = icon;
            this.eventId = eventId;
            this.clickListener = clickListener;
        }
    }
}
