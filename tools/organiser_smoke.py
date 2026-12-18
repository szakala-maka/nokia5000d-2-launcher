"""Use only on the dedicated default-layout preview AVD. Never save a system alarm."""
from smoke import adb, keys, shot
from PIL import Image, ImageChops

assert b'Nokia5000Preview' in adb('emu','avd','name')
def press(*codes):
    keys(*(f'KEYCODE_{k}' if isinstance(k,int) else k for k in codes))

def frame(name,wait=1):
    im = shot('org-'+name,wait)
    assert im.size==(480,640)
    return im.resize((240,320),Image.Resampling.NEAREST)

def changed(a,b):
    assert ImageChops.difference(a,b).crop((0,48,240,292)).getbbox()

enter,up,down,right,back,menu='ENTER','DPAD_UP','DPAD_DOWN','DPAD_RIGHT','BACK','MENU'
adb('shell','am force-stop org.retro.nokia; am start -W -n org.retro.nokia/.Home; sleep 5')
assert b'org.retro.nokia.Home' in adb('shell','dumpsys window | grep mCurrentFocus')
press(enter)
frame('grid',2)
press(7,1)
alarm=frame('alarm')
def mode(im,asset):
    with Image.open(f'app/src/main/assets/art/mode-{asset}.png') as art:
        return im.crop((96,2,124,20)).tobytes()==art.tobytes()

assert mode(alarm,'numbers'), 'Alarm time field missing'
press(0,9,0,0,down,right,down,right)
changed(alarm,frame('days'))
press(back,back,2)
frame('today')
# Match the firmware calendar capture without changing the Android system date.
press(menu,3)
adb('shell','input keyevent --longpress BACK')
press(0,1,0,3,2,0,0,8,enter)
month=frame('month')
press(menu,2)
changed(month,frame('week'))
press(menu,1)
frame('new-note')
press(back,back,back,4)
frame('notes')
press(enter)
empty=frame('editor')
assert mode(empty,'sentence'), 'Notes editor missing'
press(5,6)
changed(empty,frame('writing'))
press('ESCAPE',back,6)
timer=frame('timer')
press(0,0,0,1,0,0,enter)
changed(timer,frame('timer-note'))
press(enter)
frame('running')
press(6)
frame('timer-options')
press(2,7)
watch=frame('watch')
press(enter,enter)
changed(watch,frame('split'))
press(enter,back)
frame('stop')
press(menu,3,enter,back,back,5)
calc=frame('calculator')
press(2,up,3,enter)
changed(calc,frame('five'))
press(menu,1)
science=frame('scientific')
press('STAR',down,enter,3,0,up,right,enter,down,right,right,enter)
changed(science,frame('sin'))
press(menu,2,menu,2)
loan=frame('loan-entry')
# First use displays an Instructions page. Numeric mode has a green pencil.
if not mode(loan,'numbers'):
    press(enter)
assert mode(frame('loan'),'numbers'), 'Loan amount entry missing'
press(1,0,0,0,down,1,2,down,1,down,enter)
frame('payment')
press('ESCAPE',back,8,2,2)
frame('splash',.5)
frame('converter',3.3)
press(enter,1,1,3,2)
temp=frame('freezing')
press(enter)
frame('categories')
press(2,1,1,0,0)
changed(temp,frame('currency'))
press(enter,5,7,1,'POUND',2,7)
frame('imperial')
press(enter,1,1)
assert b'org.retro.nokia.Home' in adb('shell','dumpsys window | grep mCurrentFocus')
print('Organiser and Converter keypad sequences finished')
