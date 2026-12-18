"""Exercise Drafts, Saved items and Templates with fictional, address-free text."""
from time import time
from smoke import adb, has_icon, keys, shot
from PIL import Image, ImageChops

assert b"Nokia5000Preview" in adb("emu","avd","name")

def frame(name, seq="", wait=1.5):
    if seq:
        keys(*("KEYCODE_"+k if k.isdigit() else k for k in seq.split()))
    pic = shot("folders17-"+name,wait).resize((240,320),Image.Resampling.NEAREST)
    assert b"org.retro.nokia.Home" in adb("shell","dumpsys window | grep mCurrentFocus"),name
    return pic

def same(a,b,box):
    return not ImageChops.difference(a,b).crop(box).getbbox()

def home():
    adb("shell","am force-stop org.retro.nokia; am start -W -n org.retro.nokia/.Home; sleep 10")

home()
frame("new","DPAD_LEFT")
body=frame("body","DPAD_DOWN 8 2 7 0 6 2 7")
frame("opts","F1")
frame("bottom","DPAD_UP")
dest=frame("savewhere","DPAD_UP DPAD_UP ENTER")
assert dest.getpixel((190,190))[2]>120
frame("saved","ENTER")
frame("exit","BACK F1 DPAD_UP ENTER")
home()
frame("main","DPAD_CENTER",3)
drafts=frame("drafts","1 4",2)
frame("draftopts","F1")
view=frame("view","2")
assert min(view.getpixel((210,270)))>200
frame("meta","BACK 7")
frame("move","BACK 4")
frame("moved","ENTER")
frame("saveitems","BACK 7")
frame("stored","ENTER")
opened=frame("opened","ENTER")
assert same(opened,view,(4,62,220,282))
frame("openedopts","F1")
assert has_icon(frame("mark","BACK BACK F1 DPAD_UP ENTER"),227,200,50)
frame("markopts","F1")
frame("unmark","DPAD_UP ENTER")
frame("folders","BACK")
frame("folderopts","F1")
frame("addfolder","3")
# Use a fresh folder name for consecutive runs.
suffix=" DPAD_RIGHT ".join(str(int(time()))[-4:])
added=frame("added","2 3 DPAD_RIGHT "+suffix+" ENTER")
assert has_icon(added,250,1,56)
templates=frame("templates","2")
frame("tmo","F1")
original=frame("tmview","ENTER")
frame("templateused","BACK BACK ENTER")
frame("name","F1 DPAD_UP DPAD_UP DPAD_UP ENTER DPAD_UP ENTER")
frame("savedtemplate","6 2 7 DPAD_RIGHT "+suffix+" ENTER")
home()
frame("reopen","DPAD_CENTER",3)
new=frame("tmnew","1 7 2")
assert has_icon(new,590,0,51) and not same(templates,new,(28,48,195,77))
custom=frame("customview","F1 1")
assert same(original,custom,(4,62,220,282)) and min(custom.getpixel((210,270)))>200
print("Draft, move, saved message and template flow complete")
