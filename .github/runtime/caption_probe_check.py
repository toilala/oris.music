#!/usr/bin/env python3
"""Which songs actually carry a caption track, and whether youtube will translate one.
Translated lyrics can only show for a song that has captions, so this picks a real one
instead of proving the feature against a song that has none."""
import time
from playback_check import adb, screen, PKG

# Well-known songs with uploads; the probe reports which of them has a caption track at all.
IDS = 'dQw4w9WgXcQ,kJQP7kiw5Fk,JGwWNGJdvx8,RgKAFK5djSk,09R8_2nJtjg,wXTJBr9tt8Q'

adb('shell', 'am', 'start', '-n', PKG + '/com.orismusic.client.debug.CaptionProbeActivity',
    '--es', 'video_ids', IDS)
rows = []
end = time.monotonic() + 180
while time.monotonic() < end:
    log = adb('logcat', '-d', '-s', 'OrisCaptionProbe').decode('utf-8', 'replace')
    rows = [row.strip() for row in log.splitlines() if 'probe ' in row and 'tracks=' in row]
    if len(rows) >= len(IDS.split(',')):
        break
    time.sleep(3)
screen('caption_probe')
print('PROBE ROWS:\n' + '\n'.join(rows), flush=True)
usable = [row for row in rows if 'translation_es=' in row and not row.endswith('translation_es=0')]
if not usable:
    raise AssertionError('no probed song produced a translation, so translated lyrics cannot be shown for any of them')
print('PASS: ' + usable[0], flush=True)
