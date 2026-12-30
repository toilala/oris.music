#!/usr/bin/env python3
"""A frame of the Oris face's seek row, playing, on the page the cover makes.

The handle on that face is drawn in the page's own colour so it reads as a notch in the white
line instead of a white disc on it; this photographs the row to prove it. The song is the local
tone fixture rather than a feed card, because a feed that has not filled in yet gave the last
attempt no pill to open and no frame at all.
"""
import time

from nav_shots import launch_playing, put
from playback_check import adb, PKG, screen, tree, wait_label


def pill():
    import re
    best, best_area = None, 0
    for node in tree().iter('node'):
        if node.get('clickable') != 'true':
            continue
        descs = [d.get('content-desc') for d in node.iter('node')]
        if not any(d in ('Play', 'Pause', 'Replay') for d in descs):
            continue
        x1, y1, x2, y2 = (int(v) for v in re.findall(r'-?\d+', node.get('bounds')))
        area = (x2 - x1) * (y2 - y1)
        if area > best_area:
            best_area, best = area, ((x1 + x2) // 2, (y1 + y2) // 2)
    return best


head = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map>"
put('player_look', head + '<string name="background_style">Gradient</string><string name="skin">Oris</string></map>')
launch_playing()
time.sleep(4)

spot = pill()
assert spot is not None, 'no mini player pill to open the player from'
adb('shell', 'input', 'tap', str(spot[0]), str(spot[1]))
time.sleep(3)
wait_label('Sleep timer', seconds=25)
screen('seek_oris_player')
print('SEEK_FRAME_OK the Oris face with its seek row', flush=True)
