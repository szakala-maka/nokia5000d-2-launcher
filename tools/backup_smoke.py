"""On an isolated test AVD, take a settings-only backup, change the active GPRS slot and restore."""
from smoke import adb, keys, shot
from PIL import Image, ImageChops
import time
assert b"Nokia5000Preview" in adb("emu","avd","name")

def press(seq):
    keys(*("KEYCODE_"+k if k.isnumeric() else k for k in seq.split()))

def frame(name, seq="", wait=3):
    if seq: press(seq)
    assert b"org.retro.nokia.Home" in adb("shell","dumpsys window | grep mCurrentFocus")
    return shot("checkpoint-"+name,wait).resize((240,320),Image.Resampling.NEAREST)

def restart():
    adb("shell","am force-stop org.retro.nokia; am start -W -n org.retro.nokia/.Home; sleep 9")
    press("ENTER")
    time.sleep(2)

def same(a,b):
    return not ImageChops.difference(a,b).crop((0,24,240,290)).getbbox()

restart()
old=frame("old","4 8 2 2")
backup=frame("backup","BACK BACK BACK 7 F1 ENTER")
# Only run against a fresh installation with no backup. Check that both the
# Restore and Delete rows are disabled before offering to create a checkpoint.
for top in (108,168):
    assert backup.crop((0,top,180,top+32)).convert("L").getextrema()[1]<140, "Existing backup"
frame("create","ENTER F1")
created=frame("created","ENTER")
assert not same(backup,created)
changed=frame("changed","BACK BACK 8 2 2 1 DPAD_DOWN ENTER")
assert not same(old,changed)
restart()
assert same(changed,frame("persisted","4 8 2 2"))
frame("confirm","BACK BACK BACK 7 F1 ENTER 2 F1")
frame("restored","ENTER")
restart()
assert same(old,frame("verified","4 8 2 2"))
frame("clean","BACK BACK BACK 7 F1 ENTER 3 ENTER")
assert same(backup,frame("selected","DPAD_UP DPAD_UP"))
print("Scoped backup survived restart and restored the active launcher profile")
