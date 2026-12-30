#!/usr/bin/env python3
"""Frames for the pass in hand, shot twice: once with the phone in light mode and once in dark.

Every surface is shot in both modes because the ink on a page painted from a cover must not come
from the theme. A page that reads on a dark phone and vanishes on a light one is the failure this
pass exists to catch, and one mode cannot show it.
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


def mode(name):
    """Pin the app's own theme mode. The phone's setting is not used: the app follows System by
    default, so a light run has to say Light or both passes come out the same."""
    put('appearance', "<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map>"
        f'<string name="theme">{name}</string>'
        '<boolean name="artwork_color" value="true" />'
        '<boolean name="adaptive" value="true" />'
        '</map>')


def dump_tree(name):
    """The view hierarchy at this moment, saved beside the frames: when something is painted that
    no code explains, the tree names the node instead of leaving it to a guess."""
    adb('shell', 'uiautomator', 'dump', '/sdcard/%s.xml' % name)
    raw = adb('shell', 'cat', '/sdcard/%s.xml' % name)
    text = raw.decode('utf-8', 'replace') if isinstance(raw, bytes) else raw
    open(OUT + '/' + name + '.xml', 'w').write(text)
    print('TREE %s %d' % (name, len(text)), flush=True)


def same(name, other):
    """True when two frames came out byte for byte the same, which means the tap that was meant to
    move the app did not move it and the frame proves nothing."""
    a, b = OUT + '/pass_' + name + '.png', OUT + '/pass_' + other + '.png'
    try:
        return open(a, 'rb').read() == open(b, 'rb').read()
    except OSError:
        return False


def shot(name, fn):
    try:
        fn()
        print('SHOT ' + name, flush=True)
    except Exception as err:
        print('SHOT_FAILED %s %s %s' % (name, type(err).__name__, str(err)[:160]), flush=True)


def launch():
    adb('shell', 'am', 'force-stop', PKG)
    adb('shell', 'am', 'start', '-n', MAIN)
    wait_label('Home', seconds=90)
    # The shelves fill their covers from the network: a frame taken before they arrive says
    # nothing about the app, so the page is given time to paint its artwork before it is shot.
    time.sleep(9)


def to_bottom(times=9):
    for _ in range(times):
        adb('shell', 'input', 'swipe', '540', '1700', '540', '500', '200')
        time.sleep(0.35)
    time.sleep(1.5)


def to_top(times=10):
    # The dock hides while the page scrolls down, so the next surface has to bring it back.
    for _ in range(times):
        adb('shell', 'input', 'swipe', '540', '600', '540', '1800', '200')
        time.sleep(0.3)
    time.sleep(1.5)


adb('wait-for-device')
adb('install', '-r', glob.glob('app/build/outputs/apk/foss/debug/*.apk')[0])
seed()


def play_something():
    """Start a song before the shots. Without playback there is no pill, no player and no lyric
    line in any frame, which is why none of them had ever appeared in evidence."""
    tap('All I Want for Christmas Is You', pkg=PKG)
    time.sleep(4)
    # Tapping a song can open the player; come back so the page is Home with the pill on it.
    adb('shell', 'input', 'keyevent', '4')
    time.sleep(3)


def pass_shots(tag):
    # A pass that dies takes the whole run with it and tells nobody why. Every stage is guarded, so
    # a broken shot costs its own frame and the log still names what went wrong.
    try:
        launch()
    except Exception as err:
        print('LAUNCH_FAILED %s %s %s' % (tag, type(err).__name__, str(err)[:200]), flush=True)
        return
    shot('home_' + tag, lambda: screen('pass_home_' + tag))
    # The Home tree, for the labels a frame cannot name. A clipped word on a card is unreadable in
    # a picture and exact in the dump.
    shot('home_tree_' + tag, lambda: dump_tree('home_tree_' + tag))
    # The end of the scroll is where the dock clearance shows, and the top of the page never can.
    shot('home_end_' + tag, lambda: (to_bottom(), screen('pass_home_end_' + tag)))
    shot('back_to_top_' + tag, lambda: to_top())
    # The library remembers which sub-tab was last open across launches, so the two passes opened on
    # different screens and the pair proved nothing. The sub-tab is named here, in both passes.
    shot('library_' + tag, lambda: (tap('Library', pkg=PKG), time.sleep(2.5), tap('Playlists', pkg=PKG),
                                    time.sleep(2.5), screen('pass_library_' + tag)))
    shot('albums_' + tag, lambda: (tap('Albums', pkg=PKG), time.sleep(1.8), screen('pass_albums_' + tag)))
    shot('album_' + tag, lambda: (tap('Frame album 1', pkg=PKG), time.sleep(3), screen('pass_album_' + tag)))
    shot('album_tree_' + tag, lambda: dump_tree('album_tree_' + tag))
    shot('search_' + tag, lambda: (tap('Search', pkg=PKG), time.sleep(3), screen('pass_search_' + tag)))
    # Settings opens from the library's header: it is a page like any other and takes the same ink.
    # Back out of search first, then the library, then the header: last pass the tap never landed and
    # the run published no settings frame at all, which is worse than a wrong one.
    def to_settings():
        # One attempt, checked against the library frame, so a tap that did not land can never be
        # published as a settings frame. Retrying inside the pass cost the whole run last time.
        adb('shell', 'input', 'keyevent', '4')
        time.sleep(1.5)
        tap('Library', pkg=PKG)
        time.sleep(2.5)
        tap('Settings', pkg=PKG)
        time.sleep(2.5)
        screen('pass_settings_' + tag)
    shot('settings_' + tag, to_settings)
    shot('settings_check_' + tag, lambda: (
        print('SHOT_SAME settings vs library' if same('settings_' + tag, 'library_' + tag) else 'SHOT_OK settings', flush=True)))
    shot('settings_end_' + tag, lambda: (to_bottom(6), screen('pass_settings_end_' + tag)))
    # The foot of a mood page. A shelf page shares Home's list, so it carries the same clearance,
    # but the claim is only worth making with the end of the page in a frame: the chip is tapped,
    # the shelves are given time to arrive, and the list is scrolled to its last row.
    def mood_foot():
        adb('shell', 'input', 'keyevent', '4')
        time.sleep(1.5)
        tap('Home', pkg=PKG)
        time.sleep(2.5)
        tap('Chill', pkg=PKG)
        time.sleep(9)
        for _ in range(7):
            adb('shell', 'input', 'swipe', '540', '1700', '540', '500', '200')
            time.sleep(0.4)
        time.sleep(1.8)
        screen('pass_mood_end_' + tag)
        dump_tree('mood_end_tree_' + tag)
    shot('mood_end_' + tag, mood_foot)


for mode_name in ('Light', 'Dark'):
    try:
        mode(mode_name)
        # The pref is written before the app starts, and the dark pass produced no frames at all:
        # stop the app and give it a moment so the second pass starts where the first one did.
        adb('shell', 'am', 'force-stop', PKG)
        time.sleep(3)
        pass_shots(mode_name.lower())
    except Exception as err:
        print('PASS_FAILED %s %s %s' % (mode_name, type(err).__name__, str(err)[:200]), flush=True)

print('PASS SHOTS DONE', flush=True)
