/*
 * Copyright (C) 2021 The Android Open Source Project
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

package com.unbolt.home.launcher.widget.picker.search;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.ImageButton;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.unbolt.home.launcher.ExtendedEditText;
import com.unbolt.home.launcher.R;

import com.unbolt.home.font.FontManager;
import com.unbolt.home.theme.drawable.DrawableTokens;
import com.unbolt.home.theme.preset.ThemePaletteRole;
import com.unbolt.home.ui.surface.UnboltSurfaces;

/**
 * View for a search bar with an edit text with a cancel button.
 */
public class LauncherWidgetsSearchBar extends LinearLayout implements WidgetsSearchBar {
    private WidgetsSearchBarController mController;
    private ExtendedEditText mEditText;
    private ImageButton mCancelButton;

    public LauncherWidgetsSearchBar(Context context) {
        this(context, null, 0);
    }

    public LauncherWidgetsSearchBar(@NonNull Context context,
            @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public LauncherWidgetsSearchBar(@NonNull Context context, @Nullable AttributeSet attrs,
            int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    @Override
    public void initialize(WidgetsSearchDataProvider dataProvider,
            SearchModeListener searchModeListener) {
        mController = new WidgetsSearchBarController(
                new SimpleWidgetsSearchAlgorithm(dataProvider),
                mEditText, mCancelButton, searchModeListener);
    }

    @Override
    public void reset() {
        mController.clearSearchResult();
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        mEditText = findViewById(R.id.widgets_search_bar_edit_text);
        mCancelButton = findViewById(R.id.widgets_search_cancel_button);
        // Widget picker search field uses the same preset card as the drawer
        // search field: preset surface, hairline border, preset corner radius.
        setBackground(UnboltSurfaces.card(getContext(), ThemePaletteRole.SurfaceHigh,
                ThemePaletteRole.Line, 1f, Integer.MAX_VALUE));
        mEditText.setTextColor(UnboltSurfaces.color(getContext(), ThemePaletteRole.Text));
        mEditText.setHintTextColor(UnboltSurfaces.color(getContext(), ThemePaletteRole.Dim));

        FontManager fontManager = FontManager.INSTANCE.get(getContext());
        fontManager.setCustomFont(mEditText, R.id.font_body_medium);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        mController.onDestroy();
    }

    @Override
    public boolean isSearchBarFocused() {
        return mEditText.isFocused();
    }

    @Override
    public void clearSearchBarFocus() {
        mController.clearFocus();
    }
}
