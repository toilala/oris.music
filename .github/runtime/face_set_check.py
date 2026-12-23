#!/usr/bin/env python3
"""One frame per seek design, so the whole set can be judged in a single run.

The designs are a setting the app reads at launch, so each one needs its own launch. Every frame
lands in runtime-evidence and the workflow publishes them all to the frames branch.
"""
import json
import os
import re
import time

from nav_shots import put
from playback_check import adb, PKG, screen_small, tree, wait_label

MAIN = PKG + '/com.orismusic.client.MainActivity'
# The set under review, kept beside this script so a change to it needs no workflow edit.
CONFIG = json.load(open(os.path.join(os.path.dirname(__file__), 'face_set.json')))
SKIN = CONFIG.get('skin') or 'Cover'
BUTTONS = CONFIG.get('buttons') or 'Copy'
SEEKS = CONFIG.get('seeks') or ['Line']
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


def open_player(seek):
    head = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map>"
    put('player_look', head
        + '<string name="background_style">Gradient</string>'
        + '<string name="skin">' + SKIN + '</string>'
        + '<string name="face_seek_design">' + seek + '</string>'
        + '<string name="face_button_design">' + BUTTONS + '</string>'
        + '<boolean name="face_artist" value="true" /></map>')
    adb('shell', 'am', 'force-stop', PKG)
    adb('shell', 'am', 'start', '-n', MAIN)
    wait_label('Home', seconds=60)
    wait_label('Quick picks', seconds=60)
    time.sleep(1)
    card = first_card()
    assert card is not None, 'no song card on the feed for ' + seek
    adb('shell', 'input', 'tap', str(card[0]), str(card[1]))
    time.sleep(4)
    spot = None
    end = time.monotonic() + 20
    while spot is None and time.monotonic() < end:
        spot = pill()
        if spot is None:
            time.sleep(1)
    assert spot is not None, 'the pill never appeared for ' + seek
    adb('shell', 'input', 'tap', str(spot[0]), str(spot[1]))
    time.sleep(3)


adb('wait-for-device')
adb('shell', 'input', 'keyevent', '82')
for seek in SEEKS:
    open_player(seek)
    screen_small('seek_' + seek, width=520)
    print('FRAME seek=' + seek, flush=True)
print('FACE_SET_OK ' + str(len(SEEKS)) + ' frames on ' + SKIN + ' with ' + BUTTONS + ' buttons', flush=True)
