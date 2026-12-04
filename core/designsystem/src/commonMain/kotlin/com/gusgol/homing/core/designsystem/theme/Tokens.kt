package com.gusgol.homing.core.designsystem.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp

// Values come from docs/design/design-system.md (Layout & Spacing, Shapes, Elevation, Motion).

/** Spacing scale (8dp rhythm, 4dp half-step). Read it through [HomingTheme.spacing]. */
@Immutable
data class HomingSpacing(
    val gutterXs: Dp = 4.dp,
    val gutterSm: Dp = 8.dp,
    val gutterMd: Dp = 16.dp,
    val gutterLg: Dp = 24.dp,
    val gutterXl: Dp = 32.dp,
    val section: Dp = 40.dp,
    /** Horizontal page margin on phones. */
    val pageMargin: Dp = 20.dp,
    /** Gap between cards in a feed. */
    val cardGap: Dp = 16.dp,
    /** Clearance above the bottom navigation bar. */
    val bottomBarClearance: Dp = 80.dp,
    /** Grid gutter at widths >= [HomingBreakpoints.Expanded]. */
    val expandedGutter: Dp = 24.dp,
)

/** Width breakpoints. */
object HomingBreakpoints {
    /** At or above this width: centered max-width column or 2-column grid, and large type sizes. */
    val Expanded: Dp = 600.dp
}

/**
 * Corner radii mapped onto Material 3 shape roles (nested elements step down: outer radius minus padding):
 * extraSmall = sm (6), small = DEFAULT (12), medium = md (16), large = lg (20), extraLarge = xl (28).
 * Use `CircleShape` for the spec's `full`.
 */
internal val HomingShapes =
    Shapes(
        extraSmall = RoundedCornerShape(6.dp),
        small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(16.dp),
        large = RoundedCornerShape(20.dp),
        extraLarge = RoundedCornerShape(28.dp),
    )

/** Motion tokens: calm and purposeful, never bouncy. Read them through [HomingTheme.motion]. */
@Immutable
data class HomingMotion(
    val stateChangeMillis: Int = 120,
    val stateChangeEasing: Easing = EaseOut,
    val surfaceEnterMillis: Int = 240,
    val surfaceEnterEasing: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f),
    val surfaceExitMillis: Int = 160,
    val surfaceExitEasing: Easing = CubicBezierEasing(0.3f, 0f, 1f, 1f),
) {
    /** Small state changes: toggles, selection, color/opacity changes. */
    fun <T> stateChange(): TweenSpec<T> = tween(stateChangeMillis, easing = stateChangeEasing)

    /** Surfaces appearing: sheets, dialogs, expanding cards. */
    fun <T> surfaceEnter(): TweenSpec<T> = tween(surfaceEnterMillis, easing = surfaceEnterEasing)

    /** Surfaces leaving. */
    fun <T> surfaceExit(): TweenSpec<T> = tween(surfaceExitMillis, easing = surfaceExitEasing)
}

/**
 * Soft ambient card shadow (spec: `0 2px 12px rgba(2, 55, 39, 0.05)`). Pair it with a hairline
 * `outlineVariant` border at 50% alpha when the card sits on a matching off-white ground.
 * No heavy shadows, glassmorphism, or decorative stripes.
 */
fun Modifier.homingCardShadow(shape: Shape): Modifier =
    dropShadow(
        shape = shape,
        shadow = Shadow(radius = 12.dp, color = Color(0xFF023727), offset = DpOffset(0.dp, 2.dp), alpha = 0.05f),
    )
