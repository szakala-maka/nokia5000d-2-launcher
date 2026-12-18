"""Run on the isolated 480x640 AVD with only synthetic contacts and READ_CONTACTS.
Fixture: Ad Tggm (mobile 555), Mat Ad (mobile 5550, home 5551), sorted given name first.
No call key, send command, recipient persistence, contact writes or role changes.
"""
from smoke import adb, keys, shot, has_icon
from PIL import Image, ImageChops

pkg="org.retro.nokia"
assert b"Nokia5000Preview" in adb("emu","avd","name")
grants=adb("shell","dumpsys package "+pkg)
assert b"android.permission.READ_CONTACTS: granted=true" in grants
assert b"android.permission.SEND_SMS: granted=true" not in grants
assert b"android.permission.CALL_PHONE: granted=true" not in grants

def capture(name,seq="",wait=1):
    if seq:
        keys(*("KEYCODE_"+k if k.isnumeric() else k for k in seq.split()))
    pic=shot("recipient18-"+name,wait).resize((240,320),Image.Resampling.NEAREST)
    assert b"org.retro.nokia.Home" in adb("shell","dumpsys window | grep mCurrentFocus"),name
    return pic

def same(a,b,box):
    return not ImageChops.difference(a,b).crop(box).getbbox()

def launch():
    adb("shell","am force-stop org.retro.nokia; am start -W -n org.retro.nokia/.Home; sleep 8")

launch()
empty=capture("new","DPAD_LEFT",2)
assert has_icon(empty,"mode-sentence",96,2)
typed=capture("ad","2 3")
assert has_icon(typed,"mode-lower",96,2)
resolved=capture("match","ENTER",3)
assert resolved.getpixel((180,95))[1]<empty.getpixel((180,95))[1], "Did not resolve Ad"
up=capture("up","DPAD_UP")
assert up.getpixel((10,87))[2]>220
cleared=capture("removed","BACK")
assert same(empty,cleared,(12,82,220,117))
miss=capture("miss","9 ENTER",3)
assert miss.getpixel((190,52))[2]>100
capture("missback","BACK")
capture("missclear","BACK")
assert has_icon(capture("hash1","POUND"),"mode-upper",96,2)
assert has_icon(capture("hash2","POUND"),"mode-lower",96,2)
assert has_icon(capture("hash3","POUND"),"mode-numbers",96,2)
capture("hash4","POUND")
for i in range(3):
    adb("shell","input keyevent --longpress KEYCODE_5")
held=capture("number")
capture("body","DPAD_DOWN")
capture("again","DPAD_UP")
capture("blank","BACK")
adb("shell","input keyevent --longpress POUND")
capture("heldhash")
mode=capture("direct","ENTER")
assert has_icon(mode,"mode-numbers",96,2)
number=capture("numdigits","5 5 5")
assert same(number,held,(6,82,45,115))
capture("directmatch","ENTER",2)
chosen=capture("chosen","ENTER",2)
assert same(resolved,chosen,(4,82,219,117))
capture("ma","DPAD_UP 6 2")
filtered=capture("mamat","ENTER",3)
assert has_icon(filtered,"names-find",8,257)
popup=capture("pick","ENTER")
capture("pickhome","DPAD_DOWN")
home=capture("homechosen","ENTER")
assert not same(home,resolved,(4,82,219,117))
launch()
capture("names","BACK",3)
capture("namesmsg","DPAD_DOWN F1 DPAD_DOWN")
send=capture("viaNames","ENTER")
assert has_icon(send,589,2,53), "Send menu"
capture("normal","ENTER",3)
capture("home","DPAD_DOWN")
other=capture("resolved","ENTER")
assert same(home,other,(4,82,219,117))
launch()
capture("empty","DPAD_LEFT DPAD_DOWN")
symbols=capture("syma","STAR")
assert symbols.getpixel((12,128))[2]>215
capture("symb","DPAD_RIGHT")
faces=capture("smilea","STAR")
assert not same(symbols,faces,(10,126,207,250))
capture("smileb","DPAD_RIGHT")
insert=capture("insert01","DPAD_LEFT ENTER")
assert insert.getpixel((17,170))[0]>150
capture("delete","BACK")
capture("contact-options","BACK BACK F1")
capture("contact-pick","6",3)
card=capture("contact-detail","DPAD_DOWN ENTER",2)
assert has_icon(card,663,2,124), "Contact detail card missing"
inserted=capture("contact-number","DPAD_DOWN ENTER")
assert same(number,inserted,(6,82,45,115)) is False
assert not same(empty,inserted,(8,157,60,182))
print("SMS Match, picker, held digits, number mode, Send menu and smiley insertion passed")
