package com.vkb.app

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Gravity
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

fun overlayParams(x: Int, y: Int, w: Int, h: Int, blur: Boolean = false): WindowManager.LayoutParams {
    val lp = WindowManager.LayoutParams(
        w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT
    )
    lp.gravity = Gravity.TOP or Gravity.START; lp.x = x; lp.y = y
    if (Build.VERSION.SDK_INT >= 31 && blur) { lp.flags = lp.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND; lp.blurBehindRadius = Settings.blur }
    return lp
}

/** Сетка клавиш внутри панели. */
class GridBody(c: Context, private val pn: Panel, private val onEdit: (KeyDef) -> Unit) : ViewGroup(c) {
    private val views = ArrayList<KeyView>()
    init { rebuild() }

    fun rebuild() {
        removeAllViews(); views.clear()
        for (d in Settings.keyDefs(pn)) { val v = KeyView(context, d, onEdit); views.add(v); addView(v) }
    }

    fun resetAll() { views.forEach { it.reset() } }

    override fun onMeasure(ws: Int, hs: Int) { setMeasuredDimension(MeasureSpec.getSize(ws), MeasureSpec.getSize(hs)) }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val bw = (r - l).toFloat(); val bh = (b - t).toFloat()
        if (bw <= 0 || bh <= 0 || views.isEmpty()) return
        val pad = Look.dp(context, Settings.PAD_DP.toFloat())
        val ex = Settings.extent(pn)
        val u = minOf((bw - 2 * pad) / ex.first, (bh - 2 * pad) / ex.second)
        val ox = (bw - u * ex.first) / 2f; val oy = (bh - u * ex.second) / 2f
        val g = Look.dp(context, Settings.gap.toFloat())
        for (v in views) {
            val d = v.def; val b0 = Settings.binds[d.id]
            val lab = b0?.label?.takeIf { it.isNotEmpty() } ?: d.label
            v.label = lab; v.custom = b0 != null
            val n = lab.length
            val base = if (d.w >= 3f) .34f else if (n > 5) .22f else if (n > 3) .27f else if (n > 2) .32f else .42f
            v.fsPx = maxOf(18f, u * base * Settings.fs)
            val left = (ox + d.x * u + g / 2).toInt(); val top = (oy + d.y * u + g / 2).toInt()
            val w = (d.w * u - g).toInt().coerceAtLeast(4); val h = (d.h * u - g).toInt().coerceAtLeast(4)
            v.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY))
            v.layout(left, top, left + w, top + h)
            v.invalidate()
        }
    }
}

/** Корень панели: фон по теме + шапка + тело + ручка ресайза. */
class PanelRoot(c: Context) : FrameLayout(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val r = RectF()
    init { setWillNotDraw(false) }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val rad = Look.dp(context, Settings.rad.toFloat() + 8f)
        val ka = Settings.ka; r.set(1.5f, 1.5f, w - 1.5f, h - 1.5f)
        p.shader = null; p.style = Paint.Style.FILL
        when (Settings.theme) {
            "matte" -> { p.color = Look.a(ka * .5f + .5f, 0xFF1A1C22.toInt()); cv.drawRoundRect(r, rad, rad, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = 2f; p.color = Look.a(.08f, 0xFFFFFFFF.toInt()); cv.drawRoundRect(r, rad, rad, p) }
            "clear" -> { p.style = Paint.Style.STROKE; p.strokeWidth = 2f; p.color = Look.a(.3f * ka, 0xFFFFFFFF.toInt()); p.pathEffect = DashPathEffect(floatArrayOf(14f, 10f), 0f)
                cv.drawRoundRect(r, rad, rad, p); p.pathEffect = null }
            "neon" -> { p.color = Look.a(ka * .5f + .25f, 0xFF080812.toInt()); cv.drawRoundRect(r, rad, rad, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = 8f; p.color = Look.a(.2f, Settings.accent); cv.drawRoundRect(r, rad, rad, p)
                p.strokeWidth = 2.5f; p.color = Settings.accent; cv.drawRoundRect(r, rad, rad, p) }
            "light" -> { p.color = Look.a(ka * .5f + .2f, 0xFFFFFFFF.toInt()); cv.drawRoundRect(r, rad, rad, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = 2f; p.color = Look.a(.7f, 0xFFFFFFFF.toInt()); cv.drawRoundRect(r, rad, rad, p) }
            else -> {
                p.shader = LinearGradient(0f, 0f, w, h, Look.a(.22f * ka, 0xFFFFFFFF.toInt()), Look.a(.05f * ka, 0xFFFFFFFF.toInt()), Shader.TileMode.CLAMP)
                cv.drawRoundRect(r, rad, rad, p); p.shader = null
                p.style = Paint.Style.STROKE; p.strokeWidth = 2f; p.color = Look.a(.4f, 0xFFFFFFFF.toInt()); cv.drawRoundRect(r, rad, rad, p)
            }
        }
    }
}

/** Окно одной панели. */
class PanelWindow(private val ctx: Context, private val wm: WindowManager, val pn: Panel) {
    val root = PanelRoot(ctx)
    private val lp = overlayParams(pn.x, pn.y, pn.w, pn.h, Settings.theme == "glass")
    private var body: View? = null
    private val title = TextView(ctx)
    private val d = ctx.resources.displayMetrics.density
    private var attached = false

    private fun btn(txt: String, onClick: () -> Unit): TextView {
        val t = TextView(ctx); t.text = txt; t.setTextColor(Look.textColor()); t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        t.gravity = Gravity.CENTER; t.setPadding((9 * d).toInt(), 0, (9 * d).toInt(), 0)
        t.setOnClickListener { onClick() }; return t
    }

    init {
        val hh = (Settings.HEADER_DP * d).toInt()
        val header = LinearLayout(ctx); header.orientation = LinearLayout.HORIZONTAL; header.gravity = Gravity.CENTER_VERTICAL
        val grip = TextView(ctx); grip.text = "⠿"; grip.setTextColor(Look.a(.7f, Look.textColor())); grip.setPadding((8 * d).toInt(), 0, (4 * d).toInt(), 0)
        title.text = pn.title; title.setTextColor(Look.a(.85f, Look.textColor())); title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f); title.maxLines = 1
        header.addView(grip); header.addView(title, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        if (pn.type == "pad") header.addView(btn("＋") {
            val nb = PadBtn(pn.nextI++, "Кнопка", ""); pn.btns.add(nb); Settings.fitH(pn, d); Settings.changed()
            ctx.startActivity(Intent(ctx, EditorActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("key", "pad:${pn.id}:${nb.i}"))
        })
        header.addView(btn("⚙") { ctx.startActivity(Intent(ctx, EditorActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("panel", pn.id)) })
        header.addView(btn("✕") { pn.vis = false; Settings.changed() })
        root.addView(header, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, hh))
        // перетаскивание за шапку
        var sx = 0f; var sy = 0f; var ox = 0; var oy = 0
        header.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { sx = e.rawX; sy = e.rawY; ox = pn.x; oy = pn.y; root.bringToFront() }
                MotionEvent.ACTION_MOVE -> {
                    val m = ctx.resources.displayMetrics
                    pn.x = (ox + (e.rawX - sx)).toInt().coerceIn(-pn.w + 80, m.widthPixels - 80)
                    pn.y = (oy + (e.rawY - sy)).toInt().coerceIn(0, m.heightPixels - hh)
                    lp.x = pn.x; lp.y = pn.y; update()
                }
                MotionEvent.ACTION_UP -> Settings.save()
            }
            false
        }
        buildBody()
        // ручка ресайза
        val rs = object : View(ctx) {
            val pp = Paint(Paint.ANTI_ALIAS_FLAG)
            override fun onDraw(c: Canvas) {
                pp.style = Paint.Style.STROKE; pp.strokeWidth = 3f; pp.color = Look.a(.55f, Look.textColor())
                val w = width.toFloat(); val h = height.toFloat()
                c.drawLine(w - 8 * d, h - 20 * d, w - 20 * d, h - 8 * d, pp); c.drawLine(w - 8 * d, h - 12 * d, w - 12 * d, h - 8 * d, pp)
            }
        }
        rs.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { sx = e.rawX; sy = e.rawY; ox = pn.w; oy = pn.h }
                MotionEvent.ACTION_MOVE -> {
                    val m = ctx.resources.displayMetrics
                    pn.w = (ox + (e.rawX - sx)).toInt().coerceIn((110 * d).toInt(), (m.widthPixels * 1.3).toInt())
                    if (Settings.hasGrid(pn)) Settings.fitH(pn, d) else pn.h = (oy + (e.rawY - sy)).toInt().coerceIn((90 * d).toInt(), (m.heightPixels * 1.3).toInt())
                    lp.width = pn.w; lp.height = pn.h; update()
                }
                MotionEvent.ACTION_UP -> Settings.save()
            }
            true
        }
        val rsz = (30 * d).toInt()
        root.addView(rs, FrameLayout.LayoutParams(rsz, rsz, Gravity.END or Gravity.BOTTOM))
    }

    private fun buildBody() {
        body?.let { root.removeView(it) }
        val hh = (Settings.HEADER_DP * d).toInt()
        val v: View = when (pn.type) {
            "touchpad" -> TouchpadView(ctx, pn)
            "joystick" -> JoystickView(ctx, pn)
            else -> GridBody(ctx, pn) { def -> ctx.startActivity(Intent(ctx, EditorActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("key", def.id)) }
        }
        val blp = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        blp.topMargin = hh
        root.addView(v, 1.coerceAtMost(root.childCount), blp)
        body = v
    }

    fun resetInputs() {
        when (val b = body) { is GridBody -> b.resetAll(); is TouchpadView -> b.reset(); is JoystickView -> b.reset() }
    }

    fun refreshLook() {
        title.setTextColor(Look.a(.85f, Look.textColor()))
        lp.x = pn.x; lp.y = pn.y; lp.width = pn.w; lp.height = pn.h
        if (Build.VERSION.SDK_INT >= 31) {
            if (Settings.theme == "glass") { lp.flags = lp.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND; lp.blurBehindRadius = Settings.blur }
            else lp.flags = lp.flags and WindowManager.LayoutParams.FLAG_BLUR_BEHIND.inv()
        }
        root.visibility = if (Settings.hidden) View.GONE else View.VISIBLE
        (body as? GridBody)?.requestLayout()
        body?.invalidate(); root.invalidate(); update()
    }

    fun show() { if (!attached) { try { wm.addView(root, lp); attached = true } catch (_: Throwable) { } }; refreshLook() }
    fun hide() { resetInputs(); if (attached) { try { wm.removeView(root) } catch (_: Throwable) { }; attached = false } }
    private fun update() { if (attached) try { wm.updateViewLayout(root, lp) } catch (_: Throwable) { } }
}
