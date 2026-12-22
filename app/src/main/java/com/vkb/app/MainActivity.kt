package com.vkb.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings as AndroidSettings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import rikka.shizuku.Shizuku

class MainActivity : Activity() {
    private lateinit var root: LinearLayout
    private lateinit var scroll: ScrollView
    private val permListener = Shizuku.OnRequestPermissionResultListener { _, _ -> ShizukuInput.reset(); runOnUiThread { build() } }
    private val binderListener = Shizuku.OnBinderReceivedListener { runOnUiThread { build() } }
    private val deadListener = Shizuku.OnBinderDeadListener { ShizukuInput.reset(); runOnUiThread { build() } }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        scroll = ScrollView(this); scroll.setBackgroundColor(Ui.BG); scroll.isFillViewport = true
        root = Ui.col(this)
        scroll.addView(root, ViewGroup.LayoutParams(-1, -2)); setContentView(scroll)
        try {
            Shizuku.addRequestPermissionResultListener(permListener)
            Shizuku.addBinderReceivedListenerSticky(binderListener)
            Shizuku.addBinderDeadListener(deadListener)
        } catch (_: Throwable) { }
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 5)
    }

    override fun onDestroy() {
        try {
            Shizuku.removeRequestPermissionResultListener(permListener)
            Shizuku.removeBinderReceivedListener(binderListener)
            Shizuku.removeBinderDeadListener(deadListener)
        } catch (_: Throwable) { }
        super.onDestroy()
    }

    override fun onResume() { super.onResume(); build() }

    private fun shizukuInstalled() = try { packageManager.getPackageInfo("moe.shizuku.privileged.api", 0); true } catch (_: Exception) { false }

    private fun build() {
        val y = scroll.scrollY
        root.removeAllViews()
        val pad = Ui.dp(this, 14f); root.setPadding(pad, Ui.dp(this, 24f), pad, Ui.dp(this, 40f))
        val d = resources.displayMetrics.density
        val sw = maxOf(resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels)
        val sh = minOf(resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels)

        // ---- шапка ----
        root.addView(Ui.text(this, "Virtual Keyboard", 28f, android.graphics.Color.WHITE, true))
        root.addView(Ui.text(this, "Клавиатура и мышь ПК поверх любой игры", 13f, Ui.DIM))

        // ---- старт/стоп ----
        val on = OverlayService.running()
        val big = Ui.button(this, if (on) "⏹  Выключить оверлей" else "▶  Включить оверлей", primary = !on, danger = on) { toggle() }
        big.textSize = 17f; big.setPadding(0, Ui.dp(this, 16f), 0, Ui.dp(this, 16f))
        root.addView(big, Ui.lp(Ui.dp(this, 16f)))

        // ---- подготовка ----
        val s = Ui.card(this, root); Ui.title(this, s, "ПОДГОТОВКА")
        val ov = AndroidSettings.canDrawOverlays(this)
        statusRow(s, "Поверх других окон", ov, if (ov) "разрешено" else "нужно разрешить") {
            startActivity(Intent(AndroidSettings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
        val inst = shizukuInstalled(); val run = ShizukuInput.available(); val gr = ShizukuInput.granted()
        val shText = when { !inst -> "Shizuku не установлен"; !run -> "Shizuku не запущен"; !gr -> "нужно выдать разрешение"; else -> "готово" }
        statusRow(s, "Shizuku (нажатия как с ПК)", gr, shText) {
            when {
                !inst -> startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/")))
                !run -> packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")?.let { startActivity(it) }
                else -> try { Shizuku.requestPermission(7) } catch (_: Throwable) { }
            }
        }
        if (!gr) Ui.note(this, s, "Shizuku запускается один раз после перезагрузки: Параметры → Для разработчиков → Беспроводная отладка → в приложении Shizuku «Запуск через беспроводную отладку». Без него ввод идёт только на ПК по Wi-Fi.")
        if (ShizukuInput.lastError.isNotEmpty() && gr) Ui.note(this, s, "Ошибка инжектора: " + ShizukuInput.lastError)

        // ---- куда отправлять ----
        val t = Ui.card(this, root); Ui.title(this, t, "КУДА ОТПРАВЛЯТЬ ВВОД")
        Ui.chips(this, t, listOf("shizuku" to "Этот телефон", "pc" to "ПК по Wi-Fi", "both" to "Оба"), Settings.backend) {
            Settings.backend = it; Settings.save(); if (OverlayService.running() && it != "shizuku") Backend.connectPc(); build()
        }
        if (Settings.backend != "shizuku") {
            Ui.label(this, t, "Адрес приёмника на ПК (pc_receiver.py)")
            val e = Ui.edit(this, Settings.wsUrl); t.addView(e); Ui.onText(e) { Settings.wsUrl = it.trim(); Settings.save() }
            t.addView(Ui.button(this, "Подключиться к ПК") { Backend.connectPc(); Toast.makeText(this, "Подключаюсь…", Toast.LENGTH_SHORT).show() }, Ui.lp(Ui.dp(this, 8f)))
            Ui.note(this, t, "Статус: " + Backend.wsState)
        }
        if (Settings.backend != "pc") {
            Ui.check(this, t, "Мышь как «относительная» (для игр с захватом курсора)", Settings.relMouse) { Settings.relMouse = it; Settings.save() }
            Ui.note(this, t, "Включено — движение идёт как у настоящей мыши в играх (Minecraft, Roblox с захватом). Выключено — обычный курсор по экрану.")
        }

        // ---- панели ----
        val p = Ui.card(this, root); Ui.title(this, p, "ПАНЕЛИ")
        for (pn in ArrayList(Settings.panels)) {
            val r = LinearLayout(this); r.orientation = LinearLayout.HORIZONTAL; r.gravity = Gravity.CENTER_VERTICAL
            r.setPadding(0, Ui.dp(this, 4f), 0, Ui.dp(this, 4f))
            val nm = Ui.text(this, pn.title + "\n" + (Settings.TYPES[pn.type] ?: ""), 14f); nm.setLineSpacing(0f, 1.05f)
            r.addView(nm, LinearLayout.LayoutParams(0, -2, 1f))
            val sw = android.widget.Switch(this); sw.isChecked = pn.vis
            sw.setOnCheckedChangeListener { _, v -> pn.vis = v; Settings.changed() }
            r.addView(sw)
            val g = Ui.button(this, "⚙") { startActivity(Intent(this, EditorActivity::class.java).putExtra("panel", pn.id)) }
            g.setPadding(Ui.dp(this, 14f), Ui.dp(this, 6f), Ui.dp(this, 14f), Ui.dp(this, 6f))
            r.addView(g, LinearLayout.LayoutParams(-2, -2).also { it.leftMargin = Ui.dp(this, 10f) })
            p.addView(r)
        }
        Ui.label(this, p, "Добавить панель")
        val sv = android.widget.HorizontalScrollView(this); val ar = LinearLayout(this); sv.addView(ar)
        for ((k, name) in Settings.TYPES) {
            val bt = Ui.button(this, "＋ $name") { addPanel(k, sw, sh); build() }
            ar.addView(bt, LinearLayout.LayoutParams(-2, -2).also { it.rightMargin = Ui.dp(this, 6f) })
        }
        p.addView(sv)
        Ui.label(this, p, "Готовые наборы")
        val pr = LinearLayout(this); val sv2 = android.widget.HorizontalScrollView(this); sv2.addView(pr)
        for ((k, name) in listOf("game" to "Игра: клава + мышь + камера", "full" to "Полный ПК", "mini" to "Джойстик + мини", "roblox" to "Roblox (палец)")) {
            pr.addView(Ui.button(this, name) { Settings.preset(this, k); Settings.changed(); build() }, LinearLayout.LayoutParams(-2, -2).also { it.rightMargin = Ui.dp(this, 6f) })
        }
        p.addView(sv2)
        Ui.note(this, p, "Панели двигаются за заголовок, размер — уголок справа внизу. Кнопка ✎ на плавающей панельке включает настройку клавиш.")

        // ---- диагностика ----
        val dg = Ui.card(this, root); Ui.title(this, dg, "ДИАГНОСТИКА ВВОДА")
        Ui.note(this, dg, "Shizuku: " + (if (ShizukuInput.granted()) "разрешение есть" else "нет разрешения / не запущен") +
            "\nОтправлено событий: ${ShizukuInput.sent}, ошибок: ${ShizukuInput.failed}" +
            (if (ShizukuInput.lastError.isNotEmpty()) "\nПоследняя ошибка: " + ShizukuInput.lastError else ""))
        Ui.row(this, dg, Ui.button(this, "Тест: Space") { Backend.testKey(); scroll.postDelayed({ build() }, 300) },
            Ui.button(this, "Тест: тап в центр") { Backend.testTap(); scroll.postDelayed({ build() }, 300) },
            Ui.button(this, "Обновить") { build() })

        // ---- вид ----
        val v = Ui.card(this, root); Ui.title(this, v, "ВНЕШНИЙ ВИД")
        Ui.label(this, v, "Тема")
        Ui.chips(this, v, Look.themes.entries.map { it.key to it.value }, Settings.theme) { Settings.theme = it; Settings.looked() }
        Ui.label(this, v, "Акцентный цвет")
        val colors = intArrayOf(0xFF4DA3FF.toInt(), 0xFF7C5CFF.toInt(), 0xFFFF5C8A.toInt(), 0xFFFF9F43.toInt(), 0xFF2ED573.toInt(), 0xFF1ED2C8.toInt(), 0xFFFFD43B.toInt(), 0xFFFFFFFF.toInt())
        val cr = LinearLayout(this)
        for (cl in colors) {
            val dot = View(this); dot.background = Ui.bg(this, cl, 20f, if (cl == Settings.accent) 0xFFFFFFFF.toInt() else 0)
            dot.setOnClickListener { Settings.accent = cl; Settings.looked(); build() }
            cr.addView(dot, LinearLayout.LayoutParams(Ui.dp(this, 36f), Ui.dp(this, 36f)).also { it.rightMargin = Ui.dp(this, 8f) })
        }
        v.addView(cr)
        Ui.label(this, v, "Шрифт")
        Ui.chips(this, v, Look.fonts.entries.map { it.key to it.value }, Settings.font) { Settings.font = it; Settings.looked() }
        Ui.slider(this, v, "Прозрачность / плотность", .1f, 1.5f, .05f, Settings.ka, { String.format("%.2f", it) }) { Settings.ka = it; Settings.looked() }
        Ui.slider(this, v, "Скругление", 0f, 30f, 1f, Settings.rad.toFloat(), { it.toInt().toString() }) { Settings.rad = it.toInt(); Settings.looked() }
        Ui.slider(this, v, "Размер подписей", .6f, 1.8f, .05f, Settings.fs, { String.format("%.2f", it) }) { Settings.fs = it; Settings.looked() }
        Ui.slider(this, v, "Зазор между кнопками", 0f, 10f, 1f, Settings.gap.toFloat(), { it.toInt().toString() }) { Settings.gap = it.toInt(); Settings.looked() }
        Ui.check(this, v, "Залипание Shift / Ctrl / Alt / Win", Settings.sticky) { Settings.sticky = it; Settings.save() }
        Ui.check(this, v, "Вибрация при нажатии", Settings.haptic) { Settings.haptic = it; Settings.save() }

        // ---- профили ----
        val f = Ui.card(this, root); Ui.title(this, f, "ПРОФИЛИ")
        val en = Ui.edit(this, "", "Название, например: Roblox"); f.addView(en)
        f.addView(Ui.button(this, "Сохранить текущую настройку") {
            val n = en.text.toString().trim(); if (n.isNotEmpty()) { Settings.saveProfile(n); build() }
        }, Ui.lp(Ui.dp(this, 8f)))
        val profs = Settings.profiles()
        for (n in profs.keys()) {
            Ui.row(this, f, Ui.text(this, n, 14f), Ui.button(this, "Загрузить") { Settings.loadProfile(n); build() }, Ui.button(this, "🗑", danger = true) { Settings.deleteProfile(n); build() })
        }

        // ---- справка ----
        val h = Ui.card(this, root); Ui.title(this, h, "КАК ЭТО РАБОТАЕТ")
        Ui.note(this, h, "• Этот телефон: через Shizuku приложение отправляет системе настоящие события клавиатуры и мыши — игры видят их как с подключённых устройств.\n" +
            "• ПК по Wi-Fi: запусти pc_receiver.py на компьютере, укажи его адрес — нажатия идут на ПК.\n" +
            "• Roblox на телефоне: используй «Палец» — панели ставят палец в нужную точку экрана (стик, камера, прыжок). Подходит для любых игр с тач-управлением.\n" +
            "• Макросы, автоклик до 250/с, тап/удержание и сочетания клавиш задаются в режиме ✎.")
        scroll.post { scroll.scrollTo(0, y) }
    }

    private fun statusRow(parent: LinearLayout, name: String, ok: Boolean, state: String, onFix: () -> Unit) {
        val r = LinearLayout(this); r.orientation = LinearLayout.HORIZONTAL; r.gravity = Gravity.CENTER_VERTICAL
        r.setPadding(0, Ui.dp(this, 6f), 0, Ui.dp(this, 6f))
        val c = Ui.col(this)
        c.addView(Ui.text(this, name, 14f)); c.addView(Ui.text(this, (if (ok) "✅ " else "⚠️ ") + state, 12f, if (ok) 0xFF2ED573.toInt() else 0xFFFFB84D.toInt()))
        r.addView(c, LinearLayout.LayoutParams(0, -2, 1f))
        if (!ok) r.addView(Ui.button(this, "Исправить") { onFix() })
        parent.addView(r)
    }

    private fun toggle() {
        if (OverlayService.running()) { stopService(Intent(this, OverlayService::class.java)); build(); scroll.postDelayed({ build() }, 300); return }
        if (!AndroidSettings.canDrawOverlays(this)) {
            Toast.makeText(this, "Разреши «Поверх других окон»", Toast.LENGTH_LONG).show()
            startActivity(Intent(AndroidSettings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))); return
        }
        startForegroundService(Intent(this, OverlayService::class.java))
        scroll.postDelayed({ build() }, 400)
        if (!ShizukuInput.granted() && Settings.backend != "pc") Toast.makeText(this, "Shizuku не готов — нажатия пока не пойдут в игру", Toast.LENGTH_LONG).show()
    }

    private fun addPanel(type: String, W: Int, H: Int) {
        val d = resources.displayMetrics.density
        val pn = when (type) {
            "keyboard" -> Settings.newPanel(this, type, (W * .2).toInt(), (H * .3).toInt(), (W * .5).toInt())
            "mouse" -> Settings.newPanel(this, type, (W * .7).toInt(), (H * .4).toInt(), (W * .2).toInt())
            "pad" -> Settings.newPanel(this, type, (W * .3).toInt(), (H * .3).toInt(), (260 * d).toInt())
            "touchpad" -> Settings.newPanel(this, type, (W * .5).toInt(), (H * .1).toInt(), (W * .35).toInt(), (H * .4).toInt())
            else -> Settings.newPanel(this, type, (W * .05).toInt(), (H * .3).toInt(), (170 * d).toInt(), (170 * d).toInt() + (Settings.HEADER_DP * d).toInt())
        }
        Settings.panels.add(pn); Settings.changed()
    }
}
