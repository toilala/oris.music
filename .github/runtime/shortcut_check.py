#!/usr/bin/env python3
"""The Home shortcut band: does each of the four open the section it names, and does a picked
mood hide the band? Every tap is followed by the view tree, so the answer is labels, not a guess
at a picture. The app is relaunched before each tap so one tap can never be read as another's.
"""
import io
import re
import time

from nav_shots import *


def tree_text(tag):
    adb('shell', 'uiautomator', 'dump', '/sdcard/%s.xml' % tag)
    raw = adb('shell', 'cat', '/sdcard/%s.xml' % tag)
    text = raw.decode('utf-8', 'replace') if isinstance(raw, bytes) else raw
    io.open(OUT + '/' + tag + '.xml', 'w', encoding='utf-8').write(text)
    return text


def labels(tag):
    text = tree_text(tag)
    return [m.replace('&amp;', '&') for m in re.findall(r'text="([^"]+)"', text) if m.strip()]


def home_again():
    adb('shell', 'am', 'force-stop', PKG)
    adb('shell', 'am', 'start', '-n', MAIN)
    wait_label('Home', seconds=90)
    time.sleep(9)


def show(tag, names):
    print('SC %s %s' % (tag, ' | '.join(names[:22])), flush=True)


home_again()
show('home', labels('sc_home'))
screen('pass_sc_home')

for label, tag in (('Liked', 'liked'), ('Downloaded', 'downloaded'), ('Local', 'local'), ('Replay', 'replay')):
    try:
        home_again()
        tap(label, pkg=PKG)
        time.sleep(3)
        screen('pass_sc_' + tag)
        show(tag, labels('sc_' + tag))
    except Exception as err:
        print('SC_FAILED %s %s %s' % (tag, type(err).__name__, str(err)[:160]), flush=True)

try:
    home_again()
    tap('Chill', pkg=PKG)
    time.sleep(3)
    screen('pass_sc_mood')
    # The foot of a mood page: its last row has to clear the dock the way Home's does, so the
    # page is scrolled to its end and shot there rather than judged from a mid-scroll frame.
    for _ in range(6):
        adb('shell', 'input', 'swipe', '540', '1700', '540', '500', '200')
        time.sleep(0.4)
    time.sleep(1.5)
    screen('pass_sc_mood_end')
    show('mood_end', labels('sc_mood_end'))
    picked = labels('sc_mood')
    show('mood', picked)
    left = [n for n in ('Liked', 'Downloaded', 'Local', 'Replay') if n in picked]
    print('SC_BAND_WITH_MOOD %s' % ('|'.join(left) if left else 'gone'), flush=True)
except Exception as err:
    print('SC_FAILED mood %s %s' % (type(err).__name__, str(err)[:160]), flush=True)

print('SC DONE', flush=True)
