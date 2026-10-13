package com.symphony.music.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * A handle on the right edge of a long list: it shows while the list moves, and dragging it jumps
 * through the list with a bubble showing the first letter where it lands.
 */
@Composable
fun BoxScope.FastScroller(state: LazyListState, count: Int, bottomPadding: androidx.compose.ui.unit.Dp, label: (Int) -> String) {
    if (count < 30) return
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    var track by remember { mutableFloatStateOf(1f) }
    var dragging by remember { mutableStateOf(false) }
    var dragY by remember { mutableFloatStateOf(0f) }
    var visible by remember { mutableStateOf(false) }
    val scrolling = state.isScrollInProgress
    LaunchedEffect(scrolling, dragging) {
        if (scrolling || dragging) visible = true else { delay(1200); visible = false }
    }
    val alpha by animateFloatAsState(if (visible) 1f else 0f, tween(250), label = "scroller")
    val thumbH = with(density) { 44.dp.toPx() }
    val fraction by remember(count) {
        derivedStateOf {
            val shown = state.layoutInfo.visibleItemsInfo.size.coerceAtLeast(1)
            (state.firstVisibleItemIndex.toFloat() / (count - shown).coerceAtLeast(1)).coerceIn(0f, 1f)
        }
    }
    val y = if (dragging) dragY else fraction * (track - thumbH)
    val index = ((y / (track - thumbH).coerceAtLeast(1f)) * (count - 1)).roundToInt().coerceIn(0, count - 1)
    Box(
        Modifier
            .align(Alignment.TopEnd)
            .fillMaxHeight()
            .padding(top = 8.dp, bottom = bottomPadding)
            .width(28.dp)
            .onSizeChanged { track = it.height.toFloat() }
            .graphicsLayer { this.alpha = alpha }
            .pointerInput(count) {
                detectVerticalDragGestures(
                    onDragStart = { dragging = true; dragY = (it.y - thumbH / 2).coerceIn(0f, track - thumbH) },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false },
                ) { change, amount ->
                    change.consume()
                    dragY = (dragY + amount).coerceIn(0f, track - thumbH)
                    val target = ((dragY / (track - thumbH).coerceAtLeast(1f)) * (count - 1)).roundToInt()
                    scope.launch { state.scrollToItem(target) }
                }
            },
    ) {
        Box(
            Modifier
                .offset { IntOffset(0, y.roundToInt()) }
                .align(Alignment.TopEnd)
                .padding(end = 6.dp)
                .size(width = 5.dp, height = 44.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = if (dragging) 0.9f else 0.45f)),
        )
    }
    if (dragging) {
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .padding(top = 8.dp, end = 40.dp)
                .offset { IntOffset(0, (y - with(density) { 8.dp.toPx() }).roundToInt()) }
                .size(56.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.selection),
            contentAlignment = Alignment.Center,
        ) {
            Text(label(index), color = MaterialTheme.colorScheme.surface, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}
