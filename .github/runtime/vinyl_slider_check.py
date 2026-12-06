#!/usr/bin/env python3
"""Vinyl player with the restyled volume slider, from the fake-state skin check."""
import time
from playback_check import adb, wait_label, screen, PKG

adb('shell', 'am', 'start', '-n', PKG+'/com.orismusic.client.debug.PlayerSkinCheckActivity', '--es', 'skin', 'label')
time.sleep(6)
wait_label('Slow Orbit', 30)
time.sleep(2)
screen('vinyl_volume_slider')
