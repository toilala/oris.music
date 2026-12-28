#!/usr/bin/env python3
"""One frame per face, straight from the face activity.

The player's own frames need playback: a tone that resolves, a pill to tap, a player to open. Each
of those can fail for reasons that have nothing to do with the face, and when one does there is no
frame at all. This draws the face itself from a fixed state instead, so a frame of a face depends on
the face and nothing else.
"""
import time

from playback_check import adb, PKG, screen_small

FACE = PKG + '/com.orismusic.client.debug.PlayerSkinCheckActivity'
# The activity matches the extra against the enum name lowercased, so the extra is
# lowercase and the frame keeps the face's own name.
SKINS = (('sleeve', 'Sleeve'), ('oris', 'Oris'), ('label', 'Label'))

adb('wait-for-device')
adb('shell', 'input', 'keyevent', '82')

for extra, name in SKINS:
    adb('shell', 'am', 'force-stop', PKG)
    adb('shell', 'am', 'start', '-n', FACE, '--es', 'skin', extra)
    # The face settles its own art and colour from the preview covers, so a few seconds is the
    # whole wait: there is no network here and nothing to resolve.
    time.sleep(6)
    screen_small('face_' + name, width=520)
    print('FRAME face=' + name, flush=True)
