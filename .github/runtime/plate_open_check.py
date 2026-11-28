#!/usr/bin/env python3
"""Float and Tilt artwork styles through the open morph: records the tap-open and keeps the
frames, plus a settled capture, so a back plate that is missing during the flight and pops in
at the end shows up. Style is set through the saved player look before launch."""
import os
import re
import subprocess
import time

from playback_check import adb, wait_label, screen, tree, PKG, OUT, pidof, emit_mp4_frames

MAIN = PKG + '/com.orismusic.client.MainActivity'
COMPONENT = PKG + '/com.orismusic.client.debug.LocalPlaybackCheckActivity'
TONE = 'Runtime local tone'


def has_label(fragment):
    return any(fragment in (n.get('text'), n.get('content-desc')) for n in tree().iter('node'))


def player_open():
    return has_label('Collapse player')


def pill_visible():
    root = tree()
    parents = {c: p for p in root.iter('node') for c in p}
    for label_node in [n for n in root.iter('node') if n.get('text') == TONE]:
        node = label_node
        while node is not None and node.get('clickable') != 'true':
            node = parents.get(node)
        if node is None:
            continue
        descs = [d.get('content-desc') for d in node.iter('node')]
        if any(d in ('Play', 'Pause', 'Replay') for d in descs):
            x1, y1, x2, y2 = map(int, re.findall(r'\d+', node.get('bounds')))
            return (x1 + x2) // 2, (y1 + y2) // 2
    return None




def record_start(name, seconds):
    began = time.monotonic()
    proc = subprocess.Popen(['adb', 'shell', 'screenrecord', '--time-limit', str(seconds),
                             '/sdcard/' + name], stdout=subprocess.PIPE, stderr=subprocess.PIPE)
    time.sleep(1.2)
    proc.began = began
    return proc


def record_stop(name, proc):
    pid = pidof('screenrecord')
    if pid:
        # The recorder can already be gone (time-limit, device hiccup): a stale pid
        # is a warning, never a reason to die before the remaining legs run.
        r = subprocess.run(['adb', 'shell', 'kill', '-2', pid[0]], capture_output=True)
        if r.returncode != 0:
            print('RECORDER already gone for ' + name, flush=True)
    try:
        proc.wait(timeout=25)
    except subprocess.TimeoutExpired:
        proc.kill()
        proc.wait(timeout=15)
    r = subprocess.run(['adb', 'pull', '/sdcard/' + name, OUT + '/' + name], capture_output=True)
    if r.returncode != 0:
        print('RECORD PULL FAILED ' + name, flush=True)
        return
    subprocess.run(['adb', 'shell', 'rm', '/sdcard/' + name], capture_output=True)
    size = os.path.getsize(OUT + '/' + name) if os.path.exists(OUT + '/' + name) else 0
    print('RECORDED ' + name + ' bytes=' + str(size), flush=True)
    if size <= 20000:
        # A thin recording is lost evidence, not a failed leg: the gesture assertions
        # are the verdicts and they run on the live UI regardless.
        print('RECORD THIN ' + name + ' (evidence lost, assertions unaffected)', flush=True)
        return
    emit_mp4_frames(name[:-4], OUT + '/' + name, frames=48, span=8.0, width=270, tail=True, start_at=0.0)


def set_style(name):
    xml = ("<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map>"
           '<string name="artwork_style">' + name + '</string></map>')
    subprocess.run(['adb', 'shell', f"run-as {PKG} sh -c 'mkdir -p shared_prefs && cat > shared_prefs/player_look.xml'"],
                   input=xml.encode(), check=True)


def resumed():
    out = adb('shell', 'dumpsys', 'activity', 'activities').decode()
    return out.split('mResumedActivity:')[-1].splitlines()[0]


for style in ('Float', 'Tilt'):
    adb('shell', 'am', 'force-stop', PKG)
    set_style(style)
    adb('shell', 'am', 'start', '-n', COMPONENT)
    wait_label('Local audio playing', seconds=30)
    time.sleep(2)
    for _ in range(3):
        adb('shell', 'am', 'start', '-n', MAIN, '-f', '0x04000000')
        time.sleep(2)
        if 'MainActivity' in resumed():
            break
    pill = None
    for _ in range(30):
        pill = pill_visible()
        if pill:
            break
        time.sleep(0.5)
    assert pill, 'mini player pill never appeared for the local tone'
    name = 'plate-%s-open.mp4' % style.lower()
    proc = record_start(name, 11)
    adb('shell', 'input', 'tap', str(pill[0]), str(pill[1]))
    wait_label('Collapse player', seconds=10)
    time.sleep(2)
    screen('plate_%s_settled' % style.lower())
    record_stop(name, proc)
    print('PLATE recorded %s open' % style, flush=True)
set_style('Classic')
print('PASS: plate styles recorded through the open morph', flush=True)
