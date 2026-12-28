#!/usr/bin/env python3
"""A search arriving through the app's own media session, asked the way a car head unit or
Assistant asks it: connect a browser, request the search, read the page of songs back."""
import time
from playback_check import adb, screen, PKG


def search_log():
    return adb('logcat', '-d', '-s', 'OrisSessionSearch').decode('utf-8', 'replace')


adb('shell', 'am', 'start', '-n', PKG + '/com.orismusic.client.debug.SessionSearchCheckActivity',
    '--es', 'query', 'yesterday')
answer = None
end = time.monotonic() + 150
while time.monotonic() < end:
    for row in search_log().splitlines():
        if 'songs, first:' in row or 'search failed' in row:
            answer = row.strip()
            break
    if answer:
        break
    time.sleep(2)
screen('session_search')
if not answer:
    print('SEARCH_LOGCAT', search_log(), flush=True)
    raise AssertionError('the session answered neither songs nor a failure')
if 'search failed' in answer:
    raise AssertionError('the session search failed: ' + answer)
count = 0
for part in answer.replace(':', ' ').split():
    if part.isdigit():
        count = int(part)
        break
if count <= 0:
    raise AssertionError('the session answered with no songs: ' + answer)
print('PASS: ' + answer, flush=True)
