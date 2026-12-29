package com.unbolt.home.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.os.Process;

import com.unbolt.home.launcher.util.ComponentKey;
import com.patrykmichalik.opto.core.PreferenceExtensionsKt;

import com.unbolt.home.launcher.dagger.ApplicationContext;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import javax.inject.Inject;

import com.unbolt.home.preferences2.PreferenceManager2;

/**
 * Utility class to filter out components from various lists
 */
public class AppFilter {

    private final Set<ComponentName> mFilteredComponents;

    @Inject
    public AppFilter(@ApplicationContext Context context) {
        mFilteredComponents = Arrays.stream(
                context.getResources().getStringArray(R.array.filtered_components))
                .map(ComponentName::unflattenFromString)
                .collect(Collectors.toSet());
    }

    public boolean shouldShowApp(ComponentName app) {
        return !mFilteredComponents.contains(app);
    }
}
