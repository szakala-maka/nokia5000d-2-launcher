"""Exercise Settings with keys on the dedicated Android preview. No network or reset commands."""
from smoke import adb, keys, shot, has_icon
from PIL import Image, ImageChops

assert b"Nokia5000Preview" in adb("emu","avd","name")
adb("shell","am force-stop org.retro.nokia; am start -W -n org.retro.nokia/.Home; sleep 11")


def capture(name, sequence="", delay=1):
    if sequence:
        keys(*("KEYCODE_"+k if k.isnumeric() else k for k in sequence.split()))
    pic = shot("set19-"+name,delay).resize((240,320),Image.Resampling.NEAREST)
    assert b"org.retro.nokia.Home" in adb("shell","dumpsys window | grep mCurrentFocus"), name
    return pic


def equal(left,right,box=(0,48,224,292)):
    assert not ImageChops.difference(left,right).crop(box).getbbox()


def grid():
    menu = capture("main","DPAD_CENTER",3)
    assert menu.getpixel((78,134))[2]>120, "Menu didn't open"
grid()
sync=capture("sync","4 7",2)
assert has_icon(sync,613,1,56) and has_icon(sync,617,1,116)
switch=capture("switch","ENTER")
first=capture("first","ENTER")
assert has_icon(first,227,2,53)
capture("options","F1")
assert has_icon(capture("uncheck","BACK ENTER"),228,2,53)
capture("op2","F1")
empty=capture("unmarkAll","ENTER DPAD_DOWN ENTER F1 DPAD_DOWN ENTER")
assert all(has_icon(empty,228,2,53+i*34) for i in range(5))
equal(switch,capture("empty","BACK"))
capture("copyTo","DPAD_DOWN ENTER")
capture("copyFrom","F1 ENTER BACK DPAD_DOWN ENTER")
capture("methods","BACK")
capture("save-confirm","ENTER")
transfer=capture("transfer","BACK BACK F1 ENTER BACK BACK DPAD_DOWN ENTER")
assert has_icon(transfer,356,2,53) and has_icon(transfer,242,2,87)
capture("transferOptions","DPAD_UP F1")
capture("pcEdit","ENTER")
capture("serverSettings","BACK F1 ENTER")
capture("backup","BACK BACK F1 ENTER")
capture("backupGroups","ENTER")
capture("connectivity","BACK BACK BACK 8")
capture("bluetooth","ENTER")
capture("power","ENTER")
paired=capture("paired","BACK 3")
assert has_icon(paired,646,2,53)
capture("visibility","BACK 5")
capture("packet-data","BACK BACK 2")
capture("connection","ENTER")
capture("gprs-modem","BACK 2")
capture("access-points","ENTER")
capture("last-access-point","DPAD_UP")
capture("edit-active","BACK 2")
capture("alias","ENTER")
capture("alias-options","F1")
adb("shell","am force-stop org.retro.nokia; am start -W -n org.retro.nokia/.Home; sleep 10")
grid()
capture("settings","4",2)
capture("enhancements-charger","DPAD_UP DPAD_UP DPAD_UP DPAD_UP ENTER")
capture("charger","1")
capture("charger-profiles","ENTER")
capture("lights","BACK 2")
capture("headphones","BACK BACK 2")
capture("profiles","ENTER")
capture("configuration","BACK BACK BACK DPAD_DOWN ENTER")
capture("configurations","1")
capture("personal","BACK 6")
add=capture("add","ENTER")
assert all(has_icon(add,n,2,53+34*i) for i,n in enumerate([233,269,359,360,369]))
capture("restore","BACK BACK BACK DPAD_DOWN DPAD_DOWN ENTER")
capture("restore-end","DPAD_DOWN")
capture("security","BACK DPAD_UP ENTER")
capture("barring","3")
capture("outgoing","ENTER")
capture("group-row","BACK BACK DPAD_DOWN")
capture("codes","7")
capture("module","BACK DPAD_DOWN DPAD_DOWN DPAD_DOWN DPAD_DOWN")
capture("users","DPAD_UP ENTER")
capture("authority","BACK DPAD_UP ENTER",5)
capture("details","ENTER")
print("Settings navigation complete")
