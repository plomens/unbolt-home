// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home

import android.content.Context
import android.content.Intent
import android.content.pm.ResolveInfo

fun Context.resolveIntent(intent: Intent): ResolveInfo? = packageManager.resolveActivity(intent, 0)
