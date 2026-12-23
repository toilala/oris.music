#!/usr/bin/env python3
"""A frame of the default face with a real song's cover, so the cover block can be judged.

The fixture cover is a square test image; the question this answers is how a real photographic
cover sits on the page. So it plays the top card on the feed, opens the player from the pill and
saves the frame as cover_wide.
"""
import re
import time

from nav_shots import put
from playback_check import adb, PKG, screen, tree, wait_label

CONTROLS = {'Play', 'Pause', 'Replay', 'Search', 'Library', 'Home', 'Oris', 'Shuffle', 'More',
            'Settings', 'Queue', 'Lyrics', 'Sleep timer', 'Back', 'Next', 'Previous', 'Like'}


def bounds(node):
    return tuple(int(v) for v in re.findall(r'-?\d+', node.get('bounds')))


def pill():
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


def first_card():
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


adb('wait-for-device')
adb('shell', 'input', 'keyevent', '82')
# The artist line under the title is off by default; the reference has it, so the frame needs it on.
head = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map>"
put('player_look', head + '<string name="background_style">Gradient</string><string name="skin">Metrolist</string>'
    '<boolean name="face_artist" value="true" /></map>')
adb('shell', 'am', 'force-stop', PKG)
adb('shell', 'am', 'start', '-n', PKG + '/com.orismusic.client.MainActivity')
wait_label('Home', seconds=60)
wait_label('Quick picks', seconds=60)
time.sleep(2)

card = first_card()
assert card is not None, 'no song card on the feed to play'
adb('shell', 'input', 'tap', str(card[0]), str(card[1]))
time.sleep(6)

spot = None
end = time.monotonic() + 25
while spot is None and time.monotonic() < end:
    spot = pill()
    if spot is None:
        time.sleep(1)
assert spot is not None, 'the mini player pill never appeared after starting a song'
adb('shell', 'input', 'tap', str(spot[0]), str(spot[1]))
# No label wait: each face draws its own actions, so waiting for one face's label fails the others.
time.sleep(4)
# Start it, so the frame shows a song playing with its position moving rather than 0:00 paused.
play = None
for node in tree().iter('node'):
    if (node.get('content-desc') or '') == 'Play' and node.get('clickable') == 'true':
        x1, y1, x2, y2 = bounds(node)
        play = ((x1 + x2) // 2, (y1 + y2) // 2)
        break
if play is not None:
    adb('shell', 'input', 'tap', str(play[0]), str(play[1]))
    time.sleep(5)
print('PLAYBACK started=' + str(play is not None), flush=True)
# Let the cover land: the small still first, then the full one over it.
time.sleep(3)
screen('cover_wide')
print('COVER_FRAME_OK the default face with a real cover', flush=True)
