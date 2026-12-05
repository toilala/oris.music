#!/usr/bin/env python3
"""One player frame per background style from a local fixture track. No playback assertions."""
import glob
import time
from nav_shots import *

adb('wait-for-device')
adb('shell', 'input', 'keyevent', '82')
adb('install', '-r', glob.glob('app/build/outputs/apk/foss/debug/*.apk')[0])
prefs('Dark', 0)
put('appearance', "<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map><string name=\"theme\">Dark</string><boolean name=\"hide_status\" value=\"true\" /></map>")
head = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map>"
put('player_look', head + '<string name="background_style">Gradient</string><string name="skin">Label</string></map>')
adb('shell', 'am', 'force-stop', PKG)
seed_library()
try:
    launch_fixtures()
    tap_mini_player('Runtime local tone')
    time.sleep(9)
    screen('vinyl_lyrics')
    import re
    m = re.search(rb'(\d+)x(\d+)', adb('shell', 'wm', 'size'))
    w, h = (int(m.group(1)), int(m.group(2))) if m else (1080, 1920)
    adb('shell', 'input', 'swipe', str(w // 2), str(int(h * 0.45)), str(w // 2), str(int(h * 0.75)), '120')
    time.sleep(2.5)
    screen('after_swipe_down')
except Exception as err:
    print('VINYL_STEP_FAILED', err, flush=True)
    for line in adb('logcat', '-d', '-t', '4000').decode(errors='replace').splitlines():
        if any(k in line for k in ('FATAL', 'Process: toilala', 'toilala.oris', 'AndroidRuntime: Caused', 'Exception')):
            print('VINYL_LOG', line[:240], flush=True)
variants = {
    'vinyl_big_leftarm': '<string name="size">Large</string><string name="arm_side">Left</string><string name="arm_length">Long</string><string name="ring_width">Thick</string>',
    'vinyl_small_bare': '<string name="size">Small</string><string name="height">Low</string><boolean name="arm" value="false" /><boolean name="ring" value="false" /><string name="controls_side">Left</string><string name="lyrics_pos">High</string>',
}
for name, body in variants.items():
    put('vinyl_look', head + body + '</map>')
    put('player_look', head + '<string name="background_style">Gradient</string><string name="skin">Label</string></map>')
    adb('shell', 'am', 'force-stop', PKG)
    seed_library()
    launch_fixtures()
    tap_mini_player('Runtime local tone')
    time.sleep(6)
    screen(name)
adb('shell', 'run-as', PKG, 'rm', '-f', 'shared_prefs/vinyl_look.xml')
adb('shell', 'am', 'force-stop', PKG)
for mode in ['Gradient', 'Blur', 'Solid']:
    put('player_look', head + f'<string name="background_style">{mode}</string></map>')
    adb('shell', 'am', 'force-stop', PKG)
    seed_library()
    launch_fixtures()
    tap_mini_player('Runtime local tone')
    time.sleep(3.5)
    screen('static_player_' + mode.lower())
put('player_look', head + '<string name="background_style">Gradient</string></map>')
adb('shell', 'am', 'force-stop', PKG)
seed_library()
for attempt in range(2):
    try:
        launch_fixtures('--ez', 'brightcover', 'true')
        break
    except AssertionError:
        if attempt == 1:
            raise
        # A slow emulator can ANR the service start; dismiss the dialog and retry once.
        adb('shell', 'input', 'keyevent', 'KEYCODE_BACK')
        time.sleep(2)
tap_mini_player('Runtime local tone')
time.sleep(3.5)
screen('static_player_bright')
adb('shell', 'am', 'force-stop', PKG)
print('PLAYER_BG_OK', flush=True)
