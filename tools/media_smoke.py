"""Playback and permission-free recorder navigation on Nokia5000Preview."""
from smoke import adb, keys, shot
from PIL import Image, ImageChops


def capture(name, sequence='', wait=1.2):
    if sequence:
        keys(*sequence.split())
    im = shot('media-' + name, wait).resize((240, 320), Image.Resampling.NEAREST)
    assert b'org.retro.nokia' in adb('shell', 'dumpsys window | grep mCurrentFocus'), name
    return im


def changed(a, b, rect):
    return ImageChops.difference(a.crop(rect), b.crop(rect)).getbbox() is not None


assert b'Nokia5000Preview' in adb('emu', 'avd', 'name')
adb('shell', 'am force-stop org.retro.nokia; am start -W -n org.retro.nokia/.Home')
capture('standby', wait=6)
capture('menu', 'ENTER', 2)
capture('media', 'KEYCODE_6', 2)
idle = capture('player', 'KEYCODE_3', 2)
assert idle.getpixel((20, 170)) == (82, 85, 82), 'Expected music player'
capture('options', 'F1')
capture('empty', 'DPAD_CENTER')
capture('songs', 'BACK F1 KEYCODE_2')
play = capture('play', 'DPAD_CENTER', 2)
assert changed(idle, play, (108, 267, 132, 287)), 'Playback did not start'
pause = capture('pause', 'DPAD_CENTER')
assert changed(play, pause, (108, 267, 132, 287))
modes = capture('modes', 'F1 KEYCODE_3 F1 KEYCODE_4 F1 KEYCODE_5')
for x in (10, 40, 170):
    assert changed(pause, modes, (x, 261, x+16, 279)), x
playing = capture('resume', 'DPAD_CENTER KEYCODE_6 DPAD_UP')
assert changed(playing, modes, (203, 240, 231, 284))
assert changed(playing, modes, (59, 222, 181, 227))
capture('recorder', 'BACK KEYCODE_5')
capture('rec-options', 'F1')
capture('quality', 'DPAD_DOWN DPAD_CENTER')
entry = capture('radio-entry', 'BACK BACK KEYCODE_4')
# The initial Search automatically prompt only appears before the first choice.
if entry.getpixel((20, 150)) != (123, 125, 123):
    radio = capture('radio', 'BACK')
else:
    radio = capture('radio')
assert radio.getpixel((20, 150)) == (123, 125, 123)
capture('radio-options', 'F1')
capture('frequency', 'KEYCODE_4')
paused = capture('off', 'BACK DPAD_CENTER')
assert changed(radio, paused, (108, 267, 132, 287))
capture('exit', 'BACK')
print('Media keypad checks passed')
