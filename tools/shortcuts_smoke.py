"""Default keypad and settings on the isolated 480x640 AVD. Restore changes."""
from smoke import adb, keys, shot
from PIL import Image, ImageChops
import time

assert b'Nokia5000Preview' in adb('emu','avd','name')

def press(*codes):
    keys(*(f'KEYCODE_{k}' if isinstance(k,int) else k for k in codes))

def capture(name, delay=1):
    image=shot('keys15-'+name,delay).resize((240,320),Image.Resampling.NEAREST)
    assert b'org.retro.nokia.Home' in adb('shell','dumpsys window | grep mCurrentFocus'),name
    return image

def same(a,b):
    return not ImageChops.difference(a,b).crop((0,43,240,320)).getbbox()

def restart():
    adb('shell','am force-stop org.retro.nokia; am start -W -n org.retro.nokia/.Home; sleep 6')

ok,back,left,right,down,up='ENTER','BACK','DPAD_LEFT','DPAD_RIGHT','DPAD_DOWN','DPAD_UP'
restart()
idle=capture('idle')
press("DPAD_CENTER")
time.sleep(.45)
press("STAR")
lock=capture('lock')
assert not same(idle,lock)
press(3)
assert not same(lock,capture('help',.3))
press(ok)
capture('unlock',.2)
press('STAR')
assert same(idle,capture('open',2))
adb('shell','input keyevent --longpress KEYCODE_8')
capture('speed')
press(back)
assert same(idle,capture('return'))
press(right)
calendar=capture('calendar')
assert not same(calendar,idle)
press(back,ok,4,6)
shortcuts=capture('shortcuts')
press(3)
original=capture('navigation')
press(1)
camera=capture('camera')
press(4)
changed=capture('changed',2.2)
assert not same(original,changed)
restart()
press(up)
apps=capture('apps',2)
press(back,ok,8,3)
assert same(apps,capture('direct',2))
press(back,back,4,6,3,1,*([down]*11))
assert same(camera,capture('camera-again'))
press(ok)
assert same(original,capture('restored',2.2))
press(back,back,9)
call=capture('call')
press(2)
capture('anykey')
press(back,6)
capture('duration')
press(back,7)
capture('summary')
press(back,back,down,ok)
phone=capture('phone')
press(2)
capture('memory',2)
press(up)
capture('memory-last')
press(back,3,1)
capture('delay')
press(0,0,0,4,ok,back,back,back)
assert same(lock,capture('automatic',5))
press(ok,'STAR',ok,4,9,back,down,ok,3,2,up,up)
assert same(phone,capture('automatic-off',2))
press(back,back,back)
assert same(idle,capture('done'))
print('Shortcuts, remap persistence, keyguard and settings passed')
