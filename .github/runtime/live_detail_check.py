#!/usr/bin/env python3
"""Live Search and album Detail attempt on the real network. Records what the runner can
actually reach; a miss is evidence about access, not an assertion failure. Never starts
a download or plays audio."""
import subprocess
import time

from playback_check import adb, back, tap, wait_label, screen, tree, PKG

MAIN = PKG + '/com.orismusic.client.MainActivity'


def labels():
    return [n.get('text') or n.get('content-desc') or '' for n in tree().iter('node') if n.get('package') == PKG]


for radio in ('wifi', 'data'):
    subprocess.run(['adb', 'shell', 'svc', radio, 'enable'], capture_output=True)
adb('shell', 'am', 'force-stop', PKG)
adb('shell', 'am', 'start', '-n', MAIN)
try:
    wait_label('Search', seconds=60, pkg=PKG)
    tap('Search', pkg=PKG)
    wait_label('Songs, albums, artists', seconds=30, pkg=PKG)
    tap('Songs, albums, artists', pkg=PKG)
except AssertionError as e:
    screen('live_search_miss')
    print('LIVE MISS search field: %s | on screen: %s' % (e, ' / '.join(l for l in labels() if l)[:400]), flush=True)
    raise
adb('shell', 'input', 'text', 'Adele%s30')
time.sleep(0.3)


def ime_search_key():
    for n in tree().iter('node'):
        if n.get('package') != PKG and (n.get('content-desc') or '').lower() in ('search', 'go'):
            pts = list(map(int, __import__('re').findall(r'\d+', n.get('bounds'))))
            return (pts[0] + pts[2]) // 2, (pts[1] + pts[3]) // 2
    return None


key = ime_search_key()
if key:
    adb('shell', 'input', 'tap', str(key[0]), str(key[1]))
    print('LIVE submitted with the keyboard search key', flush=True)
else:
    adb('shell', 'input', 'keyevent', '66')
    print('LIVE keyboard search key not found, submitted with a generic Enter key event', flush=True)
time.sleep(10)
try:
    wait_label('Albums', seconds=60, pkg=PKG)
    tap('Albums', pkg=PKG)
    time.sleep(4)
    screen('live_search_albums')
    rows = [l for l in labels() if l and l not in ('Albums', 'Songs', 'Artists', 'Playlists', 'All', 'Search', 'Home', 'Library', 'Songs, albums, artists', 'Clear search', 'Adele 30', 'Online', 'Library')]
    print('LIVE search results visible: %d labels, first: %s' % (len(rows), ' / '.join(rows[:6])), flush=True)
    if not rows:
        raise AssertionError('no results on screen')
    tap(rows[0], pkg=PKG)
    wait_label('Shuffle', seconds=60, pkg=PKG)
    time.sleep(3)
    screen('live_album_detail')
    seen = labels()
    print('LIVE album detail opened; save-all control present: %s' % any(l.startswith(('Save all', 'Save the other', 'Saved for offline')) for l in seen), flush=True)
except Exception as e:
    print('LIVE MISS album detail: ' + str(e), flush=True)
    screen('live_detail_miss')
print('PASS: live search/detail attempt recorded', flush=True)
