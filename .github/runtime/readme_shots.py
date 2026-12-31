#!/usr/bin/env python3
"""The screenshots for the README gallery, from the app as it is.

No seeding, no fixtures, no debug surfaces: the feed, the library, search and settings are
whatever the app shows on a phone with no account. Full resolution screencaps, no scaling and
no crops, so the files are exactly what the phone drew.
"""
import re
import time

from nav_shots import prefs, MAIN
from playback_check import adb, screen, tree, wait_label, PKG

MODE = 'Light'


def set_mode(mode):
    """Stop the app first: a running app flushes its own prefs over the file we write."""
    adb('shell', 'am', 'force-stop', PKG)
    time.sleep(2)
    prefs(mode, 0)
    adb('shell', 'cmd', 'uimode', 'night', 'no' if mode == 'Light' else 'yes')
    time.sleep(1)


def launch(seconds=90):
    adb('shell', 'am', 'start', '-n', MAIN)
    wait_label('Home', seconds=seconds)
    # The shelves fill their covers from the network; a frame taken early shows empty cards.
    time.sleep(10)


def tap_label(label, timeout=12):
    end = time.monotonic() + timeout
    while time.monotonic() < end:
        for n in tree().iter('node'):
            if (n.get('text') or '') == label or (n.get('content-desc') or '') == label:
                x1, y1, x2, y2 = (int(v) for v in re.findall(r'-?\d+', n.get('bounds')))
                adb('shell', 'input', 'tap', str((x1 + x2) // 2), str((y1 + y2) // 2))
                time.sleep(2.2)
                return True
        time.sleep(1)
    raise AssertionError('could not find ' + label)


def edit_field():
    for n in tree().iter('node'):
        if (n.get('class') or '').endswith('EditText'):
            x1, y1, x2, y2 = (int(v) for v in re.findall(r'-?\d+', n.get('bounds')))
            return ((x1 + x2) // 2, (y1 + y2) // 2)
    return None


def shot(name, fn):
    try:
        fn()
        print('README_SHOT ' + name, flush=True)
    except Exception as err:
        print('README_SHOT_FAILED %s %s %s' % (name, type(err).__name__, str(err)[:140]), flush=True)


def home():
    launch()
    screen('readme_home_' + MODE.lower())


def library():
    launch()
    tap_label('Library')
    tap_label('Playlists')
    screen('readme_library_playlists_' + MODE.lower())


def search():
    launch()
    tap_label('Search')
    time.sleep(2)
    spot = edit_field()
    assert spot is not None, 'no search field'
    adb('shell', 'input', 'tap', str(spot[0]), str(spot[1]))
    time.sleep(1)
    # A space has to travel as %s through adb shell input text.
    adb('shell', 'input', 'text', 'the%sweeknd')
    time.sleep(2)
    adb('shell', 'input', 'keyevent', '66')
    time.sleep(8)
    screen('readme_search_' + MODE.lower() + '_typing')
    # Back closes the keyboard first and leaves the page where it is, so the results fill the frame.
    adb('shell', 'input', 'keyevent', '4')
    time.sleep(2)
    screen('readme_search_' + MODE.lower())


def settings():
    launch()
    tap_label('Library')
    tap_label('Settings')
    screen('readme_settings_' + MODE.lower())


for MODE in ('Light', 'Dark'):
    set_mode(MODE)
    if MODE == 'Light':
        shot('home_light', home)
    else:
        shot('home_dark', home)
        shot('library_playlists_dark', library)
        shot('search_dark', search)
        shot('settings_dark', settings)

print('README_SHOTS_DONE', flush=True)
