"""
Приёмник для Virtual Input Overlay.
Запускается на ПК и превращает события с телефона в настоящие нажатия клавиш и мыши.

Установка:   pip install websockets pynput
Запуск:      python pc_receiver.py            (порт 8765)
             python pc_receiver.py 9000       (свой порт)
В оверлее: Меню -> Ввод -> "ПК по Wi-Fi" -> адрес ws://<IP ПК>:8765 -> Подключиться.
Телефон и ПК должны быть в одной Wi-Fi сети.
"""
import asyncio
import json
import socket
import sys

import websockets
from pynput.keyboard import Controller as Kb, Key
from pynput.mouse import Button, Controller as Ms

kb, ms = Kb(), Ms()

SPECIAL = {
    'Space': Key.space, 'Enter': Key.enter, 'NumpadEnter': Key.enter, 'Escape': Key.esc,
    'Tab': Key.tab, 'Backspace': Key.backspace, 'Delete': Key.delete, 'Insert': Key.insert,
    'Home': Key.home, 'End': Key.end, 'PageUp': Key.page_up, 'PageDown': Key.page_down,
    'ArrowUp': Key.up, 'ArrowDown': Key.down, 'ArrowLeft': Key.left, 'ArrowRight': Key.right,
    'ShiftLeft': Key.shift, 'ShiftRight': Key.shift_r,
    'ControlLeft': Key.ctrl, 'ControlRight': Key.ctrl_r,
    'AltLeft': Key.alt, 'AltRight': Key.alt_gr,
    'MetaLeft': Key.cmd, 'MetaRight': Key.cmd_r,
    'CapsLock': Key.caps_lock, 'ContextMenu': Key.menu,
    'PrintScreen': Key.print_screen, 'ScrollLock': Key.scroll_lock,
    'Pause': Key.pause, 'NumLock': Key.num_lock,
}
for i in range(1, 13):
    SPECIAL[f'F{i}'] = getattr(Key, f'f{i}')

CHARS = {
    'Minus': '-', 'Equal': '=', 'BracketLeft': '[', 'BracketRight': ']', 'Backslash': '\\',
    'Semicolon': ';', 'Quote': "'", 'Comma': ',', 'Period': '.', 'Slash': '/', 'Backquote': '`',
    'NumpadAdd': '+', 'NumpadSubtract': '-', 'NumpadMultiply': '*', 'NumpadDivide': '/',
    'NumpadDecimal': '.',
}

BUTTONS = {0: Button.left, 1: Button.middle, 2: Button.right}
for idx, name in ((3, 'x1'), (4, 'x2')):
    if hasattr(Button, name):
        BUTTONS[idx] = getattr(Button, name)


def to_key(code):
    if code in SPECIAL:
        return SPECIAL[code]
    if code.startswith('Key'):
        return code[3:].lower()
    if code.startswith('Digit'):
        return code[5:]
    if code.startswith('Numpad') and code[6:].isdigit():
        return code[6:]
    return CHARS.get(code)


acc = {'x': 0.0, 'y': 0.0}


def rel_move(dx, dy):
    acc['x'] += dx
    acc['y'] += dy
    ix, iy = int(acc['x']), int(acc['y'])
    acc['x'] -= ix
    acc['y'] -= iy
    if not (ix or iy):
        return
    if sys.platform == 'win32':
        import ctypes
        ctypes.windll.user32.mouse_event(0x0001, ix, iy, 0, 0)  # относительное движение (работает в играх)
    else:
        ms.move(ix, iy)


def handle(ev):
    t = ev.get('type')
    if t == 'key':
        k = to_key(ev.get('code', ''))
        if k is None:
            return
        (kb.press if ev.get('down') else kb.release)(k)
    elif t == 'mouse':
        b = BUTTONS.get(ev.get('btn'))
        if b is None:
            return
        (ms.press if ev.get('down') else ms.release)(b)
    elif t == 'move':
        rel_move(float(ev.get('dx', 0)), float(ev.get('dy', 0)))
    elif t == 'wheel':
        ms.scroll(0, -int(ev.get('d', 0)))


async def server(ws):
    print('Телефон подключён')
    try:
        async for msg in ws:
            try:
                handle(json.loads(msg))
            except Exception as err:
                print('Ошибка события:', err)
    finally:
        print('Телефон отключён')


async def main(port):
    try:
        ip = socket.gethostbyname(socket.gethostname())
    except OSError:
        ip = '<IP ПК>'
    print(f'Слушаю ws://{ip}:{port}')
    async with websockets.serve(server, '0.0.0.0', port):
        await asyncio.Future()


if __name__ == '__main__':
    asyncio.run(main(int(sys.argv[1]) if len(sys.argv) > 1 else 8765))
