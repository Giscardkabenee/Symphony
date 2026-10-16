package com.symphony.music.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.launch

/**
 * Play and pause drawn as one shape that morphs: the triangle splits into the two bars and back,
 * with a little squash-and-bounce and a soft ring that spreads out, as in the big streaming apps.
 */
@Composable
fun PlayPauseMorph(playing: Boolean, size: Dp, label: String, modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) {
    // 0 = play triangle, 1 = pause bars.
    val t by animateFloatAsState(if (playing) 1f else 0f, spring(dampingRatio = 0.62f, stiffness = 420f), label = "morph")
    val squash = remember { Animatable(1f) }
    val ring = remember { Animatable(1f) }
    var first by remember { androidx.compose.runtime.mutableStateOf(true) }
    LaunchedEffect(playing) {
        if (first) { first = false; return@LaunchedEffect }
        kotlinx.coroutines.coroutineScope {
            launch {
                squash.snapTo(0.78f)
                squash.animateTo(1f, spring(dampingRatio = 0.38f, stiffness = 520f))
            }
            launch {
                ring.snapTo(0f)
                ring.animateTo(1f, tween(520))
            }
        }
    }
    Box(modifier.size(size).semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            // The ring: grows from the button and fades away.
            val r = ring.value
            if (r < 1f) {
                drawCircle(tint.copy(alpha = 0.28f * (1f - r)), radius = this.size.minDimension * (0.32f + 0.36f * r), style = Stroke(width = this.size.minDimension * 0.05f * (1f - r) + 1f))
            }
        }
        Canvas(Modifier.size(size).graphicsLayer { scaleX = squash.value; scaleY = squash.value }) {
            val w = this.size.width / 24f
            fun lerp(a: Float, b: Float) = a + (b - a) * t
            fun p(px: Float, py: Float, qx: Float, qy: Float) = Offset(lerp(px, qx) * w, lerp(py, qy) * w)
            // Left half of the triangle becomes the left bar; right half becomes the right bar.
            val left = listOf(p(7f, 4.5f, 6f, 5f), p(13f, 8.3f, 10f, 5f), p(13f, 15.7f, 10f, 19f), p(7f, 19.5f, 6f, 19f))
            val right = listOf(p(13f, 8.3f, 14f, 5f), p(19.5f, 12f, 18f, 5f), p(19.5f, 12f, 18f, 19f), p(13f, 15.7f, 14f, 19f))
            for (shape in listOf(left, right)) {
                val path = Path().apply {
                    moveTo(shape[0].x, shape[0].y)
                    for (i in 1 until shape.size) lineTo(shape[i].x, shape[i].y)
                    close()
                }
                drawPath(path, tint)
                // Rounded corners, like the system's rounded icons.
                drawPath(path, tint, style = Stroke(width = 1.6f * w, join = StrokeJoin.Round))
            }
        }
    }
}
