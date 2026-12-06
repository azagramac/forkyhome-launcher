package dev.azagra.forkyhome.ui

import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal const val TREBUCHET_MAX_DEEP_SHORTCUTS = 4
internal const val TREBUCHET_SHORTCUT_COLLAPSE_THRESHOLD = 6

private val PopupItemWidth = 216.dp
private val PopupItemHeight = 52.dp
private val PopupMargin = 2.dp
private val PopupSectionGap = 8.dp
private val PopupOutlineRadius = 24.dp
private val PopupSmallerRadius = 4.dp
private val PopupSingleItemRadius = 26.dp
private val PopupPaddingStart = 10.dp
private val PopupPaddingEnd = 14.dp
private val PopupVerticalPadding = 4.dp
private val PopupArrowWidth = 12.dp
private val PopupArrowHeight = 10.dp
private val PopupArrowVerticalOffset = (-1).dp
private val PopupArrowHorizontalCenterOffset = 26.dp
private val PopupArrowCornerRadius = 2.dp
private val DeepShortcutIconSize = 35.dp
private val DeepShortcutTextPaddingStart = 54.dp
private val SystemShortcutIconSize = 20.dp
private val SystemShortcutMarginStart = 16.dp
private val SystemShortcutHeaderIconTouchSize = 48.dp
private val PopupElevation = 6.dp
private val PopupOuterShadowPad = 8.dp

private const val OPEN_DURATION_MS = 200
private const val OPEN_OVERSHOOT_DURATION_MS = 200
private const val OPEN_FADE_DURATION_MS = 83
private const val CLOSE_DURATION_MS = 233
private const val CLOSE_FADE_DELAY_MS = 150L
private const val CLOSE_FADE_DURATION_MS = 83

private val EmphasizedDecelerateEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
private val EmphasizedAccelerateEasing = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)
private val OvershootEasing = CubicBezierEasing(0.3f, 0.0f, 0.33f, 1.0f)

internal data class PopupRect(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

internal data class PopupPlacement(
    val popupX: Int,
    val popupY: Int,
    val arrowX: Int,
    val arrowY: Int,
    val isLeftAligned: Boolean,
    val isAboveIcon: Boolean,
    val showArrow: Boolean,
    val arrowPointingUp: Boolean,
    val pivotFractionX: Float,
    val pivotFractionY: Float,
)

internal fun shouldCollapseSystemShortcuts(
    deepShortcutCount: Int,
    systemShortcutCount: Int,
): Boolean = deepShortcutCount > 0 && (deepShortcutCount + systemShortcutCount) > TREBUCHET_SHORTCUT_COLLAPSE_THRESHOLD

/**
 * Port 1:1 de ArrowPopup.orientAboutObject(), onLayout(), getArrowLeft() y setPivotForOpenCloseAnimation().
 */
internal fun computeTrebuchetPopupPlacement(
    anchor: PopupRect,
    popupWidthPx: Int,
    popupHeightPx: Int,
    screenWidthPx: Int,
    screenHeightPx: Int,
    insetsLeftPx: Int,
    insetsTopPx: Int,
    insetsRightPx: Int,
    insetsBottomPx: Int,
    arrowWidthPx: Int,
    arrowHeightPx: Int,
    arrowOffsetVerticalPx: Int,
    arrowOffsetHorizontalPx: Int,
    extraVerticalPaddingPx: Int,
    isRtl: Boolean,
): PopupPlacement {
    val extraVerticalSpace = arrowHeightPx + arrowOffsetVerticalPx + extraVerticalPaddingPx
    val totalHeightWithArrow = popupHeightPx + extraVerticalSpace

    val leftAlignedX = anchor.left
    val rightAlignedX = anchor.right - popupWidthPx
    val iconWidth = anchor.width
    val xOffset = iconWidth / 2 - arrowOffsetHorizontalPx - arrowWidthPx / 2

    fun computeX(leftAligned: Boolean): Int {
        val baseX = if (leftAligned) leftAlignedX else rightAlignedX
        return baseX + if (leftAligned) xOffset else -xOffset
    }

    var isLeftAligned = !isRtl
    var x = computeX(isLeftAligned)
    val canBeLeftAligned = { candX: Int -> candX + popupWidthPx <= screenWidthPx - insetsRightPx }
    val canBeRightAligned = { candX: Int -> candX >= insetsLeftPx }

    var centerHorizontal = false
    val firstValid = if (isLeftAligned) canBeLeftAligned(x) else canBeRightAligned(x)
    if (!firstValid) {
        val flippedLeftAligned = !isLeftAligned
        val flippedX = computeX(flippedLeftAligned)
        val flippedValid = if (flippedLeftAligned) canBeLeftAligned(flippedX) else canBeRightAligned(flippedX)
        if (flippedValid) {
            isLeftAligned = flippedLeftAligned
            x = flippedX
        } else {
            // Ninguna alineación cabe completa; orientAboutObject() mantiene el último intento
            // y onLayout() detecta que desborda y centra horizontalmente ocultando la flecha.
            centerHorizontal = true
        }
    }

    val iconHeight = anchor.height
    var y = anchor.top - totalHeightWithArrow
    var isAboveIcon = y > insetsTopPx
    if (!isAboveIcon) {
        y = anchor.top + iconHeight + extraVerticalSpace
    }

    var centerVertical = false
    if ((y + popupHeightPx) > (screenHeightPx - insetsBottomPx)) {
        centerVertical = true
        val rightSide = leftAlignedX + iconWidth
        val leftSide = rightAlignedX - iconWidth
        if (!isRtl) {
            if (rightSide + popupWidthPx < screenWidthPx - insetsRightPx) {
                x = rightSide
                isLeftAligned = true
                centerHorizontal = false
            } else if (leftSide >= insetsLeftPx) {
                x = leftSide
                isLeftAligned = false
                centerHorizontal = false
            }
        } else {
            if (leftSide > insetsLeftPx) {
                x = leftSide
                isLeftAligned = false
                centerHorizontal = false
            } else if (rightSide + popupWidthPx < screenWidthPx - insetsRightPx) {
                x = rightSide
                isLeftAligned = true
                centerHorizontal = false
            }
        }
        isAboveIcon = true
    }

    if (x < insetsLeftPx || x + popupWidthPx > screenWidthPx - insetsRightPx) {
        centerHorizontal = true
    }

    val finalX = if (centerHorizontal) {
        ((screenWidthPx - popupWidthPx) / 2).coerceAtLeast(insetsLeftPx)
    } else {
        x
    }
    val finalY = if (centerVertical) {
        ((screenHeightPx - popupHeightPx) / 2).coerceAtLeast(insetsTopPx)
    } else {
        y
    }

    val showArrow = !centerHorizontal && !centerVertical
    val arrowLeftOffset = if (isLeftAligned) {
        arrowOffsetHorizontalPx
    } else {
        popupWidthPx - arrowOffsetHorizontalPx - arrowWidthPx
    }
    val arrowX = finalX + arrowLeftOffset
    val arrowY = if (isAboveIcon) {
        finalY + popupHeightPx + arrowOffsetVerticalPx
    } else {
        finalY - arrowHeightPx - arrowOffsetVerticalPx
    }

    val arrowCenter = arrowOffsetHorizontalPx + arrowWidthPx / 2f
    val safeW = popupWidthPx.coerceAtLeast(1).toFloat()
    val pivotFractionX = if (centerHorizontal) {
        0.5f
    } else if (isLeftAligned) {
        (arrowCenter / safeW).coerceIn(0f, 1f)
    } else {
        ((safeW - arrowCenter) / safeW).coerceIn(0f, 1f)
    }
    val pivotFractionY = when {
        centerVertical -> 0.5f
        isAboveIcon -> 1f
        else -> 0f
    }

    return PopupPlacement(
        popupX = finalX,
        popupY = finalY,
        arrowX = arrowX,
        arrowY = arrowY,
        isLeftAligned = isLeftAligned,
        isAboveIcon = isAboveIcon,
        showArrow = showArrow,
        arrowPointingUp = !isAboveIcon,
        pivotFractionX = pivotFractionX,
        pivotFractionY = pivotFractionY,
    )
}

@Composable
internal fun TrebuchetAppPopup(
    anchorBoundsInWindow: Rect?,
    actions: List<MenuAction>,
    onDismiss: () -> Unit,
    showArrowWhenPossible: Boolean = true,
) {
    if (actions.isEmpty()) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }

    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val isRtl = layoutDirection == LayoutDirection.Rtl
    val rootView = LocalView.current
    val scope = rememberCoroutineScope()

    val statusTopPx = WindowInsets.statusBars.getTop(density)
    val navBottomPx = WindowInsets.navigationBars.getBottom(density)

    val arrowWidthPx = with(density) { PopupArrowWidth.roundToPx() }
    val arrowHeightPx = with(density) { PopupArrowHeight.roundToPx() }
    val arrowOffsetVerticalPx = with(density) { PopupArrowVerticalOffset.roundToPx() }
    val arrowOffsetHorizontalPx = with(density) {
        PopupArrowHorizontalCenterOffset.roundToPx() - arrowWidthPx / 2
    }
    val arrowCornerRadiusPx = with(density) { PopupArrowCornerRadius.toPx() }
    val outlineRadiusPx = with(density) { PopupOutlineRadius.toPx() }
    val extraVerticalPaddingPx = with(density) { PopupVerticalPadding.roundToPx() }
    val shadowPadPx = with(density) { PopupOuterShadowPad.roundToPx() }
    val arrowShadowBlurPx = with(density) { 4.dp.toPx() }
    val arrowShadowDyPx = with(density) { 2.dp.toPx() }

    val deepShortcuts = remember(actions) {
        actions.filter { it.isShortcut }.take(TREBUCHET_MAX_DEEP_SHORTCUTS)
    }
    val systemActions = remember(actions) {
        actions.filter { !it.isShortcut }
    }
    val collapseSystem = remember(deepShortcuts.size, systemActions.size) {
        shouldCollapseSystemShortcuts(deepShortcuts.size, systemActions.size)
    }
    val widgetAction = remember(systemActions, collapseSystem) {
        if (collapseSystem) systemActions.firstOrNull { it.isWidgetShortcut } else null
    }
    val headerSystemActions = remember(systemActions, collapseSystem, widgetAction) {
        if (collapseSystem && widgetAction != null) {
            systemActions.filterNot { it === widgetAction }
        } else {
            systemActions
        }
    }

    val containerWidth = remember(collapseSystem, headerSystemActions.size) {
        if (collapseSystem) {
            val iconsWidth = SystemShortcutHeaderIconTouchSize * headerSystemActions.size
            max(PopupItemWidth.value, iconsWidth.value).dp
        } else {
            PopupItemWidth
        }
    }

    val itemHeightPx = with(density) { PopupItemHeight.roundToPx() }
    val itemGapPx = with(density) { PopupMargin.roundToPx() }
    val sectionGapPx = with(density) { PopupSectionGap.roundToPx() }
    val estimatedBodyWidthPx = with(density) { containerWidth.roundToPx() }
    val estimatedBodyHeightPx = remember(
        collapseSystem,
        headerSystemActions.size,
        widgetAction,
        deepShortcuts.size,
        itemHeightPx,
        itemGapPx,
        sectionGapPx,
    ) {
        val topBlocks = buildList {
            if (collapseSystem) {
                if (headerSystemActions.isNotEmpty()) add(itemHeightPx)
                if (widgetAction != null) add(itemHeightPx)
            } else if (headerSystemActions.isNotEmpty()) {
                val n = headerSystemActions.size
                add(n * itemHeightPx + (n - 1) * itemGapPx)
            }
        }
        val topHeight = if (topBlocks.isEmpty()) 0 else topBlocks.sum() + (topBlocks.size - 1) * itemGapPx
        val deepHeight = if (deepShortcuts.isEmpty()) {
            0
        } else {
            val m = deepShortcuts.size
            m * itemHeightPx + (m - 1) * itemGapPx
        }
        val gapBetweenSections = if (topHeight > 0 && deepHeight > 0) sectionGapPx else 0
        (topHeight + gapBetweenSections + deepHeight).coerceAtLeast(itemHeightPx)
    }

    val surfaceColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val textColor = MaterialTheme.colorScheme.onSurface
    val iconTint = MaterialTheme.colorScheme.onSurface

    val initialPlacement = remember(
        anchorBoundsInWindow,
        estimatedBodyWidthPx,
        estimatedBodyHeightPx,
        statusTopPx,
        navBottomPx,
        isRtl,
    ) {
        if (anchorBoundsInWindow == null || rootView.width <= 0 || rootView.height <= 0) {
            null
        } else {
            computeTrebuchetPopupPlacement(
                anchor = PopupRect(
                    left = anchorBoundsInWindow.left.roundToInt(),
                    top = anchorBoundsInWindow.top.roundToInt(),
                    right = anchorBoundsInWindow.right.roundToInt(),
                    bottom = anchorBoundsInWindow.bottom.roundToInt(),
                ),
                popupWidthPx = estimatedBodyWidthPx,
                popupHeightPx = estimatedBodyHeightPx,
                screenWidthPx = rootView.width,
                screenHeightPx = rootView.height,
                insetsLeftPx = 0,
                insetsTopPx = statusTopPx,
                insetsRightPx = 0,
                insetsBottomPx = navBottomPx,
                arrowWidthPx = arrowWidthPx,
                arrowHeightPx = arrowHeightPx,
                arrowOffsetVerticalPx = arrowOffsetVerticalPx,
                arrowOffsetHorizontalPx = arrowOffsetHorizontalPx,
                extraVerticalPaddingPx = extraVerticalPaddingPx,
                isRtl = isRtl,
            )
        }
    }

    var bodySize by remember { mutableStateOf(IntSize.Zero) }
    var lastPlacement by remember(initialPlacement) { mutableStateOf(initialPlacement) }
    var isClosing by remember { mutableStateOf(false) }

    val scaleAnim = remember { Animatable(0.5f) }
    val alphaAnim = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        coroutineScope {
            launch {
                alphaAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = OPEN_FADE_DURATION_MS, easing = LinearEasing),
                )
            }
            launch {
                scaleAnim.animateTo(
                    targetValue = 1.02f,
                    animationSpec = tween(durationMillis = OPEN_DURATION_MS, easing = EmphasizedDecelerateEasing),
                )
                scaleAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = OPEN_OVERSHOOT_DURATION_MS, easing = OvershootEasing),
                )
            }
        }
    }

    fun triggerClose(afterClose: (() -> Unit)? = null) {
        if (isClosing) return
        isClosing = true
        scope.launch {
            coroutineScope {
                launch {
                    scaleAnim.animateTo(
                        targetValue = 0.5f,
                        animationSpec = tween(durationMillis = CLOSE_DURATION_MS, easing = EmphasizedAccelerateEasing),
                    )
                }
                launch {
                    delay(CLOSE_FADE_DELAY_MS)
                    alphaAnim.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = CLOSE_FADE_DURATION_MS, easing = LinearEasing),
                    )
                }
            }
            onDismiss()
            afterClose?.invoke()
        }
    }

    fun onActionSelected(action: MenuAction) {
        onDismiss()
        action.onClick()
    }

    val positionProvider = remember(
        anchorBoundsInWindow,
        bodySize,
        estimatedBodyWidthPx,
        estimatedBodyHeightPx,
        showArrowWhenPossible,
        statusTopPx,
        navBottomPx,
        arrowWidthPx,
        arrowHeightPx,
        arrowOffsetVerticalPx,
        arrowOffsetHorizontalPx,
        extraVerticalPaddingPx,
        shadowPadPx,
        isRtl,
    ) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ): IntOffset {
                val anchor = if (anchorBoundsInWindow != null && anchorBoundsInWindow.width > 0f && anchorBoundsInWindow.height > 0f) {
                    PopupRect(
                        left = anchorBoundsInWindow.left.roundToInt(),
                        top = anchorBoundsInWindow.top.roundToInt(),
                        right = anchorBoundsInWindow.right.roundToInt(),
                        bottom = anchorBoundsInWindow.bottom.roundToInt(),
                    )
                } else {
                    PopupRect(
                        left = anchorBounds.left,
                        top = anchorBounds.top,
                        right = anchorBounds.right,
                        bottom = anchorBounds.bottom,
                    )
                }

                val measuredW = if (bodySize.width > 0) bodySize.width else estimatedBodyWidthPx
                val measuredH = if (bodySize.height > 0) bodySize.height else estimatedBodyHeightPx

                val placement = computeTrebuchetPopupPlacement(
                    anchor = anchor,
                    popupWidthPx = measuredW,
                    popupHeightPx = measuredH,
                    screenWidthPx = windowSize.width,
                    screenHeightPx = windowSize.height,
                    insetsLeftPx = 0,
                    insetsTopPx = statusTopPx,
                    insetsRightPx = 0,
                    insetsBottomPx = navBottomPx,
                    arrowWidthPx = arrowWidthPx,
                    arrowHeightPx = arrowHeightPx,
                    arrowOffsetVerticalPx = arrowOffsetVerticalPx,
                    arrowOffsetHorizontalPx = arrowOffsetHorizontalPx,
                    extraVerticalPaddingPx = extraVerticalPaddingPx,
                    isRtl = isRtl,
                )
                lastPlacement = placement
                val hasArrow = showArrowWhenPossible && placement.showArrow
                val topOriginY = if (hasArrow && !placement.isAboveIcon) {
                    minOf(placement.popupY, placement.arrowY)
                } else {
                    placement.popupY
                }
                return IntOffset(
                    x = placement.popupX - shadowPadPx,
                    y = topOriginY - shadowPadPx,
                )
            }
        }
    }

    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = { triggerClose() },
        properties = PopupProperties(
            focusable = true,
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            clippingEnabled = false,
        ),
    ) {
        val placement = lastPlacement
        val showArrow = showArrowWhenPossible && (placement?.showArrow == true)
        val effectiveBodyW = if (bodySize.width > 0) bodySize.width else estimatedBodyWidthPx
        val effectiveBodyH = if (bodySize.height > 0) bodySize.height else estimatedBodyHeightPx
        val isAboveIcon = placement?.isAboveIcon ?: true
        val isLeftAligned = placement?.isLeftAligned ?: !isRtl
        val arrowOverlapPx = arrowHeightPx + arrowOffsetVerticalPx

        val bodyTopOffsetPx = if (showArrow && !isAboveIcon) arrowOverlapPx else 0
        val arrowTopOffsetPx = if (isAboveIcon) {
            effectiveBodyH + arrowOffsetVerticalPx
        } else {
            0
        }
        val arrowLeftOffsetPx = if (isLeftAligned) {
            arrowOffsetHorizontalPx
        } else {
            (effectiveBodyW - arrowOffsetHorizontalPx - arrowWidthPx).coerceAtLeast(0)
        }

        val arrowSpaceDp = with(density) { arrowOverlapPx.coerceAtLeast(0).toDp() }

        Box(
            modifier = Modifier
                .padding(PopupOuterShadowPad)
                .graphicsLayer {
                    val s = scaleAnim.value
                    scaleX = s
                    scaleY = s
                    alpha = alphaAnim.value
                    transformOrigin = TransformOrigin(
                        pivotFractionX = placement?.pivotFractionX ?: 0.5f,
                        pivotFractionY = placement?.pivotFractionY ?: 1f,
                    )
                },
        ) {
            // Reserva altura extra cuando la flecha está visible para que el contenedor
            // incluya tanto el cuerpo como la flecha sin recortarse.
            Box(
                modifier = Modifier
                    .width(containerWidth)
                    .let { m ->
                        if (showArrow) {
                            val totalHeightDp = with(density) { effectiveBodyH.toDp() } + arrowSpaceDp
                            m.height(totalHeightDp)
                        } else {
                            m
                        }
                    },
            ) {
                val hasTopSection = headerSystemActions.isNotEmpty() || widgetAction != null
                val hasBottomSection = deepShortcuts.isNotEmpty()
                Column(
                    modifier = Modifier
                        .offset { IntOffset(0, bodyTopOffsetPx) }
                        .width(containerWidth)
                        .onSizeChanged { bodySize = it },
                    verticalArrangement = Arrangement.Top,
                ) {
                    if (collapseSystem) {
                        Column(verticalArrangement = Arrangement.spacedBy(PopupMargin)) {
                            if (headerSystemActions.isNotEmpty()) {
                                SystemShortcutIconsRow(
                                    actions = headerSystemActions,
                                    containerColor = surfaceColor,
                                    iconTint = iconTint,
                                    onActionClick = ::onActionSelected,
                                )
                            }
                            if (widgetAction != null) {
                                PopupRowSurface(
                                    shape = RoundedCornerShape(PopupSingleItemRadius),
                                    containerColor = surfaceColor,
                                    onClick = { onActionSelected(widgetAction) },
                                ) {
                                    SystemShortcutRowContent(
                                        action = widgetAction,
                                        textColor = textColor,
                                        iconTint = iconTint,
                                    )
                                }
                            }
                        }
                    } else if (headerSystemActions.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(PopupMargin)) {
                            headerSystemActions.forEachIndexed { idx, action ->
                                val shape = segmentedBlockShape(idx, headerSystemActions.size)
                                PopupRowSurface(
                                    shape = shape,
                                    containerColor = surfaceColor,
                                    onClick = { onActionSelected(action) },
                                ) {
                                    SystemShortcutRowContent(
                                        action = action,
                                        textColor = textColor,
                                        iconTint = iconTint,
                                    )
                                }
                            }
                        }
                    }

                    if (hasTopSection && hasBottomSection) {
                        Spacer(Modifier.height(PopupSectionGap))
                    }

                    if (deepShortcuts.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(PopupMargin)) {
                            deepShortcuts.forEachIndexed { idx, action ->
                                val shape = segmentedBlockShape(idx, deepShortcuts.size)
                                PopupRowSurface(
                                    shape = shape,
                                    containerColor = surfaceColor,
                                    onClick = { onActionSelected(action) },
                                ) {
                                    DeepShortcutRowContent(
                                        action = action,
                                        textColor = textColor,
                                        iconTint = iconTint,
                                    )
                                }
                            }
                        }
                    }
                }

                if (showArrow) {
                    RoundedArrowView(
                        widthPx = arrowWidthPx.toFloat(),
                        heightPx = arrowHeightPx.toFloat(),
                        tipRadiusPx = arrowCornerRadiusPx,
                        popupRadiusPx = outlineRadiusPx,
                        popupWidthPx = effectiveBodyW.toFloat(),
                        popupHeightPx = effectiveBodyH.toFloat(),
                        arrowOffsetXPx = arrowOffsetHorizontalPx.toFloat(),
                        arrowOverlapYPx = (-arrowOffsetVerticalPx).toFloat(),
                        isPointingUp = !isAboveIcon,
                        leftAligned = isLeftAligned,
                        color = surfaceColor,
                        shadowBlurPx = arrowShadowBlurPx,
                        shadowDyPx = arrowShadowDyPx,
                        modifier = Modifier
                            .offset { IntOffset(arrowLeftOffsetPx, arrowTopOffsetPx) }
                            .size(PopupArrowWidth, PopupArrowHeight),
                    )
                }
            }
        }
    }
}

private fun segmentedBlockShape(index: Int, count: Int): Shape = when {
    count <= 1 -> RoundedCornerShape(PopupSingleItemRadius)
    index == 0 -> RoundedCornerShape(
        topStart = PopupOutlineRadius,
        topEnd = PopupOutlineRadius,
        bottomStart = PopupSmallerRadius,
        bottomEnd = PopupSmallerRadius,
    )
    index == count - 1 -> RoundedCornerShape(
        topStart = PopupSmallerRadius,
        topEnd = PopupSmallerRadius,
        bottomStart = PopupOutlineRadius,
        bottomEnd = PopupOutlineRadius,
    )
    else -> RoundedCornerShape(PopupSmallerRadius)
}

@Composable
private fun PopupRowSurface(
    shape: Shape,
    containerColor: Color,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = shape,
        color = containerColor,
        shadowElevation = PopupElevation,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(PopupItemHeight)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.CenterStart,
        ) {
            content()
        }
    }
}

@Composable
private fun SystemShortcutIconsRow(
    actions: List<MenuAction>,
    containerColor: Color,
    iconTint: Color,
    onActionClick: (MenuAction) -> Unit,
) {
    val shape = RoundedCornerShape(PopupSingleItemRadius)
    Surface(
        shape = shape,
        color = containerColor,
        shadowElevation = PopupElevation,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(PopupItemHeight)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End,
        ) {
            actions.forEach { action ->
                Box(
                    modifier = Modifier
                        .size(SystemShortcutHeaderIconTouchSize)
                        .clip(RoundedCornerShape(24.dp))
                        .clickable { onActionClick(action) },
                    contentAlignment = Alignment.Center,
                ) {
                    action.icon?.let { ic ->
                        Icon(
                            imageVector = ic,
                            contentDescription = action.label,
                            tint = iconTint,
                            modifier = Modifier.size(SystemShortcutIconSize),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SystemShortcutRowContent(
    action: MenuAction,
    textColor: Color,
    iconTint: Color,
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.CenterStart,
    ) {
        action.icon?.let { ic ->
            Icon(
                imageVector = ic,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier
                    .padding(start = SystemShortcutMarginStart)
                    .size(SystemShortcutIconSize),
            )
        }
        Text(
            text = action.label,
            color = textColor,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(
                start = DeepShortcutTextPaddingStart,
                end = PopupPaddingEnd,
            ),
        )
    }
}

@Composable
private fun DeepShortcutRowContent(
    action: MenuAction,
    textColor: Color,
    iconTint: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = PopupPaddingStart, end = PopupPaddingEnd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(DeepShortcutIconSize),
            contentAlignment = Alignment.Center,
        ) {
            when {
                action.iconBitmap != null -> {
                    Image(
                        bitmap = action.iconBitmap,
                        contentDescription = null,
                        modifier = Modifier.size(DeepShortcutIconSize),
                    )
                }
                action.icon != null -> {
                    Icon(
                        imageVector = action.icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(SystemShortcutIconSize),
                    )
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = action.label,
            color = textColor,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Port 1:1 de RoundedArrowDrawable.java: triángulo redondeado recortado con Path.Op.DIFFERENCE
 * contra el borde redondeado del popup para evitar solapamientos con alpha o costuras.
 */
@Composable
private fun RoundedArrowView(
    widthPx: Float,
    heightPx: Float,
    tipRadiusPx: Float,
    popupRadiusPx: Float,
    popupWidthPx: Float,
    popupHeightPx: Float,
    arrowOffsetXPx: Float,
    arrowOverlapYPx: Float,
    isPointingUp: Boolean,
    leftAligned: Boolean,
    color: Color,
    shadowBlurPx: Float,
    shadowDyPx: Float,
    modifier: Modifier = Modifier,
) {
    val colorArgb = color.toArgb()
    val path = remember(
        widthPx,
        heightPx,
        tipRadiusPx,
        popupRadiusPx,
        popupWidthPx,
        popupHeightPx,
        arrowOffsetXPx,
        arrowOverlapYPx,
        isPointingUp,
        leftAligned,
    ) {
        buildRoundedArrowPath(
            width = widthPx,
            height = heightPx,
            radius = tipRadiusPx,
            popupRadius = popupRadiusPx,
            popupWidth = popupWidthPx,
            popupHeight = popupHeightPx,
            arrowOffsetX = arrowOffsetXPx,
            arrowOffsetY = arrowOverlapYPx,
            isPointingUp = isPointingUp,
            leftAligned = leftAligned,
        )
    }
    val paint = remember(colorArgb, shadowBlurPx, shadowDyPx) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            this.color = colorArgb
            setShadowLayer(shadowBlurPx, 0f, shadowDyPx, 0x26000000)
        }
    }

    Canvas(modifier = modifier) {
        drawIntoCanvas { canvas ->
            canvas.nativeCanvas.drawPath(path, paint)
        }
    }
}

private fun buildRoundedArrowPath(
    width: Float,
    height: Float,
    radius: Float,
    popupRadius: Float,
    popupWidth: Float,
    popupHeight: Float,
    arrowOffsetX: Float,
    arrowOffsetY: Float,
    isPointingUp: Boolean,
    leftAligned: Boolean,
): Path {
    val path = Path()
    val tanTheta = width / (2.0f * height)
    val theta = atan(tanTheta.toDouble()).toFloat()
    val roundedPointCenterY = (height - (radius / sin(theta.toDouble()))).toFloat()
    val p = radius / tanTheta
    val lineRoundPointIntersectFromCenter = (p * sin(theta.toDouble())).toFloat()
    val lineRoundPointIntersectFromTop = (height - (p * cos(theta.toDouble()))).toFloat()
    val centerX = width / 2.0f
    val thetaDeg = Math.toDegrees(theta.toDouble()).toFloat()

    path.moveTo(0f, 0f)
    path.lineTo(width, 0f)
    path.lineTo(centerX + lineRoundPointIntersectFromCenter, lineRoundPointIntersectFromTop)
    path.arcTo(
        centerX - radius,
        roundedPointCenterY - radius,
        centerX + radius,
        roundedPointCenterY + radius,
        thetaDeg,
        180f - (2f * thetaDeg),
        false,
    )
    path.lineTo(0f, 0f)
    path.close()

    val clipPiece = Path()
    clipPiece.addRoundRect(
        0f,
        0f,
        popupWidth,
        popupHeight,
        popupRadius,
        popupRadius,
        Path.Direction.CW,
    )
    clipPiece.offset(-arrowOffsetX, -popupHeight + arrowOffsetY - 0.5f)
    path.op(clipPiece, Path.Op.DIFFERENCE)

    val pathTransform = Matrix()
    pathTransform.setScale(
        if (leftAligned) 1f else -1f,
        if (isPointingUp) -1f else 1f,
        width * 0.5f,
        height * 0.5f,
    )
    path.transform(pathTransform)
    return path
}
