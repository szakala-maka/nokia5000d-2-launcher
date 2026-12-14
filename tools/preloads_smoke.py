"""Use the isolated AVD with default menu order. No web pages or store launches."""
from smoke import adb, keys, shot
from PIL import Image,ImageChops
import time

assert b'Nokia5000Preview' in adb('emu','avd','name')
def press(*codes):
    keys(*(f'KEYCODE_{k}' if isinstance(k,int) else k for k in codes))

def frame(name,wait=1):
    return shot('pre-'+name,wait).resize((240,320),Image.Resampling.NEAREST)

ok,back,left,right,down='ENTER','BACK','DPAD_LEFT','DPAD_RIGHT','DPAD_DOWN'
adb('shell','am force-stop org.retro.nokia; am start -W -n org.retro.nokia/.Home; sleep 5')
assert b'org.retro.nokia.Home' in adb('shell','dumpsys window | grep mCurrentFocus')
idle=frame('idle',2)
press('DPAD_UP')
apps=frame('installed')
assert ImageChops.difference(idle,apps).crop((0,46,240,320)).getbbox()
press(back,ok,8)
frame('applications')
press(3)
direct=frame('android')
assert ImageChops.difference(apps,direct).crop((0,46,240,320)).getbbox() is None
press('MENU')
frame('filter')
press(back,back,2)
frame('collection')
press(4)
frame('opera-splash',.85)
start=frame('opera',2)
assert start.getpixel((1,25))==(255,255,255)
press(down,right)
frame('wikipedia')
press(ok)
frame('search')
press(back,'POUND',5)
frame('opera-bookmarks')
press(back,back,3)
frame('download-splash')
frame('download-prompt',2.4)
import sys
if '--first-use' in sys.argv:
    press(ok)
    frame('disclaimer')
    press(ok)
    frame('latest')
press(back)
frame('download')
press(right)
frame('games')
press(right)
frame('suites')
press(ok)
frame('details')
press('ESCAPE',back,back,9)
frame('web')
press(3)
frame('bookmarks')
press(back,4)
frame('address')
press(back,6)
frame('web-settings')
press(1)
frame('web-display')
assert b'org.retro.nokia.Home' in adb('shell','dumpsys window | grep mCurrentFocus')
