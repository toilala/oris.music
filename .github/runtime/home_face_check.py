#!/usr/bin/env python3
"""Home after the shortcut band came off, the quick pick's more key, and the default player face.

Nothing is seeded: the feed is whatever the app fetches, and the player is opened by the debug
tone activity so a real face draws with real controls.
"""
import time

from nav_shots import launch_home, wait_feed, launch_playing, crashcheck
from playback_check import adb, screen

launch_home()
wait_feed()
time.sleep(9)
screen('home_tidy_top')

adb('shell', 'input', 'swipe', '540', '1500', '540', '950', '400')
time.sleep(2.5)
screen('home_tidy_picks')

launch_playing()
time.sleep(5)
screen('face_oris')
crashcheck('homeface')
print('HOME_FACE_DONE', flush=True)
