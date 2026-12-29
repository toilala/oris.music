#!/usr/bin/env python3
"""Back from the player closes the player, never the app.

He reported that back from the full player dropped him on the phone's launcher: the gesture
reached nothing and the activity finished. This presses the real back key on the player and on the
words page above it, and asserts the app is still in front and the player is the thing that closed.

The player is opened by intent rather than by tapping the mini player: the pill is not reliably
reachable on the emulator, and a check that cannot reach the player tests nothing.
"""
import re
import time

from playback_check import adb, PKG, screen, tree, wait_label

TONE = PKG + '/com.orismusic.client.debug.LocalPlaybackCheckActivity'
MAIN = PKG + '/com.orismusic.client.MainActivity'


def texts():
    return [(n.get('text') or '') for n in tree().iter('node')]


def descriptions():
    return [(n.get('content-desc') or '') for n in tree().iter('node')]


def focused():
    out = adb('shell', 'dumpsys', 'window', 'displays').decode(errors='replace')
    match = re.search(r'mCurrentFocus=Window\{[^}]*\s(\S+/\S+)\}', out)
    if not match:
        match = re.search(r'mFocusedApp=.*?\s(\S+/\S+)', out)
    return match.group(1) if match else ''


def in_front(where):
    focus = focused()
    print('FOCUS %s %s' % (where, focus), flush=True)
    assert PKG in focus, where + ': the app is not in front after back, focus is ' + focus


def player_open():
    """The player's own marks: the close chevron and the bottom row are on the face itself, so
    this holds for every face, unlike a label that only lives in the tray."""
    descs = descriptions()
    return 'Close' in descs and ('Up next' in descs or 'Lyrics' in descs)


def open_player(tag):
    # A cold start, so the extra is the activity's own intent: a warm activity receives it as a new
    # intent instead, and the debug reader only looks at the one the activity was created with.
    adb('shell', 'am', 'force-stop', PKG)
    adb('shell', 'am', 'start', '-n', TONE)
    time.sleep(6)
    adb('shell', 'am', 'start', '-n', MAIN, '--ez', 'open_player', 'true')
    deadline = time.time() + 25
    while time.time() < deadline:
        if player_open():
            time.sleep(1)
            screen(tag)
            return
        time.sleep(0.5)
    print('DESCS ' + ' | '.join(d for d in descriptions() if d)[:400], flush=True)
    raise AssertionError(tag + ': the player did not open')


def size():
    out = adb('shell', 'wm', 'size').decode()
    w, h = out.strip().split(' ')[-1].split('x')
    return int(w), int(h)


adb('shell', 'am', 'force-stop', PKG)
# A local tone, so the player has a song without asking the network for one.
adb('shell', 'am', 'start', '-n', TONE)
time.sleep(6)
adb('shell', 'am', 'start', '-n', MAIN)
wait_label('Home', seconds=60)
time.sleep(2)
in_front('home')

# 1. Back on the player: the player closes, the app stays.
open_player('back_player_open')
adb('shell', 'input', 'keyevent', '4')
time.sleep(2)
screen('back_after_player')
in_front('player back')
assert not player_open(), 'back on the player did not close it'
wait_label('Home', seconds=20)
print('BACK_PLAYER_OK back closed the player and left the app in front', flush=True)

# 2. Back on the words page: the page closes, the player stays.
open_player('back_player_again')
w, h = size()
adb('shell', 'input', 'swipe', str(w // 2), str(int(h * 0.55)), str(w // 2), str(int(h * 0.28)), '260')
time.sleep(2)
screen('back_lyrics_open')
adb('shell', 'input', 'keyevent', '4')
time.sleep(2)
screen('back_after_lyrics')
in_front('lyrics back')
assert player_open(), 'back on the words page closed the player too, not just the page'
print('BACK_LYRICS_OK back closed the words page and kept the player', flush=True)
print('BACK_OK the player takes back on both pages', flush=True)
