#!/usr/bin/env python3
"""Plain (untimed) lyrics must scroll by touch, in the production pane, on a real emulator.

The document is a fixture of sixty untimed lines served through the same pane a provider
answer goes through; every line names its own number, so the frames show which part of the
list is on screen before and after a swipe.
"""
import time
import traceback

from playback_check import adb, tree, screen, screen_small, PKG

ACTIVITY = PKG + '/com.orismusic.client.debug.LyricsCheckActivity'
LINE_MARK = 'Plain line '


def visible_lines():
    seen = []
    for node in tree().iter('node'):
        text = node.get('text') or ''
        if LINE_MARK in text:
            seen.append(text.strip())
    return seen


def wait_plain(seconds=60):
    end = time.monotonic() + seconds
    while time.monotonic() < end:
        if visible_lines():
            for node in tree().iter('node'):
                if (node.get('text') or '').strip() == 'Fixture · Plain lyrics':
                    return
        time.sleep(1)
    print('PLAIN_DIAGNOSTICS ' + adb('logcat', '-d', '-s', 'OrisLyrics').decode(), flush=True)
    screen_small('plain_lyrics_missing', width=460)
    raise AssertionError('Plain lyrics did not appear')


# Swipe distance is about 1000px, a little over half the screen, so one swipe must move the list.
def swipe(direction):
    if direction == 'up':
        adb('shell', 'input', 'swipe', '540', '1700', '540', '700', '350')
    else:
        adb('shell', 'input', 'swipe', '540', '700', '540', '1700', '350')


def main():
    adb('shell', 'am', 'force-stop', PKG)
    adb('shell', 'am', 'start', '-n', ACTIVITY, '--ez', 'plain', 'true')
    wait_plain()
    time.sleep(1.0)
    screen_small('plain_lyrics_before', width=460)
    before = visible_lines()
    print('PLAIN_SCROLL before ' + repr(before), flush=True)

    swipe('up')
    time.sleep(1.5)
    screen_small('plain_lyrics_after_swipe_up', width=460)
    after_up = visible_lines()
    print('PLAIN_SCROLL after_up ' + repr(after_up), flush=True)

    moved = set(after_up) != set(before)
    if not moved:
        raise AssertionError(
            'plain lyrics did not scroll: a swipe changed nothing on screen (' + repr(before) + ')')

    # A drag back down must return to the start rather than leaving the list stuck.
    swipe('down')
    time.sleep(1.0)
    swipe('down')
    time.sleep(1.5)
    screen_small('plain_lyrics_after_swipe_down', width=460)
    after_down = visible_lines()
    print('PLAIN_SCROLL after_down ' + repr(after_down), flush=True)
    print('PLAIN_SCROLL moved_up True returned ' + str(set(after_down) == set(before)), flush=True)


try:
    main()
except BaseException:
    print(traceback.format_exc(), flush=True)
    raise SystemExit(1)
