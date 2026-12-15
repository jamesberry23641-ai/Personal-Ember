package ai.ember.embodiment.bodyui.screen

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke

/** Tiny vector glyphs drawn on Canvas: no icon library, no extra dependency. All fit a square of side s centered at c. */
internal object Glyphs {
    fun DrawScope.mic(c: Offset, s: Float, color: Color) {
        val w = s * 0.34f
        drawRoundRect(color, Offset(c.x - w / 2f, c.y - s * 0.42f), Size(w, s * 0.55f), CornerRadius(w / 2f), style = Fill)
        val st = Stroke(width = s * 0.09f, cap = StrokeCap.Round)
        val p = Path().apply {
            arcTo(androidx.compose.ui.geometry.Rect(c.x - s * 0.30f, c.y - s * 0.30f, c.x + s * 0.30f, c.y + s * 0.26f), 0f, 180f, true)
            moveTo(c.x, c.y + s * 0.26f); lineTo(c.x, c.y + s * 0.44f)
            moveTo(c.x - s * 0.16f, c.y + s * 0.44f); lineTo(c.x + s * 0.16f, c.y + s * 0.44f)
        }
        drawPath(p, color, style = st)
    }

    fun DrawScope.pause(c: Offset, s: Float, color: Color) {
        val w = s * 0.17f
        drawRoundRect(color, Offset(c.x - s * 0.26f, c.y - s * 0.32f), Size(w, s * 0.64f), CornerRadius(w / 3f))
        drawRoundRect(color, Offset(c.x + s * 0.09f, c.y - s * 0.32f), Size(w, s * 0.64f), CornerRadius(w / 3f))
    }

    fun DrawScope.play(c: Offset, s: Float, color: Color) {
        val p = Path().apply {
            moveTo(c.x - s * 0.20f, c.y - s * 0.34f); lineTo(c.x + s * 0.32f, c.y); lineTo(c.x - s * 0.20f, c.y + s * 0.34f); close()
        }
        drawPath(p, color, style = Fill)
    }

    fun DrawScope.stop(c: Offset, s: Float, color: Color) {
        drawRoundRect(color, Offset(c.x - s * 0.28f, c.y - s * 0.28f), Size(s * 0.56f, s * 0.56f), CornerRadius(s * 0.08f))
    }

    fun DrawScope.camera(c: Offset, s: Float, color: Color) {
        val st = Stroke(width = s * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawRoundRect(color, Offset(c.x - s * 0.40f, c.y - s * 0.22f), Size(s * 0.80f, s * 0.56f), CornerRadius(s * 0.10f), style = st)
        drawCircle(color, s * 0.15f, Offset(c.x, c.y + s * 0.06f), style = st)
    }

    fun DrawScope.pin(c: Offset, s: Float, color: Color) {
        val st = Stroke(width = s * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val p = Path().apply {
            moveTo(c.x, c.y + s * 0.44f)
            cubicTo(c.x - s * 0.40f, c.y - s * 0.02f, c.x - s * 0.30f, c.y - s * 0.42f, c.x, c.y - s * 0.42f)
            cubicTo(c.x + s * 0.30f, c.y - s * 0.42f, c.x + s * 0.40f, c.y - s * 0.02f, c.x, c.y + s * 0.44f)
        }
        drawPath(p, color, style = st)
        drawCircle(color, s * 0.09f, Offset(c.x, c.y - s * 0.14f), style = Fill)
    }

    /** Arrow leaving a doorway: quick exit. */
    fun DrawScope.exit(c: Offset, s: Float, color: Color) {
        val st = Stroke(width = s * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val p = Path().apply {
            moveTo(c.x - s * 0.05f, c.y - s * 0.38f); lineTo(c.x - s * 0.38f, c.y - s * 0.38f); lineTo(c.x - s * 0.38f, c.y + s * 0.38f); lineTo(c.x - s * 0.05f, c.y + s * 0.38f)
            moveTo(c.x - s * 0.10f, c.y); lineTo(c.x + s * 0.40f, c.y)
            moveTo(c.x + s * 0.20f, c.y - s * 0.20f); lineTo(c.x + s * 0.40f, c.y); lineTo(c.x + s * 0.20f, c.y + s * 0.20f)
        }
        drawPath(p, color, style = st)
    }

    fun DrawScope.send(c: Offset, s: Float, color: Color) {
        val st = Stroke(width = s * 0.10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val p = Path().apply {
            moveTo(c.x - s * 0.36f, c.y); lineTo(c.x + s * 0.36f, c.y)
            moveTo(c.x + s * 0.10f, c.y - s * 0.26f); lineTo(c.x + s * 0.36f, c.y); lineTo(c.x + s * 0.10f, c.y + s * 0.26f)
        }
        drawPath(p, color, style = st)
    }
}

/** Flat-top hexagon outline/fill path inside a box of the given size. */
internal fun hexPath(size: Size, inset: Float = 0f): Path {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val r = minOf(size.width, size.height) / 2f - inset
    return Path().apply {
        for (k in 0..5) {
            val a = (k * 60f - 30f) * (Math.PI.toFloat() / 180f) // pointy-top, matches the badge hexes in the artwork
            val x = cx + kotlin.math.cos(a) * r
            val y = cy + kotlin.math.sin(a) * r
            if (k == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
}
