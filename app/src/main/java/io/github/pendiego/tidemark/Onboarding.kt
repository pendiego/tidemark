package io.github.pendiego.tidemark

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.pendiego.tidemark.data.AccountUsage
import io.github.pendiego.tidemark.data.HIGH_USAGE_PERCENT
import io.github.pendiego.tidemark.data.Provider
import io.github.pendiego.tidemark.design.Accent
import io.github.pendiego.tidemark.design.Bg
import io.github.pendiego.tidemark.design.DangerInk
import io.github.pendiego.tidemark.design.Ink
import io.github.pendiego.tidemark.design.Ink2
import io.github.pendiego.tidemark.design.Motion
import io.github.pendiego.tidemark.design.MutedInk
import io.github.pendiego.tidemark.design.PaperLine
import io.github.pendiego.tidemark.design.PrimaryButton
import io.github.pendiego.tidemark.design.SecondaryButton
import io.github.pendiego.tidemark.design.SurfaceCream
import io.github.pendiego.tidemark.design.TideEasing
import io.github.pendiego.tidemark.design.TideMotion
import io.github.pendiego.tidemark.design.Wordmark
import io.github.pendiego.tidemark.design.waterPath
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class Step { Welcome, Connect, Ready }

internal enum class TidePhrase(@StringRes val title: Int, @StringRes val body: Int) {
    Hello(R.string.tide_hello_title, R.string.tide_hello_body),
    Calm(R.string.tide_calm_title, R.string.tide_calm_body),
    Half(R.string.tide_half_title, R.string.tide_half_body),
    High(R.string.tide_high_title, R.string.tide_high_body),
    Full(R.string.status_limit_reached, R.string.tide_full_body),
    Renewed(R.string.tide_renewed_title, R.string.tide_renewed_body),
}

internal fun tidePhrase(percent: Int, touched: Boolean, renewed: Boolean): TidePhrase = when {
    !touched -> TidePhrase.Hello
    renewed -> TidePhrase.Renewed
    percent >= 100 -> TidePhrase.Full
    percent >= HIGH_USAGE_PERCENT -> TidePhrase.High
    percent >= 50 -> TidePhrase.Half
    else -> TidePhrase.Calm
}

@Stable
private class Sea {
    val tide = TideMotion()
    val level = Animatable(0.35f)
    var tank by mutableStateOf(Rect.Zero)
    var height by mutableStateOf(0f)
}

private data class OnboardingText(val title: String, val body: String, val rank: Int)

@Composable
private fun Modifier.arrive(delayMillis: Int = 0, lift: Dp = 0.dp, durationMillis: Int = 500): Modifier {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(progress) {
        progress.animateTo(1f, tween(durationMillis = durationMillis, delayMillis = delayMillis, easing = TideEasing))
    }
    return graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * lift.toPx()
    }
}

@Composable
internal fun Onboarding(
    connected: AccountUsage?,
    isRefreshing: Boolean,
    now: Long,
    askAlerts: Boolean,
    onConnect: (Provider) -> Unit,
    onAllowAlerts: () -> Unit,
    onFinish: () -> Unit,
) {
    var atConnect by rememberSaveable { mutableStateOf(false) }
    val step = when {
        connected != null -> Step.Ready
        atConnect -> Step.Connect
        else -> Step.Welcome
    }
    BackHandler(enabled = step != Step.Welcome) {
        if (step == Step.Connect) atConnect = false else onFinish()
    }

    val sea = remember { Sea() }
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val density = LocalDensity.current
    val gapPx = with(density) { 40.dp.toPx() }
    val compact = LocalConfiguration.current.screenHeightDp < 720 || density.fontScale >= 1.3f
    val textMinHeight = with(density) { 160.sp.toDp() }
    val shift = with(density) { 24.dp.roundToPx() }

    var touched by remember { mutableStateOf(false) }
    var renewed by remember { mutableStateOf(false) }
    var turnJob by remember { mutableStateOf<Job?>(null) }
    var tapJob by remember { mutableStateOf<Job?>(null) }

    val percent by remember { derivedStateOf { (sea.level.value * 100).roundToInt() } }
    val danger by remember { derivedStateOf { sea.level.value >= HIGH_USAGE_PERCENT / 100f } }
    val accent = Accent
    val dangerInk = DangerInk
    val ink2 = Ink2
    val water by animateColorAsState(if (danger) dangerInk else accent, tween(200), label = "water")
    val gauge by animateFloatAsState(
        targetValue = if (step == Step.Connect) 0f else 1f,
        animationSpec = tween(600, easing = TideEasing),
        label = "gauge",
    )

    val window = connected?.let { criticalWindow(listOf(it), now)?.window }
    val text = when (step) {
        Step.Welcome -> {
            val phrase = tidePhrase(percent, touched, renewed)
            OnboardingText(stringResource(phrase.title), stringResource(phrase.body), phrase.ordinal)
        }
        Step.Connect -> OnboardingText(
            stringResource(R.string.onboarding_connect_title),
            stringResource(R.string.onboarding_connect_body),
            TidePhrase.entries.size,
        )
        Step.Ready -> {
            val usage = connected
            val readyTitle = stringResource(if (window != null) R.string.onboarding_ready_title else R.string.onboarding_connected_title)
            val readyBody = when {
                window != null -> {
                    val first = "${usage.account.label} · ${stringResource(window.kind.label)}"
                    val second = if (window.resetAt > 0L) resetsLabel(window, now) else null
                    if (second == null) first else "$first\n$second"
                }
                isRefreshing -> stringResource(R.string.onboarding_loading)
                usage != null -> usage.error.ifBlank { stringResource(R.string.widget_waiting_data) }
                else -> stringResource(R.string.widget_waiting_data)
            }
            OnboardingText(readyTitle, readyBody, TidePhrase.entries.size + 1)
        }
    }

    fun startTouch() {
        turnJob?.cancel()
        tapJob?.cancel()
        touched = true
        renewed = false
        scope.launch { sea.tide.swell.animateTo(1f, tween(200)) }
    }

    fun swellDown() {
        scope.launch { sea.tide.swell.animateTo(0f, tween(1800)) }
    }

    fun startTurn() {
        turnJob?.cancel()
        turnJob = scope.launch {
            delay(1400)
            renewed = true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
            }
            sea.level.animateTo(0f, tween(1600, easing = TideEasing))
        }
    }

    LaunchedEffect(Unit) {
        launch { sea.tide.rise.animateTo(1f, tween(1200, easing = TideEasing)) }
        sea.tide.swell.animateTo(0f, tween(1800))
    }

    LaunchedEffect(Unit) {
        if (coroutineContext[MotionDurationScale]?.scaleFactor == 0f) return@LaunchedEffect
        while (true) {
            sea.tide.phase.animateTo(sea.tide.phase.value + 1f, tween(6000, easing = LinearEasing))
        }
    }

    LaunchedEffect(step, touched) {
        if (step != Step.Welcome || touched) return@LaunchedEffect
        if (coroutineContext[MotionDurationScale]?.scaleFactor == 0f) return@LaunchedEffect
        delay(2500)
        while (!touched) {
            sea.level.animateTo(0.42f, tween(500, easing = TideEasing))
            sea.level.animateTo(0.35f, tween(700, easing = TideEasing))
            delay(4800)
        }
    }

    LaunchedEffect(step) {
        when (step) {
            Step.Welcome -> if (sea.level.value < 0.35f && !touched) {
                sea.level.animateTo(0.35f, tween(900, easing = TideEasing))
            }
            Step.Connect -> {
                turnJob?.cancel()
                tapJob?.cancel()
                sea.level.animateTo(0f, tween(900, easing = TideEasing))
            }
            Step.Ready -> Unit
        }
    }

    var readyEntry by remember { mutableStateOf(true) }
    LaunchedEffect(step, window != null, window?.percent) {
        if (step != Step.Ready) {
            readyEntry = true
            return@LaunchedEffect
        }
        val entering = readyEntry
        val target = if (window != null) window.percent / 100f else 0f
        if (entering) {
            readyEntry = false
            turnJob?.cancel()
            tapJob?.cancel()
            sea.level.snapTo(0f)
            launch {
                sea.tide.swell.animateTo(1f, tween(300))
                sea.tide.swell.animateTo(0f, tween(1800))
            }
        }
        if (window != null) {
            sea.level.animateTo(target, tween(1200, easing = TideEasing))
            if (entering && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
            }
        } else if (!entering && sea.level.value > 0f) {
            sea.level.animateTo(0f, tween(1200, easing = TideEasing))
        }
    }

    var fullBuzzed by remember { mutableStateOf(false) }
    LaunchedEffect(percent >= 100, step) {
        if (step == Step.Welcome && percent >= 100) {
            if (!fullBuzzed) {
                fullBuzzed = true
                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            }
        } else if (percent < 100) {
            fullBuzzed = false
        }
    }

    val draggableState = rememberDraggableState { dy ->
        scope.launch {
            val low = sea.tank.bottom - gapPx
            val high = sea.tank.top + gapPx
            sea.level.snapTo((sea.level.value - dy / (low - high)).coerceIn(0f, 1f))
        }
    }
    val tideDemo = stringResource(R.string.tide_demo)
    val gestureModifier = if (step == Step.Welcome) {
        Modifier
            .draggable(
                state = draggableState,
                orientation = Orientation.Vertical,
                onDragStarted = { startTouch() },
                onDragStopped = {
                    scope.launch {
                        if ((sea.level.value * 100).roundToInt() >= 100) startTurn()
                        sea.tide.swell.animateTo(0f, tween(1800))
                    }
                },
            )
            .pointerInput(step, gapPx) {
                detectTapGestures(
                    onPress = {
                        startTouch()
                        if (tryAwaitRelease()) swellDown()
                    },
                    onTap = { offset ->
                        val low = sea.tank.bottom - gapPx
                        val high = sea.tank.top + gapPx
                        val touchY = sea.tank.top + offset.y
                        val target = ((low - touchY) / (low - high)).coerceIn(0f, 1f)
                        tapJob?.cancel()
                        tapJob = scope.launch {
                            sea.level.animateTo(target, tween(500))
                            if ((sea.level.value * 100).roundToInt() >= 100) startTurn()
                        }
                    },
                )
            }
            .semantics {
                contentDescription = tideDemo
                progressBarRangeInfo = ProgressBarRangeInfo(percent / 100f, 0f..1f)
                setProgress { value ->
                    val target = value.coerceIn(0f, 1f)
                    startTouch()
                    tapJob = scope.launch {
                        sea.level.animateTo(target, tween(500))
                        if ((sea.level.value * 100).roundToInt() >= 100) startTurn()
                        sea.tide.swell.animateTo(0f, tween(1800))
                    }
                    true
                }
            }
    } else {
        Modifier
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .onSizeChanged { sea.height = it.height.toFloat() },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val tank = sea.tank
            val h = sea.height.takeIf { it > 0f } ?: size.height
            if (tank.height <= 0f || h <= 0f) return@Canvas
            val gap = 40.dp.toPx()
            val low = tank.bottom - gap
            val high = tank.top + gap
            val y = low - (low - high) * sea.level.value + 48.dp.toPx() * (1f - gauge)
            val path = waterPath((h - y) / h, sea.tide, least = 0.dp, rest = 4.dp, swell = 6.dp, wavelength = 240.dp)
            if (path != null) drawPath(path, water)
            drawLine(
                color = ink2,
                start = Offset(0f, high),
                end = Offset(size.width, high),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
                alpha = gauge,
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .then(if (compact) Modifier.verticalScroll(rememberScrollState()) else Modifier),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 72.dp)
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Wordmark()
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .heightIn(min = textMinHeight)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.arrive(150, 12.dp)) {
                    AnimatedContent(
                        targetState = text,
                        transitionSpec = {
                            val up = targetState.rank >= initialState.rank
                            (fadeIn(tween(Motion.Base)) + slideInVertically(tween(Motion.Base, easing = TideEasing)) { if (up) shift else -shift }) togetherWith
                                fadeOut(tween(Motion.Exit))
                        },
                        label = "onboardingTitle",
                    ) { shown ->
                        Text(
                            text = shown.title,
                            modifier = Modifier.semantics { heading() },
                            style = MaterialTheme.typography.headlineMedium,
                            color = Ink,
                        )
                    }
                }
                Box(Modifier.arrive(230, 8.dp)) {
                    AnimatedContent(
                        targetState = text,
                        transitionSpec = {
                            val up = targetState.rank >= initialState.rank
                            (fadeIn(tween(Motion.Base)) + slideInVertically(tween(Motion.Base, easing = TideEasing)) { if (up) shift else -shift }) togetherWith
                                fadeOut(tween(Motion.Exit))
                        },
                        label = "onboardingBody",
                    ) { shown ->
                        Text(
                            text = shown.body,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MutedInk,
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (compact) Modifier.heightIn(min = 220.dp) else Modifier.weight(1f))
                    .onGloballyPositioned { coords ->
                        val pos = coords.positionInRoot()
                        val measured = coords.size
                        sea.tank = Rect(pos.x, pos.y, pos.x + measured.width, pos.y + measured.height)
                    }
                    .then(gestureModifier),
            ) {
                if (step == Step.Connect) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp)
                            .then(if (compact) Modifier else Modifier.verticalScroll(rememberScrollState())),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Provider.entries.forEachIndexed { index, provider ->
                            ConnectCard(
                                provider = provider,
                                onClick = { onConnect(provider) },
                                modifier = Modifier.arrive(60 * index, 12.dp, 300),
                            )
                        }
                        Box(Modifier.arrive(60 * Provider.entries.size, 0.dp, 300)) {
                            PrivacyNote()
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 24.dp, end = 24.dp, bottom = 24.dp)
                    .heightIn(min = 108.dp),
                contentAlignment = Alignment.BottomCenter,
            ) {
                AnimatedContent(
                    targetState = step,
                    transitionSpec = { fadeIn(tween(Motion.Fast)) togetherWith fadeOut(tween(Motion.Exit)) },
                    contentAlignment = Alignment.BottomCenter,
                    label = "onboardingFooter",
                ) { shownStep ->
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        when (shownStep) {
                            Step.Welcome -> Box(Modifier.arrive(350, 6.dp)) {
                                PrimaryButton(
                                    text = stringResource(R.string.tide_start),
                                    onClick = {
                                        turnJob?.cancel()
                                        tapJob?.cancel()
                                        touched = false
                                        renewed = false
                                        atConnect = true
                                    },
                                )
                            }
                            Step.Connect -> SecondaryButton(
                                text = stringResource(R.string.onboarding_skip),
                                onClick = onFinish,
                            )
                            Step.Ready -> if (askAlerts) {
                                PrimaryButton(
                                    text = stringResource(R.string.onboarding_alerts),
                                    onClick = onAllowAlerts,
                                )
                                SecondaryButton(
                                    text = stringResource(R.string.onboarding_done),
                                    onClick = onFinish,
                                )
                            } else {
                                PrimaryButton(
                                    text = stringResource(R.string.onboarding_done),
                                    onClick = onFinish,
                                )
                            }
                        }
                    }
                }
            }
        }

        Text(
            text = stringResource(R.string.tide_limit),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .graphicsLayer {
                    val tank = sea.tank
                    translationX = -24.dp.toPx()
                    if (tank.height > 0f) {
                        translationY = tank.top + 40.dp.toPx() - 12.dp.toPx() - size.height
                        alpha = gauge
                    } else {
                        alpha = 0f
                    }
                },
            style = MaterialTheme.typography.bodyMedium,
            color = MutedInk,
        )

        Row(
            modifier = Modifier.graphicsLayer {
                val tank = sea.tank
                val h = sea.height
                if (tank.height > 0f && h > 0f) {
                    val gap = 40.dp.toPx()
                    val low = tank.bottom - gap
                    val high = tank.top + gap
                    val y = low - (low - high) * sea.level.value + 48.dp.toPx() * (1f - gauge)
                    val surface = h - (h - y) * sea.tide.rise.value
                    val phase = sea.tide.phase.value
                    val wavelength = 240.dp.toPx()
                    val centerX = tank.left + gap + 36.dp.toPx()
                    val angle = 2.0 * PI * (centerX / wavelength - phase)
                    val amplitude = 4.dp.toPx() + 6.dp.toPx() * sea.tide.swell.value
                    val dy = (-amplitude * sin(angle)).toFloat()
                    translationX = tank.left + gap
                    translationY = surface + dy - 36.dp.toPx()
                    alpha = gauge
                } else {
                    alpha = 0f
                }
            },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .graphicsLayer {
                        val tank = sea.tank
                        if (tank.height > 0f) {
                            val gap = 40.dp.toPx()
                            val phase = sea.tide.phase.value
                            val wavelength = 240.dp.toPx()
                            val centerX = tank.left + gap + 36.dp.toPx()
                            val angle = 2.0 * PI * (centerX / wavelength - phase)
                            val amplitude = 4.dp.toPx() + 6.dp.toPx() * sea.tide.swell.value
                            val slope = -amplitude * (2.0 * PI / wavelength) * cos(angle)
                            rotationZ = (atan(slope) * 180.0 / PI).toFloat()
                        }
                    }
                    .clip(CircleShape)
                    .background(Bg)
                    .border(1.dp, PaperLine, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_mark),
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(SurfaceCream)
                    .border(1.dp, PaperLine, CircleShape)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            ) {
                val showPercent = touched || step == Step.Ready
                Text(
                    text = if (showPercent) "$percent%" else stringResource(R.string.tide_drag),
                    style = if (showPercent) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
                    color = Ink,
                )
            }
        }
    }
}
