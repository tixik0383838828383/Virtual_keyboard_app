package com.vkb.app

/** Описание одной клавиши в сетке (единицы = размер клавиши 1x1). */
class KeyDef(
    val id: String, val label: String,
    val x: Float, val y: Float, val w: Float, val h: Float,
    val tap: String, val mode: String = "normal", val cps: Int = 20
)

private class K(val c: String, val l: String, val w: Float = 1f, val h: Float = 1f)

object Layouts {
    val names = linkedMapOf(
        "full" to "Полная (с цифровым блоком)",
        "tkl" to "Без цифрового блока (TKL)",
        "c65" to "Компакт 65%",
        "c60" to "Компакт 60%",
        "game" to "Игровая",
        "wasd" to "WASD мини",
        "numpad" to "Только цифровой блок",
        "fkeys" to "F-клавиши + навигация"
    )

    private fun k(c: String, l: String = c, w: Float = 1f, h: Float = 1f) = K(c, l, w, h)
    private fun gap(x: Float) = K("", "", x, 0f)
    private fun lk(ch: Char) = K("Key$ch", ch.toString())
    private fun dk(ch: Char) = K("Digit$ch", ch.toString())

    private fun row(y: Float, x0: Float, list: List<K>, out: MutableList<KeyDef>) {
        var x = x0
        for (it in list) {
            if (it.c.isEmpty()) { x += it.w; continue }
            out.add(KeyDef("k:" + it.c, it.l, x, y, it.w, it.h, it.c))
            x += it.w
        }
    }

    private fun shift(list: List<KeyDef>, dx: Float, dy: Float = 0f) =
        list.map { KeyDef(it.id, it.label, it.x + dx, it.y + dy, it.w, it.h, it.tap) }

    private fun letters(s: String) = s.map { lk(it) }

    private fun main(fn: Boolean): List<KeyDef> {
        val o = ArrayList<KeyDef>(); var y = 0f
        if (fn) {
            row(0f, 0f, listOf(k("Escape", "Esc"), gap(1f)) +
                (1..4).map { k("F$it") } + gap(.5f) + (5..8).map { k("F$it") } + gap(.5f) + (9..12).map { k("F$it") }, o)
            y = 1.25f
        }
        row(y, 0f, listOf(k("Backquote", "`")) + "1234567890".map { dk(it) } + listOf(k("Minus", "-"), k("Equal", "="), k("Backspace", "⌫", 2f)), o); y++
        row(y, 0f, listOf(k("Tab", "⇥", 1.5f)) + letters("QWERTYUIOP") + listOf(k("BracketLeft", "["), k("BracketRight", "]"), k("Backslash", "\\", 1.5f)), o); y++
        row(y, 0f, listOf(k("CapsLock", "Caps", 1.75f)) + letters("ASDFGHJKL") + listOf(k("Semicolon", ";"), k("Quote", "'"), k("Enter", "⏎", 2.25f)), o); y++
        row(y, 0f, listOf(k("ShiftLeft", "⇧", 2.25f)) + letters("ZXCVBNM") + listOf(k("Comma", ","), k("Period", "."), k("Slash", "/"), k("ShiftRight", "⇧", 2.75f)), o); y++
        row(y, 0f, listOf(k("ControlLeft", "Ctrl", 1.25f), k("MetaLeft", "⊞", 1.25f), k("AltLeft", "Alt", 1.25f), k("Space", "Space", 6.25f),
            k("AltRight", "Alt", 1.25f), k("MetaRight", "⊞", 1.25f), k("ContextMenu", "☰", 1.25f), k("ControlRight", "Ctrl", 1.25f)), o)
        return o
    }

    private fun nav(fn: Boolean): List<KeyDef> {
        val y = if (fn) 1.25f else 0f; val o = ArrayList<KeyDef>()
        if (fn) row(0f, 0f, listOf(k("PrintScreen", "PrtSc"), k("ScrollLock", "ScrLk"), k("Pause", "Paus")), o)
        row(y, 0f, listOf(k("Insert", "Ins"), k("Home"), k("PageUp", "PgUp")), o)
        row(y + 1, 0f, listOf(k("Delete", "Del"), k("End"), k("PageDown", "PgDn")), o)
        row(y + 3, 1f, listOf(k("ArrowUp", "▲")), o)
        row(y + 4, 0f, listOf(k("ArrowLeft", "◀"), k("ArrowDown", "▼"), k("ArrowRight", "▶")), o)
        return o
    }

    private fun num(fn: Boolean): List<KeyDef> {
        val y = if (fn) 1.25f else 0f; val o = ArrayList<KeyDef>()
        row(y, 0f, listOf(k("NumLock", "Num"), k("NumpadDivide", "/"), k("NumpadMultiply", "*"), k("NumpadSubtract", "-")), o)
        row(y + 1, 0f, listOf(k("Numpad7", "7"), k("Numpad8", "8"), k("Numpad9", "9"), k("NumpadAdd", "+", 1f, 2f)), o)
        row(y + 2, 0f, listOf(k("Numpad4", "4"), k("Numpad5", "5"), k("Numpad6", "6")), o)
        row(y + 3, 0f, listOf(k("Numpad1", "1"), k("Numpad2", "2"), k("Numpad3", "3"), k("NumpadEnter", "⏎", 1f, 2f)), o)
        row(y + 4, 0f, listOf(k("Numpad0", "0", 2f), k("NumpadDecimal", ".")), o)
        return o
    }

    private fun game(): List<KeyDef> {
        val o = ArrayList<KeyDef>()
        row(0f, 0f, listOf(k("Escape", "Esc"), k("F1"), k("F2"), k("F3"), k("F5"), k("F11"), gap(.5f)) + "123456789".map { dk(it) }, o)
        row(1f, 0f, listOf(k("Tab", "⇥", 1.5f)) + letters("QWERTYUIOP") + listOf(k("Slash", "/")), o)
        row(2f, 0f, listOf(k("CapsLock", "Caps", 1.75f)) + letters("ASDFGHJKL") + listOf(k("Enter", "⏎", 2f)), o)
        row(3f, 0f, listOf(k("ShiftLeft", "⇧", 2.25f)) + letters("ZXCVBNM"), o)
        row(4f, 0f, listOf(k("ControlLeft", "Ctrl", 1.25f), k("AltLeft", "Alt", 1.25f), k("Space", "Space", 5f)), o)
        row(3f, 13.75f, listOf(k("ArrowUp", "▲")), o)
        row(4f, 12.75f, listOf(k("ArrowLeft", "◀"), k("ArrowDown", "▼"), k("ArrowRight", "▶")), o)
        return o
    }

    fun keys(layout: String): List<KeyDef> = when (layout) {
        "full" -> main(true) + shift(nav(true), 15.25f) + shift(num(true), 18.5f)
        "tkl" -> main(true) + shift(nav(true), 15.25f)
        "c65" -> main(false) + shift(nav(false).filter { it.tap.startsWith("Arrow") }, 15.25f)
        "c60" -> main(false)
        "wasd" -> {
            val o = ArrayList<KeyDef>()
            row(0f, 0f, "12345".map { dk(it) }, o)
            row(1f, 0f, letters("QWERT"), o)
            row(2f, 0f, letters("ASDFG"), o)
            row(3f, 0f, listOf(k("ShiftLeft", "⇧", 2f), k("ControlLeft", "Ctrl", 1.5f), k("AltLeft", "Alt", 1.5f)), o)
            row(4f, 0f, listOf(k("Space", "Space", 5f)), o)
            o
        }
        "numpad" -> num(false)
        "fkeys" -> {
            val o = ArrayList<KeyDef>()
            row(0f, 0f, (1..6).map { k("F$it") }, o)
            row(1f, 0f, (7..12).map { k("F$it") }, o)
            row(2f, 0f, listOf(k("Escape", "Esc"), k("Tab", "⇥"), k("PrintScreen", "PrtSc"), k("Insert", "Ins"), k("Delete", "Del"), k("Backspace", "⌫")), o)
            o
        }
        else -> game()
    }

    fun mouse(): List<KeyDef> = listOf(
        KeyDef("m:LMB", "ЛКМ", 0f, 0f, 2f, 2.6f, "lmb"),
        KeyDef("m:WUp", "▲", 2f, 0f, 1f, .8f, "wheelup", "turbo", 10),
        KeyDef("m:MMB", "СКМ", 2f, .8f, 1f, 1f, "mmb"),
        KeyDef("m:WDn", "▼", 2f, 1.8f, 1f, .8f, "wheeldown", "turbo", 10),
        KeyDef("m:RMB", "ПКМ", 3f, 0f, 2f, 2.6f, "rmb"),
        KeyDef("m:X1", "◀ Назад", 0f, 2.7f, 2.5f, 1f, "x1"),
        KeyDef("m:X2", "Вперёд ▶", 2.5f, 2.7f, 2.5f, 1f, "x2")
    )
}
