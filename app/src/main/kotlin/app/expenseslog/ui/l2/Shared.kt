package app.expenseslog.ui.l2

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape

/** A6: the shared-element scopes, given by the NavHost to the screens that share the search field. */
@OptIn(ExperimentalSharedTransitionApi::class)
val LocalShared = compositionLocalOf<SharedTransitionScope?> { null }
val LocalNavScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/** The Home search button grows into Search's field (and back), ~300 ms. A no-op where there's no scope. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.searchShared(): Modifier {
    val shared = LocalShared.current ?: return this
    val anim = LocalNavScope.current ?: return this
    return with(shared) {
        this@searchShared.sharedBounds(rememberSharedContentState("search-field"), anim,
            boundsTransform = { _, _ -> tween(300, easing = FastOutSlowInEasing) },
            resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
            clipInOverlayDuringTransition = OverlayClip(androidx.compose.foundation.shape.CircleShape))
    }
}
