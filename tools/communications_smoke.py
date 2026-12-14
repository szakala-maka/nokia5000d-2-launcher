"""Use a dedicated emulator containing synthetic contacts, texts and calls only."""
from smoke import adb, keys, shot
from PIL import Image, ImageChops

assert b'Nokia5000Preview' in adb('emu','avd','name')
for permission in ('READ_CONTACTS','READ_CALL_LOG','READ_SMS'):
    assert ('android.permission.'+permission+': granted=true').encode() in adb(
        'shell','dumpsys','package','org.retro.nokia'),permission

def frame(name,wait=1):
    return shot("comm-"+name,wait).resize((240,320),Image.Resampling.NEAREST)

def press(*seq):
    keys(*('KEYCODE_'+str(k) if isinstance(k,int) else k for k in seq))

def changed(a,b):
    return ImageChops.difference(a,b).crop((0,48,224,292)).getbbox()

adb('shell','am force-stop org.retro.nokia; am start -W -n org.retro.nokia/.Home')
frame("idle",8)
ok,back,left,down,menu="ENTER","BACK","DPAD_LEFT","DPAD_DOWN","MENU"
press(back)
names=frame("names",4)
press(ok)
person=frame("person",4)
assert changed(names,person) and person.getpixel((197,74))[0]>150, "Contact card did not open"
press(menu)
frame("person-options")
press(back,back,back,ok,2,2)
new=frame("new-contact",2)
press(6,"DPAD_RIGHT",6,down,down,1,2,3,4,5)
frame("contact-input")
press("ESCAPE",back,back,ok,1,2)
inbox=frame("inbox",2)
press(ok)
reader=frame("reader",2)
press(menu)
frame("reader-options")
press(back,back,back,7)
frame("folders")
press(2)
templates=frame("templates")
press(2,menu,2)
preview=frame("preview")
press(back,"ESCAPE",back,back,back,ok,3,1)
log=frame("history",2)
press(ok)
detail=frame("call-detail")
press(back,back,back,back)
frame("done")
assert changed(names,person) and changed(inbox,reader) and changed(log,detail)
def has_icon(frame,number,x,y):
    image=Image.open("app/src/main/assets/art/%s.png"%number).convert("RGBA")
    solid=[(a,b) for a in range(image.width) for b in range(image.height) if image.getpixel((a,b))[3]==255]
    return len(solid)>20 and all(frame.getpixel((x+a,y+b))==image.getpixel((a,b))[:3] for a,b in solid)

assert any(has_icon(log,i,0,51) and has_icon(detail,i,0,52) for i in (458,459,460)), "Wrong call screens"
assert any(has_icon(inbox,i,0,51) for i in (469,470)), "Missing message envelope"
assert has_icon(templates,590,0,51)
assert new.getpixel((12,80))!=new.getpixel((12,87)), "New contact missing"
for paper in (reader,preview):
    assert min(paper.getpixel((210,270)))>200, "Message paper absent"
assert templates.getpixel((12,58))[0]>150
assert b'org.retro.nokia.Home' in adb('shell','dumpsys window | grep mCurrentFocus')
print("Contact card, new contact, inbox reader, template preview and call details passed")
