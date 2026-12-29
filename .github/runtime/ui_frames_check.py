#!/usr/bin/env python3
"""Frames of Library, Search, Settings, a playlist and the vinyl lyrics and queue pages. Evidence only."""
import json
import time
from nav_shots import *
from playback_check import back


def dock_shows(label):
    """Whether the dock's own item is on screen, in this app and not another one."""
    for node in tree().iter('node'):
        if (node.get('package') or '') != PKG:
            continue
        if label in ((node.get('text') or ''), (node.get('content-desc') or '')):
            return True
    return False


def surface(label, shot, extra=None, seconds=2.5):
    """One dock surface, reached the same way every time, and shot.

    Back out only while the dock is not on screen, so the app is never left at its root by a blind
    back, then scroll to the top, wait for the dock's own item, and tap it with the app package
    attached: without the package the tap on Search landed in the system search app.
    """
    # Scroll to the top first: the dock folds away while a list is scrolled, so asking for the dock
    # before scrolling found nothing and the step gave up on a Home that was simply scrolled down.
    for _ in range(4):
        adb('shell', 'input', 'swipe', '540', '700', '540', '1700', '300')
        time.sleep(0.8)
        if dock_shows(label):
            break
        back()
        time.sleep(0.7)
    tap(label, pkg=PKG)
    time.sleep(seconds)
    screen(shot)
    if extra is not None:
        step(shot + '_more', lambda: extra())


def step(name, fn):
    try:
        fn()
    except Exception as err:
        print('UI_STEP_FAILED', name, type(err).__name__, str(err)[:160], flush=True)


def seed():
    now = int(time.time() * 1000)
    songs = [dict(id=i, title=t, artist=a, dur=190 + 17 * n, alb='Frame album %d' % (n // 2 + 1), at=now - n * 40_000_000, **({'thumb': th} if th else {})) for n, (i, t, a, th) in enumerate(SEED)]
    esc = lambda o: json.dumps(o).replace('&', '&amp;').replace('"', '&quot;')
    plist = [dict(id='pl-1', name='Frame mix', songs=songs[:5])]
    counts = {s['id']: 6 - n for n, s in enumerate(songs)}
    head = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map>"
    put('oris-library', head + f'<string name="liked">{esc(songs)}</string><string name="history">{esc(songs)}</string>'
        f'<string name="playlog">{esc(songs)}</string><string name="counts">{esc(counts)}</string>'
        f'<string name="playlists">{esc(plist)}</string></map>')


adb('wait-for-device')
adb('shell', 'input', 'keyevent', '82')
import glob
adb('install', '-r', glob.glob('app/build/outputs/apk/foss/debug/*.apk')[0])
prefs('Dark', 0)
head = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map>"
put('player_look', head + '<string name="background_style">Gradient</string><string name="skin">Label</string></map>')
import subprocess as _sp
_sp.run(['adb', 'shell', 'pm', 'grant', PKG, 'android.permission.READ_MEDIA_AUDIO'], capture_output=True)
_sp.run(['adb', 'shell', 'pm', 'grant', PKG, 'android.permission.READ_EXTERNAL_STORAGE'], capture_output=True)
adb('shell', 'am', 'force-stop', PKG)
seed()
adb('shell', 'am', 'start', '-n', MAIN)
wait_label('Home', seconds=60)
time.sleep(3)
# Home itself: the surface the moods and genres sit on, shot before anything is tapped, so the
# tiles are judged on the page they actually land on.
screen('ui_home')
time.sleep(1)
adb('shell', 'input', 'swipe', '540', '1700', '540', '900', '320')
time.sleep(1.5)
screen('ui_home_scrolled')


def library():
    surface('Library', 'ui_library_liked')
    tap('Playlists 1', pkg=PKG)
    time.sleep(1.5)
    screen('ui_library_playlists')
    step('lib_local', lambda: (tap('Local files', pkg=PKG), time.sleep(1.5), screen('ui_local_files'), back(), time.sleep(1)))
    tap('Frame mix', pkg=PKG)
    time.sleep(1.5)
    screen('ui_playlist_open')
    back()
    for label, shot in (('Songs 6', 'ui_lib_songs'), ('Albums 3', 'ui_lib_albums'), ('Artists 5', 'ui_lib_artists'), ('History 6', 'ui_lib_history')):
        if label == 'History 6': adb('shell', 'input', 'swipe', '950', '300', '150', '300', '300'); time.sleep(0.8)
        step(shot, lambda label=label, shot=shot: (tap(label), time.sleep(1.5), screen(shot)))
    step('lib_grid', lambda: (tap('Albums 3', pkg=PKG), time.sleep(1), tap('Show as grid', pkg=PKG), time.sleep(1.5), screen('ui_lib_albums_grid')))
    # The album page itself: the surface after the library, shot from the library's own albums list.
    step('lib_album', lambda: (tap('Albums 3', pkg=PKG), time.sleep(1.2), tap('Frame album 1', pkg=PKG),
                               time.sleep(2.5), screen('ui_album'), back(), time.sleep(1)))


def search():
    def type_and_shoot():
        adb('shell', 'input', 'text', 'slow')
        time.sleep(1.8)
        screen('ui_search_typing')

    surface('Search', 'ui_search', extra=type_and_shoot)


def settings():
    tap('Library', pkg=PKG)
    time.sleep(1)
    tap('Settings', bottom=False, pkg=PKG)
    wait_label('Appearance', pkg=PKG)
    time.sleep(1)
    screen('ui_settings_home')
    tap('Player', pkg=PKG)
    time.sleep(1.5)
    screen('ui_settings_player')
    for _ in range(3):
        adb('shell', 'input', 'swipe', '540', '1800', '540', '700', '300')
        time.sleep(0.4)
    tap('Vinyl record', pkg=PKG)
    time.sleep(1)
    for _ in range(2):
        adb('shell', 'input', 'swipe', '540', '1800', '540', '700', '300')
        time.sleep(0.4)
    screen('ui_settings_vinyl_rows')


def replay():
    tap('Library', pkg=PKG)
    time.sleep(1.5)
    adb('shell', 'input', 'swipe', '150', '300', '950', '300', '300')
    time.sleep(0.8)
    tap('Playlists 1', pkg=PKG)
    time.sleep(1.5)
    tap('Replay')
    time.sleep(2)
    screen('ui_replay')
    back()
    time.sleep(1)


def queue_screen():
    tap('Library', pkg=PKG)
    time.sleep(1.5)
    tap('Queue', pkg=PKG)
    time.sleep(2)
    screen('ui_queue')


def home_scroll():
    adb('shell', 'input', 'swipe', '540', '1600', '540', '700', '350')
    time.sleep(0.3)
    screen('ui_home_scroll_mid')
    time.sleep(1.5)
    screen('ui_home_scrolled')
# The surfaces in this pass, and nothing else: Home, the library and its album page, and search.
# The other shots (settings, queue, replay, the player faces) come back with their own pass; a long
# script that trips on a surface nobody is working on costs every frame in the run.
step('home_scroll', home_scroll)
step('library', library)
step('search', search)
adb('shell', 'am', 'force-stop', PKG)
put('player_look', head + '<string name="background_style">Gradient</string><string name="skin">Oris</string></map>')
seed()


def player():
    launch_fixtures()
    tap_mini_player('Runtime local tone')
    time.sleep(5)
    step('player_tray', lambda: (tap('More', pkg=PKG), time.sleep(1.5), screen('ui_player_tray'), back(), time.sleep(1)))
    step('queue_sheet_oris', lambda: (tap('More', pkg=PKG), time.sleep(1.5), tap('Queue', pkg=PKG), time.sleep(2), screen('ui_queue_sheet_oris'), back(), time.sleep(1)))
    adb('shell', 'am', 'force-stop', PKG)
    put('player_look', head + '<string name="background_style">Gradient</string><string name="skin">Label</string></map>')
    seed()
    launch_fixtures()
    tap_mini_player('Runtime local tone')
    time.sleep(5)
    screen('ui_vinyl')
    adb('shell', 'input', 'swipe', '540', '1100', '540', '300', '250')
    time.sleep(2.5)
    screen('ui_swipe_one')
    adb('shell', 'input', 'swipe', '540', '1100', '540', '300', '250')
    time.sleep(2.5)
    screen('ui_lyrics_page')
    adb('shell', 'input', 'swipe', '540', '1100', '540', '300', '250')
    time.sleep(2.5)
    screen('ui_queue_page')
    back()
    time.sleep(1)
    tap('More', pkg=PKG)
    time.sleep(1.5)
    tap('Queue', pkg=PKG)
    time.sleep(2)
    screen('ui_queue_sheet_label')
    back()
    time.sleep(1)
    adb('shell', 'am', 'force-stop', PKG)
    put('player_look', head + '<string name="background_style">Gradient</string><string name="skin">Poster</string></map>')
    seed()
    launch_fixtures()
    tap_mini_player('Runtime local tone')
    time.sleep(5)
    tap('More', pkg=PKG)
    time.sleep(1.5)
    tap('Queue', pkg=PKG)
    time.sleep(2)
    screen('ui_queue_sheet_poster')
    back()
    time.sleep(1)


# step('player', player)  # the faces have their own check; see face_preview_check.py
adb('shell', 'am', 'force-stop', PKG)
print('UI_FRAMES_DONE', flush=True)
