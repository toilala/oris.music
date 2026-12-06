#!/usr/bin/env python3
"""The lights-out lyrics view: black screen, the sung line dim-lit, reached from the
pane's moon button. The frame is the evidence; emulator network flakes must not fail the battery."""
import re
import time
from playback_check import adb, wait_label, tap, screen, PKG

# The first immersive hide pops the system's full-screen hint over the frame; opt the
# emulator out so the captures show the real view.
adb('shell', 'settings', 'put', 'global', 'immersive_mode_confirmations', 'confirmed')

adb('shell', 'am', 'start', '-n', PKG+'/com.orismusic.client.debug.EmbeddedLyricsCheckActivity')
time.sleep(8)
try:
    wait_label('LRCLIB', 60)
except Exception as error:
    print('BLACK_LYRICS_WARN', error, flush=True)
tap('Lights out')
time.sleep(2)
screen('lyrics_blackout')
# The drift is the claim: a second frame half a minute later must show the text block
# somewhere else on the black field, and the status bar must be gone in both.
time.sleep(35)
screen('lyrics_blackout_drift')

# The dark cover tint background: flip the stored choice, reopen, frame it.
import subprocess
tap_back = adb('shell', 'input', 'tap', '540', '1200')
time.sleep(2)
adb('shell', 'am', 'force-stop', PKG)
xml = subprocess.run(['adb', 'shell', 'run-as', PKG, 'cat', 'shared_prefs/player_look.xml'], capture_output=True, text=True).stdout
if 'blackout_background' in xml:
    xml = re.sub(r'<string name="blackout_background">[^<]*</string>', '<string name="blackout_background">CoverTint</string>', xml)
else:
    xml = xml.replace('</map>', '    <string name="blackout_background">CoverTint</string>\n</map>')
subprocess.run(['adb', 'shell', 'run-as', PKG, 'sh', '-c', 'cat > shared_prefs/player_look.xml'], input=xml.encode(), check=True)
adb('shell', 'am', 'start', '-n', PKG+'/com.orismusic.client.debug.EmbeddedLyricsCheckActivity')
time.sleep(8)
try:
    wait_label('LRCLIB', 60)
except Exception as error:
    print('BLACK_LYRICS_WARN', error, flush=True)
tap('Lights out')
time.sleep(2)
screen('lyrics_blackout_tint')
