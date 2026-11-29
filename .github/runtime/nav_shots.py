#!/usr/bin/env python3
"""Home, Search and Library composition, and the player open and close at two animation speeds."""
import os
import subprocess
import time
from playback_check import adb, wait_label, screen, tap, PKG, emit_image, ensure_ffmpeg, tap_mini_player

MAIN = PKG + '/com.orismusic.client.MainActivity'
TONE = PKG + '/com.orismusic.client.debug.LocalPlaybackCheckActivity'
OUT = 'runtime-evidence'


def wait_feed(seconds=60):
    end = time.monotonic() + seconds
    while time.monotonic() < end:
        for label in ('Quick picks', 'Continue listening', 'Picked for you'):
            try:
                return wait_label(label, seconds=3)
            except AssertionError:
                pass
    screen('nav_nofeed')
    raise AssertionError('Home feed never showed')


def put(name, xml):
    subprocess.run(['adb', 'shell', f"run-as {PKG} sh -c 'mkdir -p shared_prefs && cat > shared_prefs/{name}.xml'"],
                   input=xml.encode(), check=True)


def prefs(theme, mode):
    head = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map>"
    put('appearance', head + f'<string name="theme">{theme}</string></map>')
    put('navigation', head + f'<int name="glass_debug" value="{mode}" /></map>')


def launch_playing():
    adb('shell', 'am', 'force-stop', PKG)
    adb('shell', 'am', 'start', '-n', MAIN)
    wait_label('Home', seconds=60)
    wait_feed()
    adb('shell', 'am', 'start', '-n', TONE)
    wait_label('Local audio playing', seconds=30)
    adb('shell', 'am', 'start', '-n', MAIN, '-f', '0x04000000')
    time.sleep(4)


def movie(name, src):
    if not ensure_ffmpeg():
        print('MOVIE SKIPPED ' + name, flush=True)
        return
    small = f'{OUT}/{name}_small.mp4'
    subprocess.run(['ffmpeg', '-y', '-v', 'error', '-i', src, '-vf', 'scale=360:-2,fps=12', '-c:v', 'libx264',
                    '-crf', '33', '-preset', 'veryfast', '-an', '-pix_fmt', 'yuv420p', small], check=True)
    print('MOVIE ' + name + ' bytes=' + str(os.path.getsize(small)), flush=True)
    emit_image(name, open(small, 'rb').read())


def mpref(speed, feel, swipes):
    head = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map>"
    put('motion', head + f'<string name="speed">{speed}</string><string name="player_feel">{feel}</string>'
        f'<boolean name="mini_gestures" value="{"true" if swipes else "false"}" /></map>')


def shots(theme, tag):
    prefs(theme, 0)
    launch_playing()
    screen(f'nav_h_{tag}_top')
    adb('shell', 'input', 'swipe', '540', '1800', '540', '1000', '500')
    time.sleep(1.5)
    screen(f'nav_h_{tag}_mid')
    tap('Search')
    time.sleep(2.5)
    screen(f'nav_h_{tag}_search')
    tap('Library')
    time.sleep(2.5)
    screen(f'nav_h_{tag}_library')


shots('Light', 'light')
shots('Dark', 'dark')

# Player open and close at two speeds, recorded: the tap time is printed so the open can be timed.
prefs('Light', 0)
for speed in ('Snappy', 'Relaxed'):
    mpref(speed, 'Smooth', True)
    launch_playing()
    rec = subprocess.Popen(['adb', 'shell', 'screenrecord', '--time-limit', '9', '/sdcard/open.mp4'],
                           stdout=subprocess.PIPE, stderr=subprocess.PIPE)
    t0 = time.monotonic()
    time.sleep(2)
    print(f'NAV_TIMELINE {speed} tap mini at t={time.monotonic() - t0:.2f}s', flush=True)
    tap_mini_player('Runtime local tone')
    time.sleep(3)
    print(f'NAV_TIMELINE {speed} back at t={time.monotonic() - t0:.2f}s', flush=True)
    adb('shell', 'input', 'keyevent', 'KEYCODE_BACK')
    rec.communicate(timeout=60)
    time.sleep(2)
    adb('pull', '/sdcard/open.mp4', f'{OUT}/open_{speed.lower()}.mp4')
    movie(f'nav_rec_{speed.lower()}', f'{OUT}/open_{speed.lower()}.mp4')
