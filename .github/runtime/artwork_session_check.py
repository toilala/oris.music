#!/usr/bin/env python3
"""Where the session artwork and the resolve time actually go. Plays one real song, then
prints the platform session's metadata (does it carry a bitmap?), our own artwork-loader and
resolver stage logs, and the shade. Evidence only: no assertions about playback working."""
import glob
import json
import re
import time

from playback_check import adb, screen, tap, wait_label, tree, PKG

MAIN = PKG + '/com.orismusic.client.MainActivity'
SONG_ID = 'aAkMkVFwAoo'
THUMB = 'https://i.ytimg.com/vi/aAkMkVFwAoo/hqdefault.jpg'
TITLE = 'Artwork probe'


def put(name, xml):
    adb('shell', f"run-as {PKG} sh -c 'mkdir -p shared_prefs && cat > shared_prefs/{name}.xml'", input=xml.encode())


def seed():
    now = int(time.time() * 1000)
    songs = [dict(id=SONG_ID, title=TITLE, artist='Probe', dur=200, alb='Probe', at=now, thumb=THUMB)]
    esc = lambda o: json.dumps(o).replace('&', '&amp;').replace('"', '&quot;')
    head = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map>"
    put('oris-library', head + f'<string name="liked">{esc(songs)}</string>'
        f'<string name="history">{esc(songs)}</string>'
        f'<string name="counts">{esc({SONG_ID: 1})}</string></map>')


def tap_prefix(prefix, seconds=25):
    end = time.monotonic() + seconds
    while time.monotonic() < end:
        for node in tree().iter('node'):
            text = node.get('text') or ''
            if text.startswith(prefix) and (node.get('package') or '') == PKG:
                xy = [int(v) for v in re.findall(r'\d+', node.get('bounds'))]
                adb('shell', 'input', 'tap', str((xy[0] + xy[2]) // 2), str((xy[1] + xy[3]) // 2))
                time.sleep(1)
                return True
        time.sleep(1)
    print('PREFIX_NOT_FOUND ' + prefix, flush=True)
    return False


def dump(label, args, limit=260):
    out = adb('shell', *args).decode(errors='replace')
    print('==== ' + label + ' ====', flush=True)
    print('\n'.join(out.splitlines()[:limit]), flush=True)
    return out


adb('wait-for-device')
adb('shell', 'input', 'keyevent', '82')
adb('install', '-r', glob.glob('app/build/outputs/apk/foss/debug/*.apk')[0])
seed()
adb('shell', 'am', 'force-stop', PKG)
adb('shell', 'logcat', '-c')
adb('shell', 'am', 'start', '-n', MAIN)
wait_label('Home', seconds=60)
time.sleep(3)

tap('Library')
time.sleep(1.5)
tap_prefix('Liked')
time.sleep(2)
screen('art_library')
tap(TITLE)
time.sleep(10)
screen('art_player')

session = dump('media_session', ['dumpsys', 'media_session'], 400)
print('ARTWORK_IN_SESSION ' + str('icon=Bitmap' in session or 'artwork' in session.lower()), flush=True)

logs = adb('logcat', '-d', '-s', 'YTPlayerUtils:*', 'CoilBitmapLoader:*', 'MediaSessionService:*', 'MediaSessionCompat:*')
text = logs.decode(errors='replace')
print('==== logcat ====', flush=True)
print('\n'.join(text.splitlines()[-120:]), flush=True)

adb('shell', 'cmd', 'statusbar', 'expand-notifications')
time.sleep(3)
screen('art_shade_open')
adb('shell', 'cmd', 'statusbar', 'collapse')
time.sleep(1)
print('ARTWORK_CHECK_DONE', flush=True)
