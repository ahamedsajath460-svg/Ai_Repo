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
        const val CAM_H = 1000f
        const val CAM_DEPTH = 0.839f
        const val DRAW = 220
        const val MAX_SPEED = 12000f
        const val TREE_H = 2600f
    }

    private val segs = ArrayList<Seg>()
    private var trackLen = 0f
    private var position = 0f
    private var speed = 0f
    private var playerX = 0f
    private var steer = 0
    private var skyOff = 0f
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

    private val cSkyTop = Color.rgb(59, 123, 216)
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
        decorate()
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
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE ->
                steer = if (e.x < width / 2f) -1 else 1
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> steer = 0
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
        val dx = dt * 2f * sp
        playerX += steer * dx
        playerX -= dx * sp * base.curve * 0.3f
        playerX = max(-2.2f, min(2.2f, playerX))
        val target = if (kotlin.math.abs(playerX) > 1.05f) MAX_SPEED * 0.3f else MAX_SPEED * 0.8f
        speed += (target - speed) * min(1f, 1.2f * dt)
        position += speed * dt
        while (position >= trackLen) position -= trackLen
        skyOff += 0.00025f * base.curve * sp * dt * 60f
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
        p.shader = sunShader
        c.drawRect(0f, 0f, w, h / 2f, p)
        p.shader = null
        ap.color = Color.rgb(255, 250, 225)
        c.drawCircle(w * 0.72f, h * 0.28f, h * 0.035f, ap)
        // clouds
        ap.color = Color.argb(150, 255, 255, 255)
        for (i in 0 until 5) {
            var cx = (i * 0.23f * w) - skyOff * 900f
            cx = ((cx % w) + w) % w
            val cy = h * (0.08f + 0.06f * (i % 3))
            c.drawOval(cx - w * 0.07f, cy - h * 0.025f, cx + w * 0.07f, cy + h * 0.025f, ap)
            c.drawOval(cx - w * 0.04f, cy - h * 0.045f, cx + w * 0.035f, cy + h * 0.01f, ap)
        }
        mountains(c, w, h, mix(Color.rgb(110, 130, 170), cFog, 0.35f), h * 0.20f, 0.006f, skyOff * 1500f)
        mountains(c, w, h, mix(Color.rgb(70, 110, 85), cFog, 0.25f), h * 0.10f, 0.011f, skyOff * 3000f)
        p.color = mix(cGrass1, cFog, 0.6f)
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

            p.color = mix(if (stripe) cGrass1 else cGrass2, cFog, fog)
            c.drawRect(0f, b.sy, w, a.sy + 1f, p)

            val r1 = a.sw / 6f
            val r2 = b.sw / 6f
            val kerb = mix(if (stripe) cKerb1 else cKerb2, cFog, fog)
            poly(c, a.sx - a.sw - r1, a.sy + 1f, a.sx - a.sw, a.sy + 1f, b.sx - b.sw, b.sy, b.sx - b.sw - r2, b.sy, kerb)
            poly(c, a.sx + a.sw + r1, a.sy + 1f, a.sx + a.sw, a.sy + 1f, b.sx + b.sw, b.sy, b.sx + b.sw + r2, b.sy, kerb)

            poly(c, a.sx - a.sw, a.sy + 1f, a.sx + a.sw, a.sy + 1f, b.sx + b.sw, b.sy, b.sx - b.sw, b.sy,
                mix(if (stripe) cRoad1 else cRoad2, cFog, fog))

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

            if (seg.tl != 0f) drawTree(c, seg, seg.tl, w, h, fog)
            if (seg.tr != 0f) drawTree(c, seg, seg.tr, w, h, fog)
        }

        hud.textSize = h * 0.07f
        hud.textAlign = Paint.Align.RIGHT
        c.drawText("${(speed / MAX_SPEED * 220f).toInt()} km/h", w - 24f, h * 0.10f, hud)
        hud.textSize = h * 0.035f
        hud.textAlign = Paint.Align.CENTER
        c.drawText("Touch left / right to steer", w / 2f, h - 20f, hud)
    }
}
