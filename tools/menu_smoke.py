"""Verify menu editing and softkeys on a dedicated, default-layout 480 x 640 AVD."""
from smoke import adb, keys, shot
from PIL import ImageChops

def press(*codes):
    keys(*(f'KEYCODE_{k}' if isinstance(k,int) else k for k in codes))

def frame(name):
    im = shot(name, 1)
    assert im.size == (480,640)
    return im.crop((0,46,480,640))

def same(a,b):
    return not ImageChops.difference(a,b).getbbox()

def start():
    adb('shell','am force-stop org.retro.nokia; am start -W -n org.retro.nokia/.Home; sleep 2')
    press('ENTER')

def move(direction):
    press('MENU','DPAD_DOWN','ENTER','ENTER',direction,'ENTER','BACK')

start()
grid=frame('grid-default')
press('MENU')
opt=frame('options')
assert not same(opt,grid)
press('ENTER')
views=frame('views')
assert not same(views,opt)
press('DPAD_UP','DPAD_UP','ENTER')
listing=frame('menu-list')
assert not same(listing,grid)
press('MENU','ENTER','DPAD_DOWN','ENTER')
plain=frame('menu-plain')
assert not same(plain,listing) and not same(plain,grid)
press('MENU','ENTER','DPAD_DOWN','ENTER')
assert same(frame('grid-return'),grid)
press('MENU','DPAD_DOWN','ENTER','ENTER','DPAD_RIGHT')
frame('organise')
press('BACK','BACK')
assert same(frame('move-cancel'),grid)
move('DPAD_RIGHT')
frame('save-changes')
press('MENU')
assert same(frame('move-discard'),grid)
move('DPAD_RIGHT')
press('ENTER')
# Wait for the changed grid to render and SharedPreferences.apply() to
# finish its background write before deliberately killing the process.
press('DPAD_LEFT')
saved=frame('move-saved')
assert not same(saved,grid)
start()
assert same(frame('move-persisted'),saved)
press('DPAD_RIGHT')
move('DPAD_LEFT')
press('ENTER')
assert same(frame('move-reverted'),grid)
start()
assert same(frame('move-restored'),grid)
press(8,1)
frame('games')
press('BACK',2)
frame('collection')
press('BACK','BACK',5,'DPAD_UP')
frame('gallery-end')
adb('shell','am force-stop org.retro.nokia; am start -W -n org.retro.nokia/.Home; sleep 2')
press('MENU')
goto=frame('goto')
press('MENU','ENTER')
marks=frame('marks')
assert not same(marks,goto)
press('ENTER','BACK','DPAD_UP')
frame('shortcut-added')
press('MENU','ENTER','ENTER','BACK','DPAD_DOWN')
press('BACK','MENU')
assert same(frame('goto-restored'),goto)
assert b'.Home' in adb('shell','dumpsys window | grep mCurrentFocus')
print('Menu editing, persistence and restoration passed')
