#!/usr/bin/env python3
"""Frames of the brutalist pages, so the layout is judged on the pixels and not on a description.

The brutalist look is a whole-app language, not a player skin, so its screens can only be shot by
driving the real app: home, then a song, then the player. Every frame lands in runtime-evidence and
the workflow publishes it to the frames branch.
"""
import os
import time

from nav_shots import put
from playback_check import adb, PKG, tree, wait_label

MAIN = PKG + '/com.orismusic.client.MainActivity'
EVIDENCE = 'runtime-evidence'


def write_appearance(brutalist):
    head = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map>"
    put('appearance', head
        + '<string name="theme">Light</string>'
        + '<boolean name="dynamic" value="false" />'
        + '<boolean name="adaptive" value="false" />'
        + '<string name="mode">Solid</string>'
        + '<string name="accent">Amber</string>'
        + '<boolean name="artwork_color" value="false" />'
        + '<boolean name="brutalist" value="' + ('true' if brutalist else 'false') + '" /></map>')


def tap_text(label, seconds=20):
    import re
    for _ in range(seconds):
        for node in tree().iter('node'):
            text = (node.get('text') or '').strip()
            desc = (node.get('content-desc') or '').strip()
            if text == label or desc == label:
                x1, y1, x2, y2 = (int(v) for v in re.findall(r'-?\d+', node.get('bounds')))
                adb('shell', 'input', 'tap', str((x1 + x2) // 2), str((y1 + y2) // 2))
                return True
        time.sleep(1)
    return False


def shot(name):
    os.makedirs(EVIDENCE, exist_ok=True)
    adb('shell', 'screencap', '-p', '/sdcard/oris-frame.png')
    adb('pull', '/sdcard/oris-frame.png', os.path.join(EVIDENCE, name + '.png'))
    print('shot ' + name, flush=True)


def screen_size():
    import re
    out = adb('shell', 'wm', 'size')
    if isinstance(out, bytes):
        out = out.decode('utf-8', 'replace')
    match = re.search(r'(\d+)x(\d+)', out or '')
    return (int(match.group(1)), int(match.group(2))) if match else (1080, 2400)


def main():
    write_appearance(brutalist=True)
    adb('shell', 'am', 'force-stop', PKG)
    adb('shell', 'am', 'start', '-n', MAIN)
    wait_label('ORIS', seconds=90)
    time.sleep(3)
    shot('brutalist_home')

    # A song, so the player has something playing. The first row of the songs page.
    if tap_text('01'):
        time.sleep(3)
    w, h = screen_size()
    adb('shell', 'input', 'tap', str(w // 2), str(int(h * 0.35)))
    time.sleep(4)
    shot('brutalist_detail')
    adb('shell', 'input', 'keyevent', '4')
    time.sleep(3)

    opened = False
    for dy in (548, 500, 600, 640):
        adb('shell', 'input', 'tap', str(w // 2), str(h - dy))
        # The band answers a tap with an open that takes a moment; poll instead of guessing.
        for _ in range(8):
            time.sleep(1)
            for node in tree().iter('node'):
                words = ((node.get('text') or '') + ' ' + (node.get('content-desc') or '')).upper()
                if 'NOW PLAYING' in words:
                    opened = True
                    break
            if opened:
                break
        if opened:
            break
    if opened:
        time.sleep(2)
        shot('brutalist_player')
        # The words are the page this pass is about: the foot row opens them, and the frame is
        # taken once the line being sung has had time to settle onto the page.
        if tap_text('LYRICS', seconds=8):
            time.sleep(4)
            shot('brutalist_words')
            adb('shell', 'input', 'keyevent', '4')
            time.sleep(2)
    else:
        print('player did not open', flush=True)

    write_appearance(brutalist=False)


main()
