#!/usr/bin/env python3
"""Frames for the pass in hand: Home, the library, an album page, and search. Evidence only.

Deliberately small: one launch, five shots, each in its own guard, so a surface that misbehaves
costs its own frame instead of the whole run. The longer script kept dying on surfaces nobody was
working on and taking every frame with it.
"""
import glob
import json
import time

from nav_shots import *

# Every fixture song carries a real sleeve, one cover per album: a frame of a page whose subject is
# an album has to show an album, and a seed with no artwork made every page look empty.
COVER_1 = 'https://i.ytimg.com/vi/kJQP7kiw5Fk/hqdefault.jpg'
COVER_2 = 'https://i.ytimg.com/vi/fJ9rUzIMcZQ/hqdefault.jpg'
COVER_3 = 'https://i.ytimg.com/vi/JGwWNGJdvx8/hqdefault.jpg'
SEED = [
    ('a1', 'All I Want for Christmas Is You', 'Mariah Carey', COVER_1),
    ('a2', 'Last Christmas', 'Wham!', COVER_1),
    ('a3', 'Snowman', 'Sia', COVER_2),
    ('a4', 'Christmas (Baby Please Come Home)', 'Mariah Carey', COVER_2),
    ('a5', 'Rockin Around The Christmas Tree', 'Brenda Lee', COVER_3),
    ('a6', 'Jingle Bell Rock', 'Bobby Helms', COVER_3),
]


def seed():
    now = int(time.time() * 1000)
    songs = [dict(id=i, title=t, artist=a, dur=190 + 17 * n, alb='Frame album %d' % (n // 2 + 1),
                  at=now - n * 40_000_000, **({'thumb': th} if th else {}))
             for n, (i, t, a, th) in enumerate(SEED)]
    esc = lambda o: json.dumps(o).replace('&', '&amp;').replace('"', '&quot;')
    plist = [dict(id='pl-1', name='Frame mix', songs=songs[:5])]
    counts = {s['id']: 6 - n for n, s in enumerate(songs)}
    head = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map>"
    put('oris-library', head + f'<string name="liked">{esc(songs)}</string><string name="history">{esc(songs)}</string>'
        f'<string name="playlog">{esc(songs)}</string><string name="counts">{esc(counts)}</string>'
        f'<string name="playlists">{esc(plist)}</string></map>')


def dump_tree(name):
    """The view hierarchy at this moment, saved beside the frames: when something is painted that
    no code explains, the tree names the node instead of leaving it to a guess."""
    adb('shell', 'uiautomator', 'dump', '/sdcard/%s.xml' % name)
    raw = adb('shell', 'cat', '/sdcard/%s.xml' % name)
    text = raw.decode('utf-8', 'replace') if isinstance(raw, bytes) else raw
    open(OUT + '/' + name + '.xml', 'w').write(text)
    print('TREE %s %d' % (name, len(text)), flush=True)


def shot(name, fn):
    try:
        fn()
        print('SHOT ' + name, flush=True)
    except Exception as err:
        print('SHOT_FAILED %s %s %s' % (name, type(err).__name__, str(err)[:160]), flush=True)


adb('wait-for-device')
adb('install', '-r', glob.glob('app/build/outputs/apk/foss/debug/*.apk')[0])
prefs('Dark', 0)
seed()
adb('shell', 'am', 'force-stop', PKG)
adb('shell', 'am', 'start', '-n', MAIN)
wait_label('Home', seconds=90)
# The shelves fill their covers from the network: a frame taken before they arrive says nothing
# about the app, so the page is given time to paint its artwork before it is shot.
time.sleep(9)

shot('home', lambda: screen('pass_home'))


def to_bottom(times=9):
    for _ in range(times):
        adb('shell', 'input', 'swipe', '540', '1700', '540', '500', '200')
        time.sleep(0.35)
    time.sleep(1.5)


# The end of the scroll is where the dock clearance shows, and the top of the page never can.
shot('home_end', lambda: (to_bottom(), screen('pass_home_end')))


def to_top(times=10):
    # The dock hides while the page scrolls down, so the next surface has to bring it back:
    # without this every shot after the scroll failed and the run published only Home.
    for _ in range(times):
        adb('shell', 'input', 'swipe', '540', '600', '540', '1800', '200')
        time.sleep(0.3)
    time.sleep(1.5)


shot('back_to_top', lambda: to_top())
shot('library', lambda: (tap('Library', pkg=PKG), time.sleep(3), screen('pass_library')))
shot('albums', lambda: (tap('Albums 3', pkg=PKG), time.sleep(1.8), screen('pass_albums')))
shot('album', lambda: (tap('Frame album 1', pkg=PKG), time.sleep(3), screen('pass_album')))
shot('album_tree', lambda: dump_tree('album_tree'))
# The dock is on every surface and its tabs carry their own names, so the way into search is the
# dock tab itself, scoped to the package. Relaunching first cost ninety seconds a shot waiting for
# the app to come back as the resumed activity and never got there, so search was never shot at all.
shot('search', lambda: (tap('Search', pkg=PKG), time.sleep(3), screen('pass_search')))
shot('search_typing', lambda: (adb('shell', 'input', 'text', 'slow'), time.sleep(2),
                               screen('pass_search_typing')))
# Settings is the surface he has complained about most for text and clutter, and it has never
# been shot. It opens from the library's header, so the library tab comes first, and the frame is
# taken at the top and again at the bottom: the root is a wall of groups and both ends matter.
shot('settings', lambda: (tap('Library', pkg=PKG), time.sleep(2.5), tap('Settings', pkg=PKG),
                          time.sleep(2.5), screen('pass_settings')))
shot('settings_tree', lambda: dump_tree('settings_tree'))
shot('settings_end', lambda: (to_bottom(6), screen('pass_settings_end')))
print('PASS SHOTS DONE', flush=True)
