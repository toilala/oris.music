#!/usr/bin/env python3
"""Commit the app's own face: Open Sans, with its licence, as a file in the repository.

The patch channel carries text, so a 532 KB font cannot travel through it, and the build must not
reach the network for a typeface: a font that arrives at build time can change under us and the
build fails offline. This runs inside the runtime job, which already has a checkout and a write
token, fetches the file from the Google Fonts repository, checks it against the pinned digest and
size, and commits it to main with its OFL text beside the other credits.
"""
import hashlib
import os
import subprocess
import sys
import urllib.request

FONT_URL = 'https://raw.githubusercontent.com/google/fonts/main/ofl/opensans/OpenSans%5Bwdth%2Cwght%5D.ttf'
OFL_URL = 'https://raw.githubusercontent.com/google/fonts/main/ofl/opensans/OFL.txt'
FONT_PATH = 'app/src/main/res/font/opensans_variable.ttf'
OFL_PATH = 'third_party/OpenSans-OFL.txt'
SHA = '36643644f318a812aab2d2ed3bb98f8cf0872527f835fe9398d95fe6b9adb878'
SIZE = 532636


def get(url):
    with urllib.request.urlopen(url, timeout=120) as response:
        return response.read()


font = get(FONT_URL)
digest = hashlib.sha256(font).hexdigest()
if digest != SHA:
    print('FONT digest mismatch: %s' % digest)
    sys.exit(1)
if len(font) != SIZE:
    print('FONT size mismatch: %d' % len(font))
    sys.exit(1)
ofl = get(OFL_URL)
if b'Open Sans Project Authors' not in ofl:
    print('FONT licence text is not the Open Sans OFL')
    sys.exit(1)

os.makedirs(os.path.dirname(FONT_PATH), exist_ok=True)
os.makedirs(os.path.dirname(OFL_PATH), exist_ok=True)
open(FONT_PATH, 'wb').write(font)
open(OFL_PATH, 'wb').write(ofl)
print('FONT fetched %d bytes sha256 %s' % (len(font), digest), flush=True)

subprocess.run(['git', 'config', 'user.name', 'toilala'], check=True)
subprocess.run(['git', 'config', 'user.email', '129511137+toilala@users.noreply.github.com'], check=True)
subprocess.run(['git', 'add', '-f', FONT_PATH, OFL_PATH], check=True)
if subprocess.run(['git', 'diff', '--cached', '--quiet']).returncode == 0:
    print('FONT already committed at these bytes, nothing to do', flush=True)
    sys.exit(0)
subprocess.run(['git', 'commit', '-m', 'the app face arrives'], check=True)
for _ in range(3):
    if subprocess.run(['git', 'push', 'origin', 'HEAD:main']).returncode == 0:
        print('FONT committed %s (%d bytes)' % (digest, len(font)), flush=True)
        sys.exit(0)
    subprocess.run(['git', 'pull', '--rebase', '--autostash', 'origin', 'main'], check=False)
print('FONT push failed')
sys.exit(1)
