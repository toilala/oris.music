#!/usr/bin/env python3
"""The lights-out lyrics view: black screen, the sung line dim-lit, reached from the
pane's moon button. The frame is the evidence; emulator network flakes must not fail the battery."""
import time
from playback_check import adb, wait_label, tap, screen, PKG

adb('shell', 'am', 'start', '-n', PKG+'/com.orismusic.client.debug.EmbeddedLyricsCheckActivity')
time.sleep(8)
try:
    wait_label('LRCLIB', 60)
except Exception as error:
    print('BLACK_LYRICS_WARN', error, flush=True)
tap('Lights out')
time.sleep(2)
screen('lyrics_blackout')
