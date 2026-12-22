package com.vkb.app

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView

/** Небольшой набор стилизованных виджетов для экранов приложения (без AppCompat/Compose). */
object Ui {
    const val BG = 0xFF0B0D12.toInt()
    const val CARD = 0xFF161A22.toInt()
    const val FIELD = 0xFF1D212B.toInt()
    const val DIM = 0xFF8A93A6.toInt()

    fun dp(c: Context, v: Float) = (v * c.resources.displayMetrics.density).toInt()

    fun bg(c: Context, color: Int, r: Float, stroke: Int = 0): GradientDrawable {
        val g = GradientDrawable(); g.setColor(color); g.cornerRadius = dp(c, r).toFloat()
        if (stroke != 0) g.setStroke(dp(c, 1f), stroke); return g
    }

    fun col(c: Context): LinearLayout {
        val l = LinearLayout(c); l.orientation = LinearLayout.VERTICAL; return l
    }

    fun card(c: Context, parent: LinearLayout): LinearLayout {
        val l = col(c); l.background = bg(c, CARD, 16f, 0x14FFFFFF)
        l.setPadding(dp(c, 14f), dp(c, 12f), dp(c, 14f), dp(c, 14f))
        val lp = LinearLayout.LayoutParams(-1, -2); lp.setMargins(0, dp(c, 8f), 0, dp(c, 4f))
        parent.addView(l, lp); return l
    }

    fun text(c: Context, s: String, sp: Float = 14f, color: Int = Color.WHITE, bold: Boolean = false): TextView {
        val t = TextView(c); t.text = s; t.setTextColor(color); t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
        if (bold) t.setTypeface(t.typeface, Typeface.BOLD); return t
    }

    fun title(c: Context, parent: LinearLayout, s: String) {
        val t = text(c, s, 13f, Settings.accent, true); t.setPadding(0, 0, 0, dp(c, 6f)); parent.addView(t)
    }

    fun note(c: Context, parent: LinearLayout, s: String) {
        val t = text(c, s, 12f, DIM); t.setPadding(0, dp(c, 4f), 0, dp(c, 2f)); parent.addView(t)
    }

    fun label(c: Context, parent: LinearLayout, s: String): TextView {
        val t = text(c, s, 12.5f, 0xFFC9CFDC.toInt()); t.setPadding(0, dp(c, 10f), 0, dp(c, 4f)); parent.addView(t); return t
    }

    fun button(c: Context, s: String, primary: Boolean = false, danger: Boolean = false, onClick: () -> Unit): TextView {
        val t = text(c, s, 13.5f, Color.WHITE, true); t.gravity = Gravity.CENTER
        t.background = bg(c, if (danger) 0xFF7A2530.toInt() else if (primary) Settings.accent else 0xFF262B36.toInt(), 12f)
        t.setPadding(dp(c, 14f), dp(c, 11f), dp(c, 14f), dp(c, 11f)); t.setOnClickListener { onClick() }; return t
    }

    fun row(c: Context, parent: LinearLayout, vararg views: View) {
        val r = LinearLayout(c); r.orientation = LinearLayout.HORIZONTAL
        for (v in views) { val lp = LinearLayout.LayoutParams(0, -2, 1f); lp.setMargins(dp(c, 3f), dp(c, 6f), dp(c, 3f), 0); r.addView(v, lp) }
        parent.addView(r, LinearLayout.LayoutParams(-1, -2))
    }

    /** Ряд «чипов» с одним выбранным значением. */
    fun chips(c: Context, parent: LinearLayout, opts: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
        val sv = HorizontalScrollView(c); sv.isHorizontalScrollBarEnabled = false
        val r = LinearLayout(c); r.orientation = LinearLayout.HORIZONTAL; sv.addView(r)
        val views = ArrayList<Pair<String, TextView>>()
        fun paint(sel: String) { for ((k, v) in views) v.background = bg(c, if (k == sel) Settings.accent else 0xFF262B36.toInt(), 18f) }
        for ((k, name) in opts) {
            val t = text(c, name, 13f, Color.WHITE, true); t.gravity = Gravity.CENTER
            t.setPadding(dp(c, 14f), dp(c, 9f), dp(c, 14f), dp(c, 9f))
            t.setOnClickListener { paint(k); onSelect(k) }
            val lp = LinearLayout.LayoutParams(-2, -2); lp.setMargins(0, 0, dp(c, 6f), 0)
            r.addView(t, lp); views.add(Pair(k, t))
        }
        paint(selected); parent.addView(sv)
    }

    fun check(c: Context, parent: LinearLayout, s: String, v: Boolean, onChange: (Boolean) -> Unit) {
        val r = LinearLayout(c); r.orientation = LinearLayout.HORIZONTAL; r.gravity = Gravity.CENTER_VERTICAL
        r.setPadding(0, dp(c, 8f), 0, dp(c, 8f))
        val t = text(c, s, 14f); val sw = Switch(c); sw.isChecked = v
        sw.setOnCheckedChangeListener { _, b -> onChange(b) }
        r.addView(t, LinearLayout.LayoutParams(0, -2, 1f)); r.addView(sw); parent.addView(r)
    }

    /** Ползунок с подписью значения. */
    fun slider(c: Context, parent: LinearLayout, s: String, min: Float, max: Float, step: Float, value: Float, fmt: (Float) -> String, onChange: (Float) -> Unit) {
        val head = LinearLayout(c); head.orientation = LinearLayout.HORIZONTAL; head.setPadding(0, dp(c, 8f), 0, 0)
        val t = text(c, s, 12.5f, 0xFFC9CFDC.toInt()); val vt = text(c, fmt(value), 12.5f, Color.WHITE, true)
        head.addView(t, LinearLayout.LayoutParams(0, -2, 1f)); head.addView(vt); parent.addView(head)
        val sb = SeekBar(c); sb.max = Math.round((max - min) / step)
        sb.progress = Math.round((value - min) / step)
        sb.progressTintList = android.content.res.ColorStateList.valueOf(Settings.accent)
        sb.thumbTintList = android.content.res.ColorStateList.valueOf(Settings.accent)
        sb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) { val v = min + p * step; vt.text = fmt(v); if (u) onChange(v) }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        parent.addView(sb)
    }

    fun edit(c: Context, v: String, hint: String = "", numeric: Boolean = false): EditText {
        val e = EditText(c); e.setText(v); e.hint = hint; e.setTextColor(Color.WHITE); e.setHintTextColor(DIM)
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f); e.background = bg(c, FIELD, 10f, 0xFF394050.toInt())
        e.setPadding(dp(c, 12f), dp(c, 10f), dp(c, 12f), dp(c, 10f)); e.setSingleLine(true)
        if (numeric) e.inputType = InputType.TYPE_CLASS_NUMBER
        return e
    }

    fun onText(e: EditText, f: (String) -> Unit) {
        e.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) { f(s?.toString() ?: "") }
        })
    }

    fun lp(top: Int = 0) = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).also { it.topMargin = top }
}
