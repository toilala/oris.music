#!/usr/bin/env python3
"""A frame of the Oris face seek bar, played, on the page the cover makes.

The seek row the skin faces share is drawn by hand now, so it is photographed rather than
assumed: the skin is set to Label, a real song is started from the feed, the player is opened
from the pill, and the frame is saved as seek_oris_player.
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


head = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map>"
# Written whole, the way the frame checks do it: a player_look map that carries only one key
# leaves the rest of the look unset, and the app reads that as a half-written file.
put('player_look', head + '<string name="background_style">Gradient</string><string name="skin">Oris</string></map>')
adb('shell', 'am', 'force-stop', PKG)
adb('shell', 'am', 'start', '-n', PKG + '/com.orismusic.client.MainActivity')
wait_label('Home', seconds=60)
wait_label('Quick picks', seconds=60)
time.sleep(2)

print('RESUMED ' + str(adb('shell', 'dumpsys', 'activity', 'activities').decode().split('mResumedActivity:')[-1].splitlines()[0]), flush=True)
card = first_card()
assert card is not None, 'no song card on the feed to play'
adb('shell', 'input', 'tap', str(card[0]), str(card[1]))
time.sleep(5)

# The feed can be slow to start the song; give the pill a real window rather than one look.
spot = None
end = time.monotonic() + 25
while spot is None and time.monotonic() < end:
    spot = pill()
    if spot is None:
        time.sleep(1)
assert spot is not None, 'the mini player pill never appeared after starting a song'
adb('shell', 'input', 'tap', str(spot[0]), str(spot[1]))
time.sleep(3)
wait_label('Sleep timer', seconds=20)
screen('seek_oris_player')
print('SEEK_FRAME_OK the Label face with its seek row', flush=True)
