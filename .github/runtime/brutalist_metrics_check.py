#!/usr/bin/env python3
"""Tap targets on the brutalist screens, measured rather than judged.

He has called the brutalist look's usability a horror twice, and both attempts were guesses. This
check replaces the guess with numbers: for the brutalist Home, Library, Player and Settings pages
it dumps the accessibility tree, takes every element that can be tapped, and prints its rect in dp
beside Android's own floor of 48x48dp. Anything under the floor is listed by name, so the fix is a
list rather than an opinion.

The numbers also land in runtime-evidence/brutalist_metrics.txt, which the workflow publishes to
the frames branch, so they can be read without the job log.
"""
import os
import re
import time

from nav_shots import put
from playback_check import adb, PKG, screen_small, tree, wait_label

MAIN = PKG + '/com.orismusic.client.MainActivity'
EVIDENCE = 'runtime-evidence'
FLOOR_DP = 48.0
SMALL_TEXT_SP = 12.0


def bounds(node):
    return tuple(int(v) for v in re.findall(r'-?\d+', node.get('bounds')))


def screen_size():
    out = adb('shell', 'wm', 'size')
    if isinstance(out, bytes):
        out = out.decode('utf-8', 'replace')
    match = re.search(r'(\d+)x(\d+)', out or '')
    return (int(match.group(1)), int(match.group(2))) if match else (1080, 2400)


def density():
    out = adb('shell', 'wm', 'density')
    if isinstance(out, bytes):
        out = out.decode('utf-8', 'replace')
    match = re.search(r'(\d+)', out or '')
    return int(match.group(1)) if match else 420


def write_appearance(brutalist):
    head = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map>"
    put('appearance', head
        + '<string name="theme">Light</string>'
        + '<boolean name="dynamic" value="false" />'
        + '<boolean name="adaptive" value="false" />'
        + '<string name="mode">Solid</string>'
        + '<string name="accent">Amber</string>'
        + '<boolean name="artwork_color" value="false" />'
        + '<boolean name="brutalist" value="' + ('true' if brutalist else 'false') + '" /></map>')


def tap_text(label, seconds=20):
    for _ in range(seconds):
        for node in tree().iter('node'):
            text = (node.get('text') or '').strip()
            desc = (node.get('content-desc') or '').strip()
            if text == label or desc == label:
                x1, y1, x2, y2 = bounds(node)
                adb('shell', 'input', 'tap', str((x1 + x2) // 2), str((y1 + y2) // 2))
                return True
        time.sleep(1)
    return False


def name_of(node):
    text = (node.get('text') or '').strip()
    desc = (node.get('content-desc') or '').strip()
    cls = (node.get('class') or '').split('.')[-1]
    return text or desc or ('<' + cls + '>')


def measure(screen, density_px):
    """Every tappable element on the page, its rect in dp, and whether it clears the floor."""
    rows = []
    for node in tree().iter('node'):
        tappable = node.get('clickable') == 'true' or node.get('long-clickable') == 'true'
        if not tappable:
            continue
        try:
            x1, y1, x2, y2 = bounds(node)
        except Exception:
            continue
        w = (x2 - x1) * 160.0 / density_px
        h = (y2 - y1) * 160.0 / density_px
        # The row's own position travels with its size: a rect that clears the floor on one axis
        # only is easy to name once the numbers say where on the page it sits.
        at = ' at y' + str(round(y1 * 160.0 / density_px)) + 'dp'
        rows.append((name_of(node) + at, round(w, 1), round(h, 1), w < FLOOR_DP or h < FLOOR_DP))
    rows.sort(key=lambda r: (r[1] * r[2]))
    return rows


def report(screen, rows, lines):
    # A frame beside the numbers, so the same run publishes both and the numbers are not left
    # behind in an artifact nobody reads.
    screen_small('metrics_' + screen, width=520)
    under = [r for r in rows if r[3]]
    lines.append('== ' + screen + ' ==')
    lines.append('tappable elements: ' + str(len(rows)))
    if rows:
        lines.append('smallest: ' + str(min(r[1] for r in rows)) + ' x ' + str(min(r[2] for r in rows)) + ' dp')
    lines.append('under 48x48dp: ' + str(len(under)))
    for name, w, h, _ in rows:
        lines.append('  ' + ('UNDER ' if (w < FLOOR_DP or h < FLOOR_DP) else 'ok    ')
                     + str(w) + ' x ' + str(h) + '  ' + name)
    lines.append('')
    print(screen + ': ' + str(len(rows)) + ' tappable, ' + str(len(under)) + ' under 48dp', flush=True)


def main():
    adb('wait-for-device')
    os.makedirs(EVIDENCE, exist_ok=True)
    density_px = density()
    print('density ' + str(density_px) + ' dpi', flush=True)
    lines = ['brutalist metrics, density ' + str(density_px) + ' dpi',
             'floor: 48 x 48 dp for anything tappable, 12sp for text that matters', '']

    write_appearance(brutalist=True)
    adb('shell', 'am', 'force-stop', PKG)
    adb('shell', 'am', 'start', '-n', MAIN)
    wait_label('ORIS', seconds=90)
    time.sleep(3)

    report('home', measure('home', density_px), lines)

    if tap_text('03'):
        time.sleep(4)
        report('library', measure('library', density_px), lines)
        adb('shell', 'input', 'keyevent', '4')
        time.sleep(3)

    if tap_text('02'):
        time.sleep(4)
        report('search', measure('search', density_px), lines)
        adb('shell', 'input', 'keyevent', '4')
        time.sleep(3)

    if tap_text('01'):
        time.sleep(3)
    w, h = screen_size()
    opened = False
    for dy in (548, 500, 600):
        adb('shell', 'input', 'tap', str(w // 2), str(h - dy))
        time.sleep(3)
        for node in tree().iter('node'):
            words = ((node.get('text') or '') + ' ' + (node.get('content-desc') or '')).upper()
            if 'NOW PLAYING' in words or 'CLOSE' in words:
                opened = True
                break
        if opened:
            break
    if opened:
        time.sleep(2)
        report('player', measure('player', density_px), lines)
        adb('shell', 'input', 'keyevent', '4')
        time.sleep(3)

    if tap_text('SETTINGS'):
        time.sleep(4)
        report('settings', measure('settings', density_px), lines)
        adb('shell', 'input', 'keyevent', '4')
        time.sleep(2)

    with open(os.path.join(EVIDENCE, 'brutalist_metrics.txt'), 'w') as handle:
        handle.write('\n'.join(lines) + '\n')
    print('wrote ' + os.path.join(EVIDENCE, 'brutalist_metrics.txt'), flush=True)

    write_appearance(brutalist=False)


main()
