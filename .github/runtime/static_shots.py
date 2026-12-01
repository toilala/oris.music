#!/usr/bin/env python3
"""Static Home, player and lyrics frames from a local fixture track. No playback assertions."""
import glob
import time
from nav_shots import *

adb('wait-for-device')
adb('shell', 'input', 'keyevent', '82')
adb('install', '-r', glob.glob('app/build/outputs/apk/foss/debug/*.apk')[0])
prefs('Dark', 0)
# Hide the status bar for the whole run: page headers must keep their top clearance anyway.
put('appearance', "<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map><string name=\"theme\">Dark</string><boolean name=\"hide_status\" value=\"true\" /></map>")
adb('shell', 'am', 'force-stop', PKG)
seed_library()
launch_fixtures()
screen('static_home')
tap_mini_player('Runtime local tone')
time.sleep(3.5)
screen('static_player')
# Like flight: tap the player's like button, catch the heart mid-arc toward screen centre.
adb('shell', 'input', 'tap', '844', '1379')
time.sleep(0.25)
screen('static_likeburst')
adb('shell', 'input', 'tap', '540', '2200')
time.sleep(0.25)
screen('static_lyrics_morph')
time.sleep(2.25)
screen('static_lyrics')
# Land inside the fixture's instrumental gap (about 26.5s to 34s into the tone) for the dots row.
time.sleep(4)
screen('static_lyrics_gap')
adb('shell', 'input', 'tap', '180', '215')
time.sleep(1.5)
adb('shell', 'input', 'swipe', '540', '2280', '540', '2080', '300')
time.sleep(1.5)
adb('shell', 'input', 'tap', '540', '2250')
time.sleep(2.5)
screen('static_queue')

# Player against a dark cover: the hero fade must read soft on dark art too.
adb('shell', 'am', 'force-stop', PKG)
adb('shell', 'am', 'start', '-n', TONE, '--ez', 'fixtures', 'true', '--ez', 'darkcover', 'true')
wait_label('Local audio playing', seconds=30)
adb('shell', 'am', 'start', '-n', MAIN, '-f', '0x04000000')
time.sleep(4)
tap_mini_player('Runtime local tone')
time.sleep(3.5)
screen('static_player_dark')
