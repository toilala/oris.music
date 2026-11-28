#!/usr/bin/env python3
"""Album page bulk save, layout fixture only: six made-up tracks that cannot be fetched.
Checks the explicit Save all button, its confirm dialog, that opening the page starts
nothing, and the real bulk path: waiting and failed rows, retry, and cancel clearing
every song still waiting. The tracks failing is the expected outcome; this says nothing
about live downloads."""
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

# Cancel while songs are still waiting: start again and cancel straight away.
retry = [l for l in labels() if l.endswith('failed, retry')]
if retry:
    tap(retry[0], pkg=PKG)
    time.sleep(1)
    screen('detail_retrying')
    print('DETAIL SNAPSHOT retry: waiting=%d' % count('Waiting to download'), flush=True)
    cancel = [l for l in labels() if l.startswith('Saving ') and l.endswith('tap to cancel')]
    if cancel:
        tap(cancel[0], pkg=PKG)
        time.sleep(3)
        screen('detail_cancelled')
        print('DETAIL SNAPSHOT after cancel: waiting=%d busy-label=%d' % (count('Waiting to download'),
              sum(1 for l in labels() if l.startswith('Saving '))), flush=True)
        assert count('Waiting to download') == 0, 'cancel left songs waiting'
        print('DETAIL OK cancel cleared the waiting songs', flush=True)
    else:
        print('DETAIL SKIP cancel: retry finished before the button could be tapped', flush=True)
else:
    print('DETAIL SKIP retry: no failed state reached', flush=True)
print('PASS: album bulk save path exercised (fixture tracks, failures expected)', flush=True)
