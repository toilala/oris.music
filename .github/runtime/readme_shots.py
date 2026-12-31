#!/usr/bin/env python3
"""The screenshots for the README gallery, from the app as it is.

No seeding, no fixtures, no debug surfaces: the feed, search and settings are whatever the app
shows on a phone with no account. Full resolution screencaps, no scaling and no crops, so the
files are exactly what the phone drew.

The theme is switched on the app's own Theme & colors page. Writing the appearance preference
file before launch did not take, and the page is the surface a person actually uses.
"""
import re
import time

from nav_shots import MAIN
from playback_check import adb, screen, tree, wait_label, PKG


def launch(seconds=90):
    adb('shell', 'am', 'force-stop', PKG)
    time.sleep(2)
    adb('shell', 'am', 'start', '-n', MAIN)
    wait_label('Home', seconds=seconds)
    # The shelves fill their covers from the network; a frame taken early shows empty cards.
    time.sleep(10)


def tap_label(label, timeout=15):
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


def pref_dump():
    try:
        return adb('shell', 'run-as', PKG, 'cat', 'shared_prefs/appearance.xml').decode('utf-8', 'replace').strip()
    except Exception as err:
        return 'unreadable %s' % err


def set_theme(label):
    """Switch the app's own theme, then come back out to the Library tab."""
    launch()
    tap_label('Library')
    tap_label('Settings')
    tap_label('Theme & colors')
    tap_label(label)
    time.sleep(2)
    print('README_PREF ' + pref_dump(), flush=True)
    for _ in range(3):
        adb('shell', 'input', 'keyevent', '4')
        time.sleep(1.2)


def shot(name, fn):
    try:
        fn()
        print('README_SHOT ' + name, flush=True)
    except Exception as err:
        print('README_SHOT_FAILED %s %s %s' % (name, type(err).__name__, str(err)[:140]), flush=True)


def home(name):
    def go():
        tap_label('Home')
        time.sleep(6)
        screen(name)
    return go


def search():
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
    screen('readme_search_dark')


def settings():
    tap_label('Library')
    tap_label('Settings')
    time.sleep(1)
    screen('readme_settings_dark')


shot('theme_light', lambda: set_theme('Light'))
shot('home_light', home('readme_home_light'))
shot('theme_dark', lambda: set_theme('Dark'))
shot('home_dark', home('readme_home_dark'))
shot('search_dark', search)
shot('settings_dark', settings)

print('README_SHOTS_DONE', flush=True)
