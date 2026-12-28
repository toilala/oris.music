#!/usr/bin/env python3
"""One frame per seek design, so the whole set can be judged in a single run.

The designs are a setting the app reads at launch, so each one needs its own launch. Every frame
lands in runtime-evidence and the workflow publishes them all to the frames branch.
"""
import json
import os
import re
import time

from nav_shots import put
from playback_check import adb, PKG, screen_small, tree, wait_label

MAIN = PKG + '/com.orismusic.client.MainActivity'
TONE = PKG + '/com.orismusic.client.debug.LocalPlaybackCheckActivity'
# The set under review, kept beside this script so a change to it needs no workflow edit.
CONFIG = json.load(open(os.path.join(os.path.dirname(__file__), 'face_set.json')))
SKIN = CONFIG.get('skin') or 'Cover'
BUTTONS = CONFIG.get('buttons') or 'Copy'
SEEKS = CONFIG.get('seeks') or ['Line']
SKINS = CONFIG.get('skins') or [SKIN]
PICKER = bool(CONFIG.get('picker'))
SCREENS = [tuple(pair) for pair in (CONFIG.get('screens') or [])]
CONTROLS = {'Play', 'Pause', 'Replay', 'Search', 'Library', 'Home', 'Oris', 'Shuffle', 'More',
            'Settings', 'Queue', 'Lyrics', 'Sleep timer', 'Back', 'Next', 'Previous', 'Like'}


def bounds(node):
    return tuple(int(v) for v in re.findall(r'-?\d+', node.get('bounds')))


def screen_size():
    """The panel's own pixel size, so a corner tap lands on the badge whatever the emulator's
    density is."""
    out = adb('shell', 'wm', 'size')
    if isinstance(out, bytes):
        out = out.decode('utf-8', 'replace')
    match = re.search(r'(\d+)x(\d+)', out or '')
    return (int(match.group(1)), int(match.group(2))) if match else (1080, 2400)


def write_appearance(brutalist):
    """The look is read once per process, so a frame that changes it writes the file first and
    lets the caller restart the app."""
    head = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map>"
    put('appearance', head
        + '<string name="theme">Light</string>'
        + '<boolean name="dynamic" value="false" />'
        + '<boolean name="adaptive" value="false" />'
        + '<string name="mode">Solid</string>'
        + '<string name="accent">Amber</string>'
        + '<boolean name="artwork_color" value="false" />'
        + '<boolean name="brutalist" value="' + ('true' if brutalist else 'false') + '" /></map>')


def pill():
    best, best_area = None, 0
    for node in tree().iter('node'):
        if node.get('clickable') != 'true':
            continue
        descs = [d.get('content-desc') for d in node.iter('node')]
        if not any(d in ('Play', 'Pause', 'Replay') for d in descs):
            continue
        x1, y1, x2, y2 = bounds(node)
        area = (x2 - x1) * (y2 - y1)
        if area > best_area:
            best_area, best = area, ((x1 + x2) // 2, (y1 + y2) // 2)
    return best


def tap_text(label, seconds=20):
    """Tap the node whose own text or description is exactly this. The brutalist dock has no
    descriptions, only the numbers 01, 02 and 03, so the numbers are the way in."""
    end = time.monotonic() + seconds
    while time.monotonic() < end:
        for node in tree().iter('node'):
            t = ((node.get('text') or '') + ' ' + (node.get('content-desc') or '')).strip()
            if t == label:
                x1, y1, x2, y2 = bounds(node)
                adb('shell', 'input', 'tap', str((x1 + x2) // 2), str((y1 + y2) // 2))
                return True
        time.sleep(1)
    return False


def first_card():
    best, best_y = None, 10 ** 9
    for node in tree().iter('node'):
        desc = (node.get('content-desc') or '').strip()
        if len(desc) < 3 or desc in CONTROLS:
            continue
        x1, y1, x2, y2 = bounds(node)
        if y1 < 420 or y1 > 1300:
            continue
        if y1 < best_y:
            best_y, best = y1, ((x1 + x2) // 2, (y1 + y2) // 2)
    return best


def open_player(seek, skin=None, cover=None, bleed=None):
    """The player open on the fixture tone, so every frame shows a real duration and a moving
    playhead instead of 0:00 with the thumb parked at the start."""
    head = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map>"
    put('player_look', head
        + '<string name="background_style">Gradient</string>'
        + '<string name="skin">' + (skin or SKIN) + '</string>'
        + '<string name="face_seek_design">' + seek + '</string>'
        + '<string name="face_button_design">' + BUTTONS + '</string>'
        + ('' if bleed is None else '<boolean name="sleeve_bleed" value="'
           + ('true' if bleed else 'false') + '" />')
        + '<boolean name="face_artist" value="true" /></map>')
    adb('shell', 'am', 'force-stop', PKG)
    adb('shell', 'am', 'start', '-n', MAIN)
    wait_label('Home', seconds=60)
    wait_label('Quick picks', seconds=60)
    # A minute of local tone: a real duration, a playhead that moves, no network needed.
    cover = cover if cover is not None else COVER_FULL
    if cover:
        adb('shell', 'am', 'start', '-n', TONE, '--ez', 'fixtures', 'true', '--es', 'coverpath', cover)
    else:
        adb('shell', 'am', 'start', '-n', TONE, '--ez', 'fixtures', 'true')
    wait_label('Local audio playing', seconds=30)
    adb('shell', 'am', 'start', '-n', MAIN, '-f', '0x04000000')
    time.sleep(3)
    spot = None
    end = time.monotonic() + 20
    while spot is None and time.monotonic() < end:
        spot = pill()
        if spot is None:
            time.sleep(1)
    assert spot is not None, 'the pill never appeared for ' + seek
    adb('shell', 'input', 'tap', str(spot[0]), str(spot[1]))
    # Let it play on, so the played part of the seek is a real fraction rather than zero.
    time.sleep(9)


adb('wait-for-device')
adb('shell', 'input', 'keyevent', '82')

# Real album art for the frames. The built-in fixture is one test portrait, and a portrait is the
# one shape no album cover has, so the crop, the label and the blur were all being judged on it.
# Fetched on the runner from the public iTunes catalogue, pushed to the device, and used by the
# fixture activity when it is there.
COVER_FULL = '/data/local/tmp/oris-cover.jpg'
COVER_SMALL = '/data/local/tmp/oris-cover-small.jpg'


def fetch_cover(local, size):
    """A well-known square cover at the given pixel size, or None when the network is not there."""
    import json
    import urllib.parse
    import urllib.request
    try:
        query = urllib.parse.quote('kind of blue miles davis')
        api = 'https://itunes.apple.com/search?term=' + query + '&entity=album&limit=1'
        with urllib.request.urlopen(api, timeout=30) as response:
            data = json.load(response)
        art = data['results'][0]['artworkUrl100']
        url = art.replace('100x100bb', str(size) + 'x' + str(size) + 'bb')
        with urllib.request.urlopen(url, timeout=60) as response:
            blob = response.read()
        with open(local, 'wb') as handle:
            handle.write(blob)
        print('COVER ' + str(size) + ' ' + str(len(blob)) + ' bytes', flush=True)
        return local
    except Exception as error:
        print('COVER_SKIP ' + str(size) + ' ' + str(error)[:120], flush=True)
        return None


have_full = fetch_cover('/tmp/oris-cover.jpg', 1200)
have_small = fetch_cover('/tmp/oris-cover-small.jpg', 100)
for local, device in ((have_full, COVER_FULL), (have_small, COVER_SMALL)):
    if local:
        adb('push', local, device)
if not have_full:
    COVER_FULL = ''
if not have_small:
    COVER_SMALL = ''

# A frame of every face on the real song, then the picker itself.
for skin in SKINS:
    for attempt in range(3):
        try:
            open_player(SEEKS[0], skin=skin)
            screen_small('face_' + skin, width=520)
            print('FRAME face=' + skin + ' attempt=' + str(attempt + 1), flush=True)
            break
        except AssertionError as error:
            print('RETRY face=' + skin + ' ' + str(error), flush=True)
            time.sleep(2)
    else:
        print('SKIP face=' + skin, flush=True)

# The artwork's shape is the open question on this face, so the same page is shot twice: the cover
# inset in the field it lights, and the cover edge to edge from the top. Same song, same screen,
# so the two frames are the only difference.
for bleed, name in ((False, 'face_sleeve_inset'), (True, 'face_sleeve_bleed')):
    for attempt in range(3):
        try:
            open_player(SEEKS[0], skin='Sleeve', bleed=bleed)
            screen_small(name, width=520)
            print('FRAME ' + name + ' attempt=' + str(attempt + 1), flush=True)
            break
        except AssertionError as error:
            print('RETRY ' + name + ' ' + str(error), flush=True)
            time.sleep(2)
    else:
        print('SKIP ' + name, flush=True)

# One frame on a 100px cover: what the face does when it has to fill the screen with a thumbnail.
if COVER_SMALL:
    for attempt in range(3):
        try:
            open_player(SEEKS[0], skin=SKINS[0], cover=COVER_SMALL)
            screen_small('face_' + SKINS[0] + '_small', width=520)
            print('FRAME face=' + SKINS[0] + '_small attempt=' + str(attempt + 1), flush=True)
            break
        except AssertionError as error:
            print('RETRY face_small ' + str(error), flush=True)
            time.sleep(2)
    else:
        print('SKIP face_small', flush=True)

if PICKER:
    for attempt in range(3):
        try:
            open_player(SEEKS[0], skin=SKINS[0])
            # The studio is not in the chevron menu: it is the Style tile inside the tray, which
            # the More chip opens. Tap the chip by its description, then the tile by its word.
            opened = False
            # The More chip in the chips row opens the tray, which is where the Style tile lives.
            # The chevron by the title opens a different menu, so it is only the fallback.
            for wanted in (('More',), ('Player menu', 'Song options')):
                for node in tree().iter('node'):
                    desc = (node.get('content-desc') or '').strip()
                    if desc in wanted:
                        x1, y1, x2, y2 = bounds(node)
                        adb('shell', 'input', 'tap', str((x1 + x2) // 2), str((y1 + y2) // 2))
                        time.sleep(3)
                        opened = True
                        break
                if opened:
                    break
            if not opened:
                raise AssertionError('no More chip on the player')
            if not tap_text('Style'):
                raise AssertionError('no Style tile in the tray')
            time.sleep(4)
            screen_small('picker', width=520)
            print('FRAME picker attempt=' + str(attempt + 1), flush=True)
            break
        except AssertionError as error:
            print('RETRY picker ' + str(error), flush=True)
            time.sleep(2)
    else:
        print('SKIP picker', flush=True)

if SCREENS:
    # The settings screens the build changed, shot the same way.
    for label, name in SCREENS:
        for attempt in range(3):
            try:
                if label.startswith('__brutalist'):
                    # The second look is a saved setting, so the frame writes it, restarts the app
                    # and puts the normal look back afterwards.
                    write_appearance(brutalist=True)
                adb('shell', 'am', 'force-stop', PKG)
                adb('shell', 'am', 'start', '-n', MAIN)
                if label == '__brutalist__':
                    wait_label('ORIS', seconds=90)
                    time.sleep(3)
                    screen_small(name, width=520)
                    print('FRAME ' + name + ' attempt=' + str(attempt + 1), flush=True)
                    # A second frame at the end of the list: the bottom room above the two bands
                    # can only be judged there, where the last row either clears the mini player
                    # or is still hidden under it.
                    w, h = screen_size()
                    # Swipes stay inside the list itself: a swipe that starts on the mini player
                    # band opens the player instead of scrolling, which is why the first end frame
                    # came out identical to the top one.
                    for _ in range(8):
                        adb('shell', 'input', 'swipe', str(w // 2), str(int(h * 0.60)),
                            str(w // 2), str(int(h * 0.18)), '200')
                        time.sleep(0.4)
                    time.sleep(2)
                    screen_small(name + '_end', width=520)
                    print('FRAME ' + name + '_end attempt=' + str(attempt + 1), flush=True)
                    write_appearance(brutalist=False)
                    break
                if label == '__brutalist_player__':
                    # The player in the second language, on the fixture tone so it has a real
                    # duration and a moving playhead.
                    adb('shell', 'am', 'start', '-n', TONE, '--ez', 'fixtures', 'true')
                    wait_label('Local audio playing', seconds=30)
                    adb('shell', 'am', 'start', '-n', MAIN, '-f', '0x04000000')
                    time.sleep(3)
                    # In this language the mini player is an ink bar with a mono PLAY word, not a
                    # pill, and it carries no content-desc to search for. The whole bar opens the
                    # player, so tap its middle: the dock below it is a fixed band, so the bar sits
                    # at a fixed height above the bottom of the panel.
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
                    if not opened:
                        raise AssertionError('the mini player did not open the player')
                    time.sleep(3)
                    screen_small(name, width=520)
                    print('FRAME ' + name + ' attempt=' + str(attempt + 1), flush=True)
                    write_appearance(brutalist=False)
                    break
                if label in ('__brutalist_search__', '__brutalist_library__'):
                    # The tabs in this language are the numbers in the dock, with no descriptions
                    # to search for, so the frame taps the number itself.
                    wait_label('ORIS', seconds=90)
                    time.sleep(3)
                    number = '02' if label == '__brutalist_search__' else '03'
                    if not tap_text(number):
                        raise AssertionError('no ' + number + ' in the dock')
                    time.sleep(5)
                    screen_small(name, width=520)
                    print('FRAME ' + name + ' attempt=' + str(attempt + 1), flush=True)
                    write_appearance(brutalist=False)
                    break
                if label == '__brutalist_album__':
                    # The fixtures have no albums, so the release page is reached the honest way:
                    # Library, the artists tab, then the first artist. It is the same page code with
                    # the same rows, and it is the only way in that does not need a real account.
                    wait_label('ORIS', seconds=90)
                    time.sleep(3)
                    if not tap_text('03'):
                        raise AssertionError('no library tab in the dock')
                    time.sleep(4)
                    # The Look's tabs carry no counts, so the tab is the word alone.
                    if not tap_text('ARTISTS'):
                        if not tap_text('Artists 13'):
                            if not tap_text('Artists'):
                                raise AssertionError('no artists tab on the library page')
                    time.sleep(3)
                    if not tap_text('Fixture Artist 1'):
                        raise AssertionError('no artist row to open')
                    time.sleep(5)
                    screen_small(name, width=520)
                    print('FRAME ' + name + ' attempt=' + str(attempt + 1), flush=True)
                    write_appearance(brutalist=False)
                    break
                if label.startswith('__brutalist_settings'):
                    # In this language the settings door is the word SETTINGS in the bar, so the
                    # frame taps the word; the badge corner is only the fallback.
                    wait_label('ORIS', seconds=90)
                    time.sleep(3)
                    opened = tap_text('SETTINGS')
                    if not opened:
                        w, h = screen_size()
                        adb('shell', 'input', 'tap', str(int(w * 0.91)), str(int(h * 0.055) + 40))
                        time.sleep(3)
                        if not tap_text('Looks'):
                            adb('shell', 'input', 'keyevent', '4')
                    time.sleep(3)
                    if label == '__brutalist_settings_looks__':
                        if not tap_text('Looks'):
                            raise AssertionError('no Looks row on the settings list')
                        time.sleep(4)
                    screen_small(name, width=520)
                    print('FRAME ' + name + ' attempt=' + str(attempt + 1), flush=True)
                    write_appearance(brutalist=False)
                    break
                if label == '__brutalist_queue__':
                    wait_label('ORIS', seconds=90)
                    time.sleep(3)
                    if not tap_text('03'):
                        raise AssertionError('no library tab in the dock')
                    time.sleep(4)
                    # In the Look the queue is a ruled row with the other doors, not a floating
                    # button, so the frame opens it by the word.
                    if not tap_text('QUEUE'):
                        if not tap_text('Queue'):
                            raise AssertionError('no queue row on the library page')
                    time.sleep(4)
                    screen_small(name, width=520)
                    print('FRAME ' + name + ' attempt=' + str(attempt + 1), flush=True)
                    write_appearance(brutalist=False)
                    break
                if label == '__brutalist_words__':
                    adb('shell', 'am', 'start', '-n', TONE, '--ez', 'fixtures', 'true')
                    wait_label('Local audio playing', seconds=30)
                    adb('shell', 'am', 'start', '-n', MAIN, '-f', '0x04000000')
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
                    if not opened:
                        raise AssertionError('the mini player did not open the player')
                    time.sleep(2)
                    # The page names its own ways in now, so the words are a word on the foot of
                    # the player rather than a row inside a menu.
                    if tap_text('LYRICS'):
                        time.sleep(5)
                        screen_small(name, width=520)
                        print('FRAME ' + name + ' attempt=' + str(attempt + 1), flush=True)
                        write_appearance(brutalist=False)
                        break
                    hit = False
                    for node in tree().iter('node'):
                        desc = (node.get('content-desc') or '').strip()
                        if desc in ('Song options', 'Player menu', 'More'):
                            x1, y1, x2, y2 = bounds(node)
                            adb('shell', 'input', 'tap', str((x1 + x2) // 2), str((y1 + y2) // 2))
                            time.sleep(2)
                            break
                    for node in tree().iter('node'):
                        t = ((node.get('text') or '') + ' ' + (node.get('content-desc') or '')).strip()
                        if t == 'Lyrics':
                            x1, y1, x2, y2 = bounds(node)
                            adb('shell', 'input', 'tap', str((x1 + x2) // 2), str((y1 + y2) // 2))
                            hit = True
                            break
                    if not hit:
                        raise AssertionError('no lyrics control on the player')
                    time.sleep(5)
                    screen_small(name, width=520)
                    print('FRAME ' + name + ' attempt=' + str(attempt + 1), flush=True)
                    write_appearance(brutalist=False)
                    break
                wait_label('Home', seconds=60)
                wait_label('Quick picks', seconds=60)
                time.sleep(2)
                if label == '__home__':
                    screen_small(name, width=520)
                    print('FRAME ' + name + ' attempt=' + str(attempt + 1), flush=True)
                    # One swipe down the feed, so the frame shows the shelves themselves and not
                    # only what fits above the fold.
                    w, h = screen_size()
                    adb('shell', 'input', 'swipe', str(w // 2), str(int(h * 0.75)),
                        str(w // 2), str(int(h * 0.35)), '400')
                    time.sleep(3)
                    screen_small(name + '_sections', width=520)
                    print('FRAME ' + name + '_sections attempt=' + str(attempt + 1), flush=True)
                    break
                if label == '__player__':
                    # The app's own player on the fixture tone: the face he asked to have back,
                    # shot in the default look.
                    open_player(SEEKS[0], skin='Oris')
                    time.sleep(2)
                    screen_small(name, width=520)
                    print('FRAME ' + name + ' attempt=' + str(attempt + 1), flush=True)
                    break
                if label == '__design__':
                    # The studio is a row in the player's own menu, which is the route that does
                    # not depend on a long press landing: open the player, open the menu, tap the
                    # row, and shoot whatever is up.
                    open_player(SEEKS[0], skin='Oris')
                    opened = False
                    for node in tree().iter('node'):
                        desc = (node.get('content-desc') or '').strip()
                        if desc in ('Song options', 'Player menu', 'More'):
                            x1, y1, x2, y2 = bounds(node)
                            adb('shell', 'input', 'tap', str((x1 + x2) // 2), str((y1 + y2) // 2))
                            time.sleep(2)
                            opened = True
                            break
                    if not opened:
                        raise AssertionError('no player menu for the design studio')
                    hit = False
                    for node in tree().iter('node'):
                        lab = ((node.get('text') or '') + ' ' + (node.get('content-desc') or '')).strip()
                        if 'Player design' in lab or 'Player style' in lab:
                            x1, y1, x2, y2 = bounds(node)
                            adb('shell', 'input', 'tap', str((x1 + x2) // 2), str((y1 + y2) // 2))
                            hit = True
                            break
                    if not hit:
                        raise AssertionError('no design row in the player menu')
                    time.sleep(4)
                    screen_small(name, width=520)
                    print('FRAME ' + name + ' attempt=' + str(attempt + 1), flush=True)
                    break
                if label == '__looks__':
                    # The looks page in the app's own look: the two pictures, side by side.
                    label = 'Looks'
                if label == 'Lyrics':
                    # The debug tone carries lyric lines of its own (LyricsRepository.fixtures), so
                    # the words page has real text without needing the network the emulator often
                    # loses mid-run.
                    adb('shell', 'am', 'start', '-n', TONE, '--ez', 'fixtures', 'true')
                    wait_label('Local audio playing', seconds=30)
                    adb('shell', 'am', 'start', '-n', MAIN, '-f', '0x04000000')
                    time.sleep(3)
                    spot = None
                    end = time.monotonic() + 25
                    while spot is None and time.monotonic() < end:
                        spot = pill()
                        if spot is None:
                            time.sleep(1)
                    if spot is None:
                        raise AssertionError('no pill for lyrics')
                    adb('shell', 'input', 'tap', str(spot[0]), str(spot[1]))
                    time.sleep(3)
                    # The words page is a row in the player's own menu, which is the one route
                    # that does not depend on a gesture landing on the right pane.
                    opened = False
                    for node in tree().iter('node'):
                        desc = (node.get('content-desc') or '').strip()
                        if desc in ('Song options', 'Player menu', 'More'):
                            x1, y1, x2, y2 = bounds(node)
                            adb('shell', 'input', 'tap', str((x1 + x2) // 2), str((y1 + y2) // 2))
                            time.sleep(2)
                            opened = True
                            break
                    hit = False
                    for node in tree().iter('node'):
                        t = ((node.get('text') or '') + ' ' + (node.get('content-desc') or '')).strip()
                        if t == 'Lyrics':
                            x1, y1, x2, y2 = bounds(node)
                            adb('shell', 'input', 'tap', str((x1 + x2) // 2), str((y1 + y2) // 2))
                            hit = True
                            break
                    if not hit:
                        raise AssertionError('no lyrics control on the player (menu=' + str(opened) + ')')
                    # Two frames: what the tap landed on, and the page once it has settled.
                    screen_small(name + '_tap', width=520)
                    time.sleep(4)
                    screen_small(name, width=520)
                    print('FRAME ' + name + ' attempt=' + str(attempt + 1), flush=True)
                    break
                # Settings is behind the profile badge in the top bar, and the badge carries no
                # label, so tap its corner rather than hunting for a "Settings" node that is not
                # there. Then the list is long: scroll until the section's own row is on screen
                # before tapping it, or the tap lands on whatever happens to sit at those pixels.
                w, h = screen_size()
                adb('shell', 'input', 'tap', str(int(w * 0.91)), str(int(h * 0.055) + 40))
                time.sleep(3)
                # The badge opens the settings screen on the profile page, so the list is not up
                # yet: one back press puts it back without leaving settings.
                def list_up():
                    for node in tree().iter('node'):
                        t = ((node.get('text') or '') + ' ' + (node.get('content-desc') or '')).strip()
                        if t in ('Looks', 'Theme & colors', 'Text & icons', 'Player', 'Lyrics & sing',
                                 'Home & library', 'Tabs & mini player', 'Playback'):
                            return True
                    return False
                if not list_up():
                    went_back = False
                    for node in tree().iter('node'):
                        t = ((node.get('text') or '') + ' ' + (node.get('content-desc') or '')).strip()
                        if t == 'Back':
                            x1, y1, x2, y2 = bounds(node)
                            adb('shell', 'input', 'tap', str((x1 + x2) // 2), str((y1 + y2) // 2))
                            time.sleep(2)
                            went_back = True
                            break
                    if not went_back:
                        adb('shell', 'input', 'keyevent', '4')
                        time.sleep(2)
                # Each screen starts from the top of the list: after a page deep in the list the
                # scroll sits at the bottom, and a row above the fold would never be found.
                for _ in range(5):
                    adb('shell', 'input', 'swipe', str(w // 2), str(int(h * 0.40)),
                        str(w // 2), str(int(h * 0.80)), '200')
                    time.sleep(0.4)
                found = False
                for _ in range(8):
                    for node in tree().iter('node'):
                        t = ((node.get('text') or '') + ' ' + (node.get('content-desc') or '')).strip()
                        if t != label:
                            continue
                        x1, y1, x2, y2 = bounds(node)
                        if y1 <= 0 or y2 >= h - 30:
                            continue
                        adb('shell', 'input', 'tap', str((x1 + x2) // 2), str((y1 + y2) // 2))
                        found = True
                        break
                    if found:
                        break
                    adb('shell', 'input', 'swipe', str(w // 2), str(int(h * 0.72)),
                        str(w // 2), str(int(h * 0.42)), '320')
                    time.sleep(1)
                if not found:
                    raise AssertionError('no ' + label + ' row on the settings list')
                time.sleep(3)
                screen_small(name, width=520)
                print('FRAME ' + name + ' attempt=' + str(attempt + 1), flush=True)
                break
            except AssertionError as error:
                # A face that turns the second look on and then fails must not leave it on: the
                # next face would then be shot in the wrong language, which is how the plain Home
                # frame failed after the player one.
                if label.startswith('__brutalist'):
                    write_appearance(brutalist=False)
                print('RETRY ' + name + ' ' + str(error), flush=True)
                time.sleep(2)
        else:
            write_appearance(brutalist=False)
            print('SKIP ' + name, flush=True)

print('FACE_SET_OK ' + str(len(SKINS)) + ' faces on ' + BUTTONS + ' buttons', flush=True)
