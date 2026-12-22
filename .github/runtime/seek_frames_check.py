#!/usr/bin/env python3
"""One frame of the wash face per seek state: the three weights with the thumb at rest, and
the thumb that waits for a finger. No playback."""
import glob
import time
from playback_check import adb, emit_image, PKG, OUT

ACT = PKG + '/com.orismusic.client.debug.PlayerSkinCheckActivity'

adb('wait-for-device')
adb('shell', 'input', 'keyevent', '82')
adb('install', '-r', glob.glob('app/build/outputs/apk/foss/debug/*.apk')[0])

STATES = [
    ('thin', 'Thin', 'Always'),
    ('medium', 'Medium', 'Always'),
    ('thick', 'Thick', 'Always'),
    ('drag', 'Thin', 'Drag'),
]

for name, weight, thumb in STATES:
    adb('shell', 'am', 'force-stop', PKG)
    out = adb('shell', 'am', 'start', '-n', ACT, '--es', 'skin', 'wash',
              '--es', 'seekWeight', weight, '--es', 'seekThumb', thumb).decode(errors='replace')
    print('SEEK_START', name, weight, thumb, '|', ' '.join(out.split())[:120], flush=True)
    if 'Error' in out or 'does not exist' in out:
        raise AssertionError('am start failed for ' + name)
    data = b''
    for attempt in range(4):
        time.sleep(5)
        data = adb('exec-out', 'screencap', '-p')
        if len(data) > 60000:
            break
        print('SEEK_RETRY', name, attempt, len(data), flush=True)
    open(f'{OUT}/seek_{name}.png', 'wb').write(data)
    emit_image('seek_' + name, data)

adb('shell', 'am', 'force-stop', PKG)
print('SEEK_FRAMES_OK', flush=True)
