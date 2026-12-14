"""Verify and restore the settings on a dedicated, default-layout Blue Impressions AVD."""
import time
from smoke import adb, keys, shot
from PIL import Image, ImageChops

assert b'Nokia5000Preview' in adb('emu','avd','name')
def press(*codes):
    keys(*(f'KEYCODE_{k}' if isinstance(k,int) else k for k in codes))

def frame(name,wait=1):
    im=shot('set-'+name,wait)
    assert im.size==(480,640)
    return im.resize((240,320),Image.Resampling.NEAREST)

def same(a,b,region=(0,46,240,294)):
    return not ImageChops.difference(a,b).crop(region).getbbox()

def restart():
    adb('shell','am force-stop org.retro.nokia; am start -W -n org.retro.nokia/.Home; sleep 5')
    assert b'org.retro.nokia.Home' in adb('shell','dumpsys window | grep mCurrentFocus')

enter,up,down,left,right,back,menu='ENTER','DPAD_UP','DPAD_DOWN','DPAD_LEFT','DPAD_RIGHT','BACK','MENU'
restart()
idle=frame('idle')
press(enter,4,1,1)
actions=frame('actions')
press(2)
general=frame('general')
assert general.getpixel((52,239))==(49,0,90)
press(down,down,down,down)
frame('message')
press(back,3)
frame('expiry')
press(back,back,2,2)
silent=frame('silent')
assert not same(general,silent)
press(up)
frame('rename')
press(back,back,back,2)
frame('themes')
press(back,3)
tones=frame('tones')
assert same(tones,general)
press(menu,1)
frame('call-alert')
press(back,right)
ascending=frame('ascending')
assert not same(tones,ascending)
press(enter)
time.sleep(1)
restart()
press(enter,4,3)
assert same(ascending,frame('saved'))
press(left,enter,3)
assert same(tones,frame('restored'))
press(up,right)
frame('all-calls')
press(back,back,4)
display=frame('display')
press(2)
palette=frame('palette')
assert palette.getpixel((15,263))==(255,0,0)
press(up,enter,back,back,back)
red=frame('red')
assert any(rgb==(255,0,0) for count,rgb in red.crop((195,11,240,33)).getcolors(1000))
press(enter,4,4,2,menu,5)
frame('saver')
press(4)
clock=frame('analogue')
assert clock.getpixel((5,5))==(0,0,0)
press(back,5,8)
frame('saver-off')
press(back,5)
frame('date-time')
press(2)
frame('format')
press(1)
frame('date')
press(back,2)
frame('time')
press(back,back,back,1,2,3)
frame('timed-silent')
# Set the next minute unless it is less than 25 seconds away.
hh,mm,ss=map(int,adb('shell','date +%H:%M:%S').strip().split(b':'))
minutes=(hh*60+mm+1+(ss>35))%1440
digits=f'{minutes//60:02d}{minutes%60:02d}'
press(*map(int,digits),enter)
active=frame('active',3)
assert not same(idle,active,(0,62,165,85)), 'Timed Silent did not activate'
restart()
assert same(active,frame('persisted'),(0,62,165,85))
remaining=60+(60 if ss>35 else 0)-ss
time.sleep(max(0,remaining-6))
restart()
assert same(idle,frame('expired')), 'Previous profile was not restored'
print('Profiles, saved tones, display settings, expiry and restoration passed')
