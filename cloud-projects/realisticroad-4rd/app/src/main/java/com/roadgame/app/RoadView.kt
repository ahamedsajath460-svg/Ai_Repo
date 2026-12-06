package com.roadgame.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.Choreographer
import android.view.MotionEvent
import android.view.View
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Realistic pseudo-3D road drawn 100% in code (Canvas).
 * No boxes / cubes / blocks: the road is a smooth perspective ribbon with
 * curves and hills, asphalt, kerbs, lane lines, trees, sky, sun, mountains, fog.
 * Touch left half = steer left, right half = steer right.
 */
class RoadView(ctx: Context) : View(ctx) {

    private class Pt {
        var cz = 0f; var sc = 0f; var sx = 0f; var sy = 0f; var sw = 0f
    }

    private class Seg(
        val index: Int, val z1: Float, val y1: Float,
        val z2: Float, val y2: Float, val curve: Float
    ) {
        val a = Pt(); val b = Pt()
        var tl = 0f; var tr = 0f
        var clip = 0f; var vis = false
    }

    companion object {
        const val SEG_LEN = 200f
        const val ROAD_W = 2000f
        const val CAM_H = 2200f
        const val CAM_DEPTH = 0.839f
        const val DRAW = 220
        const val MAX_SPEED = 1500f
        const val WALK_SPEED = 450f
        const val RUN_SPEED = 1300f
        const val TREE_H = 2600f
    }

    private val segs = ArrayList<Seg>()
    private var trackLen = 0f
    private var position = 0f
    private var speed = 0f
    private var playerX = 0f
    private var steer = 0
    private var touching = false
    private var skyOff = 0f
    private var runMode = false
    private var phase = 0f
    private val human = Human()
    private val rnd = java.util.Random(7)

    private val p = Paint().apply { isAntiAlias = false; style = Paint.Style.FILL }
    private val ap = Paint().apply { isAntiAlias = true; style = Paint.Style.FILL }
    private val lp = Paint().apply {
        isAntiAlias = true; style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
    }
    private val hud = Paint().apply { isAntiAlias = true; color = Color.WHITE; setShadowLayer(6f, 0f, 2f, Color.BLACK) }
    private val path = Path()
    private var skyShader: Shader? = null
    private var sunShader: Shader? = null

    private val cSkyTop = Color.rgb(168, 198, 234)
    private val cFog = Color.rgb(207, 227, 247)
    private val cGrass1 = Color.rgb(74, 143, 58)
    private val cGrass2 = Color.rgb(62, 127, 48)
    private val cRoad1 = Color.rgb(106, 106, 110)
    private val cRoad2 = Color.rgb(98, 98, 102)
    private val cKerb1 = Color.rgb(222, 222, 222)
    private val cKerb2 = Color.rgb(178, 59, 59)
    private val cLine = Color.rgb(245, 245, 240)

    private var running = false
    private var lastNs = 0L
    private val frame = object : Choreographer.FrameCallback {
        override fun doFrame(ns: Long) {
            if (!running) return
            val dt = if (lastNs == 0L) 0.016f else min(0.05f, (ns - lastNs) / 1e9f)
            lastNs = ns
            update(dt)
            invalidate()
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    init {
        buildTrack()
    }

    // ---------- track ----------
    private fun lastY() = if (segs.isEmpty()) 0f else segs.last().y2
    private fun easeIn(a: Float, b: Float, t: Float) = a + (b - a) * t * t
    private fun easeInOut(a: Float, b: Float, t: Float) = a + (b - a) * (-cos(t * PI.toFloat()) / 2f + 0.5f)

    private fun addSeg(curve: Float, y: Float) {
        val n = segs.size
        segs.add(Seg(n, n * SEG_LEN, lastY(), (n + 1) * SEG_LEN, y, curve))
    }

    private fun addRoad(enter: Int, hold: Int, leave: Int, curve: Float, hill: Float) {
        val startY = lastY()
        val endY = startY + hill * SEG_LEN
        val total = (enter + hold + leave).toFloat()
        for (n in 0 until enter) addSeg(easeIn(0f, curve, n / enter.toFloat()), easeInOut(startY, endY, n / total))
        for (n in 0 until hold) addSeg(curve, easeInOut(startY, endY, (enter + n) / total))
        for (n in 0 until leave) addSeg(
            easeInOut(curve, 0f, n / leave.toFloat()),
            easeInOut(startY, endY, (enter + hold + n) / total)
        )
    }

    private fun buildTrack() {
        addRoad(20, 20, 20, 0f, 0f)
        addRoad(25, 25, 25, 3f, 0f)
        addRoad(25, 50, 25, 0f, 30f)
        addRoad(25, 25, 25, -4f, 0f)
        addRoad(30, 40, 30, 0f, -30f)
        addRoad(25, 30, 25, 5f, 15f)
        addRoad(20, 40, 20, 0f, 0f)
        addRoad(25, 25, 25, -3f, -10f)
        addRoad(20, 60, 20, 0f, 0f)
        addRoad(30, 30, 30, 4f, 0f)
        addRoad(20, 20, 20, 0f, -lastY() / SEG_LEN)
        trackLen = segs.size * SEG_LEN
    }

    private fun decorate() {
        var i = 5
        while (i < segs.size) {
            if (rnd.nextFloat() < 0.85f) segs[i].tl = -(1.6f + rnd.nextFloat() * 3.5f)
            if (rnd.nextFloat() < 0.85f) segs[i].tr = 1.6f + rnd.nextFloat() * 3.5f
            i += 4 + rnd.nextInt(6)
        }
    }

    // ---------- loop / input ----------
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        running = true
        lastNs = 0L
        Choreographer.getInstance().postFrameCallback(frame)
    }

    override fun onDetachedFromWindow() {
        running = false
        super.onDetachedFromWindow()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                val inBtn = e.x < width * 0.2f && e.y < height * 0.18f
                if (e.actionMasked == MotionEvent.ACTION_DOWN && inBtn) {
                    runMode = !runMode
                    touching = false
                    steer = 0
                } else if (!inBtn) {
                    touching = true
                    steer = when {
                        e.x < width * 0.33f -> -1
                        e.x > width * 0.67f -> 1
                        else -> 0
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                touching = false
                steer = 0
            }
        }
        return true
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        skyShader = LinearGradient(0f, 0f, 0f, h / 2f, cSkyTop, cFog, Shader.TileMode.CLAMP)
        val r = h * 0.25f
        sunShader = RadialGradient(
            w * 0.72f, h * 0.28f, r,
            intArrayOf(Color.argb(255, 255, 246, 200), Color.argb(0, 255, 246, 200)),
            null, Shader.TileMode.CLAMP
        )
    }

    private fun update(dt: Float) {
        val base = segs[(position / SEG_LEN).toInt() % segs.size]
        val sp = speed / MAX_SPEED
        playerX += steer * dt * 1.3f * min(1f, speed / 200f)
        playerX -= dt * sp * sp * base.curve * 0.12f
        playerX = max(-2.2f, min(2.2f, playerX))
        var target = if (!touching) 0f else if (runMode) RUN_SPEED else WALK_SPEED
        if (kotlin.math.abs(playerX) > 1.05f) target *= 0.7f
        speed += (target - speed) * min(1f, 1.6f * dt)
        position += speed * dt
        while (position >= trackLen) position -= trackLen
        skyOff += 0.00025f * base.curve * sp * dt * 60f
        val freq = 0.35f + speed / MAX_SPEED
        phase += 2f * PI.toFloat() * freq * dt
        val wrap = 2f * PI.toFloat() * 100f
        if (phase > wrap) phase -= wrap
    }

    // ---------- drawing ----------
    private fun mix(a: Int, b: Int, t: Float): Int {
        val r = (Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt()
        val g = (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt()
        val bl = (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt()
        return Color.rgb(r, g, bl)
    }

    private fun project(pt: Pt, wy: Float, wz: Float, cx: Float, cy: Float, cz: Float, w: Float, h: Float) {
        pt.cz = wz - cz
        pt.sc = if (pt.cz > 0.01f) CAM_DEPTH / pt.cz else 0f
        pt.sx = w / 2f + pt.sc * (-cx) * w / 2f
        pt.sy = h / 2f - pt.sc * (wy - cy) * h / 2f
        pt.sw = pt.sc * ROAD_W * w / 2f
    }

    private fun poly(c: Canvas, x1: Float, y1: Float, x2: Float, y2: Float,
                     x3: Float, y3: Float, x4: Float, y4: Float, color: Int) {
        path.reset()
        path.moveTo(x1, y1); path.lineTo(x2, y2); path.lineTo(x3, y3); path.lineTo(x4, y4)
        path.close()
        p.color = color
        c.drawPath(path, p)
    }

    private fun mountains(c: Canvas, w: Float, h: Float, col: Int, amp: Float, freq: Float, off: Float) {
        path.reset()
        path.moveTo(0f, h / 2f)
        var x = 0f
        while (x <= w) {
            val u = (x + off) * freq
            val y = h / 2f - amp * (0.55f + 0.35f * sin(u) + 0.25f * sin(u * 2.3f + 1.7f))
            path.lineTo(x, y)
            x += 8f
        }
        path.lineTo(w, h / 2f)
        path.close()
        ap.color = col
        c.drawPath(path, ap)
    }

    private fun drawSky(c: Canvas, w: Float, h: Float) {
        p.shader = skyShader
        c.drawRect(0f, 0f, w, h / 2f + 2f, p)
        p.shader = null
        p.color = cFog
        c.drawRect(0f, h / 2f, w, h, p)
    }

    private fun drawTree(c: Canvas, seg: Seg, off: Float, w: Float, h: Float, fog: Float) {
        val a = seg.a
        val ph = a.sc * TREE_H * h / 2f
        if (ph < 3f) return
        val x = a.sx + a.sc * off * ROAD_W * w / 2f
        val y = a.sy
        val tw = ph * 0.5f
        c.save()
        c.clipRect(0f, 0f, w, max(0f, seg.clip))
        lp.color = mix(Color.rgb(74, 47, 27), cFog, fog)
        lp.strokeWidth = max(2f, ph * 0.07f)
        c.drawLine(x, y, x, y - ph * 0.32f, lp)
        val cols = intArrayOf(Color.rgb(31, 90, 34), Color.rgb(42, 110, 43), Color.rgb(55, 131, 58))
        for (t in 0..2) {
            val by = y - ph * (0.20f + 0.20f * t)
            val ty = by - ph * 0.40f
            val half = tw * (0.55f - 0.13f * t)
            path.reset()
            path.moveTo(x - half, by); path.lineTo(x, ty); path.lineTo(x + half, by)
            path.close()
            ap.color = mix(cols[t], cFog, fog)
            c.drawPath(path, ap)
        }
        c.restore()
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        drawSky(c, w, h)

        val size = segs.size
        val base = segs[(position / SEG_LEN).toInt() % size]
        val basePercent = (position % SEG_LEN) / SEG_LEN
        val playerY = base.y1 + (base.y2 - base.y1) * basePercent
        val camY = CAM_H + playerY
        val camX = playerX * ROAD_W

        var x = 0f
        var dx = -(base.curve * basePercent)
        var maxY = h
        var last = -1
        for (n in 0 until DRAW) {
            val seg = segs[(base.index + n) % size]
            val looped = seg.index < base.index
            val camZ = position - (if (looped) trackLen else 0f)
            project(seg.a, seg.y1, seg.z1, camX - x, camY, camZ, w, h)
            project(seg.b, seg.y2, seg.z2, camX - x - dx, camY, camZ, w, h)
            x += dx
            dx += seg.curve
            seg.clip = maxY
            if (seg.a.cz <= CAM_DEPTH || seg.b.sy >= seg.a.sy || seg.b.sy >= maxY) {
                seg.vis = false
                continue
            }
            seg.vis = true
            maxY = seg.a.sy
            last = n
        }

        for (n in last downTo 0) {
            val seg = segs[(base.index + n) % size]
            if (!seg.vis) continue
            val a = seg.a
            val b = seg.b
            val f = (n.toFloat() / DRAW)
            val fog = 1f - 1f / exp(f * f * 4f)
            val stripe = (seg.index / 3) % 2 == 0

            poly(c, a.sx - a.sw, a.sy + 1f, a.sx + a.sw, a.sy + 1f, b.sx + b.sw, b.sy, b.sx - b.sw, b.sy,
                mix(cRoad1, cFog, fog))

            val line = mix(cLine, cFog, fog)
            val e1 = a.sw / 48f
            val e2 = b.sw / 48f
            val o1 = a.sw * 0.92f
            val o2 = b.sw * 0.92f
            poly(c, a.sx - o1 - e1, a.sy + 1f, a.sx - o1 + e1, a.sy + 1f, b.sx - o2 + e2, b.sy, b.sx - o2 - e2, b.sy, line)
            poly(c, a.sx + o1 - e1, a.sy + 1f, a.sx + o1 + e1, a.sy + 1f, b.sx + o2 + e2, b.sy, b.sx + o2 - e2, b.sy, line)
            if (stripe) {
                val l1 = a.sw / 32f
                val l2 = b.sw / 32f
                poly(c, a.sx - l1, a.sy + 1f, a.sx + l1, a.sy + 1f, b.sx + l2, b.sy, b.sx - l2, b.sy, line)
            }
        }

        val run = ((speed - WALK_SPEED) / (RUN_SPEED - WALK_SPEED)).coerceIn(0f, 1f)
        human.draw(c, w / 2f, h * 0.93f, h * 0.43f, phase, run, min(1f, speed / 150f))

        ap.color = Color.argb(110, 0, 0, 0)
        c.drawRoundRect(16f, 16f, w * 0.2f, h * 0.18f, 24f, 24f, ap)
        hud.textSize = h * 0.05f
        hud.textAlign = Paint.Align.CENTER
        c.drawText(if (runMode) "RUN" else "WALK", (16f + w * 0.2f) / 2f, h * 0.115f, hud)

        hud.textSize = h * 0.07f
        hud.textAlign = Paint.Align.RIGHT
        c.drawText("${(speed * 0.0126f).toInt()} km/h", w - 24f, h * 0.10f, hud)
        hud.textSize = h * 0.035f
        hud.textAlign = Paint.Align.CENTER
        c.drawText("Hold screen to walk  |  left / centre / right = steer  |  top-left: WALK / RUN", w / 2f, h - 20f, hud)
    }
}
