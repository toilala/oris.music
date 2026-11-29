#!/usr/bin/env python3
"""Glass diagnostic and recorded motion for the floating nav and mini player."""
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


# Diagnostic on the same busy backdrop: normal, blur only, sharp copy only.
for theme, tag in (('Light', 'light'),):
    for mode, label in ((0, 'normal'), (1, 'blur_only'), (2, 'sharp_copy')):
        if theme == 'Dark' and mode == 1:
            continue
        prefs(theme, mode)
        launch_playing()
        adb('shell', 'input', 'swipe', '540', '1800', '540', '1250', '700')
        time.sleep(1.5)
        screen(f'nav_g_{tag}_{label}')

# Recorded motion, normal glass, dark: scroll down and up, tab switches, then open the player.
prefs('Dark', 0)
launch_playing()
t0 = time.monotonic()
rec = subprocess.Popen(['adb', 'shell', 'screenrecord', '--time-limit', '75', '/sdcard/nav.mp4'],
                       stdout=subprocess.PIPE, stderr=subprocess.PIPE)


def mark(what):
    print(f'NAV_TIMELINE t={time.monotonic() - t0:.1f}s {what}', flush=True)


time.sleep(1.5)
mark('scroll down')
adb('shell', 'input', 'swipe', '540', '1800', '540', '700', '900')
time.sleep(1.5)
mark('scroll up')
adb('shell', 'input', 'swipe', '540', '700', '540', '1800', '900')
time.sleep(1.5)
mark('tap Search')
tap('Search')
time.sleep(2)
mark('tap Library')
tap('Library')
time.sleep(2)
mark('tap Home')
tap('Home')
time.sleep(2)
mark('tap mini player (open)')
tap_mini_player('Runtime local tone')
time.sleep(3)
mark('back (close)')
adb('shell', 'input', 'keyevent', 'KEYCODE_BACK')
time.sleep(3)
mark('end')
rec.communicate(timeout=120)
time.sleep(3)
adb('pull', '/sdcard/nav.mp4', f'{OUT}/nav.mp4')
movie('nav_movie', f'{OUT}/nav.mp4')
