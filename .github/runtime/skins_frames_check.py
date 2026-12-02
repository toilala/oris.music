#!/usr/bin/env python3
"""One full-screen frame per player skin from the debug skin harness. No playback."""
import glob
import time
from playback_check import adb, emit_image, PKG, OUT

ACT = PKG + '/com.orismusic.client.debug.PlayerSkinCheckActivity'

adb('wait-for-device')
adb('shell', 'input', 'keyevent', '82')
adb('install', '-r', glob.glob('app/build/outputs/apk/foss/debug/*.apk')[0])

for skin in ['meridian', 'ledger', 'stage', 'cd', 'tide', 'label', 'verse', 'sleeve']:
    adb('shell', 'am', 'force-stop', PKG)
    out = adb('shell', 'am', 'start', '-n', ACT, '--es', 'skin', skin).decode(errors='replace')
    print('SKIN_START', skin, '|', ' '.join(out.split())[:140], flush=True)
    if 'Error' in out or 'does not exist' in out:
        raise AssertionError('am start failed for ' + skin)
    data = b''
    for attempt in range(4):
        time.sleep(5)
        data = adb('exec-out', 'screencap', '-p')
        if len(data) > 60000:
            break
        print('SKIN_RETRY', skin, attempt, len(data), flush=True)
    open(f'{OUT}/skin_{skin}.png', 'wb').write(data)
    emit_image('skin_' + skin, data)

adb('shell', 'am', 'force-stop', PKG)
print('SKIN_FRAMES_OK', flush=True)
