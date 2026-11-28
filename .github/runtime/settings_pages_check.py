#!/usr/bin/env python3
"""Every Settings sub-page, top and scrolled to the end, on the real app. Layout evidence
only: a page that cannot be reached is printed as SETTINGS MISS and fails the check."""
import time

from playback_check import adb, wait_label, screen, tap, back, PKG

MAIN = PKG + '/com.orismusic.client.MainActivity'
PAGES = ['Appearance', 'Navigation', 'Player', 'Home', 'Playback', 'Lyrics']

adb('shell', 'am', 'force-stop', PKG)
adb('shell', 'am', 'start', '-n', MAIN)
wait_label('Library', seconds=60, pkg=PKG)
time.sleep(3)
tap('Library', pkg=PKG)
tap('Settings', bottom=False, pkg=PKG)
wait_label('Appearance', pkg=PKG)
screen('settings_root')
missed = []
for page in PAGES:
    try:
        tap(page, pkg=PKG)
        time.sleep(1.5)
        screen('settings_%s_top' % page.lower())
        for _ in range(4):
            adb('shell', 'input', 'swipe', '540', '1800', '540', '600', '300')
            time.sleep(0.4)
        time.sleep(1)
        screen('settings_%s_end' % page.lower())
        print('SETTINGS OK ' + page, flush=True)
    except Exception as e:
        missed.append(page)
        print('SETTINGS MISS %s: %s' % (page, type(e).__name__), flush=True)
    back()
    time.sleep(1)
    try:
        wait_label('Appearance', seconds=10, pkg=PKG)
    except AssertionError:
        back()
assert not missed, 'unreachable settings pages: ' + ', '.join(missed)
print('PASS: settings sub-pages captured', flush=True)
