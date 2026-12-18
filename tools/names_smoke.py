"""Only on the dedicated emulator with a synthetic phonebook and READ_CONTACTS."""
from smoke import adb, keys, shot
from PIL import Image, ImageChops

assert b'Nokia5000Preview' in adb('emu','avd','name')
assert b'android.permission.READ_CONTACTS: granted=true' in adb(
    'shell','dumpsys','package','org.retro.nokia')


def take(name, *buttons):
    if buttons:
        keys(*buttons)
    return shot('names16-'+name, 2).resize((240, 320), Image.Resampling.NEAREST)


def same(a, b, box):
    return not ImageChops.difference(a,b).crop(box).getbbox()


adb('shell', 'am force-stop org.retro.nokia; am start -W -n org.retro.nokia/.Home; sleep 8')
names = take('names', 'BACK')
assert names.getpixel((197, 50))[2] > 100, 'No selected contact'
take('options', 'F1')
search = take('search', 'ENTER')
assert same(names, search, (0, 48, 224, 88))
assert not same(names, search, (2, 252, 232, 290))
miss = take('miss', 'KEYCODE_9', 'KEYCODE_8', 'KEYCODE_9', 'KEYCODE_8')
assert not same(names, miss, (0, 48, 224, 88))
again = take('restored', 'ENTER')
assert same(names, again, (0, 48, 240, 292))
card = take('card', 'ENTER')
assert card.getpixel((197,74))[0]>150, 'Contact details did not open'
take('number-options','F1')
take('name-row','BACK','DPAD_UP')
options = take('name-options','F1')
assert options.getpixel((197, 125))[2] > 100 and options.getpixel((36, 82))[2] < 130
take('name-view','BACK','ENTER')
take('exit','BACK','BACK','BACK')
print('Names, search, no matches, View all and details passed')
