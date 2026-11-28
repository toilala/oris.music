#!/usr/bin/env python3
"""Album page bulk save, layout fixture only: six made-up tracks.
Phase 1 (tracks that cannot be fetched): the explicit Save all button, its confirm dialog,
that opening the page starts nothing, then the real bulk path with failed rows and retry.
Phase 2 (a local server that never finishes a download): the first song is genuinely in
flight with five waiting behind it; tapping cancel must leave nothing running or waiting
and start nothing afterwards. This says nothing about live downloads."""
import time

from playback_check import adb, wait_label, screen, tap, tree, PKG

DETAIL = PKG + '/com.orismusic.client.debug.SettingsCheckActivity'


def labels():
    return [n.get('text') or n.get('content-desc') or '' for n in tree().iter('node')]


def count(prefix):
    return sum(1 for l in labels() if l.startswith(prefix))


adb('shell', 'am', 'force-stop', PKG)
out = adb('shell', 'am', 'start', '-n', DETAIL, '--es', 'page', 'detail').decode(errors='replace')
print('DETAIL_START ' + ' '.join(out.split())[:120], flush=True)
wait_label('Save all for offline', seconds=40, pkg=PKG)
time.sleep(2)
assert count('Waiting to download') == 0 and count('Offline download failed') == 0, 'opening the page started downloads'
screen('detail_open')
print('DETAIL OK nothing starts on open', flush=True)

tap('Save all for offline', pkg=PKG)
wait_label('Save 6 songs for offline?', seconds=10, pkg=PKG)
screen('detail_dialog')
tap('Not now', pkg=PKG)
time.sleep(1)
assert count('Waiting to download') == 0, 'declining the dialog still queued songs'
print('DETAIL OK declining queues nothing', flush=True)

tap('Save all for offline', pkg=PKG)
wait_label('Save 6 songs for offline?', seconds=10, pkg=PKG)
tap('Save', pkg=PKG)
time.sleep(1.5)
screen('detail_saving')
print('DETAIL SNAPSHOT waiting=%d failed=%d' % (count('Waiting to download'), count('Offline download failed')), flush=True)

deadline = time.monotonic() + 90
while time.monotonic() < deadline:
    if count('Offline download failed') == 6 or any(l.endswith('failed, retry') for l in labels()):
        break
    time.sleep(2)
screen('detail_failed')
print('DETAIL SNAPSHOT after wait: failed=%d waiting=%d' % (count('Offline download failed'), count('Waiting to download')), flush=True)

retry = [l for l in labels() if l.endswith('failed, retry')]
if retry:
    tap(retry[0], pkg=PKG)
    time.sleep(1)
    screen('detail_retrying')
    print('DETAIL SNAPSHOT retry: waiting=%d' % count('Waiting to download'), flush=True)
else:
    print('DETAIL SKIP retry: no failed state reached', flush=True)

# Phase 2: held download. Song 1 stays in flight, the rest must wait their turn.
adb('shell', 'am', 'force-stop', PKG)
out = adb('shell', 'am', 'start', '-n', DETAIL, '--es', 'page', 'detail_held').decode(errors='replace')
print('DETAIL_START held ' + ' '.join(out.split())[:120], flush=True)
wait_label('Save all for offline', seconds=40, pkg=PKG)
tap('Save all for offline', pkg=PKG)
wait_label('Save 6 songs for offline?', seconds=10, pkg=PKG)
tap('Save', pkg=PKG)
time.sleep(5)
active, waiting = count('Downloading'), count('Waiting to download')
screen('detail_held_saving')
print('DETAIL HELD before cancel: active=%d waiting=%d failed=%d' % (active, waiting, count('Offline download failed')), flush=True)
assert active == 1 and waiting == 5, 'held bulk save did not run one song with five waiting'
print('DETAIL OK one active, five waiting', flush=True)
cancel = [l for l in labels() if l.startswith('Saving ') and l.endswith('tap to cancel')]
assert cancel, 'no cancel button while a download is in flight'
tap(cancel[0], pkg=PKG)
time.sleep(4)
screen('detail_held_cancelled')
after = (count('Downloading'), count('Waiting to download'), count('Offline download failed'))
print('DETAIL HELD after cancel: active=%d waiting=%d failed=%d' % after, flush=True)
assert after[0] == 0 and after[1] == 0, 'cancel left a song running or waiting'
time.sleep(8)
later = (count('Downloading'), count('Waiting to download'))
print('DETAIL HELD 8s later: active=%d waiting=%d' % later, flush=True)
assert later == (0, 0), 'a song started after cancel'
print('DETAIL OK cancel stopped the active song and cleared the waiting ones; nothing started later', flush=True)

# Phase 3: mixed outcome. The local server serves the first song completely and refuses
# every later request, so one song is saved and five fail. Retry must leave the saved
# song alone (a second request would be refused and flip it), and Library must list
# exactly the saved one.
adb('shell', 'am', 'force-stop', PKG)
out = adb('shell', 'am', 'start', '-n', DETAIL, '--es', 'page', 'detail_mixed').decode(errors='replace')
print('DETAIL_START mixed ' + ' '.join(out.split())[:120], flush=True)
wait_label('Save all for offline', seconds=40, pkg=PKG)
tap('Save all for offline', pkg=PKG)
wait_label('Save 6 songs for offline?', seconds=10, pkg=PKG)
tap('Save', pkg=PKG)
wait_label('5 failed, retry', seconds=90, pkg=PKG)
time.sleep(2)
screen('detail_mixed_failed')
state = (count('Saved for offline'), count('Offline download failed'))
print('DETAIL MIXED after bulk: saved=%d failed=%d' % state, flush=True)
assert state == (1, 5), 'mixed bulk save should leave one saved and five failed'
tap('5 failed, retry', pkg=PKG)
time.sleep(2)
wait_label('5 failed, retry', seconds=90, pkg=PKG)
time.sleep(2)
screen('detail_mixed_retried')
state = (count('Saved for offline'), count('Offline download failed'), count('Downloading'))
print('DETAIL MIXED after retry: saved=%d failed=%d active=%d' % state, flush=True)
assert state == (1, 5, 0), 'retry must keep the saved song and only retry the failed ones'
print('DETAIL OK retry left the saved song alone and kept per-song failures', flush=True)
adb('shell', 'am', 'start', '-n', PKG + '/com.orismusic.client.MainActivity')
wait_label('Library', seconds=60, pkg=PKG)
tap('Library', pkg=PKG)
tap('Saved (1)', pkg=PKG)
wait_label('Fixture track 1', seconds=20, pkg=PKG)
time.sleep(1)
screen('library_saved_mixed')
shown = labels()
assert 'Fixture track 2' not in shown, 'a failed song is listed as saved in Library'
print('DETAIL OK Library lists only the saved song', flush=True)

# Phase 4: no network. The saved song from phase 3 must be reachable from Home itself.
import subprocess


def theme(name):
    xml = ("<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map>"
           '<string name="theme">' + name + '</string></map>')
    subprocess.run(['adb', 'shell', f"run-as {PKG} sh -c 'mkdir -p shared_prefs && cat > shared_prefs/appearance.xml'"],
                   input=xml.encode(), check=True)


def home_offline(shot):
    adb('shell', 'am', 'force-stop', PKG)
    adb('shell', 'am', 'start', '-n', PKG + '/com.orismusic.client.MainActivity')
    wait_label('Could not load your home feed', seconds=120, pkg=PKG)
    for attempt in range(3):
        time.sleep(3)
        name = shot if attempt == 0 else '%s_try%d' % (shot, attempt + 1)
        screen(name)
        shown = labels()
        if 'These play without a connection' in shown and 'Could not load your home feed' in shown:
            break
        print('HOME offline capture %s was not the failed state with the shelf, labels: %s' % (name, ' / '.join(l for l in shown if l)[:300]), flush=True)
    else:
        raise AssertionError('Home offline never settled on the failed card with the saved shelf')
    assert 'Fixture track 1' in shown and 'Fixture track 2' not in shown, 'Home shelf lists the wrong songs'
    time.sleep(4)
    screen(shot + '_later')
    print('HOME offline settled: captures %s and %s_later' % (name, shot), flush=True)


try:
    adb('shell', 'am', 'force-stop', PKG)
    subprocess.run(['adb', 'shell', 'svc', 'wifi', 'disable'], capture_output=True)
    subprocess.run(['adb', 'shell', 'svc', 'data', 'disable'], capture_output=True)
    time.sleep(3)
    theme('Dark')
    home_offline('home_offline_dark')
    theme('Light')
    home_offline('home_offline_light')
    print('DETAIL OK Home offline lists only the saved song, dark and light', flush=True)
finally:
    theme('Dark')
    subprocess.run(['adb', 'shell', 'svc', 'wifi', 'enable'], capture_output=True)
    subprocess.run(['adb', 'shell', 'svc', 'data', 'enable'], capture_output=True)
print('PASS: album bulk save path exercised (fixture tracks)', flush=True)
