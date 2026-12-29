/*
 * Copyright 2021, Lawnchair
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.unbolt.home.ui.preferences.components.layout

import kotlinx.coroutines.withContext
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.size
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.unbolt.home.ui.theme.UnboltTheme
import com.unbolt.home.launcher.R

@OptIn(ExperimentalMaterial3Api::class)
@Suppress("UNUSED_PARAMETER")
@Composable
fun TopBar(
    backArrowVisible: Boolean,
    label: String,
    isExpandedScreen: Boolean,
    modifier: Modifier = Modifier,
    brandTitle: Boolean = false,
    brandPill: Boolean = false,
    // Every page header is a plain bar — no card surface or outline, the same
    // cardless kicker/headline PolyQon uses.
    flat: Boolean = true,
    subtitle: String? = null,
    scrollBehavior: TopAppBarScrollBehavior? = null,
    onHelpClick: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val buttonPadding = 4.dp
    val colors = UnboltTheme.colors()
    val shape = UnboltTheme.shapes.card
    val appBarColors = TopAppBarDefaults.topAppBarColors().copy(
        containerColor = Color.Transparent,
        scrolledContainerColor = Color.Transparent,
        navigationIconContentColor = colors.text,
        titleContentColor = colors.text,
        actionIconContentColor = colors.dim,
    )

    // PolyQon's header: wordmark left, then the status pill pushed right
    // (margin-left: auto) sitting 12 px before the ? chip, then the theme chip.
    // 12 dp is the gap between every header item.
    val actionContent: @Composable RowScope.() -> Unit = {
        Row(
            modifier = Modifier.padding(horizontal = buttonPadding),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (brandPill) {
                RootPillBadge()
            }
            if (onHelpClick != null) {
                FamilyHelpChip(
                    onClick = onHelpClick,
                    contentLabel = stringResource(R.string.tutorial_help_action),
                )
            }
            actions()
            FamilyThemeChip()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            // PolyQon's header rule: one 1 dp hairline at the
            // header block's bottom edge, full width, same colour as the border
            // variable (#36415C) the web suite uses.
            .drawWithContent {
                drawContent()
                drawRect(
                    color = Color(0xFF36415C),
                    topLeft = Offset(0f, size.height - 1.dp.toPx()),
                    size = Size(size.width, 1.dp.toPx()),
                )
            }
            .padding(start = 0.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
    ) {
        val barModifier = modifier
            .fillMaxWidth()
            .then(
                if (flat) Modifier
                else Modifier
                    .clip(shape)
                    .background(colors.surface)
                    .border(1.dp, colors.border, shape)
            )
            .then(
                if (flat) Modifier
                else Modifier.drawBehind {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            listOf(Color.Transparent, colors.blue.copy(alpha = 0.55f), Color.Transparent),
                        ),
                        topLeft = Offset(0f, size.height - 1.dp.toPx()),
                        size = Size(size.width, 1.dp.toPx()),
                    )
                }
            )
        TopAppBar(
            modifier = barModifier,
            title = {
                // The family "U" mark sits at the header's top-left, 12 dp
                // before the title.
                Row(
                    // TopAppBar adds 16 dp to the title slot; the mark is measured at
                    // 12 dp from the screen edge in Unpaq, so pull back the remaining 4.
                    modifier = Modifier.offset(x = (-4.2).dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FamilyMark()
                    Spacer(Modifier.width(12.dp))
                    if (brandTitle) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                UnboltWordmark()
                                if (label.isNotEmpty()) {
                                    Text(
                                        text = label.uppercase(),
                                        style = UnboltTheme.type.monoMicro,
                                        color = colors.dim,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    } else {
                        // PolyQon's page intro: a headline with a short accent rule
                        // under it, then the purpose line. No card, no grey bar.
                        Column {
                            Text(
                                text = label,
                                style = UnboltTheme.type.section,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (flat) {
                                Spacer(Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .width(38.dp)
                                        .height(2.dp)
                                        .clip(RoundedCornerShape(1.dp))
                                        .background(colors.blue),
                                )
                            }

                        }
                    }
                }
            },
            actions = actionContent,
            navigationIcon = {
                if (backArrowVisible) {
                    Box(modifier = Modifier.padding(horizontal = buttonPadding)) {
                        ClickableIcon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            onClick = { backDispatcher?.onBackPressed() },
                            contentDescription = stringResource(R.string.navigate_up),
                            tint = colors.text,
                        )
                    }
                }
            },
            scrollBehavior = scrollBehavior,
            colors = appBarColors,
            windowInsets = WindowInsets(0, 0, 0, 0),
        )
    }
}

/** Family root pill: 28 dp, 11 dp padding, 7 dp dot, placed 12 dp after the wordmark. */
@Composable
private fun RootPillBadge() {
    val colors = UnboltTheme.colors()
    val context = LocalContext.current
    var rooted by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(Unit) {
        rooted = withContext(kotlinx.coroutines.Dispatchers.IO) {
            // Two honest signals: a superuser grant, or a KernelSU/Magisk manager
            // installed on the device. The launcher's own UID is often not on the
            // KSU allow-list, so the package check keeps the pill truthful there.
            val manager = try {
                context.packageManager.getPackageInfo("com.rifsxd.ksunext", 0)
                true
            } catch (e: Throwable) {
                try {
                    context.packageManager.getPackageInfo("me.weishu.kernelsu", 0)
                    true
                } catch (e2: Throwable) {
                    try {
                        context.packageManager.getPackageInfo("com.topjohnwu.magisk", 0)
                        true
                    } catch (e3: Throwable) {
                        false
                    }
                }
            }
            if (manager) true else try {
                val process = ProcessBuilder("su", "-c", "id").redirectErrorStream(true).start()
                val out = process.inputStream.bufferedReader().readText()
                process.waitFor()
                out.contains("uid=0")
            } catch (e: Throwable) {
                false
            }
        }
    }
    val isRoot = rooted == true
    val green = Color(0xFF30D158)
    val dot = if (isRoot) green else Color(0xFFFF6A3D)
    // Suite rule: with root, the 7 dp dot cross-fades
    // green #30D158 <-> family blue #3787FF on a 1.8 s ease-in-out cycle.
    // Without root it stays a static lava #FF6A3D. Only the dot's colour moves;
    // the pill fill, border and 28 dp geometry are fixed. Reduced motion holds green.
    val reduceMotion = remember {
        try {
            android.provider.Settings.Global.getFloat(
                context.contentResolver,
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f,
            ) == 0f
        } catch (e: Throwable) {
            false
        }
    }
    val rootBlue = Color(0xFF3787FF)
    // One clock for both surfaces: the dot runs green -> blue, the ring runs
    // blue -> green on the same phase, so they are always opposite.
    // The phase is read only in the draw phase below, never in composition: the
    // pill animates at 120 fps without recomposing the bar every frame.
    val phaseAnim = if (isRoot && !reduceMotion) {
        val transition = rememberInfiniteTransition(label = "rootDot")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "rootDotPhase",
        )
    } else null
    Row(
        modifier = Modifier
            .height(28.dp)
            .clip(RoundedCornerShape(999.dp))
            .drawBehind {
                val phase = phaseAnim?.value ?: 0f
                val dotColor = if (isRoot) androidx.compose.ui.graphics.lerp(green, rootBlue, phase) else dot
                // Ring: blue at rest (dot green), green at the far end of the cycle.
                val ringColor = if (isRoot) {
                    androidx.compose.ui.graphics.lerp(rootBlue, green, phase)
                } else {
                    dot.copy(alpha = 0.45f)
                }
                val radius = size.height / 2
                drawRoundRect(
                    color = dot.copy(alpha = 0.16f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius),
                )
                drawRoundRect(
                    color = ringColor,
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx()),
                )
                drawCircle(
                    color = dotColor,
                    radius = 3.5.dp.toPx(),
                    center = Offset(x = 11.dp.toPx() + 3.5.dp.toPx(), y = radius),
                )
            }
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.size(7.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (rooted == null) "…" else if (isRoot) "Root" else "No root",
            style = UnboltTheme.type.small,
            color = if (isRoot) Color(0xFF30D158) else dot,
        )
    }
}
