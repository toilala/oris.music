#!/usr/bin/env python3
"""The mini player pill and the morph into the player, on both looks.

The parent judges the animation, so a resting pill is not enough: each leg is recorded with
screenrecord and sampled as frames from the first visible motion, because adb screencap is
slower than the transition. The pill is found by the playing tone's own title, the same rule
the plate checks use, and uiautomator's null-root answer right after an app start is retried
instead of being read as "no pill".
"""
import os
import re
import subprocess
import time

from nav_shots import put
from playback_check import adb, PKG, tree, OUT, pidof, emit_mp4_frames, screen_small

MAIN = PKG + '/com.orismusic.client.MainActivity'
TONE_ACT = PKG + '/com.orismusic.client.debug.LocalPlaybackCheckActivity'
TONE = 'Runtime local tone'
EVIDENCE = OUT


def write_appearance(brutalist):
    head = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map>"
    put('appearance', head
        + '<string name="theme">Light</string>'
        + '<boolean name="dynamic" value="false" />'
        + '<boolean name="adaptive" value="false" />'
        + '<string name="mode">Solid</string>'
        + '<string name="accent">Amber</string>'
        + '<boolean name="artwork_color" value="false" />'
        + '<boolean name="brutalist" value="' + ('true' if brutalist else 'false') + '" /></map>')


def wake():
    adb('shell', 'input', 'keyevent', '224')
    subprocess.run(['adb', 'shell', 'wm', 'dismiss-keyguard'], capture_output=True)


def nodes():
    """uiautomator answers "null root node" for a moment after an app start; retry it."""
    for attempt in range(6):
        root = tree()
        if list(root.iter('node')):
            return root
        print('TREE EMPTY retry ' + str(attempt + 1), flush=True)
        time.sleep(1.5)
    return tree()


def screen_info():
    size = adb('shell', 'wm', 'size').decode().strip().replace('\n', ' ')
    dens = adb('shell', 'wm', 'density').decode().strip().replace('\n', ' ')
    print('SCREEN ' + size + ' | ' + dens, flush=True)


def dock_tabs():
    """Where the dock's tabs sit, so the pill's bounds can be compared with the stack."""
    out = []
    for n in nodes().iter('node'):
        desc = n.get('content-desc') or ''
        if desc in ('Home', 'Library', 'Queue', 'Search'):
            out.append(desc + '=' + (n.get('bounds') or ''))
    return out


def player_open():
    """The player's own close control: a chevron with the label in the first look, the word
    CLOSE in the paper one. Matching only one of them is what stopped the collapse leg."""
    return has_label('Collapse player') or has_label('CLOSE') or has_label('Close')


def has_label(fragment):
    return any(fragment in (n.get('text'), n.get('content-desc')) for n in nodes().iter('node'))


def visible():
    root = nodes()
    return [t for t in (n.get('text') or n.get('content-desc') for n in root.iter('node')) if t][:16]


def resumed():
    out = adb('shell', 'dumpsys', 'activity', 'activities').decode()
    return out.split('mResumedActivity:')[-1].splitlines()[0]


def centre(node):
    b = list(map(int, re.findall(r'-?\d+', node.get('bounds') or '[0,0][0,0]')))
    return (b[0] + b[2]) // 2, (b[1] + b[3]) // 2


def screen_px():
    """The device's pixel size, so the bar can be recognised by shape, not by a pixel guess."""
    out = adb('shell', 'wm', 'size').decode()
    m = re.search(r'(\d+)x(\d+)', out.split('Override size')[-1] if 'Override' in out else out)
    return (int(m.group(1)), int(m.group(2))) if m else (1080, 2400)


def px_bounds(node):
    raw = node.get('bounds') or ''
    nums = [int(v) for v in re.findall(r'-?\d+', raw)]
    return nums if len(nums) == 4 else None


def pill_centre():
    """The mini player bar: a clickable node low on the screen that spans most of its width
    and is only a bar tall. The tone's title also appears in the list, so text alone cannot
    pick it out; the shape can."""
    root = nodes()
    w, h = screen_px()
    candidates = []
    for n in root.iter('node'):
        if n.get('clickable') != 'true':
            continue
        b = px_bounds(n)
        if b is None:
            continue
        bw, bh = b[2] - b[0], b[3] - b[1]
        if b[1] < h * 0.6 or bw < w * 0.5 or bh > h * 0.12:
            continue
        texts = [(d.get('text') or '') + (d.get('content-desc') or '') for d in n.iter('node')]
        carries = any(TONE in t for t in texts)
        candidates.append((1 if carries else 0, -bh, b, carries))
    if not candidates:
        return None
    candidates.sort(reverse=True)
    score, _, b, carries = candidates[0]
    print('PILL candidates ' + str([(c[2], c[3]) for c in candidates[:4]]), flush=True)
    return (b[0] + b[2]) // 2, (b[1] + b[3]) // 2, 'bar ' + str(b) + ' carries-title=' + str(carries)


def wait_pill(seconds=45):
    end = time.monotonic() + seconds
    while time.monotonic() < end:
        found = pill_centre()
        if found is not None:
            return found
        time.sleep(1)
    return None


def motionevent(kind, x, y):
    """A finger the harness can hold. `input swipe` is a whole gesture with its own release, so
    it can never photograph the sheet while it is still in a hand; a DOWN, a few MOVEs and an UP
    can. The command only exists on newer platforms, so its absence is reported, not assumed."""
    r = subprocess.run(['adb', 'shell', 'input', 'motionevent', kind, str(int(x)), str(int(y))],
                       capture_output=True)
    text = (r.stdout or b'').decode(errors='replace') + (r.stderr or b'').decode(errors='replace')
    if 'Unknown' in text or 'Error' in text:
        print('MOTIONEVENT ' + kind + ' refused: ' + text.strip()[:120], flush=True)
        return False
    return True


def drag_frames(tag):
    """The sheet in the hand, photographed while it is held.

    Two legs: dragged down and let go past the commit, and dragged down then brought back up so
    it returns. The cover has to sit in the sleeve's rect for the whole of both, because it rides
    the sheet's own progress rather than an animation of its own.
    """
    for leg, moves in (
        ('throwback', [(1250, 'a'), (1650, 'b'), (960, None)]),
        ('drop', [(1250, 'a'), (1750, 'b'), (2150, None)]),
    ):
        pill = wait_pill(25)
        if pill is None:
            print('DRAG NO PILL ' + tag + ' ' + leg, flush=True)
            return
        adb('shell', 'input', 'tap', str(pill[0]), str(pill[1]))
        opened = False
        for _ in range(24):
            if player_open():
                opened = True
                break
            time.sleep(0.25)
        if not opened:
            print('DRAG NEVER OPENED ' + tag + ' ' + leg, flush=True)
            return
        time.sleep(1.8)
        grab_x, grab_y = pill[0], 900
        if not motionevent('DOWN', grab_x, grab_y):
            print('DRAG UNSUPPORTED ' + tag, flush=True)
            adb('shell', 'input', 'keyevent', '4')
            time.sleep(1.5)
            return
        for y, shot in moves:
            # Two moves per step, so the sheet follows a finger rather than a jump.
            motionevent('MOVE', grab_x, (grab_y + y) // 2)
            time.sleep(0.12)
            motionevent('MOVE', grab_x, y)
            time.sleep(0.45)
            if shot:
                screen_small('pill_' + tag + '_drag_' + leg + '_' + shot)
                print('DRAG HELD ' + tag + ' ' + leg + ' at y=' + str(y), flush=True)
            grab_y = y
        motionevent('UP', grab_x, grab_y)
        time.sleep(1.5)
        screen_small('pill_' + tag + '_drag_' + leg + '_after')
        if player_open():
            adb('shell', 'input', 'keyevent', '4')
            time.sleep(1.8)


def record_start(name, seconds):
    # Half-resolution capture: the emulator's encoder keeps up at 540x1200 and drops most
    # frames at 1080x2400, which is why the first attempt held only one frame of a 600ms spring.
    proc = subprocess.Popen(['adb', 'shell', 'screenrecord', '--size', '540x1200',
                             '--bit-rate', '4000000', '--time-limit', str(seconds),
                             '/sdcard/' + name],
                            stdout=subprocess.PIPE, stderr=subprocess.PIPE)
    time.sleep(1.2)
    return proc


def record_stop(name, proc, frames, span):
    pid = pidof('screenrecord')
    if pid:
        r = subprocess.run(['adb', 'shell', 'kill', '-2', pid[0]], capture_output=True)
        if r.returncode != 0:
            print('RECORDER already gone for ' + name, flush=True)
    try:
        proc.wait(timeout=25)
    except subprocess.TimeoutExpired:
        proc.kill()
        proc.wait(timeout=15)
    r = subprocess.run(['adb', 'pull', '/sdcard/' + name, EVIDENCE + '/' + name], capture_output=True)
    if r.returncode != 0:
        print('RECORD PULL FAILED ' + name, flush=True)
        return
    subprocess.run(['adb', 'shell', 'rm', '/sdcard/' + name], capture_output=True)
    size = os.path.getsize(EVIDENCE + '/' + name) if os.path.exists(EVIDENCE + '/' + name) else 0
    print('RECORDED ' + name + ' bytes=' + str(size), flush=True)
    if size <= 20000:
        print('RECORD THIN ' + name + ' (evidence lost)', flush=True)
        return
    emit_mp4_frames(name[:-4], EVIDENCE + '/' + name, frames=frames, span=span,
                    width=300, anchor=True)


def look(brutalist, tag):
    write_appearance(brutalist)
    adb('shell', 'am', 'force-stop', PKG)
    adb('shell', 'am', 'start', '-n', TONE_ACT, '--ez', 'fixtures', 'true')
    for _ in range(40):
        if has_label('Local audio playing'):
            break
        time.sleep(1)
    time.sleep(2)
    for _ in range(3):
        adb('shell', 'am', 'start', '-n', MAIN, '-f', '0x04000000')
        time.sleep(2)
        if 'MainActivity' in resumed():
            break
    wake()
    pill = wait_pill(45)
    if pill is None:
        screen_small('failure_' + tag + '_pill')
        print('PILL MISSING tag=' + tag + ' visible=' + str(visible()), flush=True)
        try:
            import xml.etree.ElementTree as ET
            open(EVIDENCE + '/failure_' + tag + '_tree.xml', 'w').write(
                ET.tostring(nodes(), encoding='unicode'))
        except Exception as e:
            print('TREE DUMP FAILED ' + type(e).__name__, flush=True)
        return
    print('PILL ' + tag + ' tap=' + str((pill[0], pill[1])) + ' how=' + pill[2], flush=True)
    print('DOCK ' + tag + ' ' + str(dock_tabs()), flush=True)
    screen_small('pill_' + tag + '_collapsed')
    proc = record_start('pill-' + tag + '-expand.mp4', 10)
    adb('shell', 'input', 'tap', str(pill[0]), str(pill[1]))
    # Stills while the sheet is still moving: a screencap is full resolution and costs no
    # encoder, so a stretched spring shows the window partway up and the cover in flight.
    time.sleep(0.6)
    screen_small('pill_' + tag + '_morph_a')
    time.sleep(1.3)
    screen_small('pill_' + tag + '_morph_b')
    time.sleep(1.3)
    screen_small('pill_' + tag + '_morph_c')
    print('NAVFLY ' + tag + ' ' + ' | '.join(
        line.split('NAV_FLY: ')[-1] for line in adb('logcat', '-d', '-s', 'NAV_FLY:I').decode().splitlines()[-5:]
    ), flush=True)
    opened = False
    for _ in range(24):
        if player_open():
            opened = True
            break
        time.sleep(0.25)
    print('OPENED ' + tag + '=' + str(opened), flush=True)
    if not opened:
        print('PLAYER NEVER OPENED ' + tag + ' visible=' + str(visible()), flush=True)
    time.sleep(1.5)
    screen_small('pill_' + tag + '_player')
    record_stop('pill-' + tag + '-expand.mp4', proc, 24, 2.5)
    if opened:
        proc = record_start('pill-' + tag + '-collapse.mp4', 10)
        adb('shell', 'input', 'keyevent', '4')
        time.sleep(1.7)
        # Halfway down the stretched close: the cover has to be flying back to the sleeve.
        screen_small('pill_' + tag + '_closemid')
        time.sleep(0.8)
        record_stop('pill-' + tag + '-collapse.mp4', proc, 12, 2.0)
        screen_small('pill_' + tag + '_back')
    else:
        adb('shell', 'input', 'keyevent', '4')
        time.sleep(2)
    drag_frames(tag)
    # The foot of a scrolling page: the last row has to clear the whole stack, not sit under it.
    for _ in range(5):
        adb('shell', 'input', 'swipe', '540', '1700', '540', '700', '300')
        time.sleep(0.8)
    time.sleep(1.5)
    screen_small('pill_' + tag + '_end')


screen_info()
for brutalist, tag in ((False, 'default'), (True, 'brutalist')):
    look(brutalist, tag)
write_appearance(False)
print('PASS pill frames', flush=True)
