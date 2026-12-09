#!/usr/bin/env python3
"""A foreign app's sound without a focus request must pause Oris, and Oris must resume on
its own once that sound stops - the reels case. The noisy neighbour is a debug activity
playing a tone with USAGE_MEDIA and no focus call."""
from playback_check import adb, wait_label, PKG
import glob
import re
import subprocess
import time

COMPONENT = PKG + '/com.orismusic.client.debug.LocalPlaybackCheckActivity'
NOISY = PKG + '/com.orismusic.client.debug.NoisyNeighbourCheckActivity'

def playing():
    return '3' in re.findall(r'state=(\d)', adb('shell', 'dumpsys', 'media_session').decode())

adb('wait-for-device')
adb('shell', 'input', 'keyevent', '82')
adb('install', '-r', glob.glob('app/build/outputs/apk/foss/debug/*.apk')[0])
adb('shell', 'am', 'force-stop', PKG)
adb('shell', 'am', 'start', '-n', COMPONENT, '-f', '0x10008000', '--ez', 'fixtures', 'true')
wait_label('Local audio playing', seconds=30)
assert playing(), 'fixture tone is not playing at start'

# Foreign sound for five seconds; the watcher pauses after its 1.5s blip guard.
adb('shell', 'am', 'start', '-n', NOISY, '-f', '0x10008000', '--el', 'duration_ms', '5000')
time.sleep(3)
assert not playing(), 'foreign sound did not pause playback within 3s'
print('FOCUS: paused while the neighbour made noise', flush=True)

# The neighbour stops at ~5s; the resume guard fires 0.9s after the quiet config lands.
end = time.monotonic() + 12
while time.monotonic() < end:
    if playing():
        break
    time.sleep(1)
assert playing(), 'playback did not resume after the foreign sound stopped'
print('FOCUS: resumed after the neighbour stopped', flush=True)

# A manual pause must NOT be undone: pause via key event, wait past the resume window.
adb('shell', 'input', 'keyevent', '127')
time.sleep(3)
assert not playing(), 'media pause keyevent did not pause playback'
time.sleep(2)
assert not playing(), 'playback resumed on its own after a manual pause'
print('FOCUS: a manual pause stays paused', flush=True)
