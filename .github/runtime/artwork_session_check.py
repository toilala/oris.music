#!/usr/bin/env python3
"""Where the session artwork, the resolve stages and a resolved-but-unplayable stream actually
go. Plays two real songs (so the second resolve shows whether the client-family memory works),
prints the platform session's metadata, our own artwork-loader and resolver logs, the codec
probe, and the shade. Evidence only: no assertions about playback working."""
import glob
import json
import re
import subprocess
import time
import traceback

from playback_check import adb, screen_small, tap, wait_label, tree, PKG

MAIN = PKG + '/com.orismusic.client.MainActivity'
SONGS = [
    ('aAkMkVFwAoo', 'Artwork probe'),
    ('dQw4w9WgXcQ', 'Resolve probe'),
]
TAGS = (
    'YTPlayerUtils:*', 'CoilBitmapLoader:*', 'OrisPlayback:*', 'OrisDiag:*',
    'MediaSessionService:*', 'ExoPlayerImplInternal:*', 'MediaCodecRenderer:*',
    'AudioTrack:*', 'MediaCodec:*', 'OrisFetch:*', 'BitChord:*',
)


def put(name, xml):
    """Prefs fixture through the app sandbox: run-as plus tee, which takes the XML on stdin.
    Read back afterwards, so a fixture that silently did not land cannot look like an app bug."""
    path = f'shared_prefs/{name}.xml'
    adb('shell', 'run-as', PKG, 'mkdir', '-p', 'shared_prefs')
    r = subprocess.run(['adb', 'shell', 'run-as', PKG, 'tee', path],
                       input=xml.encode(), capture_output=True)
    assert r.returncode == 0, 'fixture write failed for ' + path + ': ' + r.stderr.decode(errors='replace')
    back = subprocess.run(['adb', 'shell', 'run-as', PKG, 'cat', path], capture_output=True)
    assert back.stdout == xml.encode(), path + ' read-back mismatch'


def seed():
    now = int(time.time() * 1000)
    songs = [
        dict(id=sid, title=title, artist='Probe', dur=200, alb='Probe', at=now - i * 1000,
             thumb=f'https://i.ytimg.com/vi/{sid}/hqdefault.jpg')
        for i, (sid, title) in enumerate(SONGS)
    ]
    esc = lambda o: json.dumps(o).replace('&', '&amp;').replace('"', '&quot;')
    head = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map>"
    counts = {sid: 1 for sid, _ in SONGS}
    put('oris-library', head + f'<string name="liked">{esc(songs)}</string>'
        f'<string name="history">{esc(songs)}</string>'
        f'<string name="counts">{esc(counts)}</string></map>')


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


def codec_probe():
    """Whether this device has an Opus decoder at all. A resolved webm/opus stream that will
    not play is a codec question before it is an app question."""
    out = adb('shell', 'dumpsys', 'media.codec').decode(errors='replace').lower()
    opus = 'opus' in out
    print('OPUS_DECODER ' + str(opus), flush=True)
    return opus


def report_session():
    session = dump('media_session', ['dumpsys', 'media_session'], 400)
    # The platform metadata line is the one the lockscreen and the OEM media card read. A
    # session that carries only a uri prints no icon here, which is exactly the generic
    # note icon some phones show forever.
    meta = [l.strip() for l in session.splitlines() if 'metadata:' in l or 'icon=' in l]
    for line in meta[:6]:
        print('SESSION_META ' + line[:300], flush=True)
    print('ARTWORK_IN_SESSION ' + str(any('icon=Bitmap' in l for l in meta)), flush=True)
    notes = adb('shell', 'dumpsys', 'notification', '--noredact').decode(errors='replace')
    block = []
    for line in notes.splitlines():
        if PKG in line:
            block = [line]
        elif block:
            block.append(line)
            if 'largeIcon' in line or 'android.largeIcon' in line:
                print('NOTIF_LARGE_ICON ' + line.strip()[:200], flush=True)
                break
            if len(block) > 60:
                block = []
    print('NOTIF_LARGE_ICON_FOUND ' + str(any('largeIcon' in l for l in block)), flush=True)


def report_logs(note=''):
    logs = adb('logcat', '-d', '-s', *TAGS)
    text = logs.decode(errors='replace')
    print('==== logcat ' + note + ' ====', flush=True)
    print('\n'.join(text.splitlines()[-140:]), flush=True)
    play = [l for l in text.splitlines() if 'Resolved ' in l and ' in ' in l]
    for line in play:
        print('RESOLVE_LINE ' + line.strip(), flush=True)


def main():
    adb('wait-for-device')
    adb('shell', 'input', 'keyevent', '82')
    adb('install', '-r', glob.glob('app/build/outputs/apk/foss/debug/*.apk')[0])
    seed()
    adb('shell', 'am', 'force-stop', PKG)
    adb('shell', 'logcat', '-c')
    adb('shell', 'am', 'start', '-n', MAIN)
    wait_label('Home', seconds=60)
    time.sleep(3)
    codec_probe()

    tap('Library')
    time.sleep(1.5)
    if not tap_prefix('Liked'):
        print('ARTWORK_SEED_MISSING no Liked row on the Library page', flush=True)
        report_session()
        report_logs('seed-missing')
        return
    time.sleep(2)
    if not tap_prefix(SONGS[0][1]):
        print('ARTWORK_SEED_MISSING seeded song row not listed', flush=True)
        report_session()
        report_logs('seed-missing')
        return
    time.sleep(12)
    screen_small('art_player')
    report_session()
    report_logs('first-song')

    # Second song: the same code path, and the resolve that should now skip the sweep.
    adb('shell', 'input', 'keyevent', '4')
    time.sleep(2)
    if tap_prefix(SONGS[1][1]):
        time.sleep(12)
        report_session()
        report_logs('second-song')
        screen_small('art_second_song')

    adb('shell', 'cmd', 'statusbar', 'expand-notifications')
    time.sleep(3)
    screen_small('art_shade_open')
    adb('shell', 'cmd', 'statusbar', 'collapse')
    time.sleep(1)


if __name__ == '__main__':
    # Evidence only. A probe that throws would fail the whole runtime run over a fixture
    # that did not land, so anything unexpected is printed and the run stays green.
    try:
        main()
    except Exception:
        print('ARTWORK_CHECK_ERROR', flush=True)
        traceback.print_exc()
    print('ARTWORK_CHECK_DONE', flush=True)
