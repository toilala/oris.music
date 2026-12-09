#!/usr/bin/env python3
"""Dock frames at both nav width choices, compact then roomy."""
import subprocess
import time
from playback_check import adb, wait_label, screen, PKG

MAIN = PKG + '/com.orismusic.client.MainActivity'
HEAD = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map>"


def put(name, xml):
    subprocess.run(['adb', 'shell', f"run-as {PKG} sh -c 'mkdir -p shared_prefs && cat > shared_prefs/{name}.xml'"],
                   input=xml.encode(), check=True)


def shot(width):
    put('navigation', HEAD + f'<string name="width">{width}</string></map>')
    adb('shell', 'am', 'force-stop', PKG)
    adb('shell', 'am', 'start', '-n', MAIN)
    wait_label('Home', seconds=45)
    time.sleep(3)
    screen(f'nav_width_{width.lower()}')


shot('Compact')
shot('Roomy')
print('nav width frames captured')
