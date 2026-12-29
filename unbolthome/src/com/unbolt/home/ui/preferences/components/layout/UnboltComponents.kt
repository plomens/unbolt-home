/*
 * Copyright 2026, Unbolt Inc.
 *
 * Licensed under the GPL-3.0-or-later
 */

package com.unbolt.home.ui.preferences.components.layout

import androidx.annotation.DrawableRes
import android.provider.Settings
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.unit.sp
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import com.unbolt.home.ui.preferences.navigation.AdvancedSettings
import com.unbolt.home.ui.preferences.navigation.Appearance
import com.unbolt.home.ui.preferences.navigation.Community
import com.unbolt.home.ui.preferences.navigation.Saved
import com.unbolt.home.ui.preferences.navigation.Gestures
import com.unbolt.home.ui.preferences.navigation.PreferenceRootRoute
import com.unbolt.home.ui.preferences.navigation.Root
import com.unbolt.home.ui.theme.UnboltTheme
import com.unbolt.home.launcher.R

/** Family card radius — PolyQon's outline-only card. */
private const val CARD_RADIUS_DP = 20
/** Card border: accent share of the blend with the theme outline (0.78). */
private const val CARD_BORDER_ACCENT = 0.78f

/**
 * A 1px Unbolt card. Clickable cards keep a 2dp focus ring and a 44dp minimum
 * touch target; non-clickable cards are just the glass stroke and surface.
 */
@Composable
fun UnboltCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    selected: Boolean = false,
    accent: Color? = null,
    // PolyQon-style grid card: slightly dimmer fill and a thin accent outline.
    gridStyle: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(12.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = UnboltTheme.colors()
    val accentColor = accent ?: colors.blue
    // Outline-only family card: 20 dp radius, no fill, no glow.
    val shape = RoundedCornerShape(CARD_RADIUS_DP.dp)
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val pressed by interaction.collectIsPressedAsState()
    // Reduced motion: no press spring, no glow fade — the state change is instant.
    val reduced = UnboltTheme.reducedMotion
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && !reduced) 0.985f else 1f,
        animationSpec = if (reduced) snap() else spring(dampingRatio = 0.55f, stiffness = 700f),
        label = "cardPress",
    )
    // One card style for every Home surface — PolyQon's recipe, the same one
    // Hub's Ui.glowCard applies:
    //   fill    vertical gradient blend(surface, accent, 0.17) -> surface
    //   border  1 dp blend(accent, outline, 0.78)
    //   glow    accent bloom behind the card, no sweep, no second halo
    //   radius  from the theme preset (24 dp default)
    // No rainbow spectrum and no halo stack: a single helper builds every card.
    // Fill is the page surface itself: the card is an outline, not a panel.
    val base = Color.Transparent
    val clickable = onClick != null && enabled
    val stroke = when {
        focused -> accentColor
        selected -> accentColor.copy(alpha = 0.92f)
        else -> androidx.compose.ui.graphics.lerp(accentColor, colors.border, CARD_BORDER_ACCENT)
    }
    Column(
        // The caller's modifier must be applied: a grid card passes Modifier.weight(1f)
        // here, and dropping it laid every second card off-screen (2026-12-07).
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .border(
                    if (focused) 2.dp else 1.dp,
                    stroke, shape,
                )
                .then(
                    if (clickable && onClick != null) {
                        Modifier
                            .clickable(
                                interactionSource = interaction,
                                indication = ripple(color = accentColor),
                                role = Role.Button,
                                onClick = onClick,
                            )
                            .semantics { if (!enabled) disabled() }
                    } else {
                        Modifier.semantics { if (!enabled) disabled() }
                    },
                )
                .padding(contentPadding),
        content = content,
    )
}

/**
 * A destination card used by the settings dashboard and results lists.
 */
@Composable
fun UnboltDestinationCard(
    label: String,
    description: String,
    @DrawableRes icon: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    kicker: String? = null,
    staggerIndex: Int = 0,
    accent: Color? = null,
) {
    val colors = UnboltTheme.colors()
    val accentColor = accent ?: colors.blue
    // Reduced motion: no stagger, no slide-in — the card is simply there.
    val reduced = UnboltTheme.reducedMotion
    var entered by remember { mutableStateOf(reduced) }
    LaunchedEffect(Unit) {
        if (!reduced) {
            delay(40L * staggerIndex)
            entered = true
        }
    }
    val entrance by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = if (reduced) snap() else tween(220),
        label = "cardEntrance",
    )
    UnboltCard(
        modifier = modifier.graphicsLayer {
            alpha = entrance
            translationY = (1f - entrance) * 10.dp.toPx()
        },
        onClick = onClick,
        enabled = enabled,
        selected = selected,
        accent = accentColor,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(UnboltTheme.shapes.input)
                    .background(accentColor.copy(alpha = 0.13f))
                    .border(1.dp, accentColor.copy(alpha = 0.24f), UnboltTheme.shapes.input),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(id = icon),
                    contentDescription = null,
                    tint = when {
                        !enabled -> colors.muted
                        selected -> accentColor
                        else -> colors.dim
                    },
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                if (kicker != null) {
                    Text(
                        text = kicker.uppercase(),
                        style = UnboltTheme.type.monoMicro,
                        color = if (enabled) accentColor else colors.muted,
                    )
                    Spacer(Modifier.height(2.dp))
                }
                Text(
                    text = label,
                    style = UnboltTheme.type.section,
                    color = if (enabled) colors.text else colors.muted,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = description,
                    style = UnboltTheme.type.small,
                    color = if (enabled) colors.dim else colors.muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (enabled) {
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = accentColor.copy(alpha = 0.65f),
                    modifier = Modifier.size(20.dp).rotate(-90f),
                )
            }
        }
    }
}

@Composable
fun UnboltGridCard(
    label: String,
    titleMaxLines: Int = 1,
    description: String? = null,
    @DrawableRes icon: Int,
    onClick: () -> Unit,
    accent: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    staggerIndex: Int = 0,
) {
    val colors = UnboltTheme.colors()
    // Same shape as PolyQon's module tiles: icon on top, title under it, the
    // description along the bottom. A fixed height means every cell in the grid
    // is the same size no matter how long its text is, so rows never stagger and
    // nothing is clipped by a neighbour.
    UnboltCard(
        modifier = modifier.height(GRID_CARD_HEIGHT),
        onClick = onClick,
        enabled = enabled,
        selected = selected,
        accent = accent,
        gridStyle = true,
        contentPadding = PaddingValues(10.dp),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // PolyQon tile chip: 28dp, 8dp radius, 17% accent fill, 16dp icon.
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(accent.copy(alpha = 0.17f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(id = icon),
                    contentDescription = null,
                    tint = if (enabled) accent else colors.muted,
                    modifier = Modifier.size(16.dp),
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = UnboltTheme.type.body.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    lineHeight = 16.sp,
                ),
                color = if (enabled) colors.text else colors.muted,
                maxLines = titleMaxLines,
                overflow = TextOverflow.Ellipsis,
            )
            if (!description.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = description,
                    style = UnboltTheme.type.small,
                    color = if (enabled) colors.dim else colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Every dashboard module cell is this tall, so the grid stays on a rhythm. */
private val GRID_CARD_HEIGHT = 96.dp

private data class DockEntry(
    val route: PreferenceRootRoute,
    val label: String,
    @DrawableRes val icon: Int,
    val accent: Color,
)

/**
 * Root-tab dock used by every top-level settings page. Hidden in two-pane
 * layouts, where the dashboard itself is always visible.
 */
/**
 * Root tab content marker.
 *
 * The dock reserve is applied once by the settings NavHost (it owns the dock and
 * it also shows on drill-down pages), so this must not add its own bottom
 * padding or tab pages would be inset twice while sub-pages stayed covered.
 */
@Composable
fun UnboltRootTab(content: @Composable () -> Unit) {
    content()
}

/** PolyQon-style floating dock for the settings home. */
@Composable
fun UnboltDashboardDock(
    currentRoute: PreferenceRootRoute,
    onNavigate: (PreferenceRootRoute) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = UnboltTheme.colors()
    val shape = UnboltTheme.shapes.card
    val entries = listOf(
        // Same treatment as the Hub dock: every tab keeps its own family
        // colour (blue -> purple -> cyan -> green -> gold), matching the
        // destination cards above and the app docks across the ecosystem.
        DockEntry(Root, stringResource(R.string.dashboard_home_label), R.drawable.ic_dock_home, colors.blue),
        // This slot is the app's own look now, like PolyQon's Appearance tab;
        // launcher style settings stay on the dashboard's Style card.
        DockEntry(Appearance, "Appearance", R.drawable.ic_dock_appearance, colors.purple),
        // Gestures lives on the dashboard; this slot is Saved, like PolyQon.
        // Order and one ink per destination match PolyQon's dock exactly:
        // Home blue, Appearance purple, Saved green, Community cyan, More gold.
        DockEntry(Saved, "Saved", R.drawable.ic_dock_saved, colors.green),
        DockEntry(Community, "Community", R.drawable.ic_dock_community, colors.cyan),
        DockEntry(AdvancedSettings, stringResource(R.string.dashboard_more_label), R.drawable.ic_dock_more, colors.gold),
    )
    val selectedIndex = entries.indexOfFirst { it.route::class == currentRoute::class }.coerceAtLeast(0)
    val selectedEntry = entries[selectedIndex]
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val reducedMotion = UnboltTheme.reducedMotion
    val animationsOn = remember {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) > 0f
    }
    // One gate for every dock animation: the shell motion setting, the system
    // animator scale, and reduced motion all have to agree before anything moves.
    val animate = animationsOn && !reducedMotion
    val dockAccent by animateColorAsState(
        targetValue = selectedEntry.accent,
        animationSpec = if (animate) tween(180) else snap(),
        label = "dockAccent",
    )
    val pillColor by animateColorAsState(
        targetValue = selectedEntry.accent.copy(alpha = 0.14f),
        animationSpec = if (animate) tween(180) else snap(),
        label = "dockPillColor",
    )
    val pillStroke by animateColorAsState(
        targetValue = selectedEntry.accent.copy(alpha = 0.62f),
        animationSpec = if (animate) tween(180) else snap(),
        label = "dockPillStroke",
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 14.dp,
                    shape = shape,
                    ambientColor = dockAccent.copy(alpha = 0.24f),
                    spotColor = dockAccent.copy(alpha = 0.30f),
                )
                .clip(shape)
                .background(androidx.compose.ui.graphics.lerp(colors.surface, dockAccent, 0.16f))
                .border(1.dp, dockAccent.copy(alpha = 0.55f), shape)
                .padding(4.dp)
                .height(48.dp),
        ) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val spacing = 2.dp
                val itemWidth = (maxWidth - spacing * (entries.size - 1)) / entries.size
                // At 240 dp the five tabs are ~41 dp wide: a 10 sp label cannot
                // fit ("Community" needs ~50 dp), so the dock is icon-only there
                // instead of showing five ellipses.
                val showLabels = itemWidth >= 56.dp
                val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
                val column = if (rtl) entries.lastIndex - selectedIndex else selectedIndex
                val targetOffset = (itemWidth + spacing) * column
                val offset by animateDpAsState(
                    targetValue = targetOffset,
                    animationSpec = if (animate) {
                        spring(dampingRatio = 0.9f, stiffness = 500f)
                    } else {
                        snap()
                    },
                    label = "dockPillOffset",
                )
                Box(
                    modifier = Modifier
                        .offset(x = offset)
                        .width(itemWidth)
                        .fillMaxHeight()
                        .clip(UnboltTheme.shapes.input)
                        .background(pillColor)
                        .border(1.dp, pillStroke, UnboltTheme.shapes.input),
                )
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(spacing),
                ) {
                    entries.forEach { entry ->
                        val selected = entry === selectedEntry
                        // Every tab keeps its own family colour; only the selected
                        // one is at full strength (the settings dock looked grey).
                        val tint by animateColorAsState(
                            targetValue = if (selected) entry.accent
                                          else entry.accent.copy(alpha = 0.82f),
                            animationSpec = if (animate) tween(160) else snap(),
                            label = "dockTint",
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(UnboltTheme.shapes.input)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(color = entry.accent),
                                    role = Role.Tab,
                                ) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onNavigate(entry.route)
                                }
                                .padding(vertical = 2.dp)
                                .semantics { this.selected = selected },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                painter = painterResource(id = entry.icon),
                                contentDescription = null,
                                tint = tint,
                                modifier = Modifier.size(18.dp),
                            )
                            if (showLabels) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = entry.label,
                                    style = UnboltTheme.type.micro,
                                    color = tint,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Simple | Advanced mode control. Both choices are 44dp targets.
 */
@Composable
fun UnboltSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val colors = UnboltTheme.colors()
    val shape = UnboltTheme.shapes.input
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.border, shape)
            .padding(4.dp)
            .semantics { contentDescription?.let { this.contentDescription = it } },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { index, label ->
            val selected = selectedIndex == index
            val interaction = remember { MutableInteractionSource() }
            val focused by interaction.collectIsFocusedAsState()
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(UnboltTheme.shapes.input)
                    .background(if (selected) colors.blue else colors.surface)
                    .border(
                        width = if (focused) 2.dp else 0.dp,
                        color = if (focused) colors.borderHot else colors.surface,
                        shape = UnboltTheme.shapes.input,
                    )
                    .clickable(
                        interactionSource = interaction,
                        indication = ripple(color = colors.blue),
                    ) { onSelect(index) }
                    .semantics { this.selected = selected },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = UnboltTheme.type.button,
                    color = if (selected) colors.bg else colors.dim,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                )
            }
        }
    }
}

/**
 * Brand search field. The border turns hot while focused.
 */
@Composable
fun UnboltSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    contentDescription: String? = null,
) {
    val colors = UnboltTheme.colors()
    val shape = UnboltTheme.shapes.input
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clip(shape)
            .background(colors.surface)
            .border(if (focused) 2.dp else 1.dp, if (focused) colors.borderHot else colors.border, shape)
            .padding(start = 10.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = colors.blue,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester ?: remember { FocusRequester() })
                .semantics { contentDescription?.let { this.contentDescription = it } },
            singleLine = true,
            textStyle = UnboltTheme.type.body.copy(color = colors.text),
            cursorBrush = SolidColor(colors.blue),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = {}),
            interactionSource = interaction,
            decorationBox = { innerTextField ->
                Box {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = UnboltTheme.type.body,
                            color = colors.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                }
            },
        )
        if (value.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable { onValueChange("") },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Clear,
                    contentDescription = stringResource(R.string.settings_search_clear),
                    tint = colors.dim,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/**
 * Accordion header used by [PreferenceGroup]. The collapsed header is still a
 * full 44dp target and always shows a one-line summary.
 */
@Composable
fun UnboltAccordionHeader(
    label: String,
    summary: String?,
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color? = null,
) {
    val colors = UnboltTheme.colors()
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val expandedDescription = stringResource(R.string.expanded_label)
    val collapsedDescription = stringResource(R.string.collapsed_label)
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = UnboltTheme.motionOrInstant.quick),
        label = "accordionChevron",
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .border(
                width = if (focused) 2.dp else 0.dp,
                color = if (focused) colors.borderHot else colors.surface,
                shape = UnboltTheme.shapes.input,
            )
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = colors.blue),
            ) { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .semantics {
                stateDescription = if (expanded) expandedDescription else collapsedDescription
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            // PolyQon's `h2` (index.html:142): 700 11 px monospace, uppercase,
            // 1.4 px tracking, dim. No accent rail, no coloured chevron.
            Text(
                text = label.uppercase(),
                color = colors.dim,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 1.4.sp,
            )
            if (!summary.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = summary,
                    style = UnboltTheme.type.small,
                    color = colors.dim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(
            imageVector = Icons.Rounded.KeyboardArrowDown,
            contentDescription = null,
            tint = colors.dim,
            modifier = Modifier.size(16.dp).rotate(rotation),
        )
    }
}

@Composable
fun UnboltHelpLine(
    text: String,
    modifier: Modifier = Modifier,
    color: androidx.compose.ui.graphics.Color? = null,
) {
    Text(
        text = text,
        style = UnboltTheme.type.small,
        color = color ?: UnboltTheme.colors().dim,
        modifier = modifier,
    )
}

data class TutorialStep(
    val title: String,
    val body: String,
)

/**
 * The four tutorial pages, shared by the settings sheet and the first-run
 * screen so both always show the same words and the same count.
 */
@Composable
fun rememberTutorialSteps(): List<TutorialStep> = listOf(
    TutorialStep(
        title = stringResource(R.string.tutorial_step_home_title),
        body = stringResource(R.string.tutorial_step_home_body),
    ),
    TutorialStep(
        title = stringResource(R.string.tutorial_step_style_title),
        body = stringResource(R.string.tutorial_step_style_body),
    ),
    TutorialStep(
        title = stringResource(R.string.tutorial_step_undo_title),
        body = stringResource(R.string.tutorial_step_undo_body),
    ),
    TutorialStep(
        title = stringResource(R.string.tutorial_step_pairs_title),
        body = stringResource(R.string.tutorial_step_pairs_body),
    ),
)

/**
 * The shared Unbolt tutorial sheet, drawn in the same order as PolyQon's tour:
 * step counter with Skip, title, body, dots, then Back / Next (Done on the last
 * step). Colours and type come from [UnboltTheme]; only the layout is shared.
 *
 * Built for the Rabbit R1 (240x320dp): the column scrolls instead of clipping and
 * every action keeps a 48dp touch target. Hardware keys are accelerators, never
 * requirements: the R1 side wheel reports as volume up/down (och1970_holl_key),
 * so volume down = next, volume up = previous; DPAD, Enter, Space and Page keys
 * work too. Power is left to the system - screen off keeps the step because it is
 * rememberSaveable.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnboltTutorialSheet(
    steps: List<TutorialStep>,
    onSkip: () -> Unit,
    onComplete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = UnboltTheme.colors()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var step by rememberSaveable { mutableIntStateOf(0) }
    val current = steps[step.coerceIn(steps.indices)]
    val focusRequester = remember { FocusRequester() }
    val advance = {
        if (step == steps.lastIndex) {
            onComplete()
        } else {
            step += 1
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.text,
        shape = UnboltTheme.shapes.sheet,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .size(width = 42.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(colors.border),
            )
        },
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 20.dp)
                    // Key handling sits outside the scroll container so the
                    // volume wheel never turns into a scroll or volume change.
                    .onPreviewKeyEvent { event ->
                        val isVolume = event.key == Key.VolumeUp || event.key == Key.VolumeDown
                        when {
                            // Consume the matching key-up for volume so the system
                            // volume panel never opens after we used the wheel.
                            event.type == KeyEventType.KeyUp -> isVolume
                            // One step per press: a held wheel must not race to Done.
                            event.nativeKeyEvent.repeatCount > 0 -> isVolume
                            event.key == Key.VolumeDown || event.key == Key.DirectionDown ||
                                event.key == Key.PageDown -> {
                                advance(); true
                            }
                            event.key == Key.VolumeUp || event.key == Key.DirectionUp ||
                                event.key == Key.PageUp -> {
                                if (step > 0) step -= 1; true
                            }
                            event.key == Key.DirectionCenter || event.key == Key.Enter ||
                                event.key == Key.NumPadEnter || event.key == Key.Spacebar -> {
                                advance(); true
                            }
                            else -> false
                        }
                    }
                    .verticalScroll(rememberScrollState())
                    .focusRequester(focusRequester)
                    .focusable(),
            ) {
                LaunchedEffect(Unit) { focusRequester.requestFocus() }
                // 1. Counter and Skip: skipping is allowed on every step.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(
                            R.string.tutorial_progress, step + 1, steps.size,
                        ).uppercase(),
                        style = UnboltTheme.type.monoMicro,
                        color = colors.blue,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = onSkip,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.tutorial_skip),
                            style = UnboltTheme.type.button,
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                // 2. Title: one bold line per step.
                Text(
                    text = current.title,
                    style = UnboltTheme.type.title,
                    color = colors.text,
                )
                Spacer(Modifier.height(4.dp))
                // 3. Body copy.
                Text(
                    text = current.body,
                    style = UnboltTheme.type.body,
                    color = colors.dim,
                )
                Spacer(Modifier.height(12.dp))
                // 4. Step dots: current one tinted, the rest on the border colour.
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(steps.size) { index ->
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (index == step) colors.blue else colors.border),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                // 5. Buttons: Back (from step 2) and the primary Next / Done. Two
                // at most, so the row fits the R1's 240dp width.
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (step > 0) {
                        OutlinedButton(
                            onClick = { step -= 1 },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            shape = UnboltTheme.shapes.input,
                            border = BorderStroke(1.dp, colors.border),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = colors.text,
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.tutorial_back),
                                style = UnboltTheme.type.button,
                                maxLines = 1,
                            )
                        }
                    }
                    Button(
                        onClick = advance,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = UnboltTheme.shapes.input,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.blue,
                            contentColor = colors.bg,
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = if (step == steps.lastIndex) {
                                stringResource(R.string.tutorial_got_it)
                            } else {
                                stringResource(R.string.tutorial_next)
                            },
                            style = UnboltTheme.type.button,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun UnboltSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
) {
    val colors = UnboltTheme.colors()
    Text(
        text = text.uppercase(),
        style = UnboltTheme.type.monoMicro,
        color = if (accent) colors.blue else colors.dim,
        modifier = modifier,
    )
}

/**
 * The Unbolt family wordmark: "Unbolt" in on-surface white followed by the
 * product name in the accent gradient. Mirrors the Hub/Manager/PolyQon title
 * treatment so every app in the ecosystem reads the same at the top.
 */
@Composable
fun UnboltWordmark(
    product: String = "Home",
    modifier: Modifier = Modifier,
    accent: Color? = null,
    accent2: Color? = null,
) {
    val colors = UnboltTheme.colors()
    val gradient = Brush.linearGradient(
        colors = listOf(accent ?: colors.blue, accent2 ?: colors.purple),
        start = Offset(0f, 0f),
        end = Offset(520f, 0f),
    )
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(color = colors.text)) {
                append("Unbolt ")
            }
            withStyle(SpanStyle(brush = gradient)) {
                append(product)
            }
        },
        style = UnboltTheme.type.section,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.2.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}
