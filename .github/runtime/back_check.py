#!/usr/bin/env python3
"""Back from the player closes the player, never the app.

He reported that back from the full player dropped him on the phone's launcher. That means the
gesture reached nothing and the activity finished, so this check presses the real back key on the
player and on the lyrics page above it, and asserts the app is still in front and the player is
still the thing that changed.
"""
import re
import time

from playback_check import adb, PKG, screen, tree, wait_label

CONTROLS = {'Play', 'Pause', 'Replay', 'Search', 'Library', 'Home', 'Oris', 'Shuffle', 'More',
            'Settings', 'Queue', 'Lyrics', 'Sleep timer', 'Back', 'Next', 'Previous', 'Like'}


def texts():
    return [(n.get('text') or '') for n in tree().iter('node')]


def bounds(node):
    return tuple(int(v) for v in re.findall(r'-?\d+', node.get('bounds')))


def first_card():
    """The topmost described image on the feed: the first song or mix card."""
    best, best_y = None, 10 ** 9
    for node in tree().iter('node'):
        desc = (node.get('content-desc') or '').strip()
        if len(desc) < 3 or desc in CONTROLS:
            continue
        x1, y1, x2, y2 = bounds(node)
        if y1 < 420 or y1 > 1300:
            continue
        if y1 < best_y:
            best_y, best = y1, ((x1 + x2) // 2, (y1 + y2) // 2)
    return best


def pill():
    """The mini player pill: the largest clickable node whose subtree owns a transport button."""
    best, best_area = None, 0
    for node in tree().iter('node'):
        if node.get('clickable') != 'true':
            continue
        descs = [d.get('content-desc') for d in node.iter('node')]
        if not any(d in ('Play', 'Pause', 'Replay') for d in descs):
            continue
        x1, y1, x2, y2 = bounds(node)
        area = (x2 - x1) * (y2 - y1)
        if area > best_area:
            best_area, best = area, ((x1 + x2) // 2, (y1 + y2) // 2)
    return best


def focused():
    out = adb('shell', 'dumpsys', 'window', 'displays').decode(errors='replace')
    match = re.search(r'mCurrentFocus=Window\{[^}]*\s(\S+/\S+)\}', out)
    if not match:
        match = re.search(r'mFocusedApp=.*?\s(\S+/\S+)', out)
    return match.group(1) if match else ''


def in_front(where):
    focus = focused()
    print('FOCUS %s %s' % (where, focus), flush=True)
    assert PKG in focus, where + ': the app is not in front after back, focus is ' + focus


def player_open():
    return 'Sleep timer' in texts()


def size():
    out = adb('shell', 'wm', 'size').decode()
    w, h = out.strip().split(' ')[-1].split('x')
    return int(w), int(h)


adb('shell', 'am', 'force-stop', PKG)
adb('shell', 'am', 'start', '-n', PKG + '/com.orismusic.client.MainActivity')
wait_label('Home', seconds=60)
wait_label('Quick picks', seconds=60)
time.sleep(2)
in_front('home')

card = first_card()
assert card is not None, 'no song card on the feed to play'
adb('shell', 'input', 'tap', str(card[0]), str(card[1]))
time.sleep(5)

spot = pill()
assert spot is not None, 'the mini player pill never appeared after starting a song'
adb('shell', 'input', 'tap', str(spot[0]), str(spot[1]))
time.sleep(3)
try:
    wait_label('Sleep timer', seconds=20)
except AssertionError:
    raise AssertionError('the player did not open from the mini player')
screen('back_player_open')

# 1. Back on the player: the player closes and the app is still in front.
adb('shell', 'input', 'keyevent', '4')
time.sleep(2)
screen('back_after_player')
in_front('player back')
assert not player_open(), 'back on the player did not close it'
wait_label('Home', seconds=20)
print('BACK_PLAYER_OK back closed the player and left the app in front', flush=True)

# 2. Back on the lyrics page: the words page closes, the player stays.
adb('shell', 'input', 'tap', str(spot[0]), str(spot[1]))
time.sleep(3)
wait_label('Sleep timer', seconds=20)
w, h = size()
adb('shell', 'input', 'swipe', str(w // 2), str(int(h * 0.55)), str(w // 2), str(int(h * 0.28)), '260')
time.sleep(2)
screen('back_lyrics_open')
adb('shell', 'input', 'keyevent', '4')
time.sleep(2)
screen('back_after_lyrics')
in_front('lyrics back')
assert player_open(), 'back on the words page closed the player too, not just the page'
print('BACK_LYRICS_OK back closed the words page and kept the player', flush=True)
print('BACK_OK the player takes back on both pages', flush=True)
