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

SEED = [
    ('a1', 'All I Want for Christmas Is You', 'Mariah Carey', None),
    ('a2', 'Last Christmas', 'Wham!', None),
    ('a3', 'Snowman', 'Sia', None),
    ('a4', 'Christmas (Baby Please Come Home)', 'Mariah Carey', None),
    ('a5', 'Rockin Around The Christmas Tree', 'Brenda Lee', None),
    ('a6', 'Jingle Bell Rock', 'Bobby Helms', None),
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


def app_up(seconds=90):
    """The app on screen, whatever its dock calls itself: the resumed activity is ours."""
    end = time.monotonic() + seconds
    while time.monotonic() < end:
        try:
            out = adb('shell', 'dumpsys', 'activity', 'activities')
            if isinstance(out, bytes):
                out = out.decode('utf-8', 'replace')
            tail = out.split('topResumedActivity')[-1][:200] if 'topResumedActivity' in out else ''
            if PKG in tail:
                time.sleep(2)
                return True
        except Exception:
            pass
        time.sleep(1)
    return False


def to_root():
    """Every surface is reached the same way: the app's root, the dock settled, then the dock
    item scoped to the app package. Two blind backs from the album walked out of the app and left
    the search frame showing the page behind it, so search starts from a fresh root instead."""
    adb('shell', 'am', 'force-stop', PKG)
    adb('shell', 'am', 'start', '-n', MAIN)
    if not app_up(seconds=90):
        raise AssertionError('the app never came back to the front')
    time.sleep(2)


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
time.sleep(3)

shot('home', lambda: screen('pass_home'))
shot('library', lambda: (tap('Library', pkg=PKG), time.sleep(3), screen('pass_library')))
shot('albums', lambda: (tap('Albums 3', pkg=PKG), time.sleep(1.8), screen('pass_albums')))
shot('album', lambda: (tap('Frame album 1', pkg=PKG), time.sleep(3), screen('pass_album')))
shot('search', lambda: (to_root(), tap('Search', pkg=PKG), time.sleep(3), screen('pass_search')))
shot('search_typing', lambda: (to_root(), tap('Search', pkg=PKG), time.sleep(3),
                               adb('shell', 'input', 'text', 'slow'), time.sleep(2),
                               screen('pass_search_typing')))
print('PASS SHOTS DONE', flush=True)
