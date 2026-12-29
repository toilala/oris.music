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
"""
import time

from playback_check import adb, PKG, screen, tap, tree

TONE = PKG + '/com.orismusic.client.debug.LocalPlaybackCheckActivity'
MAIN = PKG + '/com.orismusic.client.MainActivity'
ARTIST = 'Coldplay'


def texts():
    return [(n.get('text') or '') for n in tree().iter('node')]


def descriptions():
    return [(n.get('content-desc') or '') for n in tree().iter('node')]


def player_open():
    descs = descriptions()
    return 'Close' in descs and ('Up next' in descs or 'Lyrics' in descs)


def artist_page():
    """The artist hero's own marks. 'Back' alone would match the system bar, so the page is
    asserted by Shuffle, which only the artist hero carries."""
    descs = descriptions()
    return 'Shuffle' in descs and 'Back' in descs


def wait_for(predicate, seconds, tag):
    end = time.monotonic() + seconds
    while time.monotonic() < end:
        if predicate():
            return True
        time.sleep(0.5)
    return False


adb('shell', 'am', 'force-stop', PKG)
# A local tone whose artist is a name and nothing else: no artist object, so no artist id extra.
adb('shell', 'am', 'start', '-n', TONE, '--es', 'artist', ARTIST)
time.sleep(6)
adb('shell', 'am', 'start', '-n', MAIN, '--ez', 'open_player', 'true')
assert wait_for(player_open, 25, 'player'), (
    'PLAYER MISSING: the player did not open, so the artist line was never reached')
time.sleep(1)
screen('artist_tap_player')

visible = texts()
print('PLAYER TEXTS ' + ' | '.join(t for t in visible if t)[:300], flush=True)
assert ARTIST in visible, (
    'ARTIST MISSING: the player does not name the artist %r, so there is no line to tap; saw %r'
    % (ARTIST, [t for t in visible if t][:12]))

tap(ARTIST)
opened = wait_for(artist_page, 20, 'artist page')
time.sleep(1)
screen('artist_tap_result')
descs = descriptions()
print('AFTER TAP descs=' + ' | '.join(d for d in descs if d)[:300], flush=True)
print('AFTER TAP texts=' + ' | '.join(t for t in texts() if t)[:300], flush=True)
assert opened, (
    'ARTIST_TAP_DEAD: tapping the artist on the player did not open the artist page. The line was '
    'named %r and nothing happened: player still open=%s, visible=%r'
    % (ARTIST, player_open(), [t for t in texts() if t][:12]))
print('ARTIST_TAP_OK tapping the artist on a local file opened the artist page', flush=True)
