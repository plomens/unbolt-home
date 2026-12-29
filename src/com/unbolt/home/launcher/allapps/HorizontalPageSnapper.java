/*
 * Copyright (C) 2026 Unbolt Home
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
package com.unbolt.home.launcher.allapps;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

/**
 * Snaps a horizontally laid out app drawer to whole pages once a fling settles.
 * Only the scroll position moves, so the cost is a single smooth scroll when the
 * user stops dragging; the vertical grid never installs this listener.
 */
public class HorizontalPageSnapper extends RecyclerView.OnScrollListener {

    private boolean mSnapping;

    @Override
    public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
        if (newState != RecyclerView.SCROLL_STATE_IDLE) {
            return;
        }
        if (mSnapping) {
            mSnapping = false;
            return;
        }
        final int pageWidth = recyclerView.getWidth()
                - recyclerView.getPaddingLeft() - recyclerView.getPaddingRight();
        if (pageWidth <= 0) {
            return;
        }
        final int scroll = recyclerView.computeHorizontalScrollOffset();
        final int page = Math.round(scroll / (float) pageWidth);
        final int target = page * pageWidth;
        final int delta = target - scroll;
        if (delta == 0) {
            return;
        }
        mSnapping = true;
        recyclerView.post(() -> recyclerView.smoothScrollBy(delta, 0));
    }
}
