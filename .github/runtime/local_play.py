#!/usr/bin/env python3
"""A playing state without a stream, so motion can be photographed.

Nothing can stream from this emulator: YouTube refuses an unsigned connection, so the pill, the
player and the lyric line would never appear in a moving state in any frame. This pushes one short
audio file onto the phone, lets the phone's own media index pick it up, and plays it through the
app's own Local files path. No test hook, no stub source, nothing that is not in the release build:
the same screen a person would use for their own files.
"""
import glob
import math
import struct
import time
import wave

import re
from nav_shots import *
from playback_check import tree

TONE = '/sdcard/Music/Oris motion test.wav'


def shot(name, fn):
    try:
        fn()
        print('SHOT ' + name, flush=True)
    except Exception as err:
        print('SHOT_FAILED %s %s %s' % (name, type(err).__name__, str(err)[:160]), flush=True)


def make_tone(path='/tmp/oris_motion_test.wav', seconds=24, rate=22050):
    """A quiet tone with a beat every half second: enough for the app to have a real duration and a
    moving position, and short enough to push quickly."""
    with wave.open(path, 'w') as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(rate)
        frames = bytearray()
        for n in range(rate * seconds):
            t = n / rate
            beat = math.exp(-8.0 * (t % 0.5)) * 0.5
            value = int(32767 * 0.12 * (math.sin(2 * math.pi * 220 * t) + beat))
            frames += struct.pack('<h', max(-32768, min(32767, value)))
        w.writeframes(bytes(frames))
    return path


def push_tone():
    local = make_tone()
    adb('push', local, TONE)
    # The phone's media index is what Local files reads, so the file is scanned in rather than the
    # app being told about it.
    adb('shell', 'am', 'broadcast', '-a', 'android.intent.action.MEDIA_SCANNER_SCAN_FILE',
        '-d', 'file://' + TONE)
    time.sleep(3)


def grant_audio():
    """The emulator boots with no grant, so the app's own Allow access button raises the system
    dialog and the fixture then sat on that dialog and tapped nothing. pm grant is the fallback
    the parent allowed: it takes the dialog out of the picture so the page lists its files."""
    for perm in ('android.permission.READ_MEDIA_AUDIO', 'android.permission.READ_EXTERNAL_STORAGE'):
        try:
            adb('shell', 'pm', 'grant', PKG, perm)
            print('GRANTED %s' % perm, flush=True)
        except Exception as err:
            print('GRANT_SKIPPED %s %s' % (perm, type(err).__name__), flush=True)


def open_local_files():
    tap('Library', pkg=PKG)
    time.sleep(3)
    # The shortcut's label is a plain Text with clickable=false, so tapping the word did nothing
    # and the shot stayed on the library. The icon above it is inside the clickable row.
    adb('shell', 'input', 'tap', '883', '570')
    time.sleep(4)
    # The page's own gate, if it is still up after the grant, and the system dialog it raises.
    try:
        tap('Allow access', pkg=PKG)
        time.sleep(2)
    except Exception as err:
        print('ALLOW_SKIPPED %s' % type(err).__name__, flush=True)
    for label in ('ALLOW', 'Allow', 'While using the app'):
        try:
            tap(label)
            print('DIALOG %s' % label, flush=True)
            time.sleep(2)
            break
        except Exception:
            continue


def tap_contains(part, seconds=15):
    """Tap the first node whose text or description contains part. The file row's label carries the
    extension, so an exact match on the bare title found nothing and the fixture never played."""
    end = time.monotonic() + seconds
    while time.monotonic() < end:
        for node in tree().iter('node'):
            text = (node.get('text') or '') + ' ' + (node.get('content-desc') or '')
            if part.lower() in text.lower() and node.get('bounds'):
                b = list(map(int, re.findall(r'\d+', node.get('bounds'))))
                adb('shell', 'input', 'tap', str((b[0]+b[2])//2), str((b[1]+b[3])//2))
                time.sleep(1)
                return text.strip()
        time.sleep(1)
    raise AssertionError('no node containing %r' % part)


def play_local():
    # Local files opens on its folder list; the tone lives one level in.
    folder = tap_contains('Music', seconds=12)
    print('FOLDER %s' % folder, flush=True)
    time.sleep(3)
    row = tap_contains('motion', seconds=12)
    print('ROW %s' % row, flush=True)
    time.sleep(5)


adb('wait-for-device')
adb('install', '-r', glob.glob('app/build/outputs/apk/foss/debug/*.apk')[0])
shot('push', push_tone)
shot('grant', grant_audio)
adb('shell', 'am', 'force-stop', PKG)
adb('shell', 'am', 'start', '-n', MAIN)
wait_label('Home', seconds=90)
time.sleep(8)
shot('local_files', open_local_files)
shot('playing', play_local)
shot('playing_page', lambda: screen('pass_playing'))
shot('back_home', lambda: (adb('shell', 'input', 'keyevent', '4'), time.sleep(3),
                           screen('pass_playing_home')))
shot('player_open', lambda: (tap_contains('motion', seconds=12), time.sleep(4),
                             screen('pass_playing_player')))
print('LOCAL PLAY DONE', flush=True)
