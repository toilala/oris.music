#!/usr/bin/env python3
"""Targeted captures: Search, Library, Settings, then the player's lyrics view and queue sheet.
Each capture is independent; a screen the script could not reach is printed as SCREENS MISS."""
import time

from playback_check import adb, wait_label, screen, tap, back, PKG, OUT

MAIN = PKG + '/com.orismusic.client.MainActivity'
COMPONENT = PKG + '/com.orismusic.client.debug.LocalPlaybackCheckActivity'
TONE = 'Runtime local tone'


def shot(name, steps):
    try:
        steps()
        time.sleep(1.5)
        screen(name)
        print('SCREENS OK ' + name, flush=True)
        return True
    except Exception as e:
        print('SCREENS MISS ' + name + ': ' + type(e).__name__, flush=True)
        return False


adb('wait-for-device')
adb('shell', 'input', 'keyevent', '82')
adb('shell', 'am', 'force-stop', PKG)
adb('shell', 'am', 'start', '-n', COMPONENT)
wait_label('Local audio playing', seconds=30)
time.sleep(2)
adb('shell', 'am', 'start', '-n', MAIN)
wait_label('Home', seconds=60)
time.sleep(2)

shot('screens_search', lambda: tap('Search'))
shot('screens_library', lambda: tap('Library'))


def settings():
    tap('Settings', bottom=False)
    wait_label('Appearance')


if shot('screens_settings', settings):
    shot('screens_settings_appearance', lambda: tap('Appearance'))
    back()
    time.sleep(1)
    shot('screens_settings_player', lambda: tap('Player'))
    back()
    time.sleep(1)
    back()
    time.sleep(1)
tap('Home')
time.sleep(1)


def open_player():
    tap(TONE)
    wait_label('Collapse player', seconds=15)
    time.sleep(1.5)


if shot('screens_player', open_player):
    shot('screens_lyrics', lambda: tap('Lyrics'))
    shot('screens_lyrics_off', lambda: tap('Lyrics'))
    shot('screens_queue', lambda: tap('Queue'))
print('PASS: targeted screen captures attempted', flush=True)
