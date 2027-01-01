#!/usr/bin/env python3
"""Home after the shortcut band came off, the quick pick's more key, and the default player face.

Nothing is seeded: the feed is whatever the app fetches, and the player is opened by the debug
tone activity so a real face draws with real controls. The feed's own shelf labels are not waited
on: on a cold emulator they arrive late, and a check that waits for them fails for a reason that
has nothing to do with what it is checking.
"""
import time

from nav_shots import launch_home, launch_playing, crashcheck
from playback_check import adb, screen, wait_label


def frame(name):
    try:
        screen(name)
        print('HOME_FACE_SHOT ' + name, flush=True)
    except Exception as err:
        print('HOME_FACE_FAILED %s %s %s' % (name, type(err).__name__, str(err)[:160]), flush=True)


launch_home()
time.sleep(14)
frame('home_tidy_top')

adb('shell', 'input', 'swipe', '540', '1500', '540', '950', '400')
time.sleep(3)
frame('home_tidy_picks')

try:
    launch_playing()
    time.sleep(6)
    frame('face_oris')
    adb('shell', 'input', 'tap', '540', '2280')
    time.sleep(3)
    frame('face_oris_tray')
except Exception as err:
    print('HOME_FACE_FAILED player %s %s' % (type(err).__name__, str(err)[:160]), flush=True)

crashcheck('homeface')
print('HOME_FACE_DONE', flush=True)
