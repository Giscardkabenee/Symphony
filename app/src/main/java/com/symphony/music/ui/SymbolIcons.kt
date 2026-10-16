package com.symphony.music.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Player icons drawn in the rounded, slightly heavy style of MusicBeat (Apple-like symbols):
 * speaker, speaker with waves, shuffle, repeat, heart and queue.
 */
object Symbols {
    private fun icon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply(block).build()

    private fun ImageVector.Builder.stroke(width: Float = 2.1f, pathBuilder: PathBuilder.() -> Unit) =
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = pathBuilder,
        )

    private fun ImageVector.Builder.fill(pathBuilder: PathBuilder.() -> Unit) =
        path(fill = SolidColor(Color.Black), pathBuilder = pathBuilder)

    private fun PathBuilder.speakerBody() {
        moveTo(3.2f, 9.2f)
        horizontalLineTo(6.4f)
        lineTo(10.6f, 5.5f)
        curveTo(11.2f, 5.0f, 12.1f, 5.4f, 12.1f, 6.2f)
        verticalLineTo(17.8f)
        curveTo(12.1f, 18.6f, 11.2f, 19.0f, 10.6f, 18.5f)
        lineTo(6.4f, 14.8f)
        horizontalLineTo(3.2f)
        curveTo(2.5f, 14.8f, 2.0f, 14.3f, 2.0f, 13.6f)
        verticalLineTo(10.4f)
        curveTo(2.0f, 9.7f, 2.5f, 9.2f, 3.2f, 9.2f)
        close()
    }

    val Speaker: ImageVector = icon("speaker") {
        fill { speakerBody() }
    }

    val SpeakerWaves: ImageVector = icon("speakerWaves") {
        fill { speakerBody() }
        stroke(1.9f) {
            moveTo(15.2f, 9.2f)
            arcTo(4.2f, 4.2f, 0f, false, true, 15.2f, 14.8f)
        }
        stroke(1.9f) {
            moveTo(17.8f, 6.6f)
            arcTo(8.0f, 8.0f, 0f, false, true, 17.8f, 17.4f)
        }
    }

    val Shuffle: ImageVector = icon("shuffle") {
        stroke {
            moveTo(3f, 7.5f)
            horizontalLineTo(5.5f)
            curveTo(8.5f, 7.5f, 9.5f, 9f, 11f, 12f)
            curveTo(12.5f, 15f, 13.5f, 16.5f, 16.5f, 16.5f)
            horizontalLineTo(20f)
        }
        stroke {
            moveTo(3f, 16.5f)
            horizontalLineTo(5.5f)
            curveTo(7.2f, 16.5f, 8.3f, 15.9f, 9.2f, 14.6f)
        }
        stroke {
            moveTo(12.8f, 9.4f)
            curveTo(13.7f, 8.1f, 14.8f, 7.5f, 16.5f, 7.5f)
            horizontalLineTo(20f)
        }
        stroke { moveTo(17.8f, 5.2f); lineTo(20.2f, 7.5f); lineTo(17.8f, 9.8f) }
        stroke { moveTo(17.8f, 14.2f); lineTo(20.2f, 16.5f); lineTo(17.8f, 18.8f) }
    }

    private fun ImageVector.Builder.loop() {
        stroke {
            moveTo(4f, 12.6f)
            verticalLineTo(11f)
            arcTo(4f, 4f, 0f, false, true, 8f, 7f)
            horizontalLineTo(19.6f)
        }
        stroke { moveTo(17.2f, 4.6f); lineTo(19.8f, 7f); lineTo(17.2f, 9.4f) }
        stroke {
            moveTo(20f, 11.4f)
            verticalLineTo(13f)
            arcTo(4f, 4f, 0f, false, true, 16f, 17f)
            horizontalLineTo(4.4f)
        }
        stroke { moveTo(6.8f, 14.6f); lineTo(4.2f, 17f); lineTo(6.8f, 19.4f) }
    }

    val Repeat: ImageVector = icon("repeat") { loop() }

    val RepeatOne: ImageVector = icon("repeatOne") {
        loop()
        stroke(1.7f) { moveTo(11.1f, 10.6f); lineTo(12.4f, 9.7f); verticalLineTo(14.3f) }
    }

    private fun PathBuilder.heart() {
        moveTo(12f, 20.2f)
        curveTo(11.6f, 20.2f, 11.2f, 20.0f, 10.9f, 19.8f)
        curveTo(6.1f, 16.2f, 3f, 13.2f, 3f, 9.3f)
        curveTo(3f, 6.6f, 5f, 4.6f, 7.6f, 4.6f)
        curveTo(9.5f, 4.6f, 11f, 5.7f, 12f, 7.2f)
        curveTo(13f, 5.7f, 14.5f, 4.6f, 16.4f, 4.6f)
        curveTo(19f, 4.6f, 21f, 6.6f, 21f, 9.3f)
        curveTo(21f, 13.2f, 17.9f, 16.2f, 13.1f, 19.8f)
        curveTo(12.8f, 20.0f, 12.4f, 20.2f, 12f, 20.2f)
        close()
    }

    val Heart: ImageVector = icon("heart") { stroke(2f) { heart() } }

    val HeartFill: ImageVector = icon("heartFill") { fill { heart() } }

    val Queue: ImageVector = icon("queue") {
        stroke { moveTo(3f, 6f); horizontalLineTo(14.5f) }
        stroke { moveTo(3f, 10.5f); horizontalLineTo(14.5f) }
        stroke { moveTo(3f, 15f); horizontalLineTo(10f) }
        stroke(2f) { moveTo(19.2f, 16.4f); verticalLineTo(5.2f); lineTo(21.6f, 4.4f) }
        fill {
            moveTo(19.2f, 16.4f)
            arcTo(2.4f, 2.2f, 0f, true, true, 14.4f, 16.4f)
            arcTo(2.4f, 2.2f, 0f, true, true, 19.2f, 16.4f)
            close()
        }
    }
}
