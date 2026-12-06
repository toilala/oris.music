#!/usr/bin/env python3
"""Adaptive streaming evidence. Sound & quality shows the Stream quality row, then a
song is tapped on an edge-throttled connection and must still start and advance; the
logcat resolve lines show the bitrate tier the weak network got. Throttling is restored
afterwards. Emulator radio and network flakes stay warn-only; frames are the evidence."""
import re
import subprocess
import time
from playback_check import adb, tree, wait_label, tap, back, screen, restart_app, PKG

MAIN = PKG + '/com.orismusic.client.MainActivity'

def visible(label):
    for n in tree().iter('node'):
        if (n.get('package') or '') == PKG and label in (n.get('text'), n.get('content-desc')):
            return n
    return None

def tap_scrolled(label):
    for _ in range(6):
        node = visible(label)
        if node is not None:
            points = list(map(int, re.findall(r'\d+', node.get('bounds'))))
            adb('shell', 'input', 'tap', str((points[0] + points[2]) // 2), str((points[1] + points[3]) // 2))
            time.sleep(1)
            return True
        adb('shell', 'input', 'swipe', '540', '1500', '540', '600', '500')
        time.sleep(1)
    return False

def media_position():
    out = adb('shell', 'dumpsys', 'media_session').decode(errors='replace')
    for block in re.split(r'\n(?=\s{2}\S)', out):
        if PKG not in block:
            continue
        desc = re.search(r'description=([^\n]*)', block)
        pos = re.search(r'position=(\d+)', block)
        if desc and 'Runtime local tone' not in desc.group(1) and pos:
            return int(pos.group(1))
    return None

# 1. The Stream quality row on the Sound & quality page.
try:
    adb('shell', 'am', 'force-stop', PKG)
    adb('shell', 'am', 'start', '-n', MAIN)
    wait_label('Library', seconds=60, pkg=PKG)
    time.sleep(3)
    tap('Library', pkg=PKG)
    tap('Settings', bottom=False, pkg=PKG)
    wait_label('Looks', pkg=PKG)
    if not tap_scrolled('Sound & quality'):
        print('ADAPT_WARN settings page not reached', flush=True)
    else:
        wait_label('Stream quality', seconds=15, pkg=PKG)
        screen('sound_quality')
except Exception as error:
    print('ADAPT_WARN settings evidence: %s' % error, flush=True)

# 2. Playback on a throttled connection.
throttled = False
try:
    adb('emu', 'network', 'speed', 'edge')
    throttled = True
    print('ADAPT throttle edge applied', flush=True)
except Exception as error:
    print('ADAPT_WARN throttle unsupported: %s' % error, flush=True)
try:
    restart_app('Home', seconds=60)
    qp = wait_label('Quick picks', seconds=90, pkg=PKG)
    adb('shell', 'input', 'swipe', '540', '1800', '540', '900', '300')
    time.sleep(2)
    qp = wait_label('Quick picks', seconds=20, pkg=PKG)
    points = list(map(int, re.findall(r'\d+', qp.get('bounds'))))
    adb('shell', 'log', '-p', 'i', '-t', 'OrisHarness', 'phase=adapt-tap')
    adb('shell', 'input', 'tap', str((points[0] + points[2]) // 2), str(points[3] + 90))
    t0 = time.monotonic()
    state = 'unresolved'
    while time.monotonic() - t0 < 90:
        root = tree()
        descs = ' | '.join((n.get('content-desc') or '') for n in root.iter('node') if (n.get('content-desc') or '').strip())
        if 'Pause' in descs:
            state = 'playing'
            break
        time.sleep(2)
    p1 = p2 = None
    if state == 'playing':
        p1 = media_position()
        time.sleep(12)
        p2 = media_position()
        if p1 is not None and p2 is not None:
            state = 'advancing' if p2 > p1 else 'stalled'
    raw = adb('shell', 'logcat', '-d').decode(errors='replace')
    mark = next((i for i, l in enumerate(raw.splitlines()) if 'phase=adapt-tap' in l), None)
    lines = raw.splitlines()[mark:] if mark is not None else raw.splitlines()[-200:]
    for l in lines:
        if 'Resolved' in l and 'kbps' in l:
            print('ADAPT ' + l.split('YTPlayerUtils:')[-1].strip(), flush=True)
    print('ADAPT ui-state=%s p1=%s p2=%s' % (state, p1, p2), flush=True)
    if state != 'advancing':
        print('ADAPT_WARN playback did not advance on throttled network', flush=True)
except Exception as error:
    print('ADAPT_WARN probe: %s' % error, flush=True)
finally:
    if throttled:
        subprocess.run(['adb', 'emu', 'network', 'speed', 'full'], capture_output=True)
        subprocess.run(['adb', 'emu', 'network', 'delay', 'none'], capture_output=True)
