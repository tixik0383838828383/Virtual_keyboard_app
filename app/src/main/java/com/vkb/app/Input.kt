package com.vkb.app

import android.os.Handler
import android.os.Looper
import android.os.SystemClock

/** Ядро ввода: учёт зажатых клавиш, макросы, автокликер. */
object Input {
    private val held = HashMap<String, Int>()
    private val main = Handler(Looper.getMainLooper())

    private fun id(a: Act) = when (a) {
        is Act.Key -> "k:" + a.id; is Act.Mouse -> "m:" + a.btn; is Act.Wheel -> "w"
        is Act.Touch -> "t:" + a.x + "," + a.y
    }
    private val tpid = HashMap<String, Int>()
    private var nextPid = 20

    fun down(a: Act) {
        if (a is Act.Wheel) { Backend.wheel(a.d); return }
        val k = id(a); val n = held[k] ?: 0; held[k] = n + 1
        if (n == 0) when (a) {
            is Act.Key -> Backend.key(a.id, a.code, true)
            is Act.Mouse -> Backend.mouseButton(a.btn, true)
            is Act.Touch -> { val p = nextPid++; if (nextPid > 200) nextPid = 20; tpid[k] = p; Backend.touchDown(p, a.x.toFloat(), a.y.toFloat()) }
            else -> {}
        }
    }

    fun up(a: Act) {
        if (a is Act.Wheel) return
        val k = id(a); val n = held[k] ?: return
        if (n <= 1) {
            held.remove(k)
            when (a) {
                is Act.Key -> Backend.key(a.id, a.code, false)
                is Act.Mouse -> Backend.mouseButton(a.btn, false)
                is Act.Touch -> tpid.remove(k)?.let { Backend.touchUp(it) }
                else -> {}
            }
        } else held[k] = n - 1
    }

    fun isDown(keyId: String) = held.containsKey("k:$keyId")

    fun releaseAll() {
        for (k in ArrayList(held.keys)) {
            held.remove(k)
            if (k.startsWith("k:")) { val id = k.substring(2); Backend.key(id, Keys.codes[id] ?: 0, false) }
            else if (k.startsWith("m:")) Backend.mouseButton(k.substring(2).toInt(), false)
        }
        tpid.clear()
        turbos.clear()
        Backend.releaseAllTouches()
    }

    fun actDown(s: String) { if (Keys.isMacro(s)) runMacro(s) else Keys.parse(s).forEach { down(it) } }
    fun actUp(s: String) { if (!Keys.isMacro(s)) Keys.parse(s).asReversed().forEach { up(it) } }
    fun actClick(s: String) {
        if (Keys.isMacro(s)) { runMacro(s); return }
        val l = Keys.parse(s); l.forEach { down(it) }; l.asReversed().forEach { up(it) }
    }

    private fun runMacro(s: String) {
        Thread {
            for (step in s.split(',')) {
                val t = step.trim()
                val m = Regex("^wait\\s*(\\d+)$", RegexOption.IGNORE_CASE).find(t)
                if (m != null) { SystemClock.sleep(m.groupValues[1].toLong()); continue }
                main.post { actClick(t) }
                SystemClock.sleep(35)
            }
        }.start()
    }

    // ---- автокликер: общий цикл с накоплением, до 250 кл/с ----
    class Turbo(val act: String, val cps: Int) { var acc = 1.0 }
    private val turbos = HashSet<Turbo>()
    private var last = SystemClock.uptimeMillis()
    private var running = false

    private val tick = object : Runnable {
        override fun run() {
            val now = SystemClock.uptimeMillis(); val dt = (now - last) / 1000.0; last = now
            for (t in ArrayList(turbos)) {
                t.acc += dt * t.cps; var n = 0
                while (t.acc >= 1 && n < 40) { t.acc -= 1; actClick(t.act); n++ }
                if (t.acc >= 1) t.acc = 0.0
            }
            if (turbos.isEmpty()) running = false else main.postDelayed(this, 4)
        }
    }

    fun startTurbo(act: String, cps: Int): Turbo {
        val t = Turbo(act, cps); turbos.add(t)
        if (!running) { running = true; last = SystemClock.uptimeMillis(); main.post(tick) }
        return t
    }

    fun stopTurbo(t: Turbo?) { if (t != null) turbos.remove(t) }
}
