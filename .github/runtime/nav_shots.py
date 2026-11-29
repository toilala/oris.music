#!/usr/bin/env python3
"""Home and nav captures with the mini player showing: rest, scrolled, back up, tab switches."""
import subprocess
import time
from playback_check import adb, wait_label, screen, tap, PKG

MAIN = PKG + '/com.orismusic.client.MainActivity'
TONE = PKG + '/com.orismusic.client.debug.LocalPlaybackCheckActivity'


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


dark = ("<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map>"
        '<string name="theme">Dark</string></map>')
adb('shell', 'am', 'force-stop', PKG)
subprocess.run(['adb', 'shell', f"run-as {PKG} sh -c 'mkdir -p shared_prefs && cat > shared_prefs/appearance.xml'"],
               input=dark.encode(), check=True)
adb('shell', 'am', 'start', '-n', MAIN)
wait_label('Home', seconds=60)
wait_feed()
time.sleep(3)
screen('nav_idle')
adb('shell', 'am', 'start', '-n', TONE)
wait_label('Local audio playing', seconds=30)
adb('shell', 'am', 'start', '-n', MAIN, '-f', '0x04000000')
time.sleep(4)
rec = subprocess.Popen(['adb', 'shell', 'screenrecord', '--time-limit', '24', '/sdcard/nav.mp4'],
                       stdout=subprocess.PIPE, stderr=subprocess.PIPE)
time.sleep(1.5)
screen('nav_rest')
time.sleep(1)
adb('shell', 'input', 'swipe', '540', '1800', '540', '700', '900')
time.sleep(1.5)
screen('nav_scrolled')
adb('shell', 'input', 'swipe', '540', '700', '540', '1800', '900')
time.sleep(1.5)
screen('nav_back_up')
tap('Search')
time.sleep(2)
screen('nav_search')
tap('Library')
time.sleep(2)
screen('nav_library')
tap('Home')
time.sleep(2)
screen('nav_home_again')
rec.communicate(timeout=60)
adb('pull', '/sdcard/nav.mp4', 'runtime-evidence/nav.mp4')
