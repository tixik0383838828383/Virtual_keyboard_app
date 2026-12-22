package com.vkb.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

class OverlayService : Service() {
    companion object {
        @Volatile var instance: OverlayService? = null
        fun running() = instance != null
        const val STOP = "com.vkb.app.STOP"
    }

    private lateinit var wm: WindowManager
    private val windows = HashMap<String, PanelWindow>()
    private var toolbar: View? = null
    private var tbLp: WindowManager.LayoutParams? = null
    private var tbEdit: TextView? = null
    private var tbHide: TextView? = null
    private var picker: View? = null

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        startFg()
        Backend.init(this)
        if (Settings.backend != "shizuku") Backend.connectPc()
        Settings.onChange = { rebuild() }
        Settings.onLook = { refresh() }
        buildToolbar(); rebuild()
    }

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        if (i?.action == STOP) { stopSelf(); return START_NOT_STICKY }
        return START_STICKY
    }

    override fun onConfigurationChanged(c: Configuration) { super.onConfigurationChanged(c); Backend.init(this); rebuild() }

    override fun onDestroy() {
        Input.releaseAll()
        windows.values.forEach { it.hide() }; windows.clear()
        toolbar?.let { try { wm.removeView(it) } catch (_: Throwable) { } }
        picker?.let { try { wm.removeView(it) } catch (_: Throwable) { } }
        Backend.disconnectPc()
        Settings.onChange = null; Settings.onLook = null; Settings.edit = false
        instance = null
        super.onDestroy()
    }

    private fun startFg() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel("vkb", "Оверлей", NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(this, 1, Intent(this, OverlayService::class.java).setAction(STOP), PendingIntent.FLAG_IMMUTABLE)
        val open = PendingIntent.getActivity(this, 2, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, "vkb").setContentTitle("Virtual Keyboard").setContentText("Оверлей работает")
            .setSmallIcon(R.drawable.ic_launcher).setContentIntent(open)
            .addAction(Notification.Action.Builder(null, "Выключить", stop).build()).setOngoing(true).build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) else startForeground(1, n)
    }

    private fun rebuild() {
        Input.releaseAll(); Settings.clamp(this)
        windows.values.forEach { it.hide() }; windows.clear()
        for (p in Settings.panels) if (p.vis) { val w = PanelWindow(this, wm, p); windows[p.id] = w; w.show() }
        updateToolbar()
    }

    private fun refresh() {
        windows.values.forEach { it.refreshLook() }
        updateToolbar()
    }

    // ---------- плавающая панелька управления ----------
    private fun round(color: Int, r: Float) = GradientDrawable().also { it.setColor(color); it.cornerRadius = r }

    private fun buildToolbar() {
        val d = resources.displayMetrics.density
        val row = LinearLayout(this); row.orientation = LinearLayout.HORIZONTAL; row.gravity = Gravity.CENTER_VERTICAL
        row.background = round(0xB3141620.toInt(), 22 * d); row.setPadding((4 * d).toInt(), (3 * d).toInt(), (4 * d).toInt(), (3 * d).toInt())
        fun b(t: String, f: () -> Unit): TextView {
            val v = TextView(this); v.text = t; v.setTextColor(Color.WHITE); v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f); v.gravity = Gravity.CENTER
            v.background = round(0x33FFFFFF, 18 * d)
            row.addView(v, LinearLayout.LayoutParams((36 * d).toInt(), (36 * d).toInt()).also { it.setMargins((2 * d).toInt(), 0, (2 * d).toInt(), 0) })
            v.setOnClickListener { f() }; return v
        }
        val grip = TextView(this); grip.text = "⠿"; grip.setTextColor(0xAAFFFFFF.toInt()); grip.setPadding((6 * d).toInt(), 0, (6 * d).toInt(), 0)
        row.addView(grip)
        b("⌂") { startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        tbEdit = b("✎") { Settings.edit = !Settings.edit; Input.releaseAll(); refresh() }
        tbHide = b("👁") { Settings.hidden = !Settings.hidden; Settings.save(); refresh() }
        b("⏹") { Input.releaseAll(); refresh() }
        val lp = overlayParams(resources.displayMetrics.widthPixels - (230 * d).toInt(), (6 * d).toInt(), WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT)
        var sx = 0f; var sy = 0f; var ox = 0; var oy = 0
        grip.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { sx = e.rawX; sy = e.rawY; ox = lp.x; oy = lp.y }
                MotionEvent.ACTION_MOVE -> { lp.x = ox + (e.rawX - sx).toInt(); lp.y = oy + (e.rawY - sy).toInt(); try { wm.updateViewLayout(row, lp) } catch (_: Throwable) { } }
            }
            true
        }
        toolbar = row; tbLp = lp
        try { wm.addView(row, lp) } catch (_: Throwable) { }
    }

    private fun updateToolbar() {
        val d = resources.displayMetrics.density
        tbEdit?.background = round(if (Settings.edit) Settings.accent else 0x33FFFFFF, 18 * d)
        tbHide?.background = round(if (Settings.hidden) Settings.accent else 0x33FFFFFF, 18 * d)
    }

    // ---------- выбор точки на экране (для touch-режима / Roblox) ----------
    fun pickPoint(onPicked: (Int, Int) -> Unit) {
        picker?.let { try { wm.removeView(it) } catch (_: Throwable) { } }
        val d = resources.displayMetrics.density
        val fl = FrameLayout(this); fl.setBackgroundColor(0x99000000.toInt())
        val tv = TextView(this); tv.text = "Тапни там, куда должен нажимать палец\n(например, на стик или кнопку прыжка в игре)"
        tv.setTextColor(Color.WHITE); tv.gravity = Gravity.CENTER; tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
        fl.addView(tv, FrameLayout.LayoutParams(-1, -1))
        fl.setOnTouchListener { _, e ->
            if (e.actionMasked == MotionEvent.ACTION_UP) {
                val x = e.rawX.toInt(); val y = e.rawY.toInt()
                try { wm.removeView(fl) } catch (_: Throwable) { }; picker = null
                onPicked(x, y)
            }
            true
        }
        val lp = WindowManager.LayoutParams(-1, -1, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            android.graphics.PixelFormat.TRANSLUCENT)
        picker = fl
        try { wm.addView(fl, lp) } catch (_: Throwable) { picker = null }
    }
}
