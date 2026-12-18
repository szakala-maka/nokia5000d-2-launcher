"""Use a dedicated emulator containing synthetic contacts, texts and calls only."""
from smoke import adb, has_icon, keys, shot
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
press(down,menu,1)
preview=frame("preview")
press(back,back,back,back,back,3,1)
log=frame("history",2)
# Only View via Options. Centre on a call row requests a call.
assert any(has_icon(log,i,0,51) for i in (458,459,460)), "Wrong call list"
press(menu)
frame("log-options")
press(down)
if not has_icon(log,458,0,51):
    press(down)
press(ok)
detail=frame("call-detail")
assert has_icon(detail,665,3,48), "Missing phone number"
press(back,back,back,back,back)
frame("done")
assert changed(names,person) and changed(inbox,reader) and changed(log,detail)
assert any(has_icon(inbox,i,0,51) for i in (469,470)), "Missing message envelope"
assert has_icon(templates,590,0,51)
assert new.getpixel((12,80))!=new.getpixel((12,87)), "New contact missing"
for paper in (reader,preview):
    assert min(paper.getpixel((210,270)))>200, "Message paper absent"
assert templates.getpixel((12,58))[0]>150
assert b'org.retro.nokia.Home' in adb('shell','dumpsys window | grep mCurrentFocus')
print("Contact card, new contact, inbox reader, template preview and call details passed")
