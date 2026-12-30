#!/usr/bin/env python3
"""The pill, the player and the lyric line: the surfaces that only exist once something plays.

No frame had ever shown the pill, because the fixture never started a song. This is a small check
of its own rather than part of the surface pass: playing a song changes what every later shot sees,
and the surface pass needs to photograph the app at rest.
"""
import glob
import time

from nav_shots import *


def shot(name, fn):
    try:
        fn()
        print('SHOT ' + name, flush=True)
    except Exception as err:
        print('SHOT_FAILED %s %s %s' % (name, type(err).__name__, str(err)[:160]), flush=True)


def play():
    tap('All I Want for Christmas Is You', pkg=PKG)
    time.sleep(5)
    # Tapping a song opens the player on this build; the back gesture puts the page back on Home
    # with the pill along its foot, which is the frame that matters here.
    adb('shell', 'input', 'keyevent', '4')
    time.sleep(3)


adb('wait-for-device')
adb('install', '-r', glob.glob('app/build/outputs/apk/foss/debug/*.apk')[0])
adb('shell', 'am', 'force-stop', PKG)
adb('shell', 'am', 'start', '-n', MAIN)
wait_label('Home', seconds=90)
time.sleep(8)

shot('play', play)
shot('home_pill', lambda: screen('pass_home_pill'))
shot('player', lambda: (tap('All I Want for Christmas Is You', pkg=PKG), time.sleep(4), screen('pass_player')))
shot('lyrics', lambda: (tap('Lyrics', pkg=PKG), time.sleep(4), screen('pass_lyrics')))
print('PILL SHOTS DONE', flush=True)
