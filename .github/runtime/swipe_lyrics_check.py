#!/usr/bin/env python3
"""Prove the upward swipe opens the words, with real touches through the app's own detector.

Two legs: a pull up on the artwork, and a pull up on the lower half of the page, which used to be
a dead zone. Both must land on the lyrics page, asserted from the tree, and both are screenshotted.
"""
import time

from playback_check import adb, PKG, screen, tree, wait_label

COMPONENT = PKG + '/com.orismusic.client.debug.LocalPlaybackCheckActivity'
MAIN = PKG + '/com.orismusic.client.MainActivity'
LYRICS = 'Lyrics page'


def resumed():
    out = adb('shell', 'dumpsys', 'activity', 'activities').decode()
    return out.split('mResumedActivity:')[-1].splitlines()[0]


def has_label(fragment):
    return any(fragment in (n.get('text'), n.get('content-desc')) for n in tree().iter('node'))


def wait_state(fragment, seconds=12):
    end = time.monotonic() + seconds
    while time.monotonic() < end:
        if has_label(fragment):
            return True
        time.sleep(0.5)
    return False


def size():
    out = adb('shell', 'wm', 'size').decode()
    w, h = out.strip().split(' ')[-1].split('x')
    return int(w), int(h)


def swipe_up(x, y_from, y_to, ms=260):
    adb('shell', 'input', 'swipe', str(x), str(y_from), str(x), str(y_to), str(ms))
    time.sleep(0.9)


# A local tone playing, then the app in front, so the mini player exists to open the player from.
adb('shell', 'am', 'force-stop', PKG)
adb('shell', 'am', 'start', '-n', COMPONENT)
wait_label('Local audio playing', seconds=30)
time.sleep(2)
for _ in range(3):
    adb('shell', 'am', 'start', '-n', MAIN, '-f', '0x04000000')
    time.sleep(2)
    if 'MainActivity' in resumed():
        break


def pill_centre(seconds=20):
    """The mini player's own bounds, found the way the morph check finds them: the tone's
    label sits inside a clickable row, and that row is the pill."""
    end_at = time.monotonic() + seconds
    while time.monotonic() < end_at:
        root = tree()
        parents = {c: p for p in root.iter('node') for c in p}
        for label_node in [n for n in root.iter('node') if (n.get('text') or '') == 'Runtime local tone']:
            node = label_node
            while node is not None and node.get('clickable') != 'true':
                node = parents.get(node)
            if node is None:
                continue
            import re
            x1, y1, x2, y2 = map(int, re.findall(r'-?\d+', node.get('bounds')))
            return (x1 + x2) // 2, (y1 + y2) // 2
        time.sleep(0.5)
    return None


# Open the player from the mini player pill. The face has no "Collapse player" label any more,
# so the proof is the frame plus the lyrics page marker after the swipe, not a chrome label.
def pill_bounds(seconds=20):
    end_at = time.monotonic() + seconds
    while time.monotonic() < end_at:
        root = tree()
        parents = {c: p for p in root.iter('node') for c in p}
        for label_node in [n for n in root.iter('node') if (n.get('text') or '') == 'Runtime local tone']:
            node = label_node
            while node is not None and node.get('clickable') != 'true':
                node = parents.get(node)
            if node is None:
                continue
            import re
            x1, y1, x2, y2 = map(int, re.findall(r'-?\d+', node.get('bounds')))
            return x1, y1, x2, y2
        time.sleep(0.5)
    return None


# Open the player from the mini player. The artwork on the left of the pill is the target the app
# opens on; a tap in the middle of the row can land on the title and do nothing.
opened = False
for attempt in range(3):
    box = pill_bounds()
    assert box is not None, 'the mini player pill never appeared'
    x1, y1, x2, y2 = box
    tap_x = x1 + max(int((x2 - x1) * 0.12), 1)
    tap_y = (y1 + y2) // 2
    adb('shell', 'input', 'tap', str(tap_x), str(tap_y))
    time.sleep(2.5)
    if has_label('Queue') or has_label('Lyrics'):
        opened = True
        break
    # The pill also opens on a pull up, which is the deck's own gesture.
    adb('shell', 'input', 'swipe', str((x1 + x2) // 2), str(y2 - 8), str((x1 + x2) // 2), str(y1 + 8), '220')
    time.sleep(2.5)
    if has_label('Queue') or has_label('Lyrics'):
        opened = True
        break
screen('swipe_lyrics_player')
assert opened, 'the player never opened from the mini player'

w, h = size()
# Leg one: the artwork.
swipe_up(w // 2, int(h * 0.30), int(h * 0.10))
screen('swipe_lyrics_from_cover')
assert wait_state(LYRICS), 'an upward pull on the artwork did not open the lyrics page'
# Back to the player before the second leg, by the page's own way out and then by a pull down.
for attempt in range(3):
    if not has_label(LYRICS):
        break
    if attempt == 0:
        adb('shell', 'input', 'keyevent', 'KEYCODE_BACK')
    else:
        adb('shell', 'input', 'swipe', str(w // 2), str(int(h * 0.58)), str(w // 2), str(int(h * 0.94)), '240')
    time.sleep(1.4)
assert not has_label(LYRICS), 'the lyrics page would not close, so the second leg could not be run'

# Leg two: below the artwork, the band that used to swallow the gesture.
swipe_up(w // 2, int(h * 0.66), int(h * 0.42))
screen('swipe_lyrics_from_page')
assert wait_state(LYRICS), 'an upward pull below the artwork did not open the lyrics page'
print('SWIPE_LYRICS_OK both legs opened the lyrics page')
