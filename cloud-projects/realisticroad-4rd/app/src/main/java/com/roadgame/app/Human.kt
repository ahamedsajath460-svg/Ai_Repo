package com.roadgame.app

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Smooth procedural human (seen from behind) - grey tee, blue washed jeans, dark sneakers.
 * Real skeleton walk/run cycle (hips, knees, ankles, shoulders, elbows) + shaded limbs + soft shadow.
 * Drawn 100% in code, no boxes.
 */
class Human {
    private class V(val x: Float, val y: Float, val z: Float) {
        fun up(d: Float) = V(x, y + d, z)
        fun add(dx: Float, dy: Float, dz: Float) = V(x + dx, y + dy, z + dz)
    }

    private class Leg(val side: Float, val hip: V, val knee: V, val ankle: V, val heel: V, val toe: V)

    private val ap = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private var cx = 0f
    private var footY = 0f
    private var H = 1f
    private val pitch = 0.35f
    private val cosP = cos(pitch)
    private val sinP = sin(pitch)

    private val skin = Color.rgb(214, 166, 128)
    private val skinDark = Color.rgb(190, 142, 108)
    private val tee = Color.rgb(160, 176, 202)
    private val teeDark = Color.rgb(132, 148, 176)
    private val jeans = Color.rgb(58, 86, 128)
    private val jeans2 = Color.rgb(50, 76, 116)
    private val jeansOut = Color.rgb(34, 54, 90)
    private val shoe = Color.rgb(34, 34, 38)
    private val sole = Color.rgb(214, 212, 205)

    private fun px(v: V) = cx + v.x * H
    private fun py(v: V) = footY - (v.y * cosP + v.z * sinP) * H

    private fun limb(c: Canvas, x1: Float, y1: Float, r1: Float, x2: Float, y2: Float, r2: Float, col: Int) {
        ap.style = Paint.Style.FILL
        ap.color = col
        c.drawCircle(x1, y1, r1, ap)
        c.drawCircle(x2, y2, r2, ap)
        val dx = x2 - x1
        val dy = y2 - y1
        val len = sqrt(dx * dx + dy * dy)
        if (len > 0.5f) {
            val nx = -dy / len
            val ny = dx / len
            path.reset()
            path.moveTo(x1 + nx * r1, y1 + ny * r1)
            path.lineTo(x2 + nx * r2, y2 + ny * r2)
            path.lineTo(x2 - nx * r2, y2 - ny * r2)
            path.lineTo(x1 - nx * r1, y1 - ny * r1)
            path.close()
            c.drawPath(path, ap)
        }
    }

    private fun limbV(c: Canvas, a: V, r1: Float, b: V, r2: Float, col: Int, ox: Float = 0f, oy: Float = 0f) {
        limb(c, px(a) + ox, py(a) + oy, r1, px(b) + ox, py(b) + oy, r2, col)
    }

    fun draw(c: Canvas, cx: Float, footY: Float, H: Float, phase: Float, run: Float, move: Float) {
        this.cx = cx; this.footY = footY; this.H = H
        val A = (0.38f + 0.27f * run) * move
        val K = (0.30f + 0.80f * run) * move
        val lean = (0.04f + 0.14f * run) * move
        val tw = (0.12f + 0.10f * run) * move
        val T1 = 0.255f
        val T2 = 0.235f
        val pi = PI.toFloat()

        // ---- legs (skeleton) ----
        val raw = ArrayList<Leg>(2)
        var minY = 1e9f
        for (i in 0..1) {
            val side = if (i == 0) -1f else 1f
            val ph = phase + (if (i == 1) pi else 0f)
            val th = A * sin(ph)
            val kf = K * max(0f, cos(ph)) + 0.06f
            val hip = V(side * 0.058f, 0.525f, 0f)
            val knee = V(hip.x + side * 0.004f, hip.y - T1 * cos(th), hip.z + T1 * sin(th))
            val a2 = th - kf
            val ankle = V(knee.x, knee.y - T2 * cos(a2), knee.z + T2 * sin(a2))
            val psi = 0.5f * th
            val cs = cos(psi)
            val sn = sin(psi)
            val heel = V(ankle.x, ankle.y - 0.032f * cs - 0.04f * sn, ankle.z - 0.04f * cs + 0.032f * sn)
            val toe = V(ankle.x, ankle.y - 0.032f * cs + 0.085f * sn, ankle.z + 0.085f * cs + 0.032f * sn)
            minY = min(minY, min(heel.y, toe.y))
            raw.add(Leg(side, hip, knee, ankle, heel, toe))
        }
        val sh = -minY
        val legs = raw.map { Leg(it.side, it.hip.up(sh), it.knee.up(sh), it.ankle.up(sh), it.heel.up(sh), it.toe.up(sh)) }

        val hipC = V(0.008f * sin(phase), 0.525f + sh, 0f)
        val shoulderC = V(hipC.x, hipC.y + 0.30f * cos(lean), 0.30f * sin(lean))
        val tau = tw * sin(phase + pi)
        val sL = V(shoulderC.x - 0.115f * cos(tau), shoulderC.y, shoulderC.z + 0.115f * sin(tau))
        val sR = V(shoulderC.x + 0.115f * cos(tau), shoulderC.y, shoulderC.z - 0.115f * sin(tau))
        val neck = shoulderC.add(0f, 0.045f, 0.004f)
        val headC = neck.add(0f, 0.062f, 0.012f)

        drawShadow(c)

        // ---- legs ----
        for (lg in legs.sortedByDescending { it.ankle.z }) {
            val r = H
            // thigh
            limbV(c, lg.hip, 0.067f * r + 1.5f, lg.knee, 0.053f * r + 1.5f, jeansOut)
            limbV(c, lg.knee, 0.051f * r + 1.5f, lg.ankle, 0.039f * r + 1.5f, jeansOut)
            limbV(c, lg.hip, 0.066f * r, lg.knee, 0.052f * r, jeans)
            limbV(c, lg.knee, 0.050f * r, lg.ankle, 0.038f * r, jeans2)
            // soft highlight (washed denim)
            limbV(c, lg.hip, 0.030f * r, lg.knee, 0.024f * r, Color.argb(70, 120, 156, 206), -0.018f * r, 0f)
            limbV(c, lg.knee, 0.024f * r, lg.ankle, 0.018f * r, Color.argb(55, 120, 156, 206), -0.014f * r, 0f)
            // knee crease
            ap.style = Paint.Style.STROKE
            ap.strokeWidth = max(1f, 0.004f * r)
            ap.color = Color.argb(90, 28, 44, 76)
            val kx = px(lg.knee)
            val ky = py(lg.knee)
            c.drawLine(kx - 0.03f * r, ky - 0.006f * r, kx + 0.03f * r, ky - 0.006f * r, ap)
            ap.style = Paint.Style.FILL
            // sneaker
            val h0 = lg.heel.up(0.030f)
            val t0 = lg.toe.up(0.030f)
            limbV(c, h0, 0.033f * r, t0, 0.029f * r, sole, 0f, 0.016f * r)
            limbV(c, h0, 0.033f * r, t0, 0.029f * r, shoe)
            limbV(c, h0.up(0.012f), 0.020f * r, t0.up(0.012f), 0.014f * r, Color.argb(60, 255, 255, 255), -0.006f * r, 0f)
        }

        // ---- pelvis ----
        val pcx = px(hipC)
        val pcy = py(hipC.up(0.010f))
        ap.style = Paint.Style.FILL
        ap.color = jeansOut
        c.drawOval(pcx - 0.098f * H, pcy - 0.058f * H, pcx + 0.098f * H, pcy + 0.058f * H, ap)
        ap.color = jeans
        c.drawOval(pcx - 0.094f * H, pcy - 0.055f * H, pcx + 0.094f * H, pcy + 0.055f * H, ap)
        // back pockets
        ap.style = Paint.Style.STROKE
        ap.strokeWidth = max(1f, 0.005f * H)
        ap.color = Color.argb(120, 130, 165, 210)
        for (s in intArrayOf(-1, 1)) {
            c.drawArc(pcx + s * 0.045f * H - 0.026f * H, pcy - 0.018f * H, pcx + s * 0.045f * H + 0.026f * H, pcy + 0.040f * H, 0f, 180f, false, ap)
        }
        ap.style = Paint.Style.FILL

        // ---- torso (t-shirt) ----
        val hemY = hipC.y - 0.015f
        val hemL = V(hipC.x - 0.092f, hemY, hipC.z)
        val hemR = V(hipC.x + 0.092f, hemY, hipC.z)
        val wz = hipC.z + 0.12f * sin(lean)
        val wL = V(hipC.x - 0.082f, hipC.y + 0.12f, wz)
        val wR = V(hipC.x + 0.082f, hipC.y + 0.12f, wz)
        path.reset()
        path.moveTo(px(sL), py(sL))
        path.quadTo(px(wL) - 0.012f * H, py(wL), px(hemL), py(hemL))
        path.quadTo(pcx, py(hemL) + 0.016f * H, px(hemR), py(hemR))
        path.quadTo(px(wR) + 0.012f * H, py(wR), px(sR), py(sR))
        path.lineTo(px(neck) + 0.034f * H, py(neck) + 0.004f * H)
        path.quadTo(px(neck), py(neck) + 0.022f * H, px(neck) - 0.034f * H, py(neck) + 0.004f * H)
        path.close()
        ap.shader = LinearGradient(
            px(sL) - 0.01f * H, 0f, px(sR) + 0.01f * H, 0f,
            intArrayOf(teeDark, tee, Color.rgb(172, 188, 212), tee, teeDark),
            floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1f), Shader.TileMode.CLAMP
        )
        c.drawPath(path, ap)
        ap.shader = LinearGradient(
            0f, py(shoulderC), 0f, py(hemL),
            Color.argb(0, 0, 0, 0), Color.argb(70, 20, 30, 50), Shader.TileMode.CLAMP
        )
        c.drawPath(path, ap)
        ap.shader = null
        ap.style = Paint.Style.STROKE
        ap.strokeWidth = max(1f, 0.006f * H)
        ap.color = Color.argb(45, 40, 55, 80)
        path.reset()
        path.moveTo(px(neck), py(neck) + 0.02f * H)
        path.quadTo(pcx + 0.006f * H, (py(neck) + py(hemL)) / 2f, pcx, py(hemL))
        c.drawPath(path, ap)
        ap.style = Paint.Style.FILL

        // ---- neck + head (back of head) ----
        val hx = px(headC)
        val hy = py(headC)
        limb(c, px(neck), py(neck) + 0.01f * H, 0.031f * H, hx, hy + 0.035f * H, 0.030f * H, skinDark)
        ap.color = skin
        c.drawOval(hx - 0.0615f * H, hy - 0.005f * H, hx - 0.047f * H, hy + 0.04f * H, ap)
        c.drawOval(hx + 0.047f * H, hy - 0.005f * H, hx + 0.0615f * H, hy + 0.04f * H, ap)
        ap.shader = RadialGradient(
            hx - 0.02f * H, hy - 0.03f * H, 0.10f * H,
            Color.rgb(100, 76, 58), Color.rgb(48, 36, 28), Shader.TileMode.CLAMP
        )
        c.drawOval(hx - 0.058f * H, hy - 0.070f * H, hx + 0.058f * H, hy + 0.062f * H, ap)
        ap.shader = null
        ap.color = Color.argb(110, 40, 30, 24)
        c.drawOval(hx - 0.045f * H, hy + 0.022f * H, hx + 0.045f * H, hy + 0.058f * H, ap)

        // ---- arms ----
        val armAmp = (0.45f + 0.5f * run) * move
        val elbowFlex = 0.12f + (0.75f * run) * move
        val abd = 0.10f
        class Arm(val s: Float, val S: V, val elbow: V, val wrist: V, val tip: V, val dir: V, val dir2: V)
        val arms = ArrayList<Arm>(2)
        for (i in 0..1) {
            val s = if (i == 0) -1f else 1f
            val S = if (i == 0) sL else sR
            val ph = phase + (if (i == 1) pi else 0f)
            val al = -armAmp * sin(ph)
            val d1 = V(s * sin(abd), -cos(al) * cos(abd), sin(al))
            val elbow = S.add(d1.x * 0.165f, d1.y * 0.165f, d1.z * 0.165f)
            val be = al + elbowFlex
            val d2 = V(s * sin(abd * 0.5f), -cos(be), sin(be))
            val wrist = elbow.add(d2.x * 0.15f, d2.y * 0.15f, d2.z * 0.15f)
            val tip = wrist.add(d2.x * 0.065f, d2.y * 0.065f, d2.z * 0.065f)
            arms.add(Arm(s, S, elbow, wrist, tip, d1, d2))
        }
        for (a in arms.sortedByDescending { it.wrist.z }) {
            limbV(c, a.S, 0.030f * H, a.elbow, 0.025f * H, skin)
            limbV(c, a.elbow, 0.026f * H, a.wrist, 0.019f * H, skin)
            limbV(c, a.elbow, 0.012f * H, a.wrist, 0.009f * H, Color.argb(50, 255, 235, 210), -0.008f * H, 0f)
            if (a.s < 0f) {
                // wrist watch
                val w1 = a.wrist.add(-a.dir2.x * 0.035f, -a.dir2.y * 0.035f, -a.dir2.z * 0.035f)
                limbV(c, w1, 0.022f * H, a.wrist, 0.021f * H, Color.rgb(190, 194, 200))
            }
            limbV(c, a.wrist, 0.021f * H, a.tip, 0.011f * H, skinDark)
            // sleeve
            val se = a.S.add(a.dir.x * 0.085f, a.dir.y * 0.085f, a.dir.z * 0.085f)
            limbV(c, a.S, 0.044f * H, se, 0.040f * H, tee)
            limbV(c, a.S, 0.024f * H, se, 0.020f * H, Color.argb(60, 255, 255, 255), -0.012f * H, 0f)
            val sc = a.S.add(a.dir.x * 0.072f, a.dir.y * 0.072f, a.dir.z * 0.072f)
            limbV(c, sc, 0.041f * H, se, 0.041f * H, teeDark)
        }
    }

    private fun drawShadow(c: Canvas) {
        c.save()
        c.translate(cx, footY + 0.015f * H)
        c.scale(1f, 0.20f)
        ap.style = Paint.Style.FILL
        ap.shader = RadialGradient(
            0f, 0f, 0.26f * H,
            Color.argb(120, 0, 0, 0), Color.argb(0, 0, 0, 0), Shader.TileMode.CLAMP
        )
        c.drawCircle(0f, 0f, 0.26f * H, ap)
        ap.shader = null
        c.restore()
    }
}
