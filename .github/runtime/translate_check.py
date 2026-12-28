#!/usr/bin/env python3
"""Real translated lyrics: the production pane, a real song that has a caption track, and a
language that is not the song's, so a translation has to come back for anything to show."""
import time
from playback_check import adb, screen, tree, wait_label, PKG


def wait_text(fragment, seconds=90):
    end = time.monotonic() + seconds
    while time.monotonic() < end:
        for node in tree().iter('node'):
            if fragment in (node.get('text') or ''):
                return node
        time.sleep(1)
    screen('translate_no_lyrics')
    raise AssertionError('the lyrics pane never showed ' + fragment)


def translate_log():
    return adb('logcat', '-d', '-s', 'OrisTranslate').decode('utf-8', 'replace')


adb('shell', 'am', 'start', '-n', PKG + '/com.orismusic.client.debug.EmbeddedLyricsCheckActivity',
    '--es', 'translate_language', 'es')
wait_label('Lyrics')
wait_text('Yesterday')
# The pane fetches the caption track and asks youtube to translate it; both take a network
# round trip, so the line is waited for rather than assumed.
found = None
failed = None
end = time.monotonic() + 120
while time.monotonic() < end:
    for row in translate_log().splitlines():
        if 'translated' in row and 'lines for' in row:
            found = row.strip()
            break
        if 'no translation for' in row:
            failed = row.strip()
    if found or failed:
        break
    time.sleep(2)
screen('translated_lyrics')
if failed:
    raise AssertionError('youtube returned no translation for the check song: ' + failed)
if not found:
    print('TRANSLATE_LOGCAT', translate_log(), flush=True)
    raise AssertionError('the translation path produced no line at all')
count = 0
for part in found.replace('|', ' ').split():
    if part.isdigit():
        count = int(part)
        break
if count <= 0:
    raise AssertionError('a translation came back empty: ' + found)
print('PASS: ' + found, flush=True)
