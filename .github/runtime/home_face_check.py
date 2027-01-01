#!/usr/bin/env python3
"""Home after the shortcut band came off, the quick pick's more key, and the default player face.

Nothing is seeded: the feed is whatever the app fetches, and the player is opened by the debug tone
activity so a real face draws with real controls.

Nothing here imports nav_shots: that module runs its whole screenshot battery at import time, which
is what took the two runs before this one down before a single frame was written.
"""
import time

from playback_check import adb, screen, wait_label, PKG

MAIN = PKG + '/com.orismusic.client.MainActivity'
TONE = PKG + '/com.orismusic.client.debug.LocalPlaybackCheckActivity'


def frame(name):
    screen(name)
    print('HOME_FACE_SHOT ' + name, flush=True)


def launch(attempts=3):
    for i in range(attempts):
        adb('shell', 'am', 'force-stop', PKG)
        time.sleep(2)
        adb('shell', 'am', 'start', '-n', MAIN)
        try:
            wait_label('Home', seconds=45)
            return
        except AssertionError:
            if i == attempts - 1:
                raise


launch()
time.sleep(14)
frame('home_tidy_top')

adb('shell', 'input', 'swipe', '540', '1500', '540', '950', '400')
time.sleep(3)
frame('home_tidy_picks')

try:
    adb('shell', 'am', 'start', '-n', TONE)
    wait_label('Local audio playing', seconds=30)
    adb('shell', 'am', 'start', '-n', MAIN, '-f', '0x04000000')
    time.sleep(5)
    # The intent does not always raise the player over a running Home: the mini player is the
    # surface that is definitely there, so open it the way a person does.
    adb('shell', 'input', 'tap', '540', '1995')
    time.sleep(4)
    frame('face_oris')
except Exception as err:
    print('HOME_FACE_FAILED player %s %s' % (type(err).__name__, str(err)[:160]), flush=True)

print('HOME_FACE_DONE', flush=True)
