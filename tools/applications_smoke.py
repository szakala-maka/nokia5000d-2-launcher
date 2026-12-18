"""Replay Applications and start-up on the dedicated Android preview, default order."""
from smoke import adb, keys, shot
from PIL import Image, ImageChops

assert b'Nokia5000Preview' in adb('emu','avd','name')
adb('shell','am force-stop org.retro.nokia; am start -W -n org.retro.nokia/.Home; sleep 10')

def frame(name, seq, wait=.65):
    assert b'org.retro.nokia.Home' in adb('shell','dumpsys window | grep mCurrentFocus'), name
    keys(*('KEYCODE_'+k if k.isdecimal() else k for k in seq.split()))
    return shot('apps22-'+name,wait).resize((240,320),Image.Resampling.NEAREST)

def same(a,b,box=(0,48,224,292)):
    assert not ImageChops.difference(a,b).crop(box).getbbox()

frame('menu','ENTER',2)
root=frame('root','8',2)
opts=frame('opts','F1')
frame('disabled','DPAD_DOWN')
details=frame('details','6')
frame('restore','F2')
view=frame('view','7')
grid=frame('grid','3')
frame('grid-right','DPAD_RIGHT')
frame('grid-open','ENTER')
simple=frame('list','F2 DPAD_LEFT F1 7 2')
frame('list-right','DPAD_RIGHT')
restored=frame('restored','DPAD_LEFT F1 7 1')
search=frame('search','4')
miss=frame('miss','F2 9')
all_items=frame('all','ENTER')
frame('settings','F1 9')
frame('version','4')
frame('games','F2 F2 F2 1')
game=frame('game','DPAD_DOWN')
frame('game-options','F1')
frame('access','6')
frame('network','1 1')
page1=frame('page1','F2 F2 F2 7')
page2=frame('page2','DPAD_DOWN')
cycled=frame('cycled','DPAD_DOWN')
marked=frame('mark','F2 DPAD_UP DPAD_UP DPAD_UP DPAD_UP DPAD_UP DPAD_UP DPAD_UP DPAD_UP ENTER')
frame('unmark','ENTER')
frame('phone','F2 F2 4 DPAD_UP DPAD_UP DPAD_UP DPAD_UP DPAD_UP ENTER',1.5)
frame('tone','6')
logo=frame('startup','F1',1)
frame('dismiss','F2')
assert b'org.retro.nokia.Home' in adb('shell','dumpsys window | grep mCurrentFocus')
same(restored,root)
same(all_items,root)
same(page1,cycled)
for a,b in [(opts,root),(details,root),(grid,simple),(search,miss),(page1,page2),(marked,game)]:
    assert ImageChops.difference(a,b).crop((0,48,224,292)).getbbox()
same(logo,Image.open('app/src/main/assets/startup/startup.png').convert('RGB'),(0,0,240,320))
