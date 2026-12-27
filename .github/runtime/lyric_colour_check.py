#!/usr/bin/env python3
"""Lyrics colour modes on the player's own embedded lyrics pane, one frame each."""
import re
import subprocess
import time
from playback_check import adb, tree, screen, PKG

ACT = PKG + '/com.orismusic.client.debug.EmbeddedLyricsCheckActivity'
HEAD = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map>"


def wait_text(fragment, seconds=90):
    end = time.monotonic() + seconds
    while time.monotonic() < end:
        for node in tree().iter('node'):
            if fragment in (node.get('text') or ''):
                return True
        time.sleep(2)
    raise AssertionError('missing ' + fragment)


def signed(colour):
    return colour - 0x100000000 if colour >= 0x80000000 else colour


def put(mode, colour=None, dark=None):
    cur = subprocess.run(['adb', 'shell', 'run-as ' + PKG + ' cat shared_prefs/player_look.xml'],
                         capture_output=True).stdout.decode()
    if '<map>' not in cur:
        cur = HEAD + '</map>'
    cur = re.sub(r'<string name="lyrics_colour_mode">[^<]*</string>', '', cur)
    cur = re.sub(r'<int name="lyrics_custom_colour" value="-?\d+" />', '', cur)
    cur = re.sub(r'<boolean name="lyrics_dark_treatment" value="(true|false)" />', '', cur)
    add = '<string name="lyrics_colour_mode">' + mode + '</string>'
    if colour is not None:
        add += '<int name="lyrics_custom_colour" value="' + str(signed(colour)) + '" />'
    if dark is not None:
        add += '<boolean name="lyrics_dark_treatment" value="' + ('true' if dark else 'false') + '" />'
    cur = cur.replace('</map>', add + '</map>')
    subprocess.run(['adb', 'shell', "run-as " + PKG + " sh -c 'mkdir -p shared_prefs && cat > shared_prefs/player_look.xml'"],
                   input=cur.encode(), check=True)


def shot(name, mode, colour=None, dark=None):
    put(mode, colour, dark)
    adb('shell', 'am', 'force-stop', PKG)
    adb('shell', 'am', 'start', '-n', ACT, '--el', 'fake_position_ms', '9000')
    wait_text('troubles seemed so far away')
    time.sleep(2)
    screen(name)


shot('lyric_colour_off', 'Off')
shot('lyric_colour_cover', 'FromTheCover')
shot('lyric_colour_custom_gold', 'Custom', 0xFFFFC857)
shot('lyric_treatment_dark', 'Custom', 0xFFFFC857, dark=True)
print('lyric colour frames captured')
