#!/usr/bin/env python3
"""Frames of the mini player pill and of the morph into the player.

The parent judges the animation, so a resting pill is not enough: this taps the pill and grabs
frames as fast as adb allows, which is the only way to see the state between the bar and the page.
"""
import os
import subprocess
import time

from nav_shots import put
from playback_check import adb, PKG, tree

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


def wait_home(seconds=90):
    """The masthead is ORIS on paper and Oris in the default look, so match either."""
    for _ in range(seconds):
        for node in tree().iter('node'):
            text = ((node.get('text') or '') + ' ' + (node.get('content-desc') or '')).upper()
            if 'ORIS' in text:
                return True
        time.sleep(1)
    return False


def shot(name):
    os.makedirs(EVIDENCE, exist_ok=True)
    adb('shell', 'screencap', '-p', '/sdcard/oris-frame.png')
    adb('pull', '/sdcard/oris-frame.png', os.path.join(EVIDENCE, name + '.png'))
    print('shot ' + name, flush=True)


def bounds(node):
    import re
    return tuple(int(v) for v in re.findall(r'-?\d+', node.get('bounds')))


def pill_centre():
    """The largest clickable node in the bottom third that carries the song's own text."""
    best, best_area = None, 0
    for node in tree().iter('node'):
        if node.get('clickable') != 'true':
            continue
        desc = ((node.get('text') or '') + ' ' + (node.get('content-desc') or '')).upper()
        if not desc.strip():
            continue
        x1, y1, x2, y2 = bounds(node)
        if y1 < 1700:
            continue
        area = (x2 - x1) * (y2 - y1)
        if area > best_area:
            best_area, best = area, ((x1 + x2) // 2, (y1 + y2) // 2)
    return best


def tap(x, y):
    adb('shell', 'input', 'tap', str(x), str(y))


def morph_frames(prefix):
    """Tap the pill, then grab frames as fast as adb will answer."""
    centre = pill_centre()
    if centre is None:
        print('no pill found', flush=True)
        return False
    shot(prefix + '_collapsed')
    tap(*centre)
    for i in range(1, 4):
        shot(prefix + '_morph_' + str(i))
    # Settle, then the page the pill expands into.
    time.sleep(3)
    shot(prefix + '_player')
    adb('shell', 'input', 'keyevent', '4')
    time.sleep(2)
    return True


def main():
    for brutalist, prefix in ((False, 'pill'), (True, 'pill_brutalist')):
        write_appearance(brutalist)
        adb('shell', 'am', 'force-stop', PKG)
        adb('shell', 'am', 'start', '-n', MAIN, '--el', 'fake_position_ms', '9000')
        if not wait_home(90):
            print('home never showed', flush=True)
        time.sleep(4)
        morph_frames(prefix)
    write_appearance(brutalist=False)


main()
