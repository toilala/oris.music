#!/usr/bin/env python3
"""Every Settings page on the real app, in the light theme, the dark theme and with large
text. Layout evidence only: a page that cannot be reached is printed as SETTINGS MISS and
fails the check."""
import re
import subprocess
import time

from playback_check import adb, wait_label, screen, tap, back, PKG, tree, wait_installed

MAIN = PKG + '/com.orismusic.client.MainActivity'
PAGES = ['Looks', 'Theme & colors', 'Text & icons', 'Player', 'Lyrics & sing',
         'Home & library', 'Tabs & mini player', 'Playback', 'Sound & quality',
         'Gestures & buttons', 'Downloads & data', 'Recommendations & history',
         'Accounts & sharing', 'Backup & about']
missed = []


def set_theme(name):
    if name:
        xml = ("<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map>"
               '<string name="theme">' + name + '</string></map>')
        cmd = "mkdir -p shared_prefs && cat > shared_prefs/appearance.xml"
    else:
        # Restoring the default theme is cleanup, and a run-as that refuses here (a data dir
        # that is not there yet, a force-stopped process) must not fail a sweep that already
        # walked every page. It is reported loudly instead of swallowed.
        xml, cmd = '', 'mkdir -p shared_prefs && rm -f shared_prefs/appearance.xml'
    done = subprocess.run(['adb', 'shell', "run-as %s sh -c '%s'" % (PKG, cmd)],
                          input=xml.encode(), capture_output=True)
    if done.returncode:
        print('SET_THEME ' + (name or 'default') + ' rc=' + str(done.returncode) + ' '
              + done.stderr.decode().strip(), flush=True)
        if name:
            done.check_returncode()


def visible(label):
    for n in tree().iter('node'):
        if (n.get('package') or '') == PKG and label in (n.get('text'), n.get('content-desc')):
            return n
    return None


def tap_scrolled(label):
    # The settings root is one scrolling column; pages sit progressively lower.
    # Back from a page returns to the top, so each search starts from the top.
    for _ in range(6):
        node = visible(label)
        if node is not None:
            points = list(map(int, re.findall(r'\d+', node.get('bounds'))))
            adb('shell', 'input', 'tap', str((points[0] + points[2]) // 2), str((points[1] + points[3]) // 2))
            time.sleep(1)
            return
        adb('shell', 'input', 'swipe', '540', '1500', '540', '600', '500')
        time.sleep(1)
    raise AssertionError('not found: ' + label)


def sweep(tag, ends, theme=None):
    adb('shell', 'am', 'force-stop', PKG)
    set_theme(theme)
    adb('shell', 'am', 'start', '-n', MAIN)
    wait_label('Library', seconds=60, pkg=PKG)
    time.sleep(3)
    tap('Library', pkg=PKG)
    tap('Settings', bottom=False, pkg=PKG)
    wait_label('Looks', pkg=PKG)
    screen('settings_%sroot' % tag)
    for page in PAGES:
        slug = page.lower().replace(' & ', '_').replace(' ', '_')
        try:
            tap_scrolled(page)
            time.sleep(1.5)
            screen('settings_%s%s_top' % (tag, slug))
            if ends or page in ('Player', 'Sound & quality'):
                for _ in range(4):
                    adb('shell', 'input', 'swipe', '540', '1800', '540', '600', '300')
                    time.sleep(0.4)
                time.sleep(1)
                screen('settings_%s%s_end' % (tag, slug))
            print('SETTINGS OK %s%s' % (tag.replace('_', ' '), page), flush=True)
        except Exception as e:
            missed.append(tag + page)
            print('SETTINGS MISS %s%s: %s' % (tag.replace('_', ' '), page, type(e).__name__), flush=True)
        back()
        time.sleep(1)
        try:
            wait_label('Looks', seconds=10, pkg=PKG)
        except AssertionError:
            back()


original_font = adb('shell', 'settings', 'get', 'system', 'font_scale').decode().strip()
# The install lands asynchronously; run-as before it finishes gives "unknown package" and the
# whole sweep fails on the launch rather than on a page.
wait_installed()
try:
    sweep('', True)
    sweep('dark_', False, 'Dark')
    adb('shell', 'settings', 'put', 'system', 'font_scale', '1.3')
    time.sleep(2)
    sweep('large_', False)
finally:
    adb('shell', 'am', 'force-stop', PKG)
    set_theme(None)
    adb('shell', 'settings', 'put', 'system', 'font_scale', original_font if original_font not in ('', 'null') else '1.0')
assert not missed, 'unreachable settings pages: ' + ', '.join(missed)
print('PASS: settings sub-pages captured', flush=True)
