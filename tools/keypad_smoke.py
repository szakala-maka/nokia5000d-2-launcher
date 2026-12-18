"""Exercise the launcher with hardware-key events on an isolated test AVD."""
from smoke import adb, keys, shot
from PIL import ImageChops

def body(image):
    w,h=image.size
    # Standby clock digits extend down to the 33rd LCD row. Ignore the
    # live indicators when comparing screens across a minute boundary.
    return image.crop((0,round(w*33/240),w,h))

def same(a,b):
    return not ImageChops.difference(body(a),body(b)).getbbox()

def same_editor(a,b):
    # The inline caret blinks. Permit only a single 1 x 27 LCD pixel caret
    # inside the first text line. All other content below the clock must match.
    w=a.width
    box=ImageChops.difference(body(a),body(b)).getbbox()
    if not box:
        return True
    left,top,right,bottom=box
    scale=w/240
    return (right-left==round(scale) and bottom-top==round(27*scale)
            and round(6*scale)<=left<round(40*scale) and top==round((157-33)*scale))

def press(*codes):
    keys(*(f'KEYCODE_{k}' if isinstance(k,int) else k for k in codes))

adb('shell','am force-stop org.retro.nokia; am start -W -n org.retro.nokia/.Home')
idle=shot('key-idle',5)
adb('shell','input tap 120 195; input swipe 180 400 180 30 180')
assert same(idle,shot('key-untouched')), 'unexpected touch navigation'
press('MENU')
go=shot('key-go')
assert not same(idle,go)
press('BACK','ENTER',4,1)
profiles=shot('key-profiles')
press('BACK')
assert not same(idle,shot('key-settings')), 'Profiles Back should show Settings'
press('BACK','BACK')
assert same(idle,shot('key-exit')), 'Menu Exit should return to standby'
press('NUMPAD_1',2,3)
number=shot('key-number')
press('DPAD_LEFT','BACK',2,'DPAD_RIGHT')
assert same(number,shot('key-cursor')), 'Clear and insert at cursor failed'
adb('shell','input keyevent --longpress BACK')
empty=shot('key-clear')
assert not same(number,empty) and not same(empty,idle)
press('BACK')
assert same(idle,shot('key-return')), 'Back from empty dialler failed'
press('DPAD_LEFT','DPAD_DOWN')
editor=shot('key-empty')
press(4,4,'DPAD_RIGHT',4,4,4)
typed=shot('key-hi',1.3)
assert not same(editor,typed)
press('STAR')
symbols=shot('key-symbols')
assert not same(typed,symbols)
press('DPAD_RIGHT','ENTER','BACK')
assert same_editor(typed,shot('key-deleted')), 'Symbol insert and Clear failed'
press('DPAD_UP','DPAD_DOWN')
assert same_editor(typed,shot('key-restored')), 'Switching fields changed editor text'
press('BACK','BACK')
# Exit changes to Close after typing in the guest. Compare the cleared fields.
erased=shot('key-erased')
def fields(pic):
    return pic.crop((0,0,pic.width,round(292*pic.width/240)))
assert same_editor(fields(editor),fields(erased))
press('BACK','ENTER',7,2)
shot('key-calendar')
press('BACK',1)
shot('key-alarm')
press('BACK',6)
shot('key-countdown')
press('BACK','BACK',5,6,1,1)
shot('key-player',2)
press('BACK','BACK','BACK','BACK',8,2,2)
shot('key-converter',4)
press('ENTER',1,1,3,2)
shot('key-conversion')
assert b'.Home' in adb('shell','dumpsys window | grep mCurrentFocus')
print('Keypad regressions passed. Inspect app panels in build/screens.')
