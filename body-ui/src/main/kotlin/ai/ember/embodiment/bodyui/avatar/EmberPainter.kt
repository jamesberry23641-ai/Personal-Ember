package ai.ember.embodiment.bodyui.avatar

import ai.ember.embodiment.bodyui.theme.EmberColors
import ai.ember.embodiment.bodyui.theme.EmberMotion
import ai.ember.embodiment.core.contracts.EmberState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RadialGradientShader
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

private const val PI_F = PI.toFloat()
private const val PI3 = PI_F / 3f
private val SQ3 = sqrt(3f)

/**
 * Pre-rendered radial falloff (white, alpha 1 -> .42 -> .1 -> 0). Every glow in the avatar is this one
 * 128px sprite drawn with [BlendMode.Plus] and a cached tint: no blur, no RenderEffect, no shader per frame.
 */
internal object GlowSprite {
    const val Px = 128
    val bitmap: ImageBitmap by lazy {
        val bmp = ImageBitmap(Px, Px)
        val c = Px / 2f
        val paint = Paint().apply {
            shader = RadialGradientShader(
                center = Offset(c, c), radius = c,
                colors = listOf(Color.White, Color.White.copy(alpha = .42f), Color.White.copy(alpha = .10f), Color.Transparent),
                colorStops = listOf(0f, .35f, .70f, 1f),
            )
        }
        Canvas(bmp).drawCircle(Offset(c, c), c, paint)
        bmp
    }
}

private fun tint(r: Int, g: Int, b: Int) = ColorFilter.tint(Color(r, g, b), BlendMode.Modulate)
private val TintHot = tint(255, 238, 200)
private val TintWarm = tint(255, 214, 130)
private val TintOrbCore = tint(255, 244, 220)
private val TintParticle = tint(255, 226, 160)
private val TintInk = tint(12, 7, 2)

private fun Path.hex(cx: Float, cy: Float, r: Float, rot: Float) {
    for (k in 0..5) {
        val a = rot + k * PI3
        val px = cx + cos(a) * r
        val py = cy + sin(a) * r
        if (k == 0) moveTo(px, py) else lineTo(px, py)
    }
    close()
}

private fun lerpF(a: Float, b: Float, t: Float) = a + (b - a) * t
private fun clamp01(x: Float) = if (x < 0f) 0f else if (x > 1f) 1f else x
private fun smoothClamp(x: Float, lo: Float, hi: Float) = if (x < lo) lo else if (x > hi) hi else x

/**
 * All animation state + drawing for Ember's body. Not a composable: it is stepped by [EmberAvatar]'s
 * frame loop and drawn inside a single Canvas. Draw math is mirrored 1:1 in preview-src/ember_renderer.mjs.
 *
 * Allocation policy: Paths are reused (rewind), glows are sprite blits with cached tints, no blur, no layers.
 */
class EmberPainter {
    var state: EmberState = EmberState.Idle
        private set
    private var prev = EmberStyle.Idle
    private var target = EmberStyle.Idle
    private var cur = EmberStyle.Idle
    private var progress = 1f

    private var t = 0f
    private var orbAngle = 0f
    private var pAngle = 0f
    private var chaseT = 0f
    private var ripT = 0f
    private var scanT = 0f
    private var pulseT = 0f
    private var amp = 0f

    private var accTint: ColorFilter = ColorFilter.tint(Color.White, BlendMode.Modulate)
    private var accKey = 0
    private val tmp = Path()
    private val lattice = Array(4) { Path() }
    private val evx = FloatArray(4)           // energy line polyline vertices (reused)
    private val evy = FloatArray(4)

    fun setState(s: EmberState, animate: Boolean = true) {
        if (s == state) return
        prev = cur; target = EmberStyle.forState(s); state = s
        if (animate) progress = 0f else { progress = 1f; cur = target }
    }

    /** Advance by [dt] seconds. [ampIn] is the raw 0..1 mic (Listening) or TTS (Speaking) level. */
    fun step(dt: Float, ampIn: Float) {
        t += dt
        if (progress < 1f) {
            progress = min(1f, progress + dt / EmberMotion.StateTransitionSeconds)
            cur = prev.lerp(target, EmberMotion.settle(progress))
        } else cur = target
        val c = cur
        val k = if (ampIn > amp) EmberMotion.AmpAttack else EmberMotion.AmpRelease
        amp += (ampIn - amp) * min(1f, k * dt * 60f)
        orbAngle += dt * c.orbSpin; pAngle += dt * c.pSpeed; chaseT += dt * c.chase
        ripT += dt * 0.5f; scanT += dt * 0.42f * c.scan; pulseT += dt * 0.9f
        val key = (c.accR.toInt() shl 16) or (c.accG.toInt() shl 8) or c.accB.toInt()
        if (key != accKey) { accKey = key; accTint = ColorFilter.tint(c.accent, BlendMode.Modulate) }
    }

    /** Jump ahead (used for static previews and reduce-motion snapshots). */
    fun fastForward(s: EmberState, seconds: Float, ampIn: Float = 0f) {
        setState(s)
        repeat((seconds * 30f).roundToInt()) { step(1f / 30f, ampIn) }
    }

    /** Current accent color (badges and rings in the UI follow the body). */
    val accent: Color get() = cur.accent
    val smoothedAmplitude: Float get() = amp
    val clock: Float get() = t

    // ---------------------------------------------------------------- drawing

    private fun DrawScope.glow(x: Float, y: Float, r: Float, filter: ColorFilter, a: Float) {
        if (a <= 0.002f) return
        val d = (r * 2f).roundToInt()
        drawImage(
            GlowSprite.bitmap, IntOffset.Zero, IntSize(GlowSprite.Px, GlowSprite.Px),
            IntOffset((x - r).roundToInt(), (y - r).roundToInt()), IntSize(d, d),
            alpha = min(1f, a), colorFilter = filter, blendMode = BlendMode.Plus, filterQuality = FilterQuality.Low,
        )
    }

    /** Full-body draw: portrait + live overlays. Fill the whole canvas (image is cropped top-aligned). */
    fun drawBody(scope: DrawScope, portrait: ImageBitmap, previous: ImageBitmap? = null, blend: Float = 1f) = with(scope) {
        val c = cur
        val w = size.width
        val h = size.height
        val sc = max(w / 880f, h / 1199f) * 1.015f
        val u = 880f * sc
        val uh = 1199f * sc
        val ox = (w - u) / 2f
        drawRect(EmberColors.Void)

        val breathePhase = 2f * PI_F * t / EmberMotion.BreathPeriodSeconds - 1.2f
        val s = 1f + c.breath * (0.5f + 0.5f * sin(breathePhase))
        withTransform({
            scale(s, s, Offset(w / 2f, h))
            translate(sin(t * 0.31f) * 0.003f * u, -sin(breathePhase) * 0.003f * u)
        }) {
            val dstO = IntOffset(ox.roundToInt(), 0)
            val dstS = IntSize(u.roundToInt(), uh.roundToInt())
            if (previous != null && blend < 1f) {
                drawImage(previous, IntOffset.Zero, IntSize(previous.width, previous.height), dstO, dstS, filterQuality = FilterQuality.Medium)
            }
            drawImage(portrait, IntOffset.Zero, IntSize(portrait.width, portrait.height), dstO, dstS, alpha = if (previous != null) blend else 1f, filterQuality = FilterQuality.Medium)
            overlays(c, w, h, u, uh, ox)
        }
    }

    private fun DrawScope.overlays(c: EmberStyle, w: Float, h: Float, u: Float, uh: Float, ox: Float) {
        val a0 = EmberAnchors
        fun px(f: FloatArray) = ox + f[0] * u
        fun py(f: FloatArray) = f[1] * uh
        val acc = c.accent
        val orbX = px(a0.Orb); val orbY = py(a0.Orb)
        val orbR = a0.OrbRadius * u * c.orbScale * (1f + c.ampOrb * amp)

        if (c.dim > 0.001f) {
            drawRect(Brush.radialGradient(
                0f to Color.Transparent, 1f to Color.Black.copy(alpha = min(1f, c.dim * 1.6f)),
                center = Offset(w / 2f, uh * 0.42f), radius = u * 0.95f,
            ))
        }
        drawLattice(c, u, uh, ox)

        val eyeA = (c.eye + c.ampEye * amp).coerceIn(0f, 1.2f)
        val pulse = 0.5f + 0.5f * sin(pulseT * 2.2f)
        for (e in arrayOf(a0.EyeL, a0.EyeR)) {
            glow(px(e), py(e), u * 0.075f, accTint, 0.50f * eyeA)
            glow(px(e), py(e), u * 0.028f, TintHot, 0.42f * eyeA)
        }
        val suit = (c.suit * (0.65f + 0.35f * pulse) + c.ampSuit * amp).coerceIn(0f, 1.3f)
        for (e in arrayOf(a0.EarL, a0.EarR)) glow(px(e), py(e), u * 0.045f, accTint, 0.55f * suit)
        glow(px(a0.Emblem), py(a0.Emblem), u * 0.085f, accTint, 0.55f * suit)
        glow(px(a0.Emblem), py(a0.Emblem), u * 0.03f, TintHot, 0.35f * suit)

        if (c.voice > 0.01f) {
            withTransform({ translate(px(a0.Mouth), py(a0.Mouth)); scale(1.7f, 0.8f, Offset.Zero) }) {
                glow(0f, 0f, u * 0.05f, accTint, c.voice * (0.10f + 0.55f * amp))
            }
        }
        if (c.scan > 0.01f) drawScan(c, w, u, uh)
        if (c.reticle > 0.01f) drawReticle(c, u, ox)

        // soften the photographed orb so the live orb is the single source of light
        glow(orbX, orbY, orbR * 1.45f, TintInk, 0.75f, BlendMode.SrcOver)
        drawRipples(c, orbX, orbY, orbR, u)
        if (c.energy > 0.01f) drawEnergy(c, orbX, orbY, orbR, u)
        drawOrb(c, orbX, orbY, orbR, u)
    }

    private fun DrawScope.glow(x: Float, y: Float, r: Float, filter: ColorFilter, a: Float, blend: BlendMode) {
        val d = (r * 2f).roundToInt()
        drawImage(
            GlowSprite.bitmap, IntOffset.Zero, IntSize(GlowSprite.Px, GlowSprite.Px),
            IntOffset((x - r).roundToInt(), (y - r).roundToInt()), IntSize(d, d),
            alpha = min(1f, a), colorFilter = filter, blendMode = blend, filterQuality = FilterQuality.Low,
        )
    }

    private fun DrawScope.drawLattice(c: EmberStyle, u: Float, uh: Float, ox: Float) {
        val a0 = EmberAnchors
        val r = u * 0.052f
        val colW = 1.5f * r
        val rowH = SQ3 * r
        val sx = floatArrayOf(ox + a0.Orb[0] * u, ox + a0.Emblem[0] * u)
        val sy = floatArrayOf(a0.Orb[1] * uh, a0.Emblem[1] * uh)
        val ys = scanT % 1f
        val bandY = lerpF(uh * 0.10f, uh * 0.52f, ys)
        for (p in lattice) p.rewind()
        var any = false
        val cols = ceil(u / colW).toInt() + 2
        val rows = ceil(uh / rowH).toInt() + 2
        val phase = pulseT * 1.6f * (0.6f + c.suit)
        val dirSign = if (c.rippleDir < 0f) -1f else 1f
        for (i in -1 until cols) for (j in -1 until rows) {
            val cx = i * colW + ox
            val cy = j * rowH + if (i and 1 == 1) rowH / 2f else 0f
            var b = 0f
            for (k in 0..1) {
                val d = hypot(cx - sx[k], cy - sy[k]) / u
                val wave = 0.5f + 0.5f * sin(d * 11f - phase * dirSign * 1.6f)
                b = max(b, exp(-d * 2.6f) * wave)
            }
            b *= (c.lattice + c.ampSuit * amp * 0.8f)
            // keep the face clean: the lattice is damped over skin/hair unless the seeing sweep is on
            val fx = (cx - ox) / u
            val fy = cy / uh
            val inFace = smoothClamp((fx - 0.26f) / 0.06f, 0f, 1f) * smoothClamp((0.99f - fx) / 0.06f, 0f, 1f) *
                smoothClamp(fy / 0.04f, 0f, 1f) * smoothClamp((0.54f - fy) / 0.06f, 0f, 1f)
            b *= 1f - 0.88f * inFace
            if (c.scan > 0.01f) { val dy = (cy - bandY) / (uh * 0.07f); b += c.scan * 0.55f * exp(-dy * dy) }
            if (b < 0.045f) continue
            val bi = if (b < 0.10f) 0 else if (b < 0.2f) 1 else if (b < 0.34f) 2 else 3
            any = true
            val p = lattice[bi]
            for (k in 0..5) {
                val a = k * PI3
                val x = cx + cos(a) * r * 0.94f
                val y = cy + sin(a) * r * 0.94f
                if (k == 0) p.moveTo(x, y) else p.lineTo(x, y)
            }
            p.close()
        }
        if (!any) return
        val sw = max(1f, u * 0.0018f)
        val alphas = floatArrayOf(0.10f, 0.20f, 0.34f, 0.55f)
        val st = Stroke(width = sw, join = StrokeJoin.Round)
        for (i in 0..3) drawPath(lattice[i], c.accent.copy(alpha = alphas[i]), style = st, blendMode = BlendMode.Plus)
    }

    private fun DrawScope.drawScan(c: EmberStyle, w: Float, u: Float, uh: Float) {
        val ys = scanT % 1f
        val y = lerpF(uh * 0.10f, uh * 0.52f, ys)
        val th = uh * 0.07f
        val a = c.scan * sin(PI_F * ys)
        val acc = c.accent
        drawRect(
            Brush.verticalGradient(0f to acc.copy(alpha = 0f), 0.5f to acc.copy(alpha = 0.30f * a), 1f to acc.copy(alpha = 0f), startY = y - th, endY = y + th),
            topLeft = Offset(0f, y - th), size = Size(w, th * 2f), blendMode = BlendMode.Plus,
        )
        val hot = Color(255, 240, 205)
        drawRect(
            Brush.horizontalGradient(0f to acc.copy(alpha = 0f), 0.2f to hot.copy(alpha = 0.85f * a), 0.8f to hot.copy(alpha = 0.85f * a), 1f to acc.copy(alpha = 0f), startX = 0f, endX = w),
            topLeft = Offset(0f, y - u * 0.0016f), size = Size(w, u * 0.0032f), blendMode = BlendMode.Plus,
        )
    }

    private fun DrawScope.drawReticle(c: EmberStyle, u: Float, ox: Float) {
        val a0 = EmberAnchors
        val uh = u / EmberAnchors.ImageAspect
        val x0 = ox + a0.Face[0] * u; val y0 = a0.Face[1] * uh
        val x1 = ox + a0.Face[2] * u; val y1 = a0.Face[3] * uh
        val len = u * 0.055f
        val br = 0.5f + 0.5f * sin(pulseT * 3f)
        val col = Color(255, 236, 190).copy(alpha = clamp01(c.reticle * (0.55f + 0.3f * br)))
        val st = Stroke(width = u * 0.003f, cap = StrokeCap.Round)
        val m = u * 0.008f * br
        fun bracket(x: Float, y: Float, dx: Float, dy: Float) {
            tmp.rewind(); tmp.moveTo(x + dx * (m + len), y + dy * m); tmp.lineTo(x + dx * m, y + dy * m); tmp.lineTo(x + dx * m, y + dy * (m + len))
            drawPath(tmp, col, style = st, blendMode = BlendMode.Plus)
        }
        bracket(x0, y0, 1f, 1f); bracket(x1, y0, -1f, 1f); bracket(x0, y1, 1f, -1f); bracket(x1, y1, -1f, -1f)
        val ring = c.accent.copy(alpha = c.reticle * 0.75f)
        val rst = Stroke(width = u * 0.0022f)
        for (e in arrayOf(a0.EyeL, a0.EyeR)) {
            tmp.rewind(); tmp.hex(ox + e[0] * u, e[1] * uh, u * (0.050f - 0.010f * br), 0f)
            drawPath(tmp, ring, style = rst, blendMode = BlendMode.Plus)
        }
    }

    private fun DrawScope.drawRipples(c: EmberStyle, ox: Float, oy: Float, r0: Float, u: Float) {
        val str = c.ripple * (0.30f + c.ampRip * amp * 1.1f)
        if (str < 0.01f) return
        val dirOut = (c.rippleDir + 1f) / 2f
        for (k in 0..3) {
            val ph = (ripT + k / 4f) % 1f
            val pp = lerpF(1f - ph, ph, dirOut)
            val rad = r0 + pp * u * 0.78f
            val a = str * (1f - pp).pow(1.4f) * (if (dirOut > 0.5f) 1f else ph.pow(0.6f))
            tmp.rewind(); tmp.hex(ox, oy, rad, orbAngle * 0.2f)
            drawPath(tmp, c.accent.copy(alpha = clamp01(a * 1.25f)), style = Stroke(width = u * (0.005f + 0.006f * (1f - pp)), join = StrokeJoin.Round), blendMode = BlendMode.Plus)
        }
    }

    private fun DrawScope.drawEnergy(c: EmberStyle, ox: Float, oy: Float, r: Float, u: Float) {
        val e = c.energy
        val total = u * 0.80f
        val segs = floatArrayOf(0.34f, 0.16f, 0.50f)
        val wide = Stroke(width = u * 0.016f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val thin = Stroke(width = u * 0.0036f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val glowCol = c.accent.copy(alpha = 0.2f * e)
        val lineCol = Color(255, 222, 150).copy(alpha = clamp01(0.85f * e))
        for (k in 0..5) {
            val base = k * PI3 + PI_F / 6f + orbAngle * 0.05f
            val sgn = if (k % 2 == 1) 1f else -1f
            val turns = floatArrayOf(sgn * PI3, -sgn * PI3, 0f)
            var x = ox + cos(base) * r * 1.15f
            var y = oy + sin(base) * r * 1.15f * 0.8f
            var ang = base
            var rem = total * e * (0.8f + 0.2f * sin(pulseT * 2f + k))
            tmp.rewind(); tmp.moveTo(x, y)
            var lenAll = 0f
            // up to 3 segments; remember the vertices for the travelling pulse
            val vx = evx; val vy = evy
            vx[0] = x; vy[0] = y
            var n = 1
            for (i in 0..2) {
                if (rem <= 0f) break
                val len = min(rem, total * segs[i])
                x += cos(ang) * len; y += sin(ang) * len
                tmp.lineTo(x, y); vx[n] = x; vy[n] = y; n++
                lenAll += len; rem -= len; ang += turns[i]
            }
            drawPath(tmp, glowCol, style = wide, blendMode = BlendMode.Plus)
            drawPath(tmp, lineCol, style = thin, blendMode = BlendMode.Plus)
            tmp.rewind(); tmp.hex(x, y, u * 0.012f, 0f)
            drawPath(tmp, Color(255, 240, 200).copy(alpha = clamp01(0.9f * e)), style = Fill, blendMode = BlendMode.Plus)
            var d = ((pulseT * 0.9f + k * 0.17f) % 1f) * lenAll
            for (i in 1 until n) {
                val sl = hypot(vx[i] - vx[i - 1], vy[i] - vy[i - 1])
                if (d <= sl) {
                    val f = if (sl > 0f) d / sl else 0f
                    glow(lerpF(vx[i - 1], vx[i], f), lerpF(vy[i - 1], vy[i], f), u * 0.03f, TintHot, 0.9f * e)
                    break
                }
                d -= sl
            }
        }
    }

    private fun DrawScope.drawOrb(c: EmberStyle, cx0: Float, cy0: Float, R: Float, u: Float) {
        val acc = c.accent
        val g = c.orbGlow * (1f + 0.25f * amp * c.ampOrb * 3f)
        val gMin = min(1f, g)
        val cx = cx0
        val cy = cy0 + sin(t * 2f * PI_F / EmberMotion.OrbBobPeriodSeconds) * R * 0.06f
        glow(cx, cy, R * 3.0f, accTint, 0.42f * g)
        glow(cx, cy, R * 1.6f, TintWarm, 0.40f * g)
        // hover rings
        for (i in 0..1) {
            val k = 1f + i * 0.35f + 0.06f * sin(pulseT * 2f + i)
            drawOval(
                acc.copy(alpha = clamp01((0.55f - i * 0.25f) * gMin)),
                topLeft = Offset(cx - R * 1.55f * k, cy + R * 1.12f - R * 0.26f * k), size = Size(R * 1.55f * k * 2f, R * 0.26f * k * 2f),
                style = Stroke(width = u * 0.0028f), blendMode = BlendMode.Plus,
            )
        }
        // hex cluster: centre + 6 neighbours, flat-top, tilted into the palm plane
        val hr = R * 0.43f
        val d = SQ3 * hr * 1.02f
        val ca = cos(orbAngle); val sa = sin(orbAngle); val tilt = 0.84f
        val fillStroke = Stroke(width = u * 0.008f, join = StrokeJoin.Round)
        val lineStroke = Stroke(width = u * 0.0028f, join = StrokeJoin.Round)
        for (i in 0..6) {
            val pxc = if (i == 0) 0f else cos(PI_F / 6f + (i - 1) * PI3) * d
            val pyc = if (i == 0) 0f else sin(PI_F / 6f + (i - 1) * PI3) * d
            val lit = 0.5f + 0.5f * sin(chaseT * 2f - i * (if (i == 0) 0f else 1.05f))
            val li = if (i == 0) 0.85f else lit
            tmp.rewind()
            for (k in 0..5) {
                val vx = pxc + cos(k * PI3) * hr * 0.96f
                val vy = pyc + sin(k * PI3) * hr * 0.96f
                val qx = cx + (vx * ca - vy * sa)
                val qy = cy + (vx * sa + vy * ca) * tilt
                if (k == 0) tmp.moveTo(qx, qy) else tmp.lineTo(qx, qy)
            }
            tmp.close()
            drawPath(tmp, acc.copy(alpha = clamp01((0.10f + 0.34f * li) * g)), style = Fill, blendMode = BlendMode.Plus)
            drawPath(tmp, acc.copy(alpha = clamp01(0.35f * g)), style = fillStroke, blendMode = BlendMode.Plus)
            drawPath(tmp, Color(255, 236, 190).copy(alpha = clamp01((0.55f + 0.4f * li) * gMin)), style = lineStroke, blendMode = BlendMode.Plus)
        }
        glow(cx, cy, R * 0.62f, TintOrbCore, 0.85f * min(1.2f, g))
        // orbiting hex particles
        val n = c.pCount
        for (i in 0 until ceil(n).toInt()) {
            val fa = (n - i).coerceIn(0f, 1f)
            val th = pAngle * (if (i % 2 == 1) -1f else 1f) * (0.75f + 0.25f * (i % 3)) + i * 2.399f
            val rho = R * (1.42f + 0.26f * (i % 4))
            val tl = i * 0.62f - 0.9f
            val ctl = cos(tl); val stl = sin(tl)
            val z = sin(th)
            val zf = 0.55f + 0.45f * (z + 1f) / 2f
            val x = cos(th) * rho; val y = sin(th) * rho * 0.40f
            val px = cx + x * ctl - y * stl; val py = cy + x * stl + y * ctl
            val sz = R * (0.10f + 0.04f * (i % 3)) * (0.75f + 0.25f * (z + 1f) / 2f)
            val dir = if (i % 2 == 1) -1f else 1f
            for (tr in 3 downTo 0) {
                val th2 = th - tr * 0.12f * dir
                val x2 = cos(th2) * rho; val y2 = sin(th2) * rho * 0.40f
                tmp.rewind(); tmp.hex(cx + x2 * ctl - y2 * stl, cy + x2 * stl + y2 * ctl, sz * (1f - tr * 0.18f), th2)
                drawPath(tmp, Color(255, 226, 160).copy(alpha = clamp01(fa * (0.85f - tr * 0.22f) * zf)), style = Fill, blendMode = BlendMode.Plus)
            }
            glow(px, py, sz * 3f, accTint, 0.4f * fa)
        }
    }

    /** Soft halo + state-colored ring behind the compact bubble. */
    fun drawBubbleHalo(scope: DrawScope, cx: Float, cy: Float, radius: Float) = with(scope) {
        val c = cur
        val a = (0.35f + 0.25f * c.orbGlow + 0.35f * amp * max(c.ampEye, c.ampOrb) * 2f)
        glow(cx, cy, radius * 1.55f, accTint, a)
    }

    /** Orb only (for the compact bubble / badges). Center and radius in px. */
    fun drawOrbOnly(scope: DrawScope, cx: Float, cy: Float, radius: Float) = with(scope) {
        drawOrb(cur, cx, cy, radius, radius * 8f)
    }

    /** Eye glow + soft face glow, drawn over the face crop in the bubble. Coordinates are bubble-local. */
    fun drawFaceGlow(scope: DrawScope, size: Float) = with(scope) {
        val c = cur
        val eyeA = (c.eye + c.ampEye * amp).coerceIn(0f, 1.2f)
        // face crop spans x 300..860, y 150..710 of the 880x1199 source
        fun fx(x: Float) = (x * 880f - 300f) / 560f * size
        fun fy(y: Float) = (y * 1199f - 150f) / 560f * size
        for (e in arrayOf(EmberAnchors.EyeL, EmberAnchors.EyeR)) {
            glow(fx(e[0]), fy(e[1]), size * 0.14f, accTint, 0.5f * eyeA)
            glow(fx(e[0]), fy(e[1]), size * 0.05f, TintHot, 0.42f * eyeA)
        }
    }
}
