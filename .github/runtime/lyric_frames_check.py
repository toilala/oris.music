#!/usr/bin/env python3
"""Frame cost of the player's lyric line while it moves.

Numbers, not stills. The same player screen is measured twice over a fixed window: once on a
real song from the feed, whose lines carry word timing so the line animates word by word, and
once on the local fixture tone, which has no lyric timing and is the baseline. Frame times come
from `dumpsys gfxinfo <pkg> framestats` (FrameCompleted minus IntendedVsync per frame), and the
report is the frame count, p50, p95 and the worst frame in milliseconds. A window with too few
frames fails rather than passing silently.
"""
import re
import time

from playback_check import adb, PKG, tree, wait_label

WINDOW = 12
TONE = PKG + '/com.orismusic.client.debug.LocalPlaybackCheckActivity'
MAIN = PKG + '/com.orismusic.client.MainActivity'
CONTROLS = {'Play', 'Pause', 'Replay', 'Search', 'Library', 'Home', 'Oris', 'Shuffle', 'More',
            'Settings', 'Queue', 'Lyrics', 'Sleep timer', 'Back', 'Next', 'Previous', 'Like'}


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


def player_line():
    """What the player is showing as the lyric line, for the log: proof the line had text."""
    seen = []
    for node in tree().iter('node'):
        text = (node.get('text') or '').strip()
        if len(text) > 8 and text not in CONTROLS:
            seen.append(text)
    return ' | '.join(seen[:3])[:160]


def stats():
    """`dumpsys gfxinfo` summary: the numbers Android itself keeps for frame health."""
    out = adb('shell', 'dumpsys', 'gfxinfo', PKG).decode(errors='replace')
    def num(pattern, default=None):
        m = re.search(pattern, out)
        return float(m.group(1)) if m else default
    total = num(r'Total frames rendered: (\d+)')
    janky = num(r'Janky frames: (\d+)')
    pct = {}
    for name, val in re.findall(r'(\d+)(?:th|st|nd|rd) percentile: (\d+)ms', out):
        pct[int(name)] = int(val)
    buckets = [int(v) for v in re.findall(r'^\s+(\d+)ms\s+(\d+)\s*$', out, re.M)]
    return total, janky, pct, buckets


def worst_frame():
    """The exact slowest frame from framestats, when the device gives it up."""
    out = adb('shell', 'dumpsys', 'gfxinfo', PKG, 'framestats').decode(errors='replace')
    marks = [m.start() for m in re.finditer('---PROFILEDATA---', out)]
    if len(marks) < 2:
        return None
    block = out[marks[0] + len('---PROFILEDATA---'):marks[1]].strip().splitlines()
    if len(block) < 2:
        return None
    head = block[0].split(',')
    try:
        i_v, i_c = head.index('IntendedVsync'), head.index('FrameCompleted')
    except ValueError:
        return None
    vals = []
    for line in block[1:]:
        parts = line.split(',')
        try:
            ms = (int(parts[i_c]) - int(parts[i_v])) / 1e6
        except (ValueError, IndexError):
            continue
        if 0 < ms < 2000:
            vals.append(ms)
    return round(max(vals), 1) if vals else None


def measure(name):
    # The counter is read twice and differenced rather than reset: on the CI emulator
    # `gfxinfo reset` came back with no counter at all, which read as zero frames.
    before = stats()[0] or 0
    time.sleep(WINDOW)
    total, janky, pct, buckets = stats()
    frames = int((total or 0) - before)
    if frames < 60:
        raise AssertionError(name + ': only ' + str(frames) + ' frames in the window ('
                             + str(total) + ' since launch)')
    jank = ('%.1f%%' % (100.0 * (janky or 0) / total)) if janky else 'n/a'
    print('LYRIC_FRAMES %s window_frames=%d since_launch=%d janky=%s p50=%sms p90=%sms '
          'p95=%sms p99=%sms slowest_bucket=%sms exact_worst=%sms line=%r'
          % (name, frames, int(total or 0), jank, pct.get(50), pct.get(90), pct.get(95),
             pct.get(99), (str(max(buckets)) if buckets else 'n/a'), worst_frame(),
             player_line()), flush=True)


def open_player():
    spot = None
    end = time.monotonic() + 25
    while spot is None and time.monotonic() < end:
        spot = pill()
        if spot is None:
            time.sleep(1)
    assert spot is not None, 'the mini player pill never appeared'
    adb('shell', 'input', 'tap', str(spot[0]), str(spot[1]))
    time.sleep(3)
    wait_label('Sleep timer', seconds=20)


adb('wait-for-device')
adb('shell', 'input', 'keyevent', '82')
adb('shell', 'settings', 'put', 'global', 'animator_duration_scale', '1')

# Animated case: a real song from the feed, whose lines carry word timing.
adb('shell', 'am', 'force-stop', PKG)
adb('shell', 'am', 'start', '-n', MAIN)
wait_label('Home', seconds=60)
wait_label('Quick picks', seconds=60)
time.sleep(2)
card = first_card()
assert card is not None, 'no song card on the feed to play'
adb('shell', 'input', 'tap', str(card[0]), str(card[1]))
time.sleep(5)
open_player()
time.sleep(2)
measure('word_timed')

# Baseline: the local tone, which has no lyric timing for the line to move through.
adb('shell', 'am', 'force-stop', PKG)
adb('shell', 'am', 'start', '-n', TONE)
wait_label('Local audio playing', seconds=30)
adb('shell', 'am', 'start', '-n', MAIN, '-f', '0x04000000')
time.sleep(4)
open_player()
time.sleep(2)
measure('baseline')

print('LYRIC_FRAMES_OK both windows measured', flush=True)
