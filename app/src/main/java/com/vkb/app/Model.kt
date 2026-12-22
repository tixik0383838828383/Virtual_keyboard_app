package com.vkb.app

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/** Настройка одной кнопки (клавиши, мыши или «своей» кнопки). */
class Bind(
    var label: String = "", var mode: String = "", var tap: String = "", var hold: String = "",
    var cps: Int = 0, var holdMs: Int = 0
) {
    fun toJson() = JSONObject().put("label", label).put("mode", mode).put("tap", tap)
        .put("hold", hold).put("cps", cps).put("holdMs", holdMs)

    companion object {
        fun from(o: JSONObject) = Bind(o.optString("label"), o.optString("mode"), o.optString("tap"),
            o.optString("hold"), o.optInt("cps"), o.optInt("holdMs"))
    }
}

class PadBtn(var i: Int, var label: String, var tap: String)

/** Панель оверлея: keyboard | mouse | touchpad | joystick | pad. */
class Panel(var id: String, var type: String) {
    var vis = true
    var x = 40; var y = 80; var w = 600; var h = 300      // пиксели
    var title = ""
    var layout = "game"
    var cols = 3
    var nextI = 4
    var btns = ArrayList<PadBtn>()
    // тачпад
    var sens = 1.2f; var scroll = 1f; var tapClick = true; var dragTap = true; var look = false; var invY = false
    // джойстик
    var jMode = "wasd"          // wasd | arrows | touch
    var dead = .25f; var sprint = true
    // «пальцевый» режим (Roblox): точка на экране, куда подставляется палец
    var anchorX = 0; var anchorY = 0; var touchMode = false

    fun toJson(): JSONObject {
        val o = JSONObject()
        o.put("id", id).put("type", type).put("vis", vis).put("x", x).put("y", y).put("w", w).put("h", h)
            .put("title", title).put("layout", layout).put("cols", cols).put("nextI", nextI)
            .put("sens", sens.toDouble()).put("scroll", scroll.toDouble()).put("tapClick", tapClick)
            .put("dragTap", dragTap).put("look", look).put("invY", invY).put("jMode", jMode)
            .put("dead", dead.toDouble()).put("sprint", sprint)
            .put("anchorX", anchorX).put("anchorY", anchorY).put("touchMode", touchMode)
        val a = JSONArray()
        for (b in btns) a.put(JSONObject().put("i", b.i).put("label", b.label).put("tap", b.tap))
        o.put("btns", a)
        return o
    }

    companion object {
        fun from(o: JSONObject): Panel {
            val p = Panel(o.getString("id"), o.getString("type"))
            p.vis = o.optBoolean("vis", true); p.x = o.optInt("x", 40); p.y = o.optInt("y", 80)
            p.w = o.optInt("w", 600); p.h = o.optInt("h", 300); p.title = o.optString("title")
            p.layout = o.optString("layout", "game"); p.cols = o.optInt("cols", 3); p.nextI = o.optInt("nextI", 4)
            p.sens = o.optDouble("sens", 1.2).toFloat(); p.scroll = o.optDouble("scroll", 1.0).toFloat()
            p.tapClick = o.optBoolean("tapClick", true); p.dragTap = o.optBoolean("dragTap", true)
            p.look = o.optBoolean("look", false); p.invY = o.optBoolean("invY", false)
            p.jMode = o.optString("jMode", "wasd"); p.dead = o.optDouble("dead", .25).toFloat()
            p.sprint = o.optBoolean("sprint", true)
            p.anchorX = o.optInt("anchorX"); p.anchorY = o.optInt("anchorY"); p.touchMode = o.optBoolean("touchMode")
            val a = o.optJSONArray("btns")
            if (a != null) for (i in 0 until a.length()) {
                val b = a.getJSONObject(i); p.btns.add(PadBtn(b.getInt("i"), b.optString("label"), b.optString("tap")))
            }
            return p
        }
    }
}

object Settings {
    var theme = "glass"
    var accent = 0xFF4DA3FF.toInt()
    var font = "sans"
    var ka = .7f            // плотность / прозрачность
    var blur = 16
    var rad = 12            // dp
    var fs = 1f
    var gap = 3             // dp
    var sticky = true
    var haptic = true
    var backend = "shizuku" // shizuku | pc | both
    var wsUrl = "ws://192.168.0.10:8765"
    var relMouse = false    // мышь как «относительная» (для игр, захват курсора)
    var edit = false
    var hidden = false
    val binds = HashMap<String, Bind>()
    val panels = ArrayList<Panel>()

    private lateinit var sp: SharedPreferences
    var onChange: (() -> Unit)? = null     // структура изменилась: пересобрать окна
    var onLook: (() -> Unit)? = null       // только внешний вид: перерисовать
    private var uid = System.currentTimeMillis()

    fun init(c: Context) {
        sp = c.getSharedPreferences("vkb", Context.MODE_PRIVATE)
        val s = sp.getString("state", null)
        if (s != null) try { load(JSONObject(s)) } catch (_: Exception) { }
        if (panels.isEmpty()) preset(c, "game")
    }

    fun newId(): String { uid++; return "p" + uid.toString(36) }

    fun save() { sp.edit().putString("state", toJson().toString()).apply() }
    fun changed() { save(); onChange?.invoke() }
    fun looked() { save(); onLook?.invoke() }

    fun toJson(): JSONObject {
        val o = JSONObject()
        o.put("theme", theme).put("accent", accent).put("font", font).put("ka", ka.toDouble()).put("blur", blur)
            .put("rad", rad).put("fs", fs.toDouble()).put("gap", gap).put("sticky", sticky).put("haptic", haptic)
            .put("backend", backend).put("wsUrl", wsUrl).put("relMouse", relMouse).put("ver", 2)
        val b = JSONObject(); for ((k, v) in binds) b.put(k, v.toJson()); o.put("binds", b)
        val a = JSONArray(); for (p in panels) a.put(p.toJson()); o.put("panels", a)
        return o
    }

    fun load(o: JSONObject) {
        theme = o.optString("theme", "glass"); accent = o.optInt("accent", 0xFF4DA3FF.toInt()); font = o.optString("font", "sans")
        ka = o.optDouble("ka", .7).toFloat(); blur = o.optInt("blur", 16); rad = o.optInt("rad", 12)
        fs = o.optDouble("fs", 1.0).toFloat(); gap = o.optInt("gap", 3); sticky = o.optBoolean("sticky", true)
        haptic = o.optBoolean("haptic", true); backend = o.optString("backend", "shizuku")
        wsUrl = o.optString("wsUrl", wsUrl); relMouse = if (o.optInt("ver", 1) < 2) false else o.optBoolean("relMouse", false)
        binds.clear()
        o.optJSONObject("binds")?.let { bo -> for (k in bo.keys()) binds[k] = Bind.from(bo.getJSONObject(k)) }
        panels.clear()
        o.optJSONArray("panels")?.let { a -> for (i in 0 until a.length()) panels.add(Panel.from(a.getJSONObject(i))) }
    }

    // ---- профили ----
    fun profiles(): JSONObject = try { JSONObject(sp.getString("profiles", "{}")!!) } catch (_: Exception) { JSONObject() }
    fun saveProfile(name: String) { val p = profiles(); p.put(name, toJson()); sp.edit().putString("profiles", p.toString()).apply() }
    fun loadProfile(name: String) { profiles().optJSONObject(name)?.let { load(it); changed() } }
    fun deleteProfile(name: String) { val p = profiles(); p.remove(name); sp.edit().putString("profiles", p.toString()).apply() }

    // ---- панели ----
    fun find(id: String) = panels.firstOrNull { it.id == id }

    fun fitH(p: Panel, dens: Float) {
        val hh = (HEADER_DP * dens).toInt(); val pad = (PAD_DP * dens).toInt()
        val (W, H) = extent(p)
        val u = (p.w - 2 * pad) / W
        p.h = (u * H + 2 * pad + hh).toInt()
    }

    fun keyDefs(p: Panel): List<KeyDef> = when (p.type) {
        "keyboard" -> Layouts.keys(p.layout)
        "mouse" -> Layouts.mouse()
        else -> p.btns.mapIndexed { idx, b ->
            KeyDef("pad:${p.id}:${b.i}", b.label, (idx % p.cols).toFloat(), (idx / p.cols).toFloat(), 1f, 1f, b.tap)
        }
    }

    fun extent(p: Panel): Pair<Float, Float> {
        val ks = keyDefs(p)
        if (ks.isEmpty()) return Pair(1f, 1f)
        return Pair(ks.maxOf { it.x + it.w }, ks.maxOf { it.y + it.h })
    }

    fun hasGrid(p: Panel) = p.type == "keyboard" || p.type == "mouse" || p.type == "pad"

    fun newPanel(c: Context, type: String, x: Int, y: Int, w: Int, h: Int = 0): Panel {
        val d = c.resources.displayMetrics.density
        val p = Panel(newId(), type)
        p.title = TYPES[type] ?: type; p.x = x; p.y = y; p.w = w
        if (type == "pad") {
            p.btns.add(PadBtn(1, "Копир.", "ctrl+c")); p.btns.add(PadBtn(2, "Встав.", "ctrl+v")); p.btns.add(PadBtn(3, "Esc", "esc"))
        }
        if (type == "touchpad") p.look = false
        if (hasGrid(p)) fitH(p, d) else p.h = h
        return p
    }

    /** Не даём панелям выходить за экран (после поворота / смены размера). */
    fun clamp(c: Context) {
        val m = c.resources.displayMetrics; val W = m.widthPixels; val H = m.heightPixels; val d = m.density
        for (p in panels) {
            val maxW = (W - 8 * d).toInt()
            if (p.w > maxW) p.w = maxW
            if (hasGrid(p)) fitH(p, d) else if (p.h > H - 8 * d) p.h = (H - 8 * d).toInt()
            p.x = p.x.coerceIn(0, maxOf(0, W - p.w)); p.y = p.y.coerceIn(0, maxOf(0, H - p.h))
        }
    }

    fun preset(c: Context, name: String) {
        val m = c.resources.displayMetrics
        val W = m.widthPixels; val H = m.heightPixels
        panels.clear()
        if (name == "roblox") {
            val d = m.density; val sz = (minOf(W, H) * .36).toInt()
            val js = newPanel(c, "joystick", (W * .03).toInt(), (H * .2).toInt(), sz, sz)
            js.title = "Стик (палец)"; js.jMode = "touch"; js.anchorX = (W * .15).toInt(); js.anchorY = (H * .75).toInt()
            val tp = newPanel(c, "touchpad", (W * .58).toInt(), (H * .06).toInt(), (W * .38).toInt(), (H * .26).toInt())
            tp.title = "Камера (палец)"; tp.look = true; tp.touchMode = true; tp.anchorX = (W * .7).toInt(); tp.anchorY = (H * .55).toInt()
            val pd = newPanel(c, "pad", (W * .35).toInt(), (H * .06).toInt(), (150 * d).toInt())
            pd.title = "Прыжок"; pd.cols = 1; pd.btns.clear(); pd.btns.add(PadBtn(1, "Прыжок", "touch@" + (W * .9).toInt() + "x" + (H * .78).toInt())); fitH(pd, d)
            panels.add(js); panels.add(tp); panels.add(pd)
            return
        }
        if (W < H) { // портрет: всё компактно и по ширине экрана
            val kb = newPanel(c, "keyboard", (W * .02).toInt(), 0, (W * .96).toInt())
            kb.layout = if (name == "full") "tkl" else "game"; fitH(kb, m.density); kb.y = H - kb.h - 12
            val ms = newPanel(c, "mouse", (W * .52).toInt(), 0, (W * .46).toInt()); ms.y = maxOf(60, kb.y - ms.h - 12)
            panels.add(kb); panels.add(ms)
            if (name != "full") {
                val tp = newPanel(c, "touchpad", (W * .04).toInt(), maxOf(60, ms.y - (H * .22).toInt() - 12), (W * .46).toInt(), (H * .22).toInt()); tp.look = true
                panels.add(tp)
            }
            return
        }
        when (name) {
            "full" -> {
                val kb = newPanel(c, "keyboard", (W * .04).toInt(), 0, (W * .92).toInt()); kb.layout = "full"; fitH(kb, m.density); kb.y = H - kb.h - 12
                val ms = newPanel(c, "mouse", W - (W * .2).toInt() - 12, 0, (W * .2).toInt()); ms.y = maxOf(60, kb.y - ms.h - 12)
                panels.add(kb); panels.add(ms)
            }
            "mini" -> {
                val js = newPanel(c, "joystick", 16, (H * .35).toInt(), (H * .5).toInt(), (H * .5).toInt())
                val kb = newPanel(c, "keyboard", (W * .28).toInt(), 0, (W * .26).toInt()); kb.layout = "wasd"; fitH(kb, m.density); kb.y = H - kb.h - 12
                val ms = newPanel(c, "mouse", W - (W * .2).toInt() - 12, 0, (W * .2).toInt()); ms.y = H - ms.h - 12
                val tp = newPanel(c, "touchpad", (W * .58).toInt(), (H * .1).toInt(), (W * .4).toInt(), (H * .36).toInt()); tp.look = true
                panels.add(js); panels.add(kb); panels.add(ms); panels.add(tp)
            }
            else -> {
                val kb = newPanel(c, "keyboard", 12, 0, (W * .52).toInt()); kb.layout = "game"; fitH(kb, m.density); kb.y = H - kb.h - 12
                val ms = newPanel(c, "mouse", W - (W * .2).toInt() - 12, 0, (W * .2).toInt()); ms.y = H - ms.h - 12
                val tp = newPanel(c, "touchpad", (W * .58).toInt(), (H * .12).toInt(), (W * .4).toInt(), (H * .34).toInt()); tp.look = true
                panels.add(kb); panels.add(ms); panels.add(tp)
            }
        }
    }

    const val HEADER_DP = 22
    const val PAD_DP = 6
    val TYPES = linkedMapOf("keyboard" to "Клавиатура", "mouse" to "Мышь", "touchpad" to "Тачпад", "joystick" to "Джойстик", "pad" to "Свои кнопки")
}
