#!/usr/bin/env python3
"""Dock composition in light and dark, and the motion settings page."""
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


def shots(theme, tag):
    prefs(theme, 0)
    launch_playing()
    screen(f'nav_c_{tag}_home')
    for _ in range(9):
        adb('shell', 'input', 'swipe', '540', '1900', '540', '700', '350')
    time.sleep(1.5)
    screen(f'nav_c_{tag}_home_end')
    tap('Search')
    time.sleep(2.5)
    screen(f'nav_c_{tag}_search')
    tap('Library')
    time.sleep(2.5)
    screen(f'nav_c_{tag}_library')


shots('Light', 'light')
shots('Dark', 'dark')

# Motion settings page, light: closed, then the preview card opened.
prefs('Light', 0)
launch_playing()
tap('Library')
time.sleep(2)
try:
    tap('Settings')
    time.sleep(2)
    screen('nav_c_settings')
    tap('Motion')
    time.sleep(2)
    screen('nav_c_motion_closed')
    adb('shell', 'input', 'tap', '540', '700')
    time.sleep(2)
    screen('nav_c_motion_open')
except Exception as e:
    print('MOTION_PAGE_FAIL ' + repr(e), flush=True)
    screen('nav_c_motion_fail')
