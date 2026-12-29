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

def resumed():
    out = adb('shell', 'dumpsys', 'activity', 'activities').decode(errors='replace')
    return FACE.split('/')[1] in out and 'mResumedActivity' in out


for extra, name in SKINS:
    adb('shell', 'am', 'force-stop', PKG)
    started = adb('shell', 'am', 'start', '-n', FACE, '--es', 'skin', extra).decode(errors='replace').strip()
    print('START ' + name + ' :: ' + started.replace('\n', ' '), flush=True)
    # A cold start on the runner is slow, and a screenshot taken before the activity is on screen
    # is a black frame that says nothing about the face. Wait for it, and say so if it never comes.
    deadline = time.time() + 45
    while time.time() < deadline:
        if resumed():
            break
        time.sleep(1)
    else:
        print('NOT_RESUMED ' + name, flush=True)
    time.sleep(3)
    screen_small('face_' + name, width=520)
    print('FRAME face=' + name, flush=True)
