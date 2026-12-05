#!/usr/bin/env python3
"""Home with the daily-mixes shelf seeded: top and scrolled frames, light and dark. Evidence only."""
import glob
from nav_shots import *

adb('wait-for-device')
adb('shell', 'input', 'keyevent', '82')
adb('install', '-r', glob.glob('app/build/outputs/apk/foss/debug/*.apk')[0])


def run(theme, tag):
    prefs(theme, 0)
    adb('shell', 'am', 'force-stop', PKG)
    seed_library()
    seed_mixes()
    launch_playing()
    try:
        wait_label('Made for you', seconds=25)
        print('MIXES OK ' + tag, flush=True)
    except AssertionError:
        print('MIXES MISS ' + tag + ': shelf never showed', flush=True)
    screen(f'mix_h_{tag}_top')
    adb('shell', 'input', 'swipe', '540', '1500', '540', '1250', '1500')
    time.sleep(2)
    screen(f'mix_h_{tag}_scroll1')
    crashcheck(tag)


run('Light', 'light')
run('Dark', 'dark')
