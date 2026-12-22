#!/usr/bin/env python3
"""Prove the upward swipe opens the words, with real touches through the app's own detector.

Two legs: a pull up on the artwork, and a pull up on the lower half of the page, which used to be
a dead zone. Both must land on the lyrics page, asserted from the tree, and both are screenshotted.
"""
import time

from playback_check import adb, PKG, screen, tree, wait_label, tap, tap_mini_any

COMPONENT = PKG + '/com.orismusic.client.debug.LocalPlaybackCheckActivity'
MAIN = PKG + '/com.orismusic.client.MainActivity'
LYRICS = 'Lyrics page'


def resumed():
    out = adb('shell', 'dumpsys', 'activity', 'activities').decode()
    return out.split('mResumedActivity:')[-1].splitlines()[0]


def has_label(fragment):
    return any(fragment in (n.get('text'), n.get('content-desc')) for n in tree().iter('node'))


def wait_state(fragment, seconds=12):
    end = time.monotonic() + seconds
    while time.monotonic() < end:
        if has_label(fragment):
            return True
        time.sleep(0.5)
    return False


def size():
    out = adb('shell', 'wm', 'size').decode()
    w, h = out.strip().split(' ')[-1].split('x')
    return int(w), int(h)


def swipe_up(x, y_from, y_to, ms=260):
    adb('shell', 'input', 'swipe', str(x), str(y_from), str(x), str(y_to), str(ms))
    time.sleep(0.9)


# A local tone playing, then the app in front, so the mini player exists to open the player from.
adb('shell', 'am', 'force-stop', PKG)
adb('shell', 'am', 'start', '-n', COMPONENT)
wait_label('Local audio playing', seconds=30)
time.sleep(2)
for _ in range(3):
    adb('shell', 'am', 'start', '-n', MAIN, '-f', '0x04000000')
    time.sleep(2)
    if 'MainActivity' in resumed():
        break


# Open the player from the mini player with the tap every other check uses: the pill's clickable
# ancestor that owns a transport button. The old local finder took the first clickable ancestor,
# tapped a container, and this check spent every run photographing Home.
tap_mini_any(['Runtime local tone'])
time.sleep(2.5)
screen('swipe_lyrics_player')
assert wait_state('Sleep timer', seconds=20), 'the player did not open from the mini player'

w, h = size()
# What the player is offering, before any swipe: if the words are one tap away but not one pull
# away, the difference is the gesture, not the page.
print('DESCS ' + ' | '.join(sorted({d for n in tree().iter('node') for d in [n.get('content-desc')] if d})), flush=True)
# Leg one: a pull up in the middle of the player.
adb('shell', 'input', 'swipe', str(w // 2), str(int(h * 0.55)), str(w // 2), str(int(h * 0.28)), '260')
time.sleep(1.2)
screen('swipe_lyrics_from_cover')
first = wait_state(LYRICS, seconds=12)

# Leg two, only if the page opened and was closed again.
if first:
    for attempt in range(3):
        if not has_label(LYRICS):
            break
        if attempt == 0:
            adb('shell', 'input', 'keyevent', 'KEYCODE_BACK')
        else:
            adb('shell', 'input', 'swipe', str(w // 2), str(int(h * 0.58)), str(w // 2), str(int(h * 0.94)), '240')
        time.sleep(1.4)
    adb('shell', 'input', 'swipe', str(w // 2), str(int(h * 0.72)), str(w // 2), str(int(h * 0.40)), '260')
    time.sleep(1.2)
    screen('swipe_lyrics_from_page')
    second = wait_state(LYRICS, seconds=12)
else:
    second = False

if not first:
    # Fall back to the capsule's own lyrics control: if the words open from there, the page is
    # fine and only the pull is missing, which is what the frame then shows.
    tap('Lyrics')
    time.sleep(1.5)
    screen('swipe_lyrics_tap_fallback')
    print('TAP FALLBACK opened=' + str(has_label(LYRICS)), flush=True)
    print('DESCS AFTER TAP ' + ' | '.join(sorted({d for n in tree().iter('node') for d in [n.get('content-desc')] if d})), flush=True)
assert first, 'an upward pull on the player did not open the lyrics page'
assert second, 'an upward pull below the artwork did not open the lyrics page'
print('SWIPE_LYRICS_OK both legs opened the lyrics page')
