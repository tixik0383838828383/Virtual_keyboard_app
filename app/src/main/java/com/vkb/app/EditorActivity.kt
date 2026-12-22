package com.vkb.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast

/** Диалоги настройки: отдельной кнопки или целой панели (запускаются поверх игры). */
class EditorActivity : Activity() {
    private lateinit var root: LinearLayout

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val sv = ScrollView(this); sv.setBackgroundColor(Ui.BG)
        root = Ui.col(this); root.setPadding(Ui.dp(this, 14f), Ui.dp(this, 14f), Ui.dp(this, 14f), Ui.dp(this, 30f))
        sv.addView(root, ViewGroup.LayoutParams(-1, -2)); setContentView(sv)
        val key = intent.getStringExtra("key"); val panel = intent.getStringExtra("panel")
        when {
            key != null -> keyEditor(key)
            panel != null -> Settings.find(panel)?.let { panelEditor(it) } ?: finish()
            else -> finish()
        }
    }

    private fun findDef(id: String): KeyDef? {
        for (p in Settings.panels) { val d = Settings.keyDefs(p).firstOrNull { it.id == id }; if (d != null) return d }
        return null
    }

    private fun padOf(id: String): Pair<Panel, PadBtn>? {
        if (!id.startsWith("pad:")) return null
        val parts = id.split(':'); if (parts.size < 3) return null
        val p = Settings.find(parts[1]) ?: return null
        val bt = p.btns.firstOrNull { it.i == parts[2].toIntOrNull() } ?: return null
        return Pair(p, bt)
    }

    // ---------------- настройка одной кнопки ----------------
    private fun keyEditor(id: String) {
        val def = findDef(id) ?: run { finish(); return }
        val pad = padOf(id)
        val b0 = Settings.binds[id]
        var mode = b0?.mode?.takeIf { it.isNotEmpty() } ?: def.mode
        var cps = b0?.cps?.takeIf { it > 0 } ?: def.cps
        var holdMs = b0?.holdMs?.takeIf { it > 0 } ?: 250
        val c = Ui.card(this, root)
        Ui.title(this, c, "Настройка кнопки")
        Ui.label(this, c, "Подпись")
        val eLabel = Ui.edit(this, b0?.label?.takeIf { it.isNotEmpty() } ?: def.label); c.addView(eLabel)
        Ui.label(this, c, "Режим")
        Ui.chips(this, c, listOf("normal" to "Обычный", "toggle" to "Залипание", "turbo" to "Автоклик (держу)", "turboToggle" to "Автоклик вкл/выкл", "tapHold" to "Тап / удержание"), mode) { mode = it }
        Ui.label(this, c, "Действие (A)")
        val pre = intent.getStringExtra("pt")
        val eTap = Ui.edit(this, pre ?: (b0?.tap?.takeIf { it.isNotEmpty() } ?: def.tap), "например: ctrl+shift+a"); c.addView(eTap)
        Ui.label(this, c, "Действие при долгом удержании (B) — для режима «Тап / удержание»")
        val eHold = Ui.edit(this, b0?.hold ?: "", "например: rmb или shift+w"); c.addView(eHold)
        Ui.note(this, c, "Быстро вставить:")
        quick(c, eTap, listOf("ctrl+", "shift+", "alt+", "lmb", "mmb", "rmb", "wheelup", "wheeldown", "space", "enter", "esc"))
        c.addView(Ui.button(this, "📍 Палец на точке экрана (для тач-управления игр, Roblox)") {
            val tapNow = eTap.text.toString()
            OverlayService.instance?.let { svc ->
                finish()
                svc.pickPoint { x, y ->
                    svc.startActivity(Intent(svc, EditorActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        .putExtra("key", id).putExtra("pt", "touch@${x}x$y"))
                }
            } ?: Toast.makeText(this, "Сначала включи оверлей", Toast.LENGTH_SHORT).show()
            if (tapNow.isEmpty()) { }
        }, Ui.lp(Ui.dp(this, 10f)))
        Ui.slider(this, c, "Скорость автоклика", 1f, 250f, 1f, cps.toFloat(), { "${it.toInt()} кл/с" }) { cps = it.toInt() }
        Ui.slider(this, c, "Порог долгого удержания", 100f, 1000f, 10f, holdMs.toFloat(), { "${it.toInt()} мс" }) { holdMs = it.toInt() }
        Ui.note(this, c, "Макрос — через запятую: ctrl+a, wait100, ctrl+c  (wait N — пауза в мс).\nМышь: lmb mmb rmb x1 x2 · колесо: wheelup wheeldown.\nПалец: touch@X x Y, например touch@900x500 (точку выбирай кнопкой выше).")
        Ui.row(this, root,
            Ui.button(this, "Сохранить", primary = true) {
                val lab = eLabel.text.toString().trim(); val tap = eTap.text.toString().trim()
                val nb = Bind(if (lab.isNotEmpty() && lab != def.label) lab else "", mode, "", eHold.text.toString().trim(), cps, holdMs)
                if (pad != null) { pad.second.label = lab.ifEmpty { pad.second.label }; pad.second.tap = tap; nb.label = "" }
                else if (tap.isNotEmpty() && tap != def.tap) nb.tap = tap
                Settings.binds[id] = nb; Settings.changed(); finish()
            },
            Ui.button(this, "Сбросить") { Settings.binds.remove(id); Settings.changed(); finish() },
            Ui.button(this, "Отмена") { finish() })
        if (pad != null) Ui.row(this, root, Ui.button(this, "Удалить кнопку", danger = true) {
            pad.first.btns.remove(pad.second); Settings.binds.remove(id); Settings.fitH(pad.first, resources.displayMetrics.density); Settings.changed(); finish()
        })
    }

    private fun quick(parent: LinearLayout, target: EditText, items: List<String>) {
        val sv = android.widget.HorizontalScrollView(this); val r = LinearLayout(this); sv.addView(r)
        for (s in items) {
            val t = Ui.button(this, s) {
                val cur = target.text.toString()
                target.setText(if (s.endsWith("+") || cur.isEmpty()) cur + s else "$cur+$s"); target.setSelection(target.text.length)
            }
            t.setPadding(Ui.dp(this, 12f), Ui.dp(this, 7f), Ui.dp(this, 12f), Ui.dp(this, 7f))
            r.addView(t, LinearLayout.LayoutParams(-2, -2).also { it.setMargins(0, 0, Ui.dp(this, 6f), 0) })
        }
        parent.addView(sv)
    }

    // ---------------- настройка панели ----------------
    private fun panelEditor(p: Panel) {
        val c = Ui.card(this, root)
        Ui.title(this, c, p.title)
        Ui.label(this, c, "Название")
        val eT = Ui.edit(this, p.title); c.addView(eT); Ui.onText(eT) { p.title = it; Settings.save() }
        when (p.type) {
            "keyboard" -> {
                Ui.label(this, c, "Раскладка")
                Ui.chips(this, c, Layouts.names.entries.map { it.key to it.value }, p.layout) {
                    p.layout = it; Settings.fitH(p, resources.displayMetrics.density); Settings.changed()
                }
            }
            "pad" -> {
                Ui.slider(this, c, "Колонок", 1f, 8f, 1f, p.cols.toFloat(), { it.toInt().toString() }) {
                    p.cols = it.toInt(); Settings.fitH(p, resources.displayMetrics.density); Settings.looked()
                }
                Ui.note(this, c, "Кнопки добавляются через «＋» в заголовке панели.")
            }
            "touchpad" -> {
                Ui.slider(this, c, "Чувствительность", .2f, 6f, .1f, p.sens, { String.format("%.1f", it) }) { p.sens = it; Settings.looked() }
                Ui.slider(this, c, "Скорость колеса (2 пальца)", .3f, 4f, .1f, p.scroll, { String.format("%.1f", it) }) { p.scroll = it; Settings.looked() }
                Ui.check(this, c, "Режим камеры (тапы не кликают)", p.look) { p.look = it; Settings.changed() }
                Ui.check(this, c, "Тап = ЛКМ, 2 пальца = ПКМ", p.tapClick) { p.tapClick = it; Settings.looked() }
                Ui.check(this, c, "Тап и сразу удержание = перетаскивание", p.dragTap) { p.dragTap = it; Settings.looked() }
                Ui.check(this, c, "Инвертировать Y", p.invY) { p.invY = it; Settings.looked() }
                Ui.check(this, c, "Режим «палец» вместо мыши (камера Roblox и тач-игр)", p.touchMode) { p.touchMode = it; Settings.changed() }
                anchorPicker(c, p)
            }
            "joystick" -> {
                Ui.label(this, c, "Режим")
                Ui.chips(this, c, listOf("wasd" to "WASD", "arrows" to "Стрелки", "touch" to "Палец (тач-стик)"), p.jMode) { p.jMode = it; Settings.changed() }
                Ui.slider(this, c, "Мёртвая зона", .05f, .6f, .05f, p.dead, { String.format("%.2f", it) }) { p.dead = it; Settings.looked() }
                Ui.check(this, c, "Упор на край = Shift (бег)", p.sprint) { p.sprint = it; Settings.looked() }
                anchorPicker(c, p)
            }
        }
        Ui.row(this, root,
            Ui.button(this, "Удалить панель", danger = true) { Settings.panels.remove(p); Settings.changed(); finish() },
            Ui.button(this, "Готово", primary = true) { finish() })
    }

    private fun anchorPicker(c: LinearLayout, p: Panel) {
        Ui.note(this, c, "Режим «палец» (Roblox на телефоне): панель сама ставит палец в выбранную точку игры — стик, зону камеры или кнопку. Точка сейчас: ${p.anchorX}, ${p.anchorY}")
        c.addView(Ui.button(this, "📍 Выбрать точку на экране") {
            OverlayService.instance?.let { svc ->
                finish(); svc.pickPoint { x, y -> p.anchorX = x; p.anchorY = y; Settings.changed() }
            } ?: Toast.makeText(this, "Сначала включи оверлей", Toast.LENGTH_SHORT).show()
        }, Ui.lp(Ui.dp(this, 8f)))
    }
}
