#!/usr/bin/env python3
"""Open the words on a real song from the feed, not the local tone, and photograph them.

The face shows debug fixture lines on any debug build (FaceFixture), so a face with words proves
nothing about the page. This check plays a real song from Home, opens the player, pulls up, and
requires at least one line on the page that is not the fixture: the song's own words.
"""
import re
import time

from playback_check import adb, PKG, screen, tree, wait_label

FIXTURE = 'the lights come up on an empty street'
CONTROLS = {'Play', 'Pause', 'Replay', 'Search', 'Library', 'Home', 'Oris', 'Shuffle', 'More',
            'Settings', 'Queue', 'Lyrics', 'Sleep timer', 'Back', 'Next', 'Previous', 'Like'}


def texts():
    return [(n.get('text') or '') for n in tree().iter('node')]


def bounds(node):
    return tuple(int(v) for v in re.findall(r'-?\d+', node.get('bounds')))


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


def size():
    out = adb('shell', 'wm', 'size').decode()
    w, h = out.strip().split(' ')[-1].split('x')
    return int(w), int(h)


adb('shell', 'am', 'force-stop', PKG)
adb('shell', 'am', 'start', '-n', PKG + '/com.orismusic.client.MainActivity')
wait_label('Home', seconds=60)
wait_label('Quick picks', seconds=60)
time.sleep(2)

card = first_card()
assert card is not None, 'no song card on the feed to play'
adb('shell', 'input', 'tap', str(card[0]), str(card[1]))
time.sleep(5)

spot = pill()
assert spot is not None, 'the mini player pill never appeared after starting a song'
adb('shell', 'input', 'tap', str(spot[0]), str(spot[1]))
time.sleep(3)
screen('lyrics_page_player')
try:
    wait_label('Sleep timer', seconds=20)
except AssertionError:
    raise AssertionError('the player did not open from the mini player on a real song')

before = set(texts())
w, h = size()
adb('shell', 'input', 'swipe', str(w // 2), str(int(h * 0.55)), str(w // 2), str(int(h * 0.28)), '260')
time.sleep(1.6)
screen('lyrics_page_open')

after = set(texts())
# A line of the song: long enough to be a lyric, not a label, and not the debug fixture.
lines = [t for t in after - before if len(t) > 14 and t not in CONTROLS and t != FIXTURE]
print('LINES ' + ' | '.join(lines[:6]), flush=True)
if not lines:
    print('FIXTURE PRESENT ' + str(any(FIXTURE in t for t in after)), flush=True)
assert lines, 'the words page opened with no lyric lines of its own'
print('LYRICS_PAGE_OK the page shows the song\'s own words', flush=True)
