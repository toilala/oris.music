#!/usr/bin/env python3
"""One frame per face, straight from the face activity.

The player's own frames need playback: a tone that resolves, a pill to tap, a player to open. Each
of those can fail for reasons that have nothing to do with the face, and when one does there is no
frame at all. This draws the face itself from a fixed state instead, so a frame of a face depends on
the face and nothing else.

A frame that has not been drawn yet is black, and a black frame is not evidence of anything. The
debug build on this emulator takes five seconds to put its first frame up and compiles Compose on
the main thread while it does, so a fixed sleep raced it and every capture came back as an empty
surface. The capture is gated on the frame itself now: the screen is sampled until it is lit, the
mean luma of the frame that ships is printed with it, and a frame that never lights fails the run
instead of being published as if it showed something.
"""
import os
import subprocess
import time

from playback_check import adb, OUT, PKG, emit_image, ensure_ffmpeg

FACE = PKG + '/com.orismusic.client.debug.PlayerSkinCheckActivity'
# The activity matches the extra against the enum name lowercased, so the extra is
# lowercase and the frame keeps the face's own name.
SKINS = (('sleeve', 'Sleeve'), ('oris', 'Oris'), ('label', 'Label'))
# A face is a lit surface: the field, the cover, the words. Even the darkest of them sits well
# above this, and an undrawn surface sits at almost nothing.
LIT = 30


def mean_luma(png):
    """Mean luma of a PNG frame, 0..255. None when it cannot be measured."""
    tmp = OUT + '/.luma.png'
    open(tmp, 'wb').write(png)
    if not ensure_ffmpeg():
        return None
    r = subprocess.run(['ffmpeg', '-v', 'error', '-i', tmp, '-vf', 'scale=1:1',
                        '-f', 'rawvideo', '-pix_fmt', 'gray', '-'], capture_output=True)
    if r.returncode != 0 or len(r.stdout) < 1:
        return None
    return r.stdout[0]


def lit_frame(timeout=60):
    """Wait until the screen actually shows something, then hand back that frame."""
    end = time.monotonic() + timeout
    best = None
    png = b''
    while time.monotonic() < end:
        png = adb('exec-out', 'screencap', '-p')
        luma = mean_luma(png)
        if luma is None:
            return None, png
        best = luma if best is None else max(best, luma)
        if luma >= LIT:
            return luma, png
        time.sleep(1.5)
    return best, png


def emit_frame(name, png, width=520):
    """The frame that was measured, small enough that several fit in one rendered log window."""
    src = OUT + '/face_' + name + '.png'
    open(src, 'wb').write(png)
    if ensure_ffmpeg():
        small = OUT + '/face_' + name + '.jpg'
        r = subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', src,
                            '-vf', 'scale=%d:-1' % width, '-q:v', '7', small], capture_output=True)
        if r.returncode == 0 and os.path.exists(small):
            emit_image(name, open(small, 'rb').read())
            return
    emit_image(name, png)


adb('wait-for-device')
# A sleeping emulator screencaps as a black screen that has nothing to do with the face.
adb('shell', 'input', 'keyevent', 'KEYCODE_WAKEUP')
try:
    adb('shell', 'wm', 'dismiss-keyguard')
except Exception:
    pass

for extra, name in SKINS:
    adb('shell', 'am', 'force-stop', PKG)
    # -W blocks until the activity is displayed, so the wait starts from the first frame the
    # system has actually put on screen rather than from the moment the launch was requested.
    start = adb('shell', 'am', 'start', '-W', '-n', FACE, '--es', 'skin', extra)
    print('START face=' + name + ' ' + start.decode('utf-8', 'replace').strip().replace('\n', ' | '),
          flush=True)
    luma, png = lit_frame()
    emit_frame(name, png)
    print('FRAME face=%s luma=%s' % (name, luma), flush=True)
    assert luma is not None, 'FRAME UNREADABLE face=' + name
    assert luma >= LIT, (
        'FRAME BLACK face=%s luma=%d - the screen never lit up after the face was displayed, so '
        'this frame shows nothing and cannot stand as evidence' % (name, luma))

# The device log travels with the frames: a frame that looks wrong is diagnosed from the log
# rather than guessed at.
try:
    open(OUT + '/face-logcat.txt', 'wb').write(adb('shell', 'logcat', '-d'))
except Exception:
    pass
print('FRAMES lit: ' + ', '.join(n for _, n in SKINS), flush=True)
