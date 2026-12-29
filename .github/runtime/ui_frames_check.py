#!/usr/bin/env python3
"""Frames of Library, Search, Settings, a playlist and the vinyl lyrics and queue pages. Evidence only."""
import json
import time
from nav_shots import *
from playback_check import back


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
    tap('Library')
    time.sleep(2)
    screen('ui_library_liked')
    tap('Playlists 1')
    time.sleep(1.5)
    screen('ui_library_playlists')
    step('lib_local', lambda: (tap('Local files'), time.sleep(1.5), screen('ui_local_files'), back(), time.sleep(1)))
    tap('Frame mix')
    time.sleep(1.5)
    screen('ui_playlist_open')
    back()
    for label, shot in (('Songs 6', 'ui_lib_songs'), ('Albums 3', 'ui_lib_albums'), ('Artists 5', 'ui_lib_artists'), ('History 6', 'ui_lib_history')):
        if label == 'History 6': adb('shell', 'input', 'swipe', '950', '300', '150', '300', '300'); time.sleep(0.8)
        step(shot, lambda label=label, shot=shot: (tap(label), time.sleep(1.5), screen(shot)))
    step('lib_grid', lambda: (tap('Albums 3'), time.sleep(1), tap('Show as grid'), time.sleep(1.5), screen('ui_lib_albums_grid')))


def search():
    # The library steps can leave the app on a sub-screen with the dock hidden, which made the tap
    # on the dock's Search icon wait until the step gave up and no frame was taken. Come back to the
    # root first, then tap.
    for _ in range(3):
        back()
        time.sleep(0.6)
    adb('shell', 'input', 'swipe', '540', '700', '540', '1700', '300')
    time.sleep(1)
    # The dock's Search icon must be the app's own: without the package the tap landed on the
    # system search app, which is a Google field on a white page and not this surface at all.
    tap('Search', pkg=PKG)
    time.sleep(2.5)
    screen('ui_search')
    adb('shell', 'input', 'text', 'slow')
    time.sleep(1.5)
    screen('ui_search_typing')


def settings():
    tap('Library')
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
    tap('Library')
    time.sleep(1.5)
    adb('shell', 'input', 'swipe', '150', '300', '950', '300', '300')
    time.sleep(0.8)
    tap('Playlists 1')
    time.sleep(1.5)
    tap('Replay')
    time.sleep(2)
    screen('ui_replay')
    back()
    time.sleep(1)


def queue_screen():
    tap('Library')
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
step('home_scroll', home_scroll)
step('library', library)
step('search', search)
step('replay', replay)
step('queue', queue_screen)
step('settings', settings)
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


step('player', player)
adb('shell', 'am', 'force-stop', PKG)
print('UI_FRAMES_DONE', flush=True)
