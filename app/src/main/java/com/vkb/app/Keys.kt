package com.vkb.app

import android.view.KeyEvent

/** Один тип действия: клавиша, кнопка мыши или колесо. */
sealed class Act {
    data class Key(val id: String, val code: Int) : Act()
    data class Mouse(val btn: Int) : Act()
    data class Wheel(val d: Int) : Act()
    data class Touch(val x: Int, val y: Int) : Act()
}

object Keys {
    /** Имя из текстового поля (ctrl, a, f5...) -> id вида KeyA / ControlLeft. */
    val names = HashMap<String, String>()
    /** id -> Android KeyEvent keycode. */
    val codes = HashMap<String, Int>()
    val mods = setOf("ShiftLeft", "ShiftRight", "ControlLeft", "ControlRight", "AltLeft", "AltRight", "MetaLeft", "MetaRight")
    private val rev = HashMap<String, String>()

    private fun def(name: String, id: String, kc: Int) {
        names[name] = id; codes[id] = kc
        if (!rev.containsKey(id)) rev[id] = name
    }

    init {
        for (i in 0..25) def(('a' + i).toString(), "Key" + ('A' + i), KeyEvent.KEYCODE_A + i)
        for (i in 0..9) {
            def(i.toString(), "Digit$i", KeyEvent.KEYCODE_0 + i)
            def("num$i", "Numpad$i", KeyEvent.KEYCODE_NUMPAD_0 + i)
        }
        for (i in 1..12) def("f$i", "F$i", KeyEvent.KEYCODE_F1 + i - 1)
        def("space", "Space", KeyEvent.KEYCODE_SPACE)
        def("enter", "Enter", KeyEvent.KEYCODE_ENTER); names["return"] = "Enter"
        def("esc", "Escape", KeyEvent.KEYCODE_ESCAPE); names["escape"] = "Escape"
        def("tab", "Tab", KeyEvent.KEYCODE_TAB)
        def("shift", "ShiftLeft", KeyEvent.KEYCODE_SHIFT_LEFT); names["lshift"] = "ShiftLeft"
        def("rshift", "ShiftRight", KeyEvent.KEYCODE_SHIFT_RIGHT)
        def("ctrl", "ControlLeft", KeyEvent.KEYCODE_CTRL_LEFT); names["lctrl"] = "ControlLeft"
        def("rctrl", "ControlRight", KeyEvent.KEYCODE_CTRL_RIGHT)
        def("alt", "AltLeft", KeyEvent.KEYCODE_ALT_LEFT); names["lalt"] = "AltLeft"
        def("ralt", "AltRight", KeyEvent.KEYCODE_ALT_RIGHT)
        def("win", "MetaLeft", KeyEvent.KEYCODE_META_LEFT); names["meta"] = "MetaLeft"
        def("rwin", "MetaRight", KeyEvent.KEYCODE_META_RIGHT)
        def("caps", "CapsLock", KeyEvent.KEYCODE_CAPS_LOCK)
        def("backspace", "Backspace", KeyEvent.KEYCODE_DEL); names["bksp"] = "Backspace"
        def("del", "Delete", KeyEvent.KEYCODE_FORWARD_DEL); names["delete"] = "Delete"
        def("ins", "Insert", KeyEvent.KEYCODE_INSERT)
        def("home", "Home", KeyEvent.KEYCODE_MOVE_HOME)
        def("end", "End", KeyEvent.KEYCODE_MOVE_END)
        def("pgup", "PageUp", KeyEvent.KEYCODE_PAGE_UP)
        def("pgdn", "PageDown", KeyEvent.KEYCODE_PAGE_DOWN)
        def("up", "ArrowUp", KeyEvent.KEYCODE_DPAD_UP)
        def("down", "ArrowDown", KeyEvent.KEYCODE_DPAD_DOWN)
        def("left", "ArrowLeft", KeyEvent.KEYCODE_DPAD_LEFT)
        def("right", "ArrowRight", KeyEvent.KEYCODE_DPAD_RIGHT)
        def("-", "Minus", KeyEvent.KEYCODE_MINUS); names["minus"] = "Minus"
        def("=", "Equal", KeyEvent.KEYCODE_EQUALS); names["equal"] = "Equal"
        def("[", "BracketLeft", KeyEvent.KEYCODE_LEFT_BRACKET)
        def("]", "BracketRight", KeyEvent.KEYCODE_RIGHT_BRACKET)
        def("\\", "Backslash", KeyEvent.KEYCODE_BACKSLASH)
        def(";", "Semicolon", KeyEvent.KEYCODE_SEMICOLON)
        def("'", "Quote", KeyEvent.KEYCODE_APOSTROPHE)
        def("comma", "Comma", KeyEvent.KEYCODE_COMMA); names[","] = "Comma"
        def(".", "Period", KeyEvent.KEYCODE_PERIOD)
        def("/", "Slash", KeyEvent.KEYCODE_SLASH)
        def("`", "Backquote", KeyEvent.KEYCODE_GRAVE)
        def("menu", "ContextMenu", KeyEvent.KEYCODE_MENU)
        def("prtsc", "PrintScreen", KeyEvent.KEYCODE_SYSRQ)
        def("scrlk", "ScrollLock", KeyEvent.KEYCODE_SCROLL_LOCK)
        def("pause", "Pause", KeyEvent.KEYCODE_BREAK)
        def("numlock", "NumLock", KeyEvent.KEYCODE_NUM_LOCK)
        def("num*", "NumpadMultiply", KeyEvent.KEYCODE_NUMPAD_MULTIPLY)
        def("num/", "NumpadDivide", KeyEvent.KEYCODE_NUMPAD_DIVIDE)
        def("num-", "NumpadSubtract", KeyEvent.KEYCODE_NUMPAD_SUBTRACT)
        def("num+", "NumpadAdd", KeyEvent.KEYCODE_NUMPAD_ADD)
        def("numenter", "NumpadEnter", KeyEvent.KEYCODE_NUMPAD_ENTER)
        def("num.", "NumpadDot", KeyEvent.KEYCODE_NUMPAD_DOT); names["NumpadDecimal"] = "NumpadDot"
        codes["NumpadDecimal"] = KeyEvent.KEYCODE_NUMPAD_DOT
    }

    private val mouse = mapOf("lmb" to 0, "mmb" to 1, "rmb" to 2, "x1" to 3, "x2" to 4)
    private val cache = HashMap<String, List<Act>>()

    fun parse(s: String?): List<Act> {
        if (s.isNullOrBlank()) return emptyList()
        return cache.getOrPut(s) {
            val out = ArrayList<Act>()
            for (raw in s.split('+')) {
                val n = raw.trim(); if (n.isEmpty()) continue
                val l = n.lowercase()
                val m = mouse[l]
                val tm = Regex("^touch@(\\d+)x(\\d+)$").find(l)
                when {
                    tm != null -> out.add(Act.Touch(tm.groupValues[1].toInt(), tm.groupValues[2].toInt()))
                    m != null -> out.add(Act.Mouse(m))
                    l == "wheelup" || l == "wup" -> out.add(Act.Wheel(-1))
                    l == "wheeldown" || l == "wdn" -> out.add(Act.Wheel(1))
                    names.containsKey(l) -> { val id = names[l]!!; out.add(Act.Key(id, codes[id]!!)) }
                    codes.containsKey(n) -> out.add(Act.Key(n, codes[n]!!))
                }
            }
            out
        }
    }

    /** id клавиши (KeyW) -> строка для parse (w). */
    fun codesName(id: String): String = rev[id] ?: id

    fun isMacro(s: String?) = s != null && s.contains(',')
    fun isMod(s: String?): Boolean {
        val p = parse(s); return p.size == 1 && p[0] is Act.Key && (p[0] as Act.Key).id in mods
    }
}
