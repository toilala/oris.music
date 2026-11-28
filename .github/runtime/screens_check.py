#!/usr/bin/env python3
"""Targeted captures with controlled fixtures (layout and interaction only, not live data):
a long queue, timed lyrics, a populated Library and a Library-mode search. Each capture is
independent; a screen the script could not reach is printed as SCREENS MISS."""
import time

import re

from playback_check import adb, wait_label, screen, tap, back, dismiss_ime, tree, PKG, OUT

MAIN = PKG + '/com.orismusic.client.MainActivity'
COMPONENT = PKG + '/com.orismusic.client.debug.LocalPlaybackCheckActivity'
TONE = 'Runtime local tone'


def shot(name, steps, settle=1.5):
    try:
        steps()
        time.sleep(settle)
        screen(name)
        print('SCREENS OK ' + name, flush=True)
        return True
    except Exception as e:
        print('SCREENS MISS ' + name + ': ' + type(e).__name__, flush=True)
        return False


def swipe(x1, y1, x2, y2, ms=350):
    adb('shell', 'input', 'swipe', str(x1), str(y1), str(x2), str(y2), str(ms))


def tap_chip(prefix):
    """Taps a Library chip by its name, whatever count it currently shows."""
    end = time.monotonic() + 20
    while time.monotonic() < end:
        for n in tree().iter('node'):
            text = n.get('text') or n.get('content-desc') or ''
            if re.fullmatch(re.escape(prefix) + r' \(\d+\)', text):
                p = list(map(int, re.findall(r'\d+', n.get('bounds'))))
                adb('shell', 'input', 'tap', str((p[0] + p[2]) // 2), str((p[1] + p[3]) // 2))
                time.sleep(1)
                return text
        time.sleep(1)
    raise AssertionError('no ' + prefix + ' chip')


adb('wait-for-device')
adb('shell', 'input', 'keyevent', '82')
adb('shell', 'am', 'force-stop', PKG)
adb('shell', 'am', 'start', '-n', COMPONENT, '--ez', 'fixtures', 'true')
wait_label('Local audio playing', seconds=30)
time.sleep(2)
adb('shell', 'am', 'start', '-n', MAIN)
wait_label('Home', seconds=60)
time.sleep(2)

shot('screens_home', lambda: None)
shot('screens_library_liked', lambda: tap('Library'))
shot('screens_library_liked_b', lambda: swipe(540, 1700, 540, 900), settle=1.0)
shot('screens_library_recent', lambda: tap_chip('Recent'))
shot('screens_library_playlists', lambda: tap_chip('Playlists'))
shot('screens_library_playlist_open', lambda: tap('Fixture mix'))
back()


def library_search():
    tap('Search')
    tap('Library', bottom=False, pkg=PKG)
    tap('Songs, albums, artists')
    adb('shell', 'input', 'text', 'Fixture')
    time.sleep(1)
    dismiss_ime()


shot('screens_search_library', library_search)
shot('screens_search_end', lambda: [swipe(540, 1700, 540, 500, 250) for _ in range(4)], settle=1.0)
shot('screens_search_cleared', lambda: tap('Clear search'))


def settings():
    tap('Library')
    tap('Settings', bottom=False)
    wait_label('Appearance')


if shot('screens_settings', settings):
    shot('screens_settings_appearance', lambda: tap('Appearance'))
    back()
    shot('screens_settings_player', lambda: tap('Player'))
    back()
    back()
tap('Home')
time.sleep(1)


def open_player():
    tap(TONE)
    wait_label('Collapse player', seconds=15)
    time.sleep(1.5)


if shot('screens_player', open_player):
    shot('screens_lyrics_a', lambda: tap('Lyrics'), settle=2.0)
    shot('screens_lyrics_b', lambda: time.sleep(9), settle=0.5)
    shot('screens_lyrics_scrolled', lambda: swipe(540, 1700, 540, 900), settle=1.0)
    shot('screens_lyrics_off', lambda: tap('Lyrics'))
    shot('screens_queue_top', lambda: tap('Queue'))
    shot('screens_queue_scrolled', lambda: swipe(540, 2000, 540, 800), settle=1.0)
    shot('screens_queue_bottom', lambda: swipe(540, 2000, 540, 400), settle=1.0)
    back()
    time.sleep(1)

    def compact_queue():
        adb('shell', 'wm', 'size', '1080x1500')
        time.sleep(3)
        try:
            wait_label('Collapse player', seconds=5)
        except AssertionError:
            open_player()
        tap('Queue')
        time.sleep(1.5)

    shot('screens_queue_compact', compact_queue)
    shot('screens_queue_compact_scrolled', lambda: swipe(540, 1300, 540, 500), settle=1.0)
    adb('shell', 'wm', 'size', 'reset')
    time.sleep(2)
adb('shell', 'am', 'force-stop', PKG)
adb('shell', 'input', 'keyevent', '3')
time.sleep(2)
screen('screens_end')
print('PASS: targeted screen captures attempted', flush=True)
