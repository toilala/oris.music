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
    time.sleep(3)
    for attempt in range(3):
        tap('Search', pkg=PKG)
        try:
            wait_label('Songs, albums, artists', seconds=8, pkg=PKG)
            break
        except AssertionError:
            print('LIVE search tab tap %d did not open Search, retrying' % (attempt + 1), flush=True)
    wait_label('Songs, albums, artists', seconds=10, pkg=PKG)
    tap('Songs, albums, artists', pkg=PKG)
except AssertionError as e:
    screen('live_search_miss')
    print('LIVE MISS search field: %s | on screen: %s' % (e, ' / '.join(l for l in labels() if l)[:400]), flush=True)
    raise
adb('shell', 'input', 'text', 'Adele%s30')
time.sleep(0.3)


def screen_size():
    out = adb('shell', 'wm', 'size').decode()
    w, h = map(int, __import__('re').findall(r'(\d+)x(\d+)', out)[-1])
    return w, h


# The keyboard's action key is not exposed to uiautomator on this image, so tap where it
# is drawn: bottom-right key of the on-screen keyboard (about 92% across, 91% down).
w, h = screen_size()
other = sorted({(n.get('package'), n.get('class')) for n in tree().iter('node') if n.get('package') != PKG})
print('LIVE other windows on screen: %s' % other[:6], flush=True)
adb('shell', 'input', 'tap', str(int(w * 0.92)), str(int(h * 0.907)))
print('LIVE tapped the keyboard search key at (%d, %d)' % (int(w * 0.92), int(h * 0.907)), flush=True)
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
    # End of the list with the mini player up: the last track row must clear the dock.
    last = None
    for _ in range(14):
        adb('shell', 'input', 'swipe', str(w // 2), str(int(h * 0.75)), str(w // 2), str(int(h * 0.25)), '250')
        time.sleep(0.6)
        now = labels()
        if now == last:
            break
        last = now
    time.sleep(2)
    screen('live_album_end')
    root = tree()
    def bounds(n):
        return list(map(int, __import__('re').findall(r'\d+', n.get('bounds'))))
    mini = ('Offline fixture tone', 'Oris test', "Can't play this song", 'No connection')
    nodes = [n for n in root.iter('node') if n.get('package') == PKG]
    dock = [bounds(n)[1] for n in nodes if (n.get('content-desc') or '') in ('Home', 'Search', 'Library')]
    rows = [(bounds(n)[3], n.get('text')) for n in nodes
            if n.get('text') and n.get('text') not in mini and not n.get('text').startswith(('Save', 'Adele', '30'))
            and bounds(n)[3] < h]
    mini_top = [bounds(n)[1] for n in nodes if n.get('text') == 'Offline fixture tone']
    last_row = max(rows) if rows else None
    print('LIVE album end: last row %s, mini title top %s, dock top %s' % (last_row, mini_top[:1], dock[:1]), flush=True)
    if last_row and dock and last_row[0] > min(dock):
        print('LIVE INSET overlap: last row bottom %d is below the dock top %d' % (last_row[0], min(dock)), flush=True)
    elif last_row:
        print('LIVE INSET ok: last row bottom is above the dock', flush=True)
except Exception as e:
    print('LIVE MISS album detail: ' + str(e), flush=True)
    screen('live_detail_miss')
print('PASS: live search/detail attempt recorded', flush=True)
