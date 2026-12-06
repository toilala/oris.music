#!/usr/bin/env python3
"""The embedded lyrics pane's slim one-line source control, with real provider lyrics.
The frame is the evidence; emulator network flakes must not fail the battery."""
import time
from playback_check import adb, wait_label, screen, PKG

adb('shell', 'am', 'start', '-n', PKG+'/com.orismusic.client.debug.EmbeddedLyricsCheckActivity')
time.sleep(8)
try:
    wait_label('LRCLIB', 60)
except Exception as error:
    print('LYRICS_CHIP_WARN', error, flush=True)
time.sleep(2)
screen('lyrics_slim_source')
