#!/usr/bin/env python3
"""One frame per piece for review: Home, the pill, the Sleeve player, and the three looks.

Everything is drawn by the running app: the feed is whatever it fetches, the player is opened by
the debug tone activity, and the looks are switched on the Looks page the way a person switches
them. Nothing is seeded and nothing is mocked.
"""
import re
import time

from playback_check import adb, screen, tree, wait_label, PKG

MAIN = PKG + '/com.orismusic.client.MainActivity'
TONE = PKG + '/com.orismusic.client.debug.LocalPlaybackCheckActivity'


def frame(name):
    screen(name)
    print('LOOK_FRAME ' + name, flush=True)


def tap_label(label, timeout=15):
    end = time.monotonic() + timeout
    while time.monotonic() < end:
        for n in tree().iter('node'):
            if (n.get('text') or '') == label or (n.get('content-desc') or '') == label:
                x1, y1, x2, y2 = (int(v) for v in re.findall(r'-?\d+', n.get('bounds')))
                adb('shell', 'input', 'tap', str((x1 + x2) // 2), str((y1 + y2) // 2))
                time.sleep(2.0)
                return True
        time.sleep(1)
    raise AssertionError('could not find ' + label)


def back(times=1):
    for _ in range(times):
        adb('shell', 'input', 'keyevent', '4')
        time.sleep(1.2)


def launch():
    adb('shell', 'am', 'force-stop', PKG)
    time.sleep(2)
    adb('shell', 'am', 'start', '-n', MAIN)
    wait_label('Home', seconds=45)
    time.sleep(12)


def looks_page():
    tap_label('Library')
    tap_label('Settings')
    tap_label('Looks')
    time.sleep(2)


def switch_look(name):
    """The Looks page, the named tile, then back out to Home."""
    looks_page()
    # The three looks are pictures of the app, one to a row, so the third one is below the fold.
    for _ in range(3):
        if any((n.get('text') or '') == name for n in tree().iter('node')):
            break
        adb('shell', 'input', 'swipe', '540', '1700', '540', '1100', '400')
        time.sleep(1.5)
    tap_label(name)
    time.sleep(3)
    back(3)
    tap_label('Home')
    time.sleep(6)


launch()
frame('look_home_top')
adb('shell', 'input', 'swipe', '540', '1500', '540', '950', '400')
time.sleep(3)
frame('look_home_scroll')

# The pill, over the feed, with a song actually playing.
adb('shell', 'am', 'start', '-n', TONE)
wait_label('Local audio playing', seconds=30)
adb('shell', 'am', 'start', '-n', MAIN, '-f', '0x04000000')
time.sleep(5)
frame('look_pill')

# The Sleeve player, opened the way a person opens it.
adb('shell', 'input', 'tap', '540', '2050')
time.sleep(4)
frame('look_sleeve')
back()
time.sleep(2)

looks_page()
frame('look_looks_page')
back(3)

switch_look('Material You')
frame('look_materialyou')
switch_look('Liquid Glass')
frame('look_liquidglass')
frame('look_liquidglass_pill')
switch_look('Default')
frame('look_default_again')

print('LOOK_FRAMES_DONE', flush=True)
