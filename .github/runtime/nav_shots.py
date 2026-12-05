#!/usr/bin/env python3
"""Home, Search and Library composition, and the player open and close at two animation speeds."""
import os
import subprocess
import time
from playback_check import adb, wait_label, screen, tap, PKG, emit_image, ensure_ffmpeg, tap_mini_player

MAIN = PKG + '/com.orismusic.client.MainActivity'
TONE = PKG + '/com.orismusic.client.debug.LocalPlaybackCheckActivity'
OUT = 'runtime-evidence'


def wait_feed(seconds=60, attempts=3):
    for attempt in range(attempts):
        if attempt:
            launch_home()
        end = time.monotonic() + seconds
        while time.monotonic() < end:
            for label in ('Quick picks', 'Continue listening', 'Picked for you'):
                try:
                    return wait_label(label, seconds=3)
                except AssertionError:
                    pass
    screen('nav_nofeed')
    raise AssertionError('Home feed never showed')


def put(name, xml):
    subprocess.run(['adb', 'shell', f"run-as {PKG} sh -c 'mkdir -p shared_prefs && cat > shared_prefs/{name}.xml'"],
                   input=xml.encode(), check=True)


def prefs(theme, mode, hide=True):
    head = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map>"
    put('appearance', head + f'<string name="theme">{theme}</string></map>')
    put('navigation', head + f'<int name="glass_debug" value="{mode}" /><boolean name="hide_on_scroll" value="{"true" if hide else "false"}" /></map>')


def launch_home(attempts=3):
    # emulator graphics crashes can kill the app at launch; retry the launch
    for attempt in range(attempts):
        adb('shell', 'am', 'force-stop', PKG)
        adb('shell', 'am', 'start', '-n', MAIN)
        try:
            return wait_label('Home', seconds=45)
        except AssertionError:
            if attempt == attempts - 1:
                raise

def launch_playing():
    launch_home()
    wait_feed()
    adb('shell', 'am', 'start', '-n', TONE)
    wait_label('Local audio playing', seconds=30)
    adb('shell', 'am', 'start', '-n', MAIN, '-f', '0x04000000')
    time.sleep(4)


def movie(name, src):
    if not ensure_ffmpeg():
        print('MOVIE SKIPPED ' + name, flush=True)
        return
    small = f'{OUT}/{name}_small.mp4'
    subprocess.run(['ffmpeg', '-y', '-v', 'error', '-i', src, '-vf', 'scale=360:-2,fps=12', '-c:v', 'libx264',
                    '-crf', '33', '-preset', 'veryfast', '-an', '-pix_fmt', 'yuv420p', small], check=True)
    print('MOVIE ' + name + ' bytes=' + str(os.path.getsize(small)), flush=True)
    emit_image(name, open(small, 'rb').read())


def mpref(speed, feel, swipes):
    head = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map>"
    put('motion', head + f'<string name="speed">{speed}</string><string name="player_feel">{feel}</string>'
        f'<boolean name="mini_gestures" value="{"true" if swipes else "false"}" /></map>')


SEED = [
    ('lib-1', 'All I Want for Christmas Is You', 'Mariah Carey', 'https://i.ytimg.com/vi/aAkMkVFwAoo/hqdefault.jpg'),
    ('lib-2', 'Last Christmas', 'Wham!', 'https://i.ytimg.com/vi/E8gmARGvPlI/hqdefault.jpg'),
    ('lib-3', 'Snowman', 'Sia', None),
    ('lib-4', 'Christmas (Baby Please Come Home)', 'Mariah Carey', 'https://i.ytimg.com/vi/E8gmARGvPlI/hqdefault.jpg'),
    ('lib-5', 'Rockin Around The Christmas Tree', 'Brenda Lee', None),
    ('lib-6', 'Jingle Bell Rock', 'Bobby Helms', None),
]


def navlog(tag):
    import re
    out = subprocess.run(['adb', 'logcat', '-d', '-s', 'NAV_DRAG:I', 'NAV_ART:I'], capture_output=True, text=True).stdout
    for line in out.splitlines()[-14:]:
        if 'NAV_' in line:
            print(f'NAVLOG {tag} ' + re.sub(r'https?://\S+', '[url]', line.split(': ', 1)[-1])[:160], flush=True)
    err = subprocess.run(['adb', 'logcat', '-d', '-t', '1500'], capture_output=True, text=True).stdout
    hits = [re.sub(r'https?://\S+', '[url]', l)[-200:] for l in err.splitlines() if re.search(r'PlaybackException|errorCode|ERROR_CODE|HttpDataSource|InvalidResponseCode|OrisDiag|StreamResolve|Cannot resolve|YTPlayerUtils|Direct client|Extraction failed', l)]
    for l in hits[-24:]:
        print(f'NAVERR {tag} {l}', flush=True)


def seed_library():
    import json
    rows = [dict(id=i, title=t, artist=a, **({'thumb': th} if th else {})) for i, t, a, th in SEED]
    body = json.dumps(json.dumps(rows)).strip('"').replace('\\"', '&quot;')
    counts = '{&quot;lib-1&quot;:3,&quot;lib-2&quot;:1}'
    head = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map>"
    put('oris-library', head + f'<string name="liked">{body}</string><string name="history">{body}</string><string name="counts">{counts}</string></map>')


def seed_mixes():
    """A ready-made day's mixes in oris-mixes.xml, so Home shows the shelf without a build."""
    import json, datetime
    day = datetime.datetime.now().strftime('%Y-%m-%d')
    thumbs = [th for _, _, _, th in SEED if th]
    def songs(n):
        out = []
        for i in range(n):
            r = SEED[i % len(SEED)]
            out.append(dict(id='mix-%d' % i, title=r[1], artist=r[2], thumbnail=(thumbs[i % len(thumbs)] if thumbs else '')))
        return out
    mixes = [dict(id='mix-%d' % m, title='Daily mix %d' % (m + 1), songs=songs(10)) for m in range(3)]
    def esc(o):
        return json.dumps(json.dumps(o)).strip('"').replace('\\"', '&quot;')
    head = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map>"
    put('oris-mixes', head + '<string name="day">%s</string><string name="mixes">%s</string><string name="served">{}</string></map>' % (day, esc(mixes)))


def find_text(label):
    from playback_check import tree
    for n in tree().iter('node'):
        if n.get('text') == label or n.get('content-desc') == label:
            import re
            return list(map(int, re.findall(r'\d+', n.get('bounds'))))
    return None


def shots(theme, tag):
    prefs(theme, 0)
    adb('shell', 'am', 'force-stop', PKG)
    seed_library()
    seed_mixes()
    launch_playing()
    try:
        wait_label('Made for you', seconds=20)
    except AssertionError:
        print('MIXES MISS: shelf never showed', flush=True)
    screen(f'nav_h_{tag}_top')
    adb('shell', 'input', 'swipe', '540', '1500', '540', '1250', '1500')
    time.sleep(2)
    screen(f'nav_h_{tag}_scroll1')
    box = None
    for _ in range(8):
        box = find_text('Community playlists')
        if box:
            break
        adb('shell', 'input', 'swipe', '540', '1700', '540', '900', '700')
        time.sleep(2)
    print(f'NAV_COMMUNITY {tag} header={box}', flush=True)
    screen(f'nav_c_{tag}_shelf')
    if box:
        adb('shell', 'input', 'tap', '300', str(box[3] + 260))
        time.sleep(7)
        screen(f'nav_c_{tag}_open')
        adb('shell', 'input', 'keyevent', '4')
        time.sleep(2)
    for _ in range(14):
        adb('shell', 'input', 'swipe', '540', '1900', '540', '700', '350')
        time.sleep(0.7)
    time.sleep(1.5)
    screen(f'nav_h_{tag}_end')
    adb('shell', 'input', 'swipe', '540', '900', '540', '1300', '350')
    time.sleep(2)
    screen(f'nav_h_{tag}_endnav')
    for _ in range(4):
        adb('shell', 'input', 'swipe', '540', '1500', '540', '700', '350')
        time.sleep(1.4)
        adb('shell', 'input', 'swipe', '540', '900', '540', '1300', '350')
        time.sleep(1.4)
    screen(f'nav_h_{tag}_cycles')
    crashcheck(tag)


def crashcheck(tag):
    out = subprocess.run(['adb', 'logcat', '-d', '-t', '4000'], capture_output=True, text=True).stdout
    n = sum(1 for l in out.splitlines() if 'FATAL EXCEPTION' in l or 'Padding must be non-negative' in l)
    print(f'NAV_FATAL {tag} count={n}', flush=True)


def endshown(theme, tag):
    prefs(theme, 0, hide=False)
    adb('shell', 'am', 'force-stop', PKG)
    seed_library()
    launch_playing()
    for _ in range(16):
        adb('shell', 'input', 'swipe', '540', '1900', '540', '700', '350')
        time.sleep(0.7)
    time.sleep(1.5)
    screen(f'nav_s_{tag}_end')
    crashcheck(tag)


def cold(theme, tag):
    prefs(theme, 0)
    adb('shell', 'am', 'force-stop', PKG)
    put('oris-library', "<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map></map>")
    launch_playing()
    box = None
    for _ in range(8):
        box = find_text('Community playlists')
        if box:
            break
        adb('shell', 'input', 'swipe', '540', '1700', '540', '900', '700')
        time.sleep(2)
    print(f'NAV_COMMUNITY {tag} header={box}', flush=True)
    screen(f'nav_c_{tag}_shelf')


def banner_labels(tag):
    from playback_check import tree
    seen = []
    for i in range(7):
        adb('shell', 'input', 'swipe', '200', '700', '900', '700', '250')
        time.sleep(0.5)
    for i in range(7):
        labels = [n.get('text') for n in tree().iter('node') if (n.get('text') or '').startswith(('On repeat', 'Because you listen to', 'Picked for you', 'Continue listening'))]
        print(f'NAV_BANNER {tag} step={i} labels={labels[:2]}', flush=True)
        adb('shell', 'input', 'swipe', '900', '700', '200', '700', '250')
        time.sleep(0.6)
    for i in range(7):
        adb('shell', 'input', 'swipe', '200', '700', '900', '700', '250')
        time.sleep(0.5)


def banner(theme, tag, seeded):
    prefs(theme, 0)
    adb('shell', 'am', 'force-stop', PKG)
    if seeded:
        seed_library()
    else:
        put('oris-library', "<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map></map>")
    launch_playing()
    time.sleep(1)
    name = f'rec_{tag}.mp4'
    proc = subprocess.Popen(['adb', 'shell', 'screenrecord', '--time-limit', '22', '--size', '540x1170', '/sdcard/' + name],
                            stdout=subprocess.PIPE, stderr=subprocess.PIPE)
    time.sleep(2)
    banner_labels(tag)
    screen(f'nav_b_{tag}_p1')
    for i in range(3):
        adb('shell', 'input', 'swipe', '900', '700', '200', '700', '350')
        time.sleep(3)
        if i < 2:
            screen(f'nav_b_{tag}_p{i + 2}')
    screen(f'nav_b_{tag}_p4')
    box = None
    for _ in range(4):
        box = find_text('Play something random')
        if box:
            break
        time.sleep(1)
    if not box:
        size = adb('shell', 'wm', 'size').decode().split()[-1].split('x')
        box = [300, int(int(size[1]) * 0.40), 600, int(int(size[1]) * 0.42)]
    print(f'NAV_RANDOM {tag} button={box}', flush=True)
    if box:
        adb('shell', 'input', 'tap', str((box[0] + box[2]) // 2), str((box[1] + box[3]) // 2))
        time.sleep(5)
        screen(f'nav_b_{tag}_random')
        print(f'NAV_RANDOM_AFTER {tag} player_open={bool(find_text("Close player") or find_text("More controls and queue"))} mini_tone={bool(find_text("Runtime local tone"))}', flush=True)
        navlog(tag)
    try:
        proc.wait(timeout=30)
    except subprocess.TimeoutExpired:
        proc.kill()
    os.makedirs(OUT, exist_ok=True)
    subprocess.run(['adb', 'pull', '/sdcard/' + name, f'{OUT}/{name}'], check=True)
    movie(f'nav_rec_{tag}', f'{OUT}/{name}')


def collapse(theme, tag):
    prefs(theme, 0)
    adb('shell', 'am', 'force-stop', PKG)
    seed_library()
    launch_playing()
    name = f'rec_{tag}.mp4'
    proc = subprocess.Popen(['adb', 'shell', 'screenrecord', '--time-limit', '24', '--size', '540x1170', '/sdcard/' + name],
                            stdout=subprocess.PIPE, stderr=subprocess.PIPE)
    time.sleep(2)
    tap_mini_player('Runtime local tone')
    time.sleep(3)
    screen(f'nav_p_{tag}_open')
    adb('shell', 'input', 'swipe', '540', '500', '540', '1700', '500')
    time.sleep(3)
    screen(f'nav_p_{tag}_landed')
    adb('shell', 'input', 'swipe', '540', '1700', '540', '700', '400')
    time.sleep(2.5)
    screen(f'nav_p_{tag}_navhidden')
    adb('shell', 'input', 'swipe', '540', '800', '540', '1700', '400')
    time.sleep(3)
    screen(f'nav_p_{tag}_navback')
    navlog(tag)
    try:
        proc.wait(timeout=30)
    except subprocess.TimeoutExpired:
        proc.kill()
    subprocess.run(['adb', 'pull', '/sdcard/' + name, f'{OUT}/{name}'], check=True)
    movie(f'nav_rec_{tag}', f'{OUT}/{name}')


def launch_fixtures(*extra):
    adb('shell', 'am', 'force-stop', PKG)
    adb('shell', 'am', 'start', '-n', MAIN)
    wait_label('Home', seconds=60)
    wait_feed()
    adb('shell', 'am', 'start', '-n', TONE, '--ez', 'fixtures', 'true', *extra)
    wait_label('Local audio playing', seconds=30)
    adb('shell', 'am', 'start', '-n', MAIN, '-f', '0x04000000')
    time.sleep(4)


def player_ref(theme, tag):
    """The player layout, then lyrics on and a real skip through a 13-track queue, then the panel."""
    prefs(theme, 0)
    launch_fixtures()
    name = f'rec_{tag}.mp4'
    proc = subprocess.Popen(['adb', 'shell', 'screenrecord', '--time-limit', '60', '--size', '540x1170', '/sdcard/' + name],
                            stdout=subprocess.PIPE, stderr=subprocess.PIPE)
    time.sleep(2)
    tap_mini_player('Runtime local tone')
    time.sleep(3.5)
    screen(f'nav_pl_{tag}_open')
    tap('Lyrics')
    time.sleep(2.5)
    screen(f'nav_pl_{tag}_lyrics')
    pz = find_text('Pause')
    print(f'NAV_LYR_PAUSE {pz}', flush=True)
    if pz:
        adb('shell', 'input', 'tap', str((pz[0] + pz[2]) // 2), str((pz[1] + pz[3]) // 2))
        time.sleep(1.2)
    screen(f'nav_pl_{tag}_l0')
    nb, pb = find_text('Next'), find_text('Previous')
    print(f'NAV_LYR_BTNS next={nb} prev={pb}', flush=True)
    def lpoke(b):
        adb('shell', 'input', 'tap', str((b[0] + b[2]) // 2), str((b[1] + b[3]) // 2))
    if nb and pb:
        lpoke(nb)
        time.sleep(1.5)
        screen(f'nav_pl_{tag}_l1')
        lpoke(nb)
        time.sleep(1.5)
        screen(f'nav_pl_{tag}_l3')
        lpoke(pb)
        time.sleep(0.5)
        screen(f'nav_pl_{tag}_l2')
        lpoke(pb)
        time.sleep(1.0)
    screen(f'nav_pl_{tag}_back')
    tap('Close lyrics')
    time.sleep(2)
    screen(f'nav_pl_{tag}_closed')
    nxt, prv = find_text('Next'), find_text('Previous')
    print(f'NAV_RAPID next={nxt} prev={prv}', flush=True)
    if nxt and prv:
        def poke(b):
            adb('shell', 'input', 'tap', str((b[0] + b[2]) // 2), str((b[1] + b[3]) // 2))
        poke(nxt)
        time.sleep(0.25)
        screen(f'nav_pl_{tag}_rapidA')
        poke(nxt)
        time.sleep(0.25)
        poke(nxt)
        time.sleep(0.6)
        screen(f'nav_pl_{tag}_rapidB')
        poke(prv)
        time.sleep(0.3)
        poke(prv)
        time.sleep(1.8)
        screen(f'nav_pl_{tag}_rapidC')
    tap('More controls and queue')
    time.sleep(2.5)
    screen(f'nav_pl_{tag}_panel')
    adb('shell', 'input', 'keyevent', '4')
    time.sleep(1.5)
    try:
        proc.wait(timeout=65)
    except subprocess.TimeoutExpired:
        proc.kill()
    subprocess.run(['adb', 'pull', '/sdcard/' + name, f'{OUT}/{name}'], check=True)
    movie(f'nav_rec_{tag}', f'{OUT}/{name}')


def player_real(theme, tag):
    """A real feed song's cover in the player: play the hero, then open the player."""
    prefs(theme, 0)
    adb('shell', 'am', 'force-stop', PKG)
    seed_library()
    launch_playing()
    try:
        tap('Play', bottom=False)
    except Exception:
        adb('shell', 'input', 'tap', '216', '850')
    time.sleep(12)
    screen(f'nav_pr_{tag}_home')
    adb('shell', 'input', 'tap', '480', '1990')
    time.sleep(4)
    screen(f'nav_pr_{tag}_open')
    navlog(tag)


def settings_pages(theme, tag):
    prefs(theme, 0)
    adb('shell', 'am', 'force-stop', PKG)
    seed_library()
    launch_playing()
    tap('Library')
    time.sleep(2.5)
    tap('Settings')
    time.sleep(2.5)
    screen(f'nav_set_{tag}_root')
    for label, name in [('Looks', 'looks'), ('Theme & colors', 'theme'), ('Home & library', 'home')]:
        tap(label, bottom=False)
        time.sleep(2.2)
        screen(f'nav_set_{tag}_{name}')
        adb('shell', 'input', 'keyevent', '4')
        time.sleep(1.5)
    adb('shell', 'input', 'swipe', '540', '1500', '540', '600', '600')
    time.sleep(1.5)
    screen(f'nav_set_{tag}_root_mid')
    for label, name in [('Sound & quality', 'sound'), ('Recommendations & history', 'recs')]:
        tap(label, bottom=False)
        time.sleep(2.2)
        screen(f'nav_set_{tag}_{name}')
        adb('shell', 'input', 'keyevent', '4')
        time.sleep(1.5)
        adb('shell', 'input', 'swipe', '540', '1500', '540', '600', '600')
        time.sleep(1.2)
    adb('shell', 'input', 'swipe', '540', '1500', '540', '600', '600')
    time.sleep(1.5)
    screen(f'nav_set_{tag}_root_bottom')
    for label, name in [('Accounts & sharing', 'accounts'), ('Backup & about', 'about')]:
        tap(label, bottom=False)
        time.sleep(2.2)
        screen(f'nav_set_{tag}_{name}')
        adb('shell', 'input', 'keyevent', '4')
        time.sleep(1.5)
    adb('shell', 'am', 'force-stop', PKG)
    adb('shell', 'am', 'start', '-n', MAIN)
    wait_label('Home', seconds=60)
    tap('Library')
    time.sleep(2.5)
    tap('Settings')
    time.sleep(2.5)
    tap('Player', bottom=False)
    time.sleep(2.5)
    screen(f'nav_set_{tag}_player_top')
    tap('Play glyph', bottom=False)
    time.sleep(1)
    screen(f'nav_set_{tag}_glyph_picker')
    tap('Sharp')
    time.sleep(1.2)
    screen(f'nav_set_{tag}_glyph_sharp')
    tap('Play glyph', bottom=False)
    time.sleep(1)
    tap('Outline')
    time.sleep(1.2)
    screen(f'nav_set_{tag}_glyph_outline')
    tap('Seek bar', bottom=False)
    time.sleep(1)
    screen(f'nav_set_{tag}_seek_picker')
    adb('shell', 'input', 'keyevent', '4')
    time.sleep(1)
    tap_preview = find_text('Preview play')
    if tap_preview:
        adb('shell', 'input', 'tap', str((tap_preview[0] + tap_preview[2]) // 2), str((tap_preview[1] + tap_preview[3]) // 2))
        time.sleep(1)
        screen(f'nav_set_{tag}_glyph_outline_pause')
    adb('shell', 'am', 'force-stop', PKG)
    adb('shell', 'am', 'start', '-n', MAIN)
    wait_label('Home', seconds=60)
    tap('Library')
    time.sleep(2.5)
    tap('Settings')
    time.sleep(2.5)
    tap('Player', bottom=False)
    time.sleep(2.5)
    screen(f'nav_set_{tag}_glyph_persist')
    adb('shell', 'input', 'swipe', '540', '1700', '540', '800', '500')
    time.sleep(1.5)
    screen(f'nav_set_{tag}_player_mid')
    box = find_text('Gestures and playback display')
    print(f'NAV_SETTINGS {tag} fold={box}', flush=True)

def glyph_player(theme, tag, glyph):
    prefs(theme, 0)
    put('player_look', "<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map>"
        f'<string name="play_glyph">{glyph}</string></map>')
    launch_fixtures()
    tap_mini_player('Runtime local tone')
    time.sleep(3.5)
    screen(f'nav_gl_{tag}_playing')
    tap('Pause')
    time.sleep(1.2)
    screen(f'nav_gl_{tag}_paused')


def focus():
    try:
        return open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'focus.txt')).read().split()
    except OSError:
        return []


ONLY = focus()


def want(name):
    return not ONLY or name in ONLY


if want('lyrics'):
    player_ref('Dark', 'pl')
if want('real'):
    player_real('Dark', 'real')
if want('banner'):
    banner('Dark', 'warm', True)
if want('collapse'):
    collapse('Dark', 'coll')
if want('banner_cold'):
    banner('Dark', 'cold2', False)
if want('settings'):
    settings_pages('Dark', 'dark')
if want('glyph'):
    glyph_player('Dark', 'sharp', 'Sharp')
    glyph_player('Dark', 'outline', 'Outlined')
    glyph_player('Dark', 'rounded', 'Rounded')
if want('home'):
    shots('Light', 'light')
    shots('Dark', 'dark')
    endshown('Dark', 'dark')
    endshown('Light', 'light')
    cold('Dark', 'cold')
