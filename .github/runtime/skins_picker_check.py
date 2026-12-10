#!/usr/bin/env python3
"""The player style picker itself: one frame per live face preview, the Edit sheet for each
face, and the Set/In use state. Drives the real settings UI; no playback, no network."""
import glob
import time
from playback_check import adb, screen_small, tap, wait_label, tree, PKG

MAIN = PKG + '/com.orismusic.client.MainActivity'
LABELS = ('Oris', 'Label', 'Poster')


def visible_skins():
    return sorted({t for n in tree().iter('node')
                   for t in [(n.get('text') or '')] if t in LABELS})


def dismiss_sheet():
    """The sheet's own scrim takes a tap: back would fall through to the settings page."""
    adb('shell', 'input', 'tap', '360', '110')
    time.sleep(1.5)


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
tap('Player', pkg=PKG)
wait_label('Player style', pkg=PKG)
time.sleep(1.5)
screen_small('skins_settings_player')

tap('Player style', pkg=PKG)
wait_label('Edit', pkg=PKG)
time.sleep(2)
print('SKINS_PICKER_PAGE1 ' + repr(visible_skins()), flush=True)
screen_small('skins_picker_page1')

tap('Edit', pkg=PKG)
time.sleep(2)
screen_small('skins_edit_page1')
dismiss_sheet()

for n, name, sheet in ((2, 'skins_picker_page2', 'skins_edit_page2'),
                       (3, 'skins_picker_page3', 'skins_edit_page3')):
    adb('shell', 'input', 'swipe', '900', '1000', '140', '1000', '260')
    time.sleep(2)
    print('SKINS_PICKER_PAGE%d %r' % (n, visible_skins()), flush=True)
    screen_small(name)
    tap('Edit', pkg=PKG)
    time.sleep(2)
    screen_small(sheet)
    dismiss_sheet()

# the chooser again, with the Set affordance and the current face's own state
print('SKINS_SET_STATE ' + repr([(n.get('text'), n.get('bounds')) for n in tree().iter('node')
                                 if (n.get('text') or '') in ('Set', 'In use')]), flush=True)
screen_small('skins_chooser_set')

adb('shell', 'am', 'force-stop', PKG)
print('SKINS_PICKER_OK', flush=True)
