#!/usr/bin/env python3
"""The Expressive style's own frames: the bar on Home, and the settings that draw it.

Everything is drawn by the running app. The style is switched on the customization screen the way
a person switches it - the Surface style row, the style's name, then Apply - so the bar in the
last frames is the one the app then wears, not a preview standing in for it.
"""
import re
import time

from playback_check import adb, screen, tree, wait_label, PKG

MAIN = PKG + '/com.orismusic.client.MainActivity'


def frame(name):
    screen(name)
    print('LOOK_FRAME ' + name, flush=True)


def tap_label(label, timeout=15):
    end = time.monotonic() + timeout
    while time.monotonic() < end:
        for n in tree().iter('node'):
            if (n.get('text') or '') == label or (n.get('content-desc') or '') == label:
                x1, y1, x2, y2 = (int(v) for v in re.findall(r'-?\d+', n.get('bounds')))
                adb('shell', 'input', 'tap', str((x1 + x2) // 2), str((y1 + y2) // 2))
                time.sleep(2.0)
                return True
        time.sleep(1)
    raise AssertionError('could not find ' + label)


def on_screen(label, lo=220, hi=2150):
    """The label's own centre, when it is actually inside the screen rather than below the fold."""
    for n in tree().iter('node'):
        if (n.get('text') or '') == label or (n.get('content-desc') or '') == label:
            x1, y1, x2, y2 = (int(v) for v in re.findall(r'-?\d+', n.get('bounds')))
            cy = (y1 + y2) // 2
            if lo <= cy <= hi:
                return ((x1 + x2) // 2, cy)
    return None


def back(times=1):
    for _ in range(times):
        adb('shell', 'input', 'keyevent', '4')
        time.sleep(1.2)


def launch():
    adb('shell', 'am', 'force-stop', PKG)
    time.sleep(2)
    adb('shell', 'am', 'start', '-n', MAIN)
    wait_label('Home', seconds=45)
    time.sleep(12)


def customization():
    """Library, Settings, then the Customization row, scrolled to the way a person scrolls."""
    tap_label('Library')
    time.sleep(2)
    tap_label('Settings')
    time.sleep(3)
    spot = None
    for _ in range(6):
        spot = on_screen('Customization')
        if spot is not None:
            break
        adb('shell', 'input', 'swipe', '540', '1700', '540', '1000', '400')
        time.sleep(1.5)
    if spot is None:
        raise AssertionError('no Customization row on Settings')
    adb('shell', 'input', 'tap', str(spot[0]), str(spot[1]))
    time.sleep(3)


def pick_style(name):
    """The Surface style row, the style's name, then Apply at the foot of the screen."""
    tap_label('Surface style')
    time.sleep(2)
    tap_label(name)
    time.sleep(2)
    # Picking closes the dialog by itself; Done is only there if this build kept it open.
    done = on_screen('Done')
    if done is not None:
        adb('shell', 'input', 'tap', str(done[0]), str(done[1]))
        time.sleep(1.5)
    tap_label('Apply')
    time.sleep(3)


def step(label, fn):
    """A frame run is one shot at a build that takes eleven minutes to make: keep going."""
    try:
        fn()
    except Exception as e:  # noqa: BLE001 - the point is to survive any of them
        print('STEP_FAILED', label, repr(e), flush=True)


launch()
frame('expressive_home_before')


def switch_step():
    customization()
    frame('expressive_settings')
    pick_style('Material 3 Expressive')
    frame('expressive_applied')
    back(2)
    tap_label('Home')
    time.sleep(6)
    frame('expressive_home')


step('switch', switch_step)


def group_step():
    customization()
    # The Expressive group sits under Style, so it is scrolled to before its frame.
    spot = None
    for _ in range(5):
        spot = on_screen('Bar size')
        if spot is not None:
            break
        adb('shell', 'input', 'swipe', '540', '1700', '540', '1000', '400')
        time.sleep(1.5)
    frame('expressive_group')
    back(3)
    tap_label('Home')
    time.sleep(4)


step('group', group_step)
