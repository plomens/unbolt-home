/*
 * Copyright (C) 2025 The Android Open Source Project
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

package android.platform.test.rule

import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement

/*
 * Local stand-ins for the AOSP platform-test device rules.
 *
 * The widgetpicker tests were written inside the Android platform tree, where
 * `android.platform.test.rule` comes from the platform test libraries. That
 * library is not published to Maven, so the JVM unit tests could not compile
 * here at all (2026-12-23). These are JVM unit tests: the device filter has no
 * meaning on the JVM, so the annotation is data and the rule is a pass-through.
 * Instrumentation runs still get the real rule from the platform tree.
 */

/** The device classes the platform rules know about (only the used ones). */
enum class DeviceProduct {
    CF_PHONE,
    CF_TABLET,
}

/** Marks which devices a test is meant for. */
@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION)
annotation class AllowedDevices(
    val allowed: Array<DeviceProduct> = [],
    val excluded: Array<DeviceProduct> = [],
)

/** Enforces [AllowedDevices]; a no-op on the JVM. */
class LimitDevicesRule : TestRule {
    override fun apply(base: Statement, description: Description): Statement = base
}
