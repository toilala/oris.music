#!/usr/bin/env python3
"""The pill, the player and the lyric line: the surfaces that only exist once something plays.

No frame had ever shown the pill, because the fixture never started a song. This is its own check
rather than part of the surface pass, because playing changes what every later shot sees.

It also answers a question the frames could not: whether tapping a song row actually starts
playback and opens the player on this build. It records what is on screen immediately after the tap
instead of assuming, so a bug there is a finding rather than a workaround.
"""
import glob
import time

from nav_shots import *


def has(label):
    return any(label in (n.get('text'), n.get('content-desc')) for n in tree().iter('node'))


def shot(name, fn):
    try:
        fn()
        print('SHOT ' + name, flush=True)
    except Exception as err:
        print('SHOT_FAILED %s %s %s' % (name, type(err).__name__, str(err)[:160]), flush=True)


def tap_song():
    # The seeded fixture songs are not what Home shows: the feed is real content, so the row that
    # is actually on the page is the one to tap. This is the row the failure frame showed.
    tap('Billie Jean', pkg=PKG)
    time.sleep(5)
    screen('pass_after_tap')
    dump_tree('after_tap')
    print('AFTER TAP player_open=%s pause=%s lyrics=%s' % (has('Lyrics'), has('Pause'), has('Queue')),
          flush=True)


adb('wait-for-device')
adb('install', '-r', glob.glob('app/build/outputs/apk/foss/debug/*.apk')[0])
adb('shell', 'am', 'force-stop', PKG)
adb('shell', 'am', 'start', '-n', MAIN)
wait_label('Home', seconds=90)
time.sleep(8)

shot('tap_song', tap_song)
shot('home_pill', lambda: (adb('shell', 'input', 'keyevent', '4') if has('Lyrics') else None,
                           time.sleep(3), screen('pass_home_pill')))
shot('player', lambda: (tap('Billie Jean', pkg=PKG), time.sleep(5), screen('pass_player')))
shot('lyrics', lambda: (tap('Lyrics', pkg=PKG), time.sleep(4), screen('pass_lyrics')))
print('PILL SHOTS DONE', flush=True)
