package com.unbolt.home.compatlib.eleven;

import androidx.annotation.NonNull;
import androidx.annotation.RequiresApi;
import com.unbolt.home.compatlib.ActivityManagerCompat;
import com.unbolt.home.compatlib.ActivityOptionsCompat;
import com.unbolt.home.compatlib.ten.QuickstepCompatFactoryVQ;

@RequiresApi(30)
public class QuickstepCompatFactoryVR extends QuickstepCompatFactoryVQ {

    @NonNull
    @Override
    public ActivityManagerCompat getActivityManagerCompat() {
        return new ActivityManagerCompatVR();
    }

    @NonNull
    @Override
    public ActivityOptionsCompat getActivityOptionsCompat() {
        return new ActivityOptionsCompatVR();
    }
}
