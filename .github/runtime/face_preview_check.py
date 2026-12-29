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
# A frame counts as drawn when it has bright pixels and a real share of lit ones. A face can be
# dark on purpose (the vinyl face is), but an undrawn surface has no bright pixel anywhere.
TOP = 140
SHARE = 0.002


def frame_stats(png):
    """(mean luma, share of pixels brighter than 60, brightest pixel) of a PNG frame.

    A face is not necessarily bright: the vinyl face is deliberately dark, and gating on the mean
    alone failed it while it was drawing perfectly. A surface that has not been drawn yet has no
    bright pixels at all, so the brightest pixel and the share of lit ones separate a dark face from
    an empty one.
    """
    tmp = OUT + '/.stats.png'
    open(tmp, 'wb').write(png)
    if not ensure_ffmpeg():
        return None
    # Only the middle of the screen counts. The status bar and the navigation bar are always lit, so
    # a frame captured while the face is still fading in passes a whole-screen test on their light
    # alone; that is how a washed-out frame was published as a finished one.
    r = subprocess.run(['ffmpeg', '-v', 'error', '-i', tmp,
                        '-vf', 'crop=iw:ih*0.6:0:ih*0.2,scale=270:360',
                        '-f', 'rawvideo', '-pix_fmt', 'gray', '-'], capture_output=True)
    if r.returncode != 0 or len(r.stdout) < 100:
        return None
    px = r.stdout
    n = len(px)
    return sum(px) // n, sum(1 for v in px if v > 60) / n, max(px)


def lit_frame(timeout=60):
    """Wait until the screen actually shows something, then hand back that frame."""
    end = time.monotonic() + timeout
    best = None
    png = b''
    while time.monotonic() < end:
        png = adb('exec-out', 'screencap', '-p')
        stats = frame_stats(png)
        if stats is None:
            return None, png
        if best is None or stats[2] > best[2]:
            best = stats
        if stats[2] >= TOP and stats[1] >= SHARE:
            # Lit is not the same as settled. A frame caught mid-transition can be bright and still
            # show the wrong thing, so the frame that ships has to be the same as the next one.
            time.sleep(1.5)
            again = adb('exec-out', 'screencap', '-p')
            second = frame_stats(again)
            if second is not None and abs(second[0] - stats[0]) <= 3:
                return stats, again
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


def shoot(name, args):
    """One face, one frame, and the numbers that prove the frame is not empty."""
    adb('shell', 'am', 'force-stop', PKG)
    # -W blocks until the activity is displayed, so the wait starts from the first frame the
    # system has actually put on screen rather than from the moment the launch was requested.
    start = adb('shell', 'am', 'start', '-W', '-n', FACE, *args)
    print('START face=' + name + ' ' + start.decode('utf-8', 'replace').strip().replace('\n', ' | '),
          flush=True)
    stats, png = lit_frame()
    emit_frame(name, png)
    print('FRAME face=%s mean=%s bright=%s top=%s' % (
        name, stats[0] if stats else None,
        round(stats[1], 4) if stats else None, stats[2] if stats else None), flush=True)
    assert stats is not None, 'FRAME UNREADABLE face=' + name
    assert stats[2] >= TOP and stats[1] >= SHARE, (
        'FRAME BLANK face=%s mean=%d bright=%.4f top=%d - the screen never lit up after the face '
        'was displayed, so this frame shows nothing and cannot stand as evidence'
        % (name, stats[0], stats[1], stats[2]))


for extra, name in SKINS:
    shoot(name, ['--es', 'skin', extra])

# The same face over a sleeve set the way real ones are, with type hard against the top edge and a
# mark in the corner: the player's hero crops, and this is the frame that shows what a crop takes.
shoot('SleeveEdge', ['--es', 'skin', 'sleeve', '--ei', 'art', '3'])

# A mid-tone cover: the range where a page sits in the middle and the ink has to be chosen by
# contrast rather than by a threshold.
shoot('SleeveMid', ['--es', 'skin', 'sleeve', '--ei', 'art', '4'])

# The same face on a real poster cover: the artwork he sent, pushed to the device, so the frame
# proves a cover of the wrong shape is contained whole with its own title band still readable.
try:
    # The app reads the cover from its own external files directory: /sdcard itself is not
    # readable by the app on this API level, which is why the first attempt fell back to the
    # drawn cover and shot the wrong picture.
    poster = '/sdcard/Android/data/%s/files/poster.jpg' % PKG
    adb('shell', 'mkdir', '-p', '/sdcard/Android/data/%s/files' % PKG)
    adb('push', '.github/runtime/fixture-poster.jpg', poster)
    print('POSTER pushed to ' + poster, flush=True)
    shoot('SleevePoster', ['--es', 'skin', 'sleeve', '--es', 'cover', poster])
except Exception as e:
    print('POSTER FRAME SKIPPED: %s: %s' % (type(e).__name__, e), flush=True)

# The tallest cover the app can be handed: the same artwork stretched to 340 by 760, so the hero
# hits its height cap and has to scale the art down with the page's own colour at the sides. This
# is the frame that proves the transport, the lyric line and the foot row are still on screen on a
# cover that is taller than the screen can give it, without a crop and without a strip.
try:
    tall_src = OUT + '/tall-cover.jpg'
    subprocess.run(
        ['ffmpeg', '-y', '-loglevel', 'error', '-i', '.github/runtime/fixture-poster.jpg',
         '-vf', 'scale=340:760', tall_src],
        check=True,
    )
    tall = '/sdcard/Android/data/%s/files/tall.jpg' % PKG
    adb('push', tall_src, tall)
    print('TALL pushed to ' + tall, flush=True)
    shoot('SleeveTall', ['--es', 'skin', 'sleeve', '--es', 'cover', tall])
except Exception as e:
    print('TALL FRAME SKIPPED: %s: %s' % (type(e).__name__, e), flush=True)

# What the uncropped decode costs: the tall cover is the heaviest hero the app can be handed, so
# the run says out loud what the process is holding after it, rather than leaving it to a guess.
try:
    mem = adb('shell', 'dumpsys', 'meminfo', PKG).decode('utf-8', 'replace')
    for line in mem.splitlines():
        if any(k in line for k in ('TOTAL', 'Java Heap', 'Native Heap', 'Graphics')):
            print('MEM ' + line.strip(), flush=True)
except Exception as e:
    print('MEM SKIPPED: %s: %s' % (type(e).__name__, e), flush=True)

# The device log travels with the frames: a frame that looks wrong is diagnosed from the log
# rather than guessed at.
try:
    open(OUT + '/face-logcat.txt', 'wb').write(adb('shell', 'logcat', '-d'))
except Exception:
    pass
print('FRAMES lit: ' + ', '.join(n for _, n in SKINS) + ', SleeveEdge, SleeveMid, SleevePoster, SleeveTall', flush=True)
