// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.smartspace.provider

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.SpannableString
import android.text.Spanned
import android.text.format.DateFormat
import com.unbolt.home.smartspace.DotMatrixSpan
import com.unbolt.home.smartspace.model.SmartspaceAction
import com.unbolt.home.smartspace.model.SmartspaceScores
import com.unbolt.home.smartspace.model.SmartspaceTarget
import com.unbolt.home.util.broadcastReceiverFlow
import com.unbolt.home.launcher.R
import java.util.Date
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

/**
 * The dot-matrix clock: the current time drawn with [DotMatrixSpan] and the
 * date as the subtitle. It is the R1-sized take on Nothing's dot-matrix
 * widgets - one cached bitmap, no animations, no wakeups beyond the minute
 * tick the system already broadcasts.
 */
class DotMatrixClockProvider(context: Context) :
    SmartspaceDataSource(
        context,
        R.string.smartspace_dot_matrix_clock,
        { smartspaceDotMatrixClock },
    ) {

    override val internalTargets = broadcastReceiverFlow(
        context,
        IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        },
    )
        .onStart { emit(Intent(Intent.ACTION_TIME_CHANGED)) }
        .map { listOf(buildTarget()) }

    private fun buildTarget(): SmartspaceTarget {
        val now = Date()
        val time = DateFormat.getTimeFormat(context).format(now).uppercase()
        val date = DateFormat.getMediumDateFormat(context).format(now)
        val label = SpannableString(time).apply {
            setSpan(DotMatrixSpan(time), 0, time.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return SmartspaceTarget(
            id = "dotMatrixClock-$time",
            headerAction = SmartspaceAction(
                id = "dotMatrixClockAction",
                title = label,
                subtitle = date,
            ),
            score = SmartspaceScores.SCORE_CLOCK,
            featureType = SmartspaceTarget.FeatureType.FEATURE_UNDEFINED,
        )
    }
}
