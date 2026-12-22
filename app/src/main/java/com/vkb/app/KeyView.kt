package com.vkb.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View

/** Одна кнопка: клавиша, кнопка мыши или «своя» кнопка. Вся логика режимов тут. */
class KeyView(c: Context, var def: KeyDef, private val onEdit: (KeyDef) -> Unit) : View(c) {
    var label: String = def.label
    var fsPx = 30f
    var custom = false

    private var isDown = false
    private var latched = false
    private var holding = false
    private var turbo: Input.Turbo? = null
    private var mode = "normal"
    private var curTap = ""; private var curHold = ""
    private val handler = Handler(Looper.getMainLooper())
    private var holdTimer: Runnable? = null

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val r = RectF()

    private fun bind() = Settings.binds[def.id]
    private fun cfgTap() = bind()?.tap?.takeIf { it.isNotEmpty() } ?: def.tap
    private fun cfgMode() = bind()?.mode?.takeIf { it.isNotEmpty() } ?: def.mode
    private fun cfgCps() = bind()?.cps?.takeIf { it > 0 } ?: def.cps
    private fun cfgHoldMs() = bind()?.holdMs?.takeIf { it > 0 } ?: 250

    fun reset() {
        holdTimer?.let { handler.removeCallbacks(it) }; holdTimer = null
        Input.stopTurbo(turbo); turbo = null
        latched = false; holding = false; isDown = false; invalidate()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (Settings.edit) { onEdit(def); return true }
                isDown = true; Look.vibrate(context, 8)
                val tap = cfgTap(); curTap = tap; curHold = bind()?.hold ?: ""
                var m = cfgMode()
                if (Settings.sticky && m == "normal" && Keys.isMod(tap)) m = "toggle"
                mode = m
                when (m) {
                    "normal" -> Input.actDown(tap)
                    "toggle" -> { latched = !latched; if (latched) Input.actDown(tap) else Input.actUp(tap) }
                    "turbo" -> turbo = Input.startTurbo(tap, cfgCps())
                    "turboToggle" -> {
                        if (turbo != null) { Input.stopTurbo(turbo); turbo = null; latched = false }
                        else { turbo = Input.startTurbo(tap, cfgCps()); latched = true }
                    }
                    "tapHold" -> {
                        holding = false
                        val hold = curHold
                        val t = Runnable { holding = true; Input.actDown(hold); Look.vibrate(context, 15); invalidate() }
                        holdTimer = t; handler.postDelayed(t, cfgHoldMs().toLong())
                    }
                }
                invalidate(); return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (!isDown) return true
                isDown = false
                when (mode) {
                    "normal" -> Input.actUp(curTap)
                    "turbo" -> { Input.stopTurbo(turbo); turbo = null }
                    "tapHold" -> {
                        holdTimer?.let { handler.removeCallbacks(it) }; holdTimer = null
                        if (holding) { Input.actUp(curHold); holding = false } else Input.actClick(curTap)
                    }
                }
                invalidate(); return true
            }
        }
        return true
    }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val rad = Look.dp(context, Settings.rad.toFloat()).coerceAtMost(minOf(w, h) / 2f)
        val ka = Settings.ka; val acc = Settings.accent
        r.set(1.5f, 1.5f, w - 1.5f, h - 1.5f)
        val pressed = isDown || holding
        if (pressed) { val s = .95f; cv.save(); cv.scale(s, s, w / 2, h / 2) }
        var textCol = Look.textColor()
        p.shader = null
        when (Settings.theme) {
            "matte" -> {
                p.style = Paint.Style.FILL; p.color = 0xFF1B1D24.toInt()
                cv.drawRoundRect(r.left, r.top + 4, r.right, r.bottom + 2, rad, rad, p)
                p.color = if (pressed) 0xFF555B6B.toInt() else 0xFF3A3E4A.toInt()
                cv.drawRoundRect(r.left, r.top, r.right, r.bottom - 3, rad, rad, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f; p.color = Look.a(.1f, Color.WHITE)
                cv.drawRoundRect(r.left, r.top, r.right, r.bottom - 3, rad, rad, p)
            }
            "clear" -> {
                p.style = Paint.Style.FILL; p.color = Look.a(if (pressed) .35f else .04f * ka, Color.WHITE)
                cv.drawRoundRect(r, rad, rad, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = 3f; p.color = Look.a(ka * .7f + .1f, Color.WHITE)
                cv.drawRoundRect(r, rad, rad, p)
            }
            "neon" -> {
                p.style = Paint.Style.FILL; p.color = if (pressed) Look.a(.8f, acc) else 0xC00A0A18.toInt()
                cv.drawRoundRect(r, rad, rad, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = 7f; p.color = Look.a(.18f, acc); cv.drawRoundRect(r, rad, rad, p)
                p.strokeWidth = 2.5f; p.color = acc; cv.drawRoundRect(r, rad, rad, p)
            }
            "light" -> {
                p.style = Paint.Style.FILL; p.color = if (pressed) 0xF2B4C8FF.toInt() else 0xCCFFFFFF.toInt()
                cv.drawRoundRect(r, rad, rad, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f; p.color = Look.a(.1f, Color.BLACK)
                cv.drawRoundRect(r, rad, rad, p)
            }
            else -> { // Liquid Glass
                p.style = Paint.Style.FILL
                val top = Look.a((if (pressed) .75f else .34f) * ka.coerceAtLeast(.3f), Color.WHITE)
                val bot = Look.a((if (pressed) .35f else .10f) * ka.coerceAtLeast(.3f), Color.WHITE)
                p.shader = LinearGradient(0f, r.top, 0f, r.bottom, top, bot, Shader.TileMode.CLAMP)
                cv.drawRoundRect(r, rad, rad, p); p.shader = null
                // блик сверху
                p.shader = LinearGradient(0f, r.top, 0f, r.top + h * .55f, Look.a(.45f, Color.WHITE), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                cv.drawRoundRect(r.left + 2, r.top + 2, r.right - 2, r.top + h * .55f, rad, rad, p); p.shader = null
                p.style = Paint.Style.STROKE; p.strokeWidth = 2f; p.color = Look.a(.45f, Color.WHITE)
                cv.drawRoundRect(r, rad, rad, p)
            }
        }
        if (latched || holding) {
            p.style = Paint.Style.STROKE; p.strokeWidth = 5f; p.color = acc
            cv.drawRoundRect(r, rad, rad, p)
        }
        if (Settings.edit && custom) { p.style = Paint.Style.FILL; p.color = acc; cv.drawCircle(w - 14f, 14f, 6f, p) }
        if (Settings.edit) { p.style = Paint.Style.STROKE; p.strokeWidth = 2f; p.color = Look.a(.9f, acc); p.pathEffect = android.graphics.DashPathEffect(floatArrayOf(10f, 8f), 0f)
            cv.drawRoundRect(r.left + 5, r.top + 5, r.right - 5, r.bottom - 5, rad, rad, p); p.pathEffect = null }
        // подпись
        p.style = Paint.Style.FILL; p.shader = null; p.typeface = Look.typeface(); p.textSize = fsPx; p.textAlign = Paint.Align.CENTER
        if (Settings.theme == "glass" || Settings.theme == "clear" || Settings.theme == "neon") p.setShadowLayer(3f, 0f, 1.5f, 0x99000000.toInt())
        p.color = textCol
        val fm = p.fontMetrics
        cv.drawText(label, w / 2, h / 2 - (fm.ascent + fm.descent) / 2, p)
        p.clearShadowLayer()
        if (pressed) cv.restore()
    }
}
