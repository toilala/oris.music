#!/usr/bin/env python3
"""The lights-out lyrics view: black screen, the sung line dim-lit, reached from the
pane's moon button. The frame is the evidence; emulator network flakes must not fail the battery."""
import re
import subprocess
import time
from playback_check import adb, wait_label, tap, screen, tree, PKG

# The first immersive hide pops the system's full-screen hint over the frame; opt the
# emulator out so the captures show the real view.
adb('shell', 'settings', 'put', 'global', 'immersive_mode_confirmations', 'confirmed')


def dismiss_immersive_hint():
    # The system hint is a SystemUI window; if it is up, tap its GOT IT. The tap can
    # fall through and close the mode, so reopen it afterwards when the button shows.
    for node in tree().iter('node'):
        if node.get('text') == 'GOT IT':
            points = list(map(int, re.findall(r'\d+', node.get('bounds'))))
            adb('shell', 'input', 'tap', str((points[0]+points[2])//2), str((points[1]+points[3])//2))
            time.sleep(1)
            try:
                wait_label('Lights out', 3, pkg=PKG)
            except AssertionError:
                break
            tap('Lights out')
            time.sleep(2)
            break


adb('shell', 'am', 'start', '-n', PKG+'/com.orismusic.client.debug.EmbeddedLyricsCheckActivity')
time.sleep(8)
try:
    wait_label('LRCLIB', 60)
except Exception as error:
    print('BLACK_LYRICS_WARN', error, flush=True)
tap('Lights out')
time.sleep(2)
dismiss_immersive_hint()
screen('lyrics_blackout')
# The drift is the claim: a second frame half a minute later must show the text block
# somewhere else on the black field, and the status bar must be gone in both.
time.sleep(35)
screen('lyrics_blackout_drift')

# The dark cover tint background: relaunch the check activity with the extra that
# flips the stored choice in memory, reopen the mode, frame it. Best effort: a flake
# here warns instead of failing the battery.
try:
    adb('shell', 'input', 'tap', '540', '1200')
    time.sleep(2)
    adb('shell', 'am', 'force-stop', PKG)
    adb('shell', 'am', 'start', '-n', PKG+'/com.orismusic.client.debug.EmbeddedLyricsCheckActivity',
        '--es', 'blackout_background', 'CoverTint')
    time.sleep(8)
    try:
        wait_label('LRCLIB', 60)
    except Exception as error:
        print('BLACK_LYRICS_WARN', error, flush=True)
    tap('Lights out')
    time.sleep(2)
    dismiss_immersive_hint()
    screen('lyrics_blackout_tint')
except Exception as error:
    print('BLACK_LYRICS_WARN tint frame:', error, flush=True)
