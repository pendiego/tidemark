package io.github.pendiego.tidemark

import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.pendiego.tidemark.design.AccentActive
import io.github.pendiego.tidemark.design.AppIcons
import io.github.pendiego.tidemark.design.Bg
import io.github.pendiego.tidemark.design.Ink
import io.github.pendiego.tidemark.design.Ink2
import io.github.pendiego.tidemark.design.Motion
import io.github.pendiego.tidemark.design.MutedInk
import io.github.pendiego.tidemark.design.NavBarMargin
import io.github.pendiego.tidemark.design.PaperLine
import io.github.pendiego.tidemark.design.Space
import io.github.pendiego.tidemark.design.SurfaceWarm
import io.github.pendiego.tidemark.design.TideEasing
import io.github.pendiego.tidemark.design.TideIcon
import io.github.pendiego.tidemark.design.TideMotion
import io.github.pendiego.tidemark.design.Wordmark
import io.github.pendiego.tidemark.design.bottomBarSpace
import io.github.pendiego.tidemark.design.slidingPill

internal enum class PhoneTab(@StringRes val labelRes: Int, val icon: ImageVector?) {
    Usage(R.string.nav_usage, null), // drawn by TideIcon
    Accounts(R.string.nav_accounts, AppIcons.Accounts),
    Settings(R.string.nav_settings, AppIcons.Settings),
}

@Composable
internal fun AppFrame(
    tab: PhoneTab,
    showRefresh: Boolean,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    worstPercent: Int?,
    tide: TideMotion,
    onSelect: (PhoneTab) -> Unit,
    content: @Composable (PhoneTab) -> Unit,
) {
    // No bottom inset here: the content scrolls under the floating tab bar, down to the screen edge.
    val insets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    Box(modifier = Modifier.fillMaxSize().windowInsetsPadding(insets), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxSize()) {
            AppHeader(showRefresh = showRefresh, isRefreshing = isRefreshing, onRefresh = onRefresh)
            val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
            val slide = with(LocalDensity.current) { 24.dp.roundToPx() } * if (rtl) -1 else 1
            AnimatedContent(
                targetState = tab,
                modifier = Modifier.weight(1f),
                transitionSpec = {
                    val offset = if (targetState > initialState) slide else -slide
                    (slideInHorizontally(tween(Motion.Base, easing = TideEasing)) { offset } + fadeIn(tween(Motion.Base))) togetherWith
                        (slideOutHorizontally(tween(Motion.Base, easing = TideEasing)) { -offset } + fadeOut(tween(Motion.Exit)))
                },
                label = "tab",
            ) { shownTab ->
                content(shownTab)
            }
        }
        // Fades the content out under the floating bar; no touch modifier, so scrolling passes through.
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(bottomBarSpace())
                .background(Brush.verticalGradient(0f to Bg.copy(alpha = 0f), 0.5f to Bg)),
        )
        BottomNav(
            selected = tab,
            worstPercent = worstPercent,
            tide = tide,
            onSelect = onSelect,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

@Composable
private fun AppHeader(showRefresh: Boolean, isRefreshing: Boolean, onRefresh: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .padding(horizontal = Space.xl, vertical = Space.m),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Wordmark()
        AnimatedVisibility(
            visible = showRefresh,
            enter = fadeIn(tween(Motion.Fast)) + scaleIn(tween(Motion.Fast), initialScale = 0.9f),
            exit = fadeOut(tween(Motion.Exit)),
        ) {
            val description = stringResource(R.string.usage_refresh_action)
            IconButton(
                onClick = onRefresh,
                enabled = !isRefreshing,
                modifier = Modifier
                    .size(48.dp)
                    .background(SurfaceWarm, CircleShape)
                    .semantics { contentDescription = description },
            ) {
                if (isRefreshing) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Ink2, strokeWidth = 2.dp)
                } else {
                    Icon(imageVector = AppIcons.Refresh, contentDescription = null, tint = Ink)
                }
            }
        }
    }
}

@Composable
private fun BottomNav(
    selected: PhoneTab,
    worstPercent: Int?,
    tide: TideMotion,
    onSelect: (PhoneTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    // Larger system fonts would push the labels out of their slots.
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.3f))) {
        Surface(
            modifier = modifier
                .navigationBarsPadding()
                .padding(horizontal = Space.l)
                .padding(bottom = NavBarMargin)
                .widthIn(max = 328.dp),
            shape = CircleShape,
            color = SurfaceWarm,
            border = BorderStroke(1.dp, PaperLine),
            shadowElevation = 6.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup()
                    .padding(Space.xs)
                    .slidingPill(selected.ordinal, PhoneTab.entries.size, gap = 0.dp, corner = 40.dp),
            ) {
                PhoneTab.entries.forEach { tab ->
                    val active = tab == selected
                    val iconTint by animateColorAsState(if (active) AccentActive else MutedInk, tween(Motion.Fast), label = "navIcon")
                    val textColor by animateColorAsState(if (active) Ink else MutedInk, tween(Motion.Fast), label = "navText")
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp)
                            .clip(CircleShape)
                            .selectable(selected = active, role = Role.Tab, onClick = { onSelect(tab) }),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        val icon = tab.icon
                        if (icon == null) {
                            TideIcon(worstPercent, iconTint, tide)
                        } else {
                            Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(24.dp))
                        }
                        Text(
                            text = stringResource(tab.labelRes),
                            modifier = Modifier.padding(top = 2.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = textColor,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
