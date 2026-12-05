#!/usr/bin/env python3
"""Light-theme dock evidence: full-frame captures (status bar and system nav included)
of Home idle and the playing mini player in the paper theme. Decides whether the black
bottom band in the earlier light_home capture was a capture artifact or a real
layout/system-bar defect."""
import subprocess
import time
from playback_check import adb, wait_label, screen, tree, PKG

def wait_feed(seconds=60, attempts=3):
    # Home may open on the hero first or either feed section depending on what the
    # library holds; any of these shows real content has replaced the skeleton.
    for attempt in range(attempts):
        if attempt:
            for launch_try in range(3):
                adb('shell', 'am', 'force-stop', PKG)
                adb('shell', 'am', 'start', '-n', MAIN)
                try:
                    wait_label('Home', seconds=45)
                    break
                except AssertionError:
                    if launch_try == 2:
                        raise
        end = time.monotonic() + seconds
        while time.monotonic() < end:
            for label in ('Quick picks', 'Continue listening', 'Picked for you'):
                try:
                    return wait_label(label, seconds=3)
                except AssertionError:
                    pass
    screen('light_dock_nofeed')
    for cmd in (['shell', 'pidof', PKG], ['shell', 'dumpsys', 'activity', 'activities'], ['logcat', '-b', 'crash', '-d', '-t', '40']):
        out = subprocess.run(['adb'] + cmd, capture_output=True, text=True).stdout
        keep = [l for l in out.splitlines() if 'FATAL' in l or 'Exception' in l or 'ResumedActivity' in l or not l.startswith(' ')]
        print('LIGHT_DOCK_DIAG', cmd[-1], '|', ' / '.join(l.strip()[:160] for l in keep[:12]), flush=True)
    texts = [n.get('text') for n in tree().iter('node') if n.get('text') and n.get('package') == PKG]
    print('LIGHT_DOCK_DIAG visible text |', ' / '.join(texts[:25]), flush=True)
    raise AssertionError('UI never showed Home feed content')


def start(component, *flags):
    out = adb('shell', 'am', 'start', '-n', component, *flags).decode(errors='replace')
    print('LIGHT_DOCK_START', component.split('/')[-1], '|', ' '.join(out.split())[:160], flush=True)
    if 'Error' in out or 'does not exist' in out or 'Exception' in out:
        raise AssertionError('am start failed for ' + component)


MAIN = PKG + '/com.orismusic.client.MainActivity'
TONE_ACTIVITY = PKG + '/com.orismusic.client.debug.LocalPlaybackCheckActivity'

light_xml = ("<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map>"
             '<string name="theme">Light</string></map>')
adb('shell', 'am', 'force-stop', PKG)
subprocess.run(['adb', 'shell', f"run-as {PKG} sh -c 'mkdir -p shared_prefs && cat > shared_prefs/appearance.xml'"],
               input=light_xml.encode(), check=True)
start(MAIN)
try:
    wait_label('Home', seconds=60, pkg=PKG)
except AssertionError:
    screen('light_dock_nohome')
    for cmd in (['logcat', '-b', 'crash', '-d', '-t', '40'], ['shell', 'pidof', PKG],
                ['shell', 'dumpsys', 'activity', 'activities']):
        out = subprocess.run(['adb'] + (cmd if cmd[0] == 'shell' else cmd), capture_output=True, text=True).stdout
        keep = [l for l in out.splitlines() if 'FATAL' in l or 'Exception' in l or PKG in l or 'ResumedActivity' in l or not l.startswith(' ')]
        print('LIGHT_DOCK_DIAG', cmd[-1], '|', ' / '.join(l.strip()[:160] for l in keep[:12]), flush=True)
    raise
# Capture at rest, not mid-load: wait for real feed content so the shot is not the
# shimmer/skeleton window that made the earlier idle capture read as dimmed.
wait_feed()
time.sleep(4)
screen('light_dock_idle')

# Playing: the debug local tone behind the real MainActivity, mini player visible.
start(TONE_ACTIVITY)
wait_label('Local audio playing', seconds=30)
start(MAIN, '-f', '0x04000000')
time.sleep(4)
screen('light_dock_playing')

# Restore dark so later checks photograph the default theme.
dark_xml = light_xml.replace('Light', 'Dark')
adb('shell', 'am', 'force-stop', PKG)
subprocess.run(['adb', 'shell', f"run-as {PKG} sh -c 'cat > shared_prefs/appearance.xml'"],
               input=dark_xml.encode(), check=True)
# Theme switch must also settle: photograph the dark theme at rest after switching back.
start(MAIN)
wait_feed()
time.sleep(4)
screen('dark_after_switch')
start(TONE_ACTIVITY)
wait_label('Local audio playing', seconds=30)
start(MAIN, '-f', '0x04000000')
time.sleep(4)
screen('dark_dock_playing')
for _ in range(14):
    adb('shell', 'input', 'swipe', '540', '1900', '540', '500', '250')
    time.sleep(0.4)
time.sleep(2)
screen('dark_scroll_end')
print('PASS: light dock captures (idle + playing) and dark after the switch back', flush=True)
