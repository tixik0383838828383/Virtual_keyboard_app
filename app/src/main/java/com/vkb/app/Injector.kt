package com.vkb.app

import android.content.Context
import android.content.pm.PackageManager
import android.os.Binder
import android.os.IBinder
import android.os.SystemClock
import android.util.DisplayMetrics
import android.view.InputDevice
import android.view.InputEvent
import android.view.KeyEvent
import android.view.MotionEvent
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuBinderWrapper
import rikka.shizuku.SystemServiceHelper
import java.lang.reflect.Method
import java.util.concurrent.Executors

/** Настоящие события ввода через Shizuku (shell-права): клавиатура, мышь, пальцы. */
object ShizukuInput {
    private var im: Any? = null
    private var inject: Method? = null
    @Volatile var lastError = ""
    @Volatile var sent = 0
    @Volatile var failed = 0

    fun available() = try { Shizuku.pingBinder() } catch (_: Throwable) { false }
    fun granted() = try {
        available() && !Shizuku.isPreV11() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (_: Throwable) { false }

    @Synchronized
    fun ensure(): Boolean {
        if (inject != null) return true
        if (!granted()) { lastError = "Shizuku не запущен или нет разрешения"; return false }
        return try {
            val b = ShizukuBinderWrapper(SystemServiceHelper.getSystemService("input"))
            val stub = Class.forName("android.hardware.input.IInputManager\$Stub")
            val obj = stub.getMethod("asInterface", IBinder::class.java).invoke(null, b)!!
            inject = obj.javaClass.getMethod("injectInputEvent", InputEvent::class.java, Int::class.javaPrimitiveType)
            im = obj; lastError = ""; true
        } catch (t: Throwable) { lastError = t.toString(); false }
    }

    fun reset() { inject = null; im = null }

    fun send(e: InputEvent) {
        if (!ensure()) { failed++; return }
        try { inject!!.invoke(im, e, 0); sent++ } catch (t: Throwable) { lastError = (t.cause ?: t).toString(); failed++; reset() }
    }
}

/** Единая точка: куда уходит ввод (телефон через Shizuku и/или ПК по Wi-Fi). */
object Backend {
    private val ex = Executors.newSingleThreadExecutor()
    private var ws: WebSocket? = null
    @Volatile var wsState = "Отключено"
    private val client = OkHttpClient()
    private var W = 1080; private var H = 2400
    private var mx = 540f; private var my = 1200f
    private var buttons = 0
    private var downTime = 0L
    private val heldKeys = HashSet<Int>()
    // пальцы (touch-режим)
    private val tIds = ArrayList<Int>(); private val tX = HashMap<Int, Float>(); private val tY = HashMap<Int, Float>()
    private var tDown = 0L

    fun init(c: Context) {
        val m = DisplayMetrics()
        @Suppress("DEPRECATION")
        (c.getSystemService(Context.WINDOW_SERVICE) as android.view.WindowManager).defaultDisplay.getRealMetrics(m)
        W = m.widthPixels; H = m.heightPixels; mx = W / 2f; my = H / 2f
    }

    fun screenSize() = Pair(W, H)

    fun updateSize(w: Int, h: Int) { W = w; H = h; mx = mx.coerceIn(0f, w - 1f); my = my.coerceIn(0f, h - 1f) }

    private fun useShizuku() = Settings.backend == "shizuku" || Settings.backend == "both"
    private fun usePc() = Settings.backend == "pc" || Settings.backend == "both"

    // ---------- PC (WebSocket, протокол как в pc_receiver.py) ----------
    fun connectPc() {
        try { ws?.cancel() } catch (_: Throwable) { }
        wsState = "Подключаюсь…"
        try {
            ws = client.newWebSocket(Request.Builder().url(Settings.wsUrl).build(), object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: okhttp3.Response) { wsState = "Подключено к ПК" }
                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { wsState = "Отключено" }
                override fun onFailure(webSocket: WebSocket, t: Throwable, response: okhttp3.Response?) { wsState = "Ошибка: " + (t.message ?: "") }
            })
        } catch (t: Throwable) { wsState = "Ошибка: " + t.message }
    }

    fun disconnectPc() { try { ws?.close(1000, null) } catch (_: Throwable) { }; ws = null; wsState = "Отключено" }

    private fun pc(o: JSONObject) { if (usePc()) try { ws?.send(o.toString()) } catch (_: Throwable) { } }

    // ---------- события ----------
    private fun meta(): Int {
        var m = 0
        for (k in heldKeys) m = m or when (k) {
            KeyEvent.KEYCODE_SHIFT_LEFT -> KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON
            KeyEvent.KEYCODE_SHIFT_RIGHT -> KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_RIGHT_ON
            KeyEvent.KEYCODE_CTRL_LEFT -> KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON
            KeyEvent.KEYCODE_CTRL_RIGHT -> KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_RIGHT_ON
            KeyEvent.KEYCODE_ALT_LEFT -> KeyEvent.META_ALT_ON or KeyEvent.META_ALT_LEFT_ON
            KeyEvent.KEYCODE_ALT_RIGHT -> KeyEvent.META_ALT_ON or KeyEvent.META_ALT_RIGHT_ON
            KeyEvent.KEYCODE_META_LEFT -> KeyEvent.META_META_ON
            KeyEvent.KEYCODE_META_RIGHT -> KeyEvent.META_META_ON
            else -> 0
        }
        return m
    }

    fun key(id: String, code: Int, down: Boolean) {
        pc(JSONObject().put("type", "key").put("code", id).put("down", down))
        if (!useShizuku()) return
        ex.execute {
            if (down) heldKeys.add(code) else heldKeys.remove(code)
            val t = SystemClock.uptimeMillis()
            val e = KeyEvent(t, t, if (down) KeyEvent.ACTION_DOWN else KeyEvent.ACTION_UP, code, 0, meta(), -1, 0, 0, InputDevice.SOURCE_KEYBOARD)
            ShizukuInput.send(e)
        }
    }

    private fun mouseSrc() = if (Settings.relMouse) InputDevice.SOURCE_MOUSE_RELATIVE else InputDevice.SOURCE_MOUSE

    private fun mev(action: Int, px: Float, py: Float, bs: Int, rx: Float = 0f, ry: Float = 0f, vs: Float = 0f): MotionEvent {
        val pp = MotionEvent.PointerProperties().apply { id = 0; toolType = MotionEvent.TOOL_TYPE_MOUSE }
        val pc = MotionEvent.PointerCoords().apply {
            clear()
            if (Settings.relMouse) { this.x = rx; this.y = ry; setAxisValue(MotionEvent.AXIS_RELATIVE_X, rx); setAxisValue(MotionEvent.AXIS_RELATIVE_Y, ry) }
            else { this.x = px; this.y = py }
            pressure = if (bs != 0) 1f else 0f; size = 1f
            if (vs != 0f) setAxisValue(MotionEvent.AXIS_VSCROLL, vs)
        }
        val t = SystemClock.uptimeMillis()
        if (action == MotionEvent.ACTION_DOWN) downTime = t
        return MotionEvent.obtain(downTime.takeIf { it != 0L } ?: t, t, action, 1, arrayOf(pp), arrayOf(pc), meta(), bs, 1f, 1f, 0, 0, mouseSrc(), 0)
    }

    private fun bsOf(b: Int) = when (b) {
        0 -> MotionEvent.BUTTON_PRIMARY; 1 -> MotionEvent.BUTTON_TERTIARY; 2 -> MotionEvent.BUTTON_SECONDARY
        3 -> MotionEvent.BUTTON_BACK; else -> MotionEvent.BUTTON_FORWARD
    }

    fun mouseButton(b: Int, down: Boolean) {
        pc(JSONObject().put("type", "mouse").put("btn", b).put("down", down))
        if (!useShizuku()) return
        ex.execute {
            val bit = bsOf(b)
            if (down) {
                val first = buttons == 0; buttons = buttons or bit
                ShizukuInput.send(mev(if (first) MotionEvent.ACTION_DOWN else MotionEvent.ACTION_MOVE, mx, my, buttons))
            } else {
                buttons = buttons and bit.inv()
                ShizukuInput.send(mev(if (buttons == 0) MotionEvent.ACTION_UP else MotionEvent.ACTION_MOVE, mx, my, buttons))
            }
        }
    }

    fun move(dx: Float, dy: Float) {
        pc(JSONObject().put("type", "move").put("dx", dx.toDouble()).put("dy", dy.toDouble()))
        if (!useShizuku()) return
        ex.execute {
            mx = (mx + dx).coerceIn(0f, W - 1f); my = (my + dy).coerceIn(0f, H - 1f)
            val act = if (buttons != 0) MotionEvent.ACTION_MOVE else MotionEvent.ACTION_HOVER_MOVE
            ShizukuInput.send(mev(act, mx, my, buttons, dx, dy))
        }
    }

    fun wheel(d: Int) {
        pc(JSONObject().put("type", "wheel").put("d", d))
        if (!useShizuku()) return
        ex.execute { ShizukuInput.send(mev(MotionEvent.ACTION_SCROLL, mx, my, buttons, 0f, 0f, -d.toFloat())) }
    }

    // ---------- пальцы (для Roblox/Minecraft Bedrock и любых игр с тач-управлением) ----------
    private fun tev(action: Int, actionIdx: Int): MotionEvent {
        val n = tIds.size
        val pp = Array(n) { i -> MotionEvent.PointerProperties().apply { id = tIds[i]; toolType = MotionEvent.TOOL_TYPE_FINGER } }
        val pc = Array(n) { i -> MotionEvent.PointerCoords().apply { x = tX[tIds[i]] ?: 0f; y = tY[tIds[i]] ?: 0f; pressure = 1f; size = 1f } }
        val a = if (action == MotionEvent.ACTION_POINTER_DOWN || action == MotionEvent.ACTION_POINTER_UP)
            action or (actionIdx shl MotionEvent.ACTION_POINTER_INDEX_SHIFT) else action
        return MotionEvent.obtain(tDown, SystemClock.uptimeMillis(), a, n, pp, pc, 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0)
    }

    fun touchDown(id: Int, x: Float, y: Float) {
        if (!useShizuku()) return
        ex.execute {
            if (tIds.contains(id)) return@execute
            if (tIds.isEmpty()) tDown = SystemClock.uptimeMillis()
            tIds.add(id); tX[id] = x; tY[id] = y
            ShizukuInput.send(tev(if (tIds.size == 1) MotionEvent.ACTION_DOWN else MotionEvent.ACTION_POINTER_DOWN, tIds.size - 1))
        }
    }

    fun touchMove(id: Int, x: Float, y: Float) {
        if (!useShizuku()) return
        ex.execute {
            if (!tIds.contains(id)) return@execute
            tX[id] = x; tY[id] = y; ShizukuInput.send(tev(MotionEvent.ACTION_MOVE, 0))
        }
    }

    fun touchUp(id: Int) {
        if (!useShizuku()) return
        ex.execute {
            val idx = tIds.indexOf(id); if (idx < 0) return@execute
            ShizukuInput.send(tev(if (tIds.size == 1) MotionEvent.ACTION_UP else MotionEvent.ACTION_POINTER_UP, idx))
            tIds.removeAt(idx); tX.remove(id); tY.remove(id)
        }
    }

    /** Диагностика: нажать и отпустить Space; тап по центру экрана. */
    fun testKey() { key("Space", KeyEvent.KEYCODE_SPACE, true); key("Space", KeyEvent.KEYCODE_SPACE, false) }
    fun testTap() { touchDown(90, W / 2f, H / 2f); touchUp(90) }

    fun releaseAllTouches() { for (id in ArrayList(tIds)) touchUp(id) }
}
