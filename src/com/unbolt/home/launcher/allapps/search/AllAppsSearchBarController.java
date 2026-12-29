/*
 * Copyright (C) 2015 The Android Open Source Project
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
package com.unbolt.home.launcher.allapps.search;

import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.SpannableStringBuilder;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.style.SuggestionSpan;
import android.util.Log;
import android.view.KeyEvent;
import android.view.inputmethod.EditorInfo;
import android.widget.TextView;
import android.widget.TextView.OnEditorActionListener;

import com.unbolt.home.launcher.ExtendedEditText;
import com.unbolt.home.launcher.Utilities;
import com.unbolt.home.launcher.allapps.BaseAllAppsAdapter.AdapterItem;
import com.unbolt.home.launcher.search.SearchAlgorithm;
import com.unbolt.home.launcher.search.SearchCallback;
import com.unbolt.home.launcher.views.ActivityContext;

/**
 * An interface to a search box that AllApps can command.
 */
public class AllAppsSearchBarController
        implements TextWatcher, OnEditorActionListener, ExtendedEditText.OnBackKeyListener {

    private static final String TAG = "AllAppsSearchBarController";
    // Typing fires a text change per keystroke and every search walks the full app list (and may
    // query shortcuts / a search session). Coalesce a burst of keystrokes into one search so a
    // low-end device doesn't queue a search per character.
    private static final long SEARCH_DEBOUNCE_MS = 120;
    protected ActivityContext mLauncher;
    protected SearchCallback<AdapterItem> mCallback;
    protected ExtendedEditText mInput;
    protected String mQuery;
    private String[] mTextConversions;

    protected SearchAlgorithm<AdapterItem> mSearchAlgorithm;

    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final Runnable mSearchRunnable = () -> {
        if (mSearchAlgorithm == null || mQuery == null || mQuery.isEmpty()) {
            return;
        }
        mSearchAlgorithm.cancel(false);
        mSearchAlgorithm.doSearch(mQuery, mTextConversions, mCallback);
    };

    public void setVisibility(int visibility) {
        mInput.setVisibility(visibility);
    }

    /**
     * Sets the references to the apps model and the search result callback.
     */
    public final void initialize(
            SearchAlgorithm<AdapterItem> searchAlgorithm, ExtendedEditText input,
            ActivityContext launcher, SearchCallback<AdapterItem> callback) {
        mCallback = callback;
        mLauncher = launcher;

        mInput = input;
        mInput.addTextChangedListener(this);
        mInput.setOnEditorActionListener(this);
        mInput.setOnBackKeyListener(this);
        mSearchAlgorithm = searchAlgorithm;
    }

    @Override
    public void beforeTextChanged(CharSequence charSequence, int i, int i1, int i2) {
        // Do nothing
    }

    @Override
    public void onTextChanged(CharSequence s, int start, int before, int count) {
        mTextConversions = extractTextConversions(s);
    }

    /**
     * Extract text conversions from composing text and send them for search.
     */
    public static String[] extractTextConversions(CharSequence text) {
        if (text instanceof SpannableStringBuilder) {
            SpannableStringBuilder spanned = (SpannableStringBuilder) text;
            SuggestionSpan[] suggestionSpans =
                spanned.getSpans(0, text.length(), SuggestionSpan.class);
            if (suggestionSpans != null && suggestionSpans.length > 0) {
                spanned.removeSpan(suggestionSpans[0]);
                return suggestionSpans[0].getSuggestions();
            }
        }
        return null;
    }

    @Override
    public void afterTextChanged(final Editable s) {
        mQuery = Utilities.trim(s);
        mHandler.removeCallbacks(mSearchRunnable);
        if (mQuery.isEmpty()) {
            mCallback.clearSearchResult();
        } else {
            mHandler.postDelayed(mSearchRunnable, SEARCH_DEBOUNCE_MS);
        }
    }

    public void refreshSearchResult() {
        if (TextUtils.isEmpty(mQuery)) {
            return;
        }
        // If play store continues auto updating an app, we want to show partial result.
        mHandler.removeCallbacks(mSearchRunnable);
        mSearchAlgorithm.cancel(false);
        mSearchAlgorithm.doSearch(mQuery, mCallback);
    }

    @Override
    public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {

        if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_GO || (
                actionId == EditorInfo.IME_NULL && event != null
                        && event.getAction() == KeyEvent.ACTION_DOWN)) {
            if (actionId == EditorInfo.IME_NULL) {
                Log.i(TAG, "User pressed ENTER key");
            } else {
                Log.i(TAG, "User tapped ime search button");
            }
            // selectFocusedView should return SearchTargetEvent that is passed onto onClick
            return mLauncher.getAppsView().getMainAdapterProvider().launchHighlightedItem();
        }
        return false;
    }

    @Override
    public boolean onBackKey() {
        // Only hide the search field if there is no query
        String query = Utilities.trim(mInput.getEditableText().toString());
        if (!query.isEmpty()) {
            reset();
            return true;
        }
        return false;
    }

    /**
     * Resets the search bar state.
     */
    public void reset() {
        mHandler.removeCallbacks(mSearchRunnable);
        // Cancel any in-flight search so a late-arriving result can't re-enter the search
        // state after the drawer has closed (see afterTextChanged/refreshSearchResult, which
        // also cancel before starting a new search).
        if (mSearchAlgorithm != null) {
            mSearchAlgorithm.cancel(true);
        }
        mCallback.clearSearchResult();
        mInput.reset();
        mInput.clearFocus();
        mInput.hideKeyboard();
        mQuery = null;
    }

    /**
     * Focuses the search field to handle key events.
     */
    public void focusSearchField() {
        mInput.showKeyboard();
    }

    /**
     * Returns whether the search field is focused.
     */
    public boolean isSearchFieldFocused() {
        return mInput.isFocused();
    }
}
