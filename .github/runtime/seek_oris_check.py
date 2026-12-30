#!/usr/bin/env python3
"""A frame of the Oris face's seek row, drawn by the app's own face preview.

The handle on that face is drawn in the page's own colour so it reads as a notch in the white
line instead of a white disc on it. The preview activity renders the same face through the same
code as the player, so this photographs the row without needing a song or a signed-in session.
"""
import glob
import time

from playback_check import adb, emit_image, PKG, OUT

ACT = PKG + '/com.orismusic.client.debug.PlayerSkinCheckActivity'

adb('wait-for-device')
adb('install', '-r', glob.glob('app/build/outputs/apk/foss/debug/*.apk')[0])

for name, weight, thumb in (('medium', 'Medium', 'Always'), ('thin', 'Thin', 'Always')):
    adb('shell', 'am', 'force-stop', PKG)
    out = adb('shell', 'am', 'start', '-n', ACT, '--es', 'skin', 'oris',
              '--es', 'seekWeight', weight, '--es', 'seekThumb', thumb).decode(errors='replace')
    print('ORIS_SEEK_START', name, weight, thumb, '|', ' '.join(out.split())[:120], flush=True)
    if 'Error' in out or 'does not exist' in out:
        raise AssertionError('am start failed for ' + name)
    data = b''
    for attempt in range(4):
        time.sleep(5)
        data = adb('exec-out', 'screencap', '-p')
        if len(data) > 60000:
            break
        print('ORIS_SEEK_RETRY', name, attempt, len(data), flush=True)
    open(f'{OUT}/seek_oris_{name}.png', 'wb').write(data)
    emit_image('seek_oris_' + name, data)

adb('shell', 'am', 'force-stop', PKG)
print('ORIS_SEEK_OK', flush=True)
