"""Use only Nokia5000Preview with Phone/SMS roles. Never confirm an outgoing request."""
from smoke import adb,keys,shot
from PIL import Image,ImageChops

assert b'Nokia5000Preview' in adb('emu','avd','name')
for role in ('DIALER','SMS'):
    assert adb('shell','cmd','role','get-role-holders','android.app.role.'+role).strip()==b'org.retro.nokia'

def press(*codes):
    keys(*(f'KEYCODE_{k}' if isinstance(k,int) else k for k in codes))

def frame(name,wait=1):
    picture=shot('comm-'+name,wait)
    assert b'org.retro.nokia.Home' in adb('shell','dumpsys window | grep mCurrentFocus'),name
    return picture.resize((240,320),Image.Resampling.NEAREST)

enter,menu,back,esc,down='ENTER','MENU','BACK','ESCAPE','DPAD_DOWN'
adb('shell','am force-stop org.retro.nokia; am start -W -n org.retro.nokia/.Home; sleep 6')
frame('idle')
press(1,2,3)
short=frame('dial')
press(4,5,6,7,8,9,0)
long=frame('long')
assert ImageChops.difference(short,long).crop((10,177,228,228)).getbbox()
press(menu)
frame('options')
press(back,enter)
frame('add')
press(esc,esc,enter,1,1)
frame('create')
press(enter)
empty=frame('empty')
press("POUND","POUND","POUND",1,5,5,5,0,1,0,2,3,4,5,down,4,4,'DPAD_RIGHT',4,4,4)
typed=frame('typed')
assert ImageChops.difference(typed,empty).crop((0,160,222,238)).getbbox()
press(menu)
frame('message-actions')
press(back,enter)
confirm=frame('send-check')
assert confirm.getpixel((12,206))!=typed.getpixel((12,206))
press(back,esc,back,2)
frame('inbox',2)
press(menu)
frame('inbox-actions')
press(back,back,back,3,1)
frame('history',2)
press(menu)
frame('filters')
adb('shell','am start -W -a android.intent.action.DIAL -d tel:15550102345 -p org.retro.nokia')
external=frame('external-dial')
assert external.crop((4,170,235,182)).tobytes()==short.crop((4,170,235,182)).tobytes()
adb('shell','am start -W -a android.intent.action.SENDTO -d smsto:15550102345 --es sms_body Hello -p org.retro.nokia')
imported=frame('external-text')
assert imported.crop((0,81,224,119)).tobytes()==typed.crop((0,81,224,119)).tobytes()
