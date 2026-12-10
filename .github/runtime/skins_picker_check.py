#!/usr/bin/env python3
"""The player style picker itself: one frame per live face preview, the Edit sheet, and
the Set/In use state. Drives the real settings UI; no playback, no network."""
import glob
import re
import time
from playback_check import adb, screen, tap, wait_label, tree, PKG

MAIN = PKG + '/com.orismusic.client.MainActivity'
LABELS = ('Oris', 'Label', 'Poster')


def visible_skins():
    return sorted({t for n in tree().iter('node')
                   for t in [(n.get('text') or '')] if t in LABELS})


adb('wait-for-device')
adb('shell', 'input', 'keyevent', '82')
adb('install', '-r', glob.glob('app/build/outputs/apk/foss/debug/*.apk')[0])

adb('shell', 'am', 'force-stop', PKG)
adb('shell', 'am', 'start', '-n', MAIN)
wait_label('Home', seconds=60)
time.sleep(2)

tap('Library')
time.sleep(1.5)
tap('Settings', bottom=False, pkg=PKG)
wait_label('Search settings', pkg=PKG)
time.sleep(1)
print('SETTINGS_HOME ' + repr([t for t in (n.get('text') or n.get('content-desc') for n in tree().iter('node')) if t][:12]), flush=True)
tap('Player', pkg=PKG)
wait_label('Player style', pkg=PKG)
time.sleep(1.5)
screen('skins_settings_player')

tap('Player style', pkg=PKG)
wait_label('Edit', pkg=PKG)
time.sleep(2)
print('SKINS_PICKER_PAGE ' + repr(visible_skins()), flush=True)
screen('skins_picker_page1')

for n, name in ((2, 'skins_picker_page2'), (3, 'skins_picker_page3')):
    adb('shell', 'input', 'swipe', '900', '1000', '140', '1000', '260')
    time.sleep(2)
    print('SKINS_PICKER_PAGE%d %r' % (n, visible_skins()), flush=True)
    screen(name)

tap('Edit', pkg=PKG)
time.sleep(2)
screen('skins_edit_sheet')
for _ in range(2):
    adb('shell', 'input', 'swipe', '540', '1700', '540', '800', '300')
    time.sleep(0.6)
screen('skins_edit_sheet_rows')

# close the sheet, then show the chooser's Set affordance and that it applies
adb('shell', 'input', 'keyevent', '4')
time.sleep(1.5)
screen('skins_chooser_set')
nodes = [n for n in tree().iter('node') if (n.get('text') or '') in ('Set', 'In use')]
print('SKINS_SET_STATE ' + repr([(n.get('text'), n.get('bounds')) for n in nodes]), flush=True)
if any((n.get('text') or '') == 'Set' for n in nodes):
    tap('Set', pkg=PKG)
    time.sleep(1.5)
    screen('skins_after_set')
    print('SKINS_SET_TAPPED ' + repr(visible_skins()), flush=True)

adb('shell', 'am', 'force-stop', PKG)
print('SKINS_PICKER_OK', flush=True)
