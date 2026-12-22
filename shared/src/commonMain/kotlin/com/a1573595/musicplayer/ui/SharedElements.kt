package com.a1573595.musicplayer.ui

import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.basicMarquee
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.navigation3.ui.LocalNavAnimatedContentScope

private val Decelerate = Easing { 1f - (1f - it) * (1f - it) }

internal fun <T> transitionTween(): FiniteAnimationSpec<T> = tween(durationMillis = 1000, easing = Decelerate)

private val SharedBoundsTransform = BoundsTransform { _, _ -> transitionTween() }

/** Null where there is no second screen to share elements with. */
internal val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }

private enum class SharedKey { Disc, Title, PlayButton }

@Composable
internal fun Modifier.sharedDisc(): Modifier = sharedElement(SharedKey.Disc)

@Composable
internal fun Modifier.sharedPlayButton(): Modifier = sharedElement(SharedKey.PlayButton)

/**
 * Put this on the text itself, not on a wider box: then the two sizes of the text have the same
 * proportions, and scaling one to the other does not make it jump.
 */
@Composable
internal fun Modifier.sharedTitle(): Modifier {
    val scope = LocalSharedTransitionScope.current ?: return basicMarquee(iterations = Int.MAX_VALUE)

    return with(scope) {
        // One copy at a time: two half-transparent ones are hard to read while a finger holds them.
        val shared = this@sharedTitle.sharedBounds(
            sharedContentState = rememberSharedContentState(SharedKey.Title),
            animatedVisibilityScope = LocalNavAnimatedContentScope.current,
            enter = EnterTransition.None,
            exit = fadeOut(snap()),
            boundsTransform = SharedBoundsTransform
        )
        if (isTransitionActive) shared else shared.basicMarquee(iterations = Int.MAX_VALUE)
    }
}

@Composable
private fun Modifier.sharedElement(key: SharedKey): Modifier {
    val scope = LocalSharedTransitionScope.current ?: return this

    return with(scope) {
        this@sharedElement.sharedElement(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = LocalNavAnimatedContentScope.current,
            boundsTransform = SharedBoundsTransform
        )
    }
}
