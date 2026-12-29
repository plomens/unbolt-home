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
package com.unbolt.home.launcher.allapps;

import android.content.Context;
import android.os.Process;
import android.os.UserHandle;
import android.text.TextUtils;

import com.unbolt.home.launcher.model.data.AppInfo;
import com.unbolt.home.launcher.pm.UserCache;
import com.unbolt.home.launcher.util.LabelComparator;
import com.unbolt.home.allapps.LauncherSorting;

import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * A comparator to arrange items based on user profiles.
 */
public class AppInfoComparator implements Comparator<AppInfo> {

    private final UserCache mUserManager;
    private final UserHandle mMyUser;
    private final LabelComparator mLabelComparator;
    private final Context mContext;

    // Unbolt: drawer sort mode + cached usage/install data. Refreshed by
    // AlphabeticalAppsList#onAppsUpdated so that a live preference change is
    // picked up without rebuilding the comparator.
    private String mSortMode = LauncherSorting.MODE_ALPHABETICAL;
    private Map<String, Integer> mUsageCounts = Collections.emptyMap();
    private final Map<String, Long> mInstallTimes = new HashMap<>();

    public AppInfoComparator(Context context) {
        mContext = context.getApplicationContext();
        mUserManager = UserCache.INSTANCE.get(context);
        mMyUser = Process.myUserHandle();
        mLabelComparator = new LabelComparator();
        refreshSort();
    }

    /**
     * Re-reads the drawer sort preference and, when it actually needs them,
     * the usage statistics that back the "most used" order.
     */
    public void refreshSort() {
        String mode = LauncherSorting.drawerSortMode(mContext);
        if (!mode.equals(mSortMode) || mUsageCounts.isEmpty()) {
            mSortMode = mode;
            mUsageCounts = LauncherSorting.MODE_MOST_USED.equals(mode)
                    ? LauncherSorting.usageCounts(mContext)
                    : Collections.emptyMap();
        }
    }

    @Override
    public int compare(AppInfo a, AppInfo b) {
        if (LauncherSorting.MODE_MOST_USED.equals(mSortMode)) {
            int usage = Integer.compare(
                    mUsageCounts.getOrDefault(b.getTargetPackage(), 0),
                    mUsageCounts.getOrDefault(a.getTargetPackage(), 0));
            if (usage != 0) {
                return usage;
            }
        } else if (LauncherSorting.MODE_RECENT_INSTALLED.equals(mSortMode)) {
            int installed = Long.compare(
                    installTime(b.getTargetPackage()), installTime(a.getTargetPackage()));
            if (installed != 0) {
                return installed;
            }
        }
        // Order by the title in the current locale
        int result = mLabelComparator.compare(
                a.title == null ? "" : a.title.toString(),
                b.title == null ? "" : b.title.toString());
        // Group app list by sectionName before sorting for Simplified Chinese only
        if (isSimpledChineseLocale()) {
            result += a.sectionName.compareTo(b.sectionName) * 10;
        }
        if (result != 0) {
            return result;
        }

        // If labels are same, compare component names
        result = a.componentName.compareTo(b.componentName);
        if (result != 0) {
            return result;
        }

        if (mMyUser.equals(a.user)) {
            return -1;
        } else {
            Long aUserSerial = mUserManager.getSerialNumberForUser(a.user);
            Long bUserSerial = mUserManager.getSerialNumberForUser(b.user);
            return aUserSerial.compareTo(bUserSerial);
        }
    }

    private long installTime(String packageName) {
        if (packageName == null) {
            return 0L;
        }
        Long cached = mInstallTimes.get(packageName);
        if (cached != null) {
            return cached;
        }
        long value = 0L;
        try {
            value = mContext.getPackageManager()
                    .getPackageInfo(packageName, 0).firstInstallTime;
        } catch (Exception ignored) {
            // Uninstalled between the model update and this comparison.
        }
        mInstallTimes.put(packageName, value);
        return value;
    }

    private boolean isSimpledChineseLocale() {
        final Locale defaultLocale = Locale.getDefault();
        return "zh".equals(defaultLocale.getLanguage()) &&
                ("CN".equals(defaultLocale.getCountry()) || "Hans".equals(defaultLocale.getScript()));
    }
}
