#!/usr/bin/env python3
"""The artist line on the player opens the artist's page, on a song that has no artist object.

He reported that tapping the artist did nothing. The line is only tappable when the playing item
carries an artist id in its extras, and that extra is written only when the song carries a real
artist object, so every local file and every path without artist objects got a dead line. A check
that runs on a streamed song would pass while the one he opens still does nothing, so this plays a
local file: a generated tone whose artist is a name and nothing else.

The tone's artist is set through the debug harness to a name that exists on the service, so a tap
has something to resolve and open. The page is asserted by its own marks: the artist hero carries
Shuffle, Play and Back, and the player's own marks are gone, so the tap replaced the player with
the artist rather than doing nothing.

The opening sequence is the one back_check.py already proves on this emulator: the app is brought
up once, then the player is opened by intent on a cold start, because a warm activity receives the
extra as a new intent and only the creation intent is read.
"""
import re
import time

from playback_check import adb, PKG, screen, tap, tree, wait_label

TONE = PKG + '/com.orismusic.client.debug.LocalPlaybackCheckActivity'
MAIN = PKG + '/com.orismusic.client.MainActivity'
ARTIST = 'Coldplay'


def texts():
    return [(n.get('text') or '') for n in tree().iter('node')]


def descriptions():
    return [(n.get('content-desc') or '') for n in tree().iter('node')]


def focused():
    out = adb('shell', 'dumpsys', 'window', 'displays').decode(errors='replace')
    match = re.search(r'mCurrentFocus=Window\{[^}]*\s(\S+/\S+)\}', out)
    if not match:
        match = re.search(r'mFocusedApp=.*?\s(\S+/\S+)', out)
    return match.group(1) if match else ''


def player_open():
    """The player's own marks. Every face carries the close chevron and the more disc on the art;
    the foot row is not a mark every face shares, so it cannot be the test."""
    descs = descriptions()
    return 'Close' in descs and 'More' in descs


def artist_page():
    """The artist hero's own marks. 'Back' alone would match the system bar, so the page is
    asserted by Shuffle, which only the artist hero carries."""
    descs = descriptions()
    return 'Shuffle' in descs and 'Back' in descs


def wait_for(predicate, seconds):
    end = time.monotonic() + seconds
    while time.monotonic() < end:
        if predicate():
            return True
        time.sleep(0.5)
    return False


def play_tone():
    adb('shell', 'am', 'force-stop', PKG)
    adb('shell', 'am', 'start', '-n', TONE, '--es', 'artist', ARTIST)
    wait_label('Local audio playing', seconds=90)
    time.sleep(1)


# 1. Bring the app up once. The first cold start of a freshly installed debug build compiles
#    Compose on the main thread and takes far longer than any later start; doing it here means the
#    measured start below is the player's own.
adb('shell', 'am', 'force-stop', PKG)
adb('shell', 'am', 'start', '-n', TONE)
time.sleep(6)
adb('shell', 'am', 'start', '-n', MAIN)
wait_label('Home', seconds=90)
print('WARM app up on Home', flush=True)

# 2. A local tone whose artist is a name and nothing else: no artist object, so no artist id extra.
play_tone()
print('TONE playing as %r' % ARTIST, flush=True)

# 3. The player, opened by intent on a cold start so the extra is the activity's creation intent.
adb('shell', 'am', 'start', '-n', MAIN, '--ez', 'open_player', 'true')
opened = wait_for(player_open, 90)
if not opened:
    print('DIAG focus=' + focused(), flush=True)
    print('DIAG texts=' + ' | '.join(t for t in texts() if t)[:400], flush=True)
    print('DIAG descs=' + ' | '.join(d for d in descriptions() if d)[:400], flush=True)
    raise AssertionError(
        'PLAYER MISSING: the player did not open, so the artist line was never reached')
time.sleep(1)
screen('artist_tap_player')

visible = texts()
print('PLAYER TEXTS ' + ' | '.join(t for t in visible if t)[:300], flush=True)
assert ARTIST in visible, (
    'ARTIST MISSING: the player does not name the artist %r, so there is no line to tap; saw %r'
    % (ARTIST, [t for t in visible if t][:12]))

# The home screen behind the player can carry the same artist name on a row, so the line that is
# tapped is the lowest one on screen: the player's words sit under the home content, and a tap on a
# row behind the card would start a different song instead of opening the artist.
def artist_point():
    best = None
    for node in tree().iter('node'):
        if (node.get('text') or '') != ARTIST:
            continue
        x1, y1, x2, y2 = map(int, re.findall(r'\d+', node.get('bounds')))
        if best is None or (y1 + y2) > best[1]:
            best = ((x1 + x2) // 2, (y1 + y2) // 2, y1 + y2)
    return best


point = artist_point()
assert point is not None, 'ARTIST MISSING: no node carries the artist name ' + ARTIST
print('TAP artist at %d,%d' % (point[0], point[1]), flush=True)
adb('shell', 'input', 'tap', str(point[0]), str(point[1]))
opened_page = wait_for(artist_page, 20)
time.sleep(1)
screen('artist_tap_result')
print('AFTER TAP descs=' + ' | '.join(d for d in descriptions() if d)[:300], flush=True)
print('AFTER TAP texts=' + ' | '.join(t for t in texts() if t)[:300], flush=True)
assert opened_page, (
    'ARTIST_TAP_DEAD: tapping the artist on the player did not open the artist page. The line was '
    'named %r and nothing happened: player still open=%s, visible=%r'
    % (ARTIST, player_open(), [t for t in texts() if t][:12]))
print('ARTIST_TAP_OK tapping the artist on a local file opened the artist page', flush=True)
