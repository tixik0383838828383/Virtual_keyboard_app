package com.vkb.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.hypot

/** Тачпад / камера: палец двигает курсор (или «подставной палец» в touch-режиме). */
class TouchpadView(c: Context, private val pn: Panel) : View(c) {
    private class Ptr(var x: Float, var y: Float, val sx: Float, val sy: Float, val t: Long) { var moved = false }
    private val ptrs = LinkedHashMap<Int, Ptr>()
    private var twoG = false; private var twoStart = 0L; private var twoMoved = false
    private var scrollAcc = 0f; private var lastUp = 0L; private var dragging = false
    private var active = false
    private var ax = 0f; private var ay = 0f; private var fingerOn = false
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val r = RectF()

    fun reset() {
        if (dragging) { Input.actUp("lmb"); dragging = false }
        if (fingerOn) { Backend.touchUp(40); fingerOn = false }
        ptrs.clear(); twoG = false; active = false; invalidate()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (Settings.edit) return true
        val now = SystemClock.uptimeMillis()
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex; val id = e.getPointerId(i)
                ptrs[id] = Ptr(e.getX(i), e.getY(i), e.getX(i), e.getY(i), now)
                active = true
                if (pn.look && pn.touchMode) {
                    if (!fingerOn && ptrs.size == 1) { ax = pn.anchorX.toFloat(); ay = pn.anchorY.toFloat(); fingerOn = true; Backend.touchDown(40, ax, ay) }
                } else {
                    if (ptrs.size == 1 && !pn.look && pn.dragTap && now - lastUp < 300) { dragging = true; Input.actDown("lmb") }
                    if (ptrs.size == 2) { twoG = true; twoStart = now; twoMoved = false; scrollAcc = 0f }
                }
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until e.pointerCount) {
                    val pt = ptrs[e.getPointerId(i)] ?: continue
                    val dx = e.getX(i) - pt.x; val dy = e.getY(i) - pt.y
                    pt.x = e.getX(i); pt.y = e.getY(i)
                    if (hypot(pt.x - pt.sx, pt.y - pt.sy) > 8f) pt.moved = true
                    val ddy = dy * (if (pn.invY) -1f else 1f)
                    if (pn.look && pn.touchMode) {
                        if (fingerOn && ptrs.size == 1) {
                            val m = Backend.screenSize()
                            ax = (ax + dx * pn.sens).coerceIn(0f, m.first - 1f); ay = (ay + ddy * pn.sens).coerceIn(0f, m.second - 1f)
                            Backend.touchMove(40, ax, ay)
                        }
                    } else if (ptrs.size == 1) {
                        Backend.move(dx * pn.sens, ddy * pn.sens)
                    } else if (ptrs.size >= 2) {
                        if (pt.moved) twoMoved = true
                        scrollAcc += dy / 2
                        val step = 26f / pn.scroll
                        while (abs(scrollAcc) >= step) {
                            Input.down(Act.Wheel(if (scrollAcc > 0) -1 else 1))
                            scrollAcc -= (if (scrollAcc > 0) 1 else -1) * step
                        }
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                val i = e.actionIndex; val id = e.getPointerId(i); val pt = ptrs[id]
                if (pt != null) {
                    if (!pn.look && pn.tapClick && e.actionMasked != MotionEvent.ACTION_CANCEL) {
                        if (twoG) { if (ptrs.size == 2 && !twoMoved && now - twoStart < 260) Input.actClick("rmb") }
                        else if (!dragging && !pt.moved && now - pt.t < 220) { Input.actClick("lmb"); lastUp = now }
                    }
                    if (dragging && ptrs.size == 1) { Input.actUp("lmb"); dragging = false }
                    ptrs.remove(id)
                }
                if (e.actionMasked == MotionEvent.ACTION_CANCEL) ptrs.clear()
                if (ptrs.isEmpty()) {
                    twoG = false; active = false
                    if (fingerOn) { Backend.touchUp(40); fingerOn = false }
                }
                invalidate()
            }
        }
        return true
    }

    override fun onDraw(cv: Canvas) {
        val m = Look.dp(context, 6f); val w = width.toFloat(); val h = height.toFloat()
        r.set(m, m, w - m, h - m)
        val rad = Look.dp(context, Settings.rad.toFloat() + 2f)
        val col = Look.textColor()
        p.style = Paint.Style.FILL; p.color = Look.a(if (active) .18f else .05f, if (Settings.theme == "light") 0xFF000000.toInt() else 0xFFFFFFFF.toInt())
        cv.drawRoundRect(r, rad, rad, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 3f; p.color = Look.a(.7f, col); p.pathEffect = DashPathEffect(floatArrayOf(18f, 12f), 0f)
        cv.drawRoundRect(r, rad, rad, p); p.pathEffect = null
        p.style = Paint.Style.FILL; p.color = Look.a(.9f, col); p.typeface = Look.typeface(); p.textAlign = Paint.Align.CENTER
        p.textSize = Look.dp(context, 13f); cv.drawText(if (pn.look) "КАМЕРА" else "ТАЧПАД", w / 2, h / 2, p)
        p.textSize = Look.dp(context, 9.5f); p.color = Look.a(.6f, col)
        val sub = if (pn.look && pn.touchMode) "палец на точке ${pn.anchorX},${pn.anchorY}" else if (pn.look) "двигай пальцем — движется мышь" else "тап — ЛКМ · 2 пальца — ПКМ · 2 пальца вверх/вниз — колесо"
        cv.drawText(sub, w / 2, h / 2 + Look.dp(context, 16f), p)
    }
}

/** Экранный джойстик: WASD, стрелки или «палец» (touch-режим). */
class JoystickView(c: Context, private val pn: Panel) : View(c) {
    private var pid = -1
    private var kx = 0f; private var ky = 0f
    private val held = HashSet<String>()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fingerId = 41

    fun reset() { setKeys(emptySet()); if (pid != -1) Backend.touchUp(fingerId); pid = -1; kx = 0f; ky = 0f; invalidate() }

    private fun setKeys(codes: Set<String>) {
        for (c in ArrayList(held)) if (c !in codes) { Keys.parse(Keys.codesName(c)).forEach { Input.up(it) }; held.remove(c) }
        for (c in codes) if (c !in held) { Keys.parse(Keys.codesName(c)).forEach { Input.down(it) }; held.add(c) }
    }

    private fun update(e: MotionEvent, first: Boolean) {
        val cx = width / 2f; val cy = height / 2f
        val R = minOf(width, height) / 2f * .85f
        val dx = e.x - cx; val dy = e.y - cy; val d = hypot(dx, dy)
        val k = if (d > R) R / d else 1f
        kx = dx * k; ky = dy * k
        if (pn.jMode == "touch") {
            val ax = pn.anchorX + kx; val ay = pn.anchorY + ky
            if (first) { Backend.touchDown(fingerId, pn.anchorX.toFloat(), pn.anchorY.toFloat()) }
            Backend.touchMove(fingerId, ax, ay)
        } else {
            val codes = HashSet<String>()
            if (d / R > pn.dead) {
                val nx = dx / d; val ny = dy / d
                val ks = if (pn.jMode == "arrows") arrayOf("ArrowUp", "ArrowDown", "ArrowLeft", "ArrowRight") else arrayOf("KeyW", "KeyS", "KeyA", "KeyD")
                if (ny < -.38f) codes.add(ks[0]); if (ny > .38f) codes.add(ks[1])
                if (nx < -.38f) codes.add(ks[2]); if (nx > .38f) codes.add(ks[3])
                if (pn.sprint && d / R >= .97f) codes.add("ShiftLeft")
            }
            setKeys(codes)
        }
        invalidate()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (Settings.edit) return true
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { if (pid == -1) { pid = e.getPointerId(0); Look.vibrate(context, 8); update(e, true) } }
            MotionEvent.ACTION_MOVE -> { if (pid != -1) update(e, false) }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (pid != -1) { if (pn.jMode == "touch") Backend.touchUp(fingerId) else setKeys(emptySet()); pid = -1; kx = 0f; ky = 0f; invalidate() }
            }
        }
        return true
    }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val R = minOf(w, h) / 2f - 6f
        val col = Look.textColor()
        p.style = Paint.Style.FILL; p.color = Look.a(.08f, 0xFFFFFFFF.toInt()); cv.drawCircle(w / 2, h / 2, R, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 4f; p.color = Look.a(.8f, col); cv.drawCircle(w / 2, h / 2, R, p)
        val kr = R * .38f
        p.style = Paint.Style.FILL
        p.shader = RadialGradient(w / 2 + kx - kr * .3f, h / 2 + ky - kr * .4f, kr * 1.3f, Look.a(.95f, 0xFFFFFFFF.toInt()), Look.a(.35f, 0xFFFFFFFF.toInt()), Shader.TileMode.CLAMP)
        cv.drawCircle(w / 2 + kx, h / 2 + ky, kr, p); p.shader = null
    }
}
