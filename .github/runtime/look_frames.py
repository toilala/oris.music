#!/usr/bin/env python3
"""One frame per piece for review: Home, the pill, the Sleeve player, and the three looks.

Everything is drawn by the running app: the feed is whatever it fetches, the player is opened by
the debug tone activity, and the looks are switched on the Looks page the way a person switches
them. Nothing is seeded and nothing is mocked.
"""
import re
import time

from playback_check import adb, screen, tree, wait_label, PKG

MAIN = PKG + '/com.orismusic.client.MainActivity'
TONE = PKG + '/com.orismusic.client.debug.LocalPlaybackCheckActivity'


def frame(name):
    screen(name)
    print('LOOK_FRAME ' + name, flush=True)


def tap_label(label, timeout=15):
    end = time.monotonic() + timeout
    while time.monotonic() < end:
        for n in tree().iter('node'):
            if (n.get('text') or '') == label or (n.get('content-desc') or '') == label:
                x1, y1, x2, y2 = (int(v) for v in re.findall(r'-?\d+', n.get('bounds')))
                adb('shell', 'input', 'tap', str((x1 + x2) // 2), str((y1 + y2) // 2))
                time.sleep(2.0)
                return True
        time.sleep(1)
    raise AssertionError('could not find ' + label)


def back(times=1):
    for _ in range(times):
        adb('shell', 'input', 'keyevent', '4')
        time.sleep(1.2)


def launch():
    adb('shell', 'am', 'force-stop', PKG)
    time.sleep(2)
    adb('shell', 'am', 'start', '-n', MAIN)
    wait_label('Home', seconds=45)
    time.sleep(12)


def looks_page():
    tap_label('Library')
    tap_label('Settings')
    tap_label('Looks')
    time.sleep(2)


def on_screen(label, lo=220, hi=2150):
    """The label's own centre, when it is actually inside the screen rather than below the fold."""
    for n in tree().iter('node'):
        if (n.get('text') or '') == label or (n.get('content-desc') or '') == label:
            x1, y1, x2, y2 = (int(v) for v in re.findall(r'-?\d+', n.get('bounds')))
            cy = (y1 + y2) // 2
            if lo <= cy <= hi:
                return ((x1 + x2) // 2, cy)
    return None


def switch_look(name):
    """The Looks page, the named tile, then back out to Home.

    The looks are pictures of the app, one to a row, so the third one starts below the fold. A
    label in the tree is not the same as a label on the screen: a tap at an off-screen node's
    centre lands nowhere, which is how the first Liquid Glass switch quietly did nothing.
    """
    looks_page()
    spot = on_screen(name)
    for _ in range(6):
        if spot is not None and spot[1] - 210 > 300 and spot[1] < 1900:
            break
        adb('shell', 'input', 'swipe', '540', '1700', '540', '1000', '400')
        time.sleep(1.8)
        spot = on_screen(name)
    if spot is None or spot[1] - 210 <= 300:
        raise AssertionError('no visible tile for ' + name)
    # The caption sits on the tile's bottom edge, with the next tile's picture starting right
    # under it, so a tap on the caption can land on the wrong look - which is how the Liquid
    # Glass switch kept doing nothing while the page still showed the look before it. The
    # picture above the caption is unambiguously this tile, and the tile is what is clickable.
    adb('shell', 'input', 'tap', str(spot[0]), str(spot[1] - 210))
    time.sleep(3)
    frame('look_pick_' + name.lower().replace(' ', '_'))
    time.sleep(3)
    back(3)
    tap_label('Home')
    time.sleep(6)


def safe(label, step):
    """Run one step of the set, and keep going if it fails.

    A frame run is one shot at a build that takes eleven minutes to make, and a single tap that
    lands on nothing - the player failing to open, a tile that never scrolls into view - used to
    throw away every frame after it. What a step can record is worth more than a clean exit.
    """
    try:
        step()
    except Exception as e:  # noqa: BLE001 - the point is to survive any of them
        print('STEP_FAILED', label, repr(e), flush=True)


launch()
frame('look_home_top')
adb('shell', 'input', 'swipe', '540', '1500', '540', '950', '400')
time.sleep(3)
frame('look_home_scroll')

# The pill, over the feed, with a song actually playing.
adb('shell', 'am', 'start', '-n', TONE)
wait_label('Local audio playing', seconds=30)
adb('shell', 'am', 'start', '-n', MAIN, '-f', '0x04000000')
time.sleep(5)
frame('look_pill')

# The Sleeve player, opened the way a person opens it.
def sleeve_step():
    adb('shell', 'input', 'tap', '540', '2050')
    time.sleep(4)
    frame('look_sleeve')
    back()
    time.sleep(2)


safe('sleeve', sleeve_step)

# The rest of the app, so a set is the app rather than one screen: search with a query typed, the
# library, and the queue with a song actually playing. Each is its own step, so one dead tap does
# not cost the frames after it.
def search_step():
    tap_label('Search')
    time.sleep(3)
    frame('look_search')
    tap_label('Songs, albums, artists')
    time.sleep(1.5)
    adb('shell', 'input', 'text', 'a')
    time.sleep(5)
    frame('look_search_rows')
    adb('shell', 'input', 'keyevent', '4')
    time.sleep(1.5)


safe('search', search_step)

def library_step():
    tap_label('Library')
    time.sleep(4)
    frame('look_library')


safe('library', library_step)

def queue_step():
    # The queue has no door in the nav or the default library: a person reaches it from the player,
    # which is open under the pill. Tap the pill, then the queue mark on the player.
    adb('shell', 'input', 'tap', '540', '2050')
    time.sleep(4)
    tap_label('Queue')
    time.sleep(3.5)
    frame('look_queue')
    adb('shell', 'input', 'swipe', '540', '1500', '540', '900', '400')
    time.sleep(2.5)
    frame('look_queue_scroll')
    back(2)
    time.sleep(2)


safe('queue', queue_step)
back(2)
time.sleep(2)

# The customization screen, and the bar mid-melt on its own stage. The stage's tabs carry the
# same names the bar gives them, so the middle one is found the way a person would tap it.
def customization_step():
    # A step of its own starts from the app, at Home: after the queue step the app may be in the
    # player, where there is no Library to tap and the step would die before its frame.
    adb('shell', 'am', 'start', '-n', MAIN)
    wait_label('Home', seconds=45)
    time.sleep(5)
    tap_label('Library')
    time.sleep(2)
    tap_label('Settings')
    time.sleep(3)
    # The row is a little way down the list, so it is scrolled to before it is tapped: a label in
    # the tree is not the same as a label on the screen.
    spot = None
    for _ in range(5):
        spot = on_screen('Customization')
        if spot is not None:
            break
        adb('shell', 'input', 'swipe', '540', '1700', '540', '1000', '400')
        time.sleep(1.5)
    if spot is not None:
        adb('shell', 'input', 'tap', str(spot[0]), str(spot[1]))
        time.sleep(3)
    # Whatever the taps reached, the frame is taken: a frame of the wrong page says where the step
    # got stuck, which a raised exception does not.
    frame('look_customization')
    spot = on_screen('Search')
    if spot is not None:
        adb('shell', 'input', 'tap', str(spot[0]), str(spot[1]))
        # Straight after the tap, so the frame lands while the drop is still travelling.
        frame('look_custom_melt')
    back(3)
    tap_label('Home')
    time.sleep(4)


safe('customization', customization_step)

def looks_step():
    looks_page()
    frame('look_looks_page')


safe('looks page', looks_step)
# The third tile starts below the fold, so the page is captured twice: the set has to show all
# three looks, and a preview that is only visible after a scroll is still part of the page.
def looks_bottom_step():
    adb('shell', 'input', 'swipe', '540', '1700', '540', '1000', '400')
    time.sleep(2)
    frame('look_looks_bottom')
    back(3)


safe('looks bottom', looks_bottom_step)

def material_step():
    switch_look('Material You')
    frame('look_materialyou')


safe('material you', material_step)

def glass_step():
    switch_look('Liquid Glass')
    frame('look_liquidglass')
    # The bar is the other glass surface, and it only shows glass once the feed moves under it.
    adb('shell', 'input', 'swipe', '540', '1500', '540', '900', '400')
    time.sleep(1.6)
    frame('look_liquidglass_scroll')
    # Glass is only glass when there is something behind it. Over the flat page the pill blurs a
# single colour and reads as a solid bar, which is exactly what it is not. These three frames
# walk the feed up a little at a time until a row of covers sits behind the pill, and one of
# them lands with the artwork under it.
    for i in range(3):
        adb('shell', 'input', 'swipe', '540', '1500', '540', '1330', '260')
        time.sleep(1.3)
        frame('look_liquidglass_pill_%d' % (i + 1))
    frame('look_liquidglass_pill')


safe('liquid glass', glass_step)

def default_step():
    switch_look('Default')
    frame('look_default_again')


safe('default', default_step)

# The song menu sheet, last so a tap that lands somewhere else cannot spoil the frames before it.
def sheet_step():
    adb('shell', 'input', 'swipe', '540', '980', '540', '980', '900')
    time.sleep(3)
    frame('look_sheet')
    back()
    time.sleep(1.5)


safe('sheet', sheet_step)

print('LOOK_FRAMES_DONE', flush=True)
