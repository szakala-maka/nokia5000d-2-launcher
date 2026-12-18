"""Only on the isolated Nokia5000Preview AVD with a synthetic SMS and call log."""
from smoke import adb, has_icon, keys, shot
from PIL import Image, ImageChops

pkg = "org.retro.nokia"
assert b"Nokia5000Preview" in adb("emu", "avd", "name")
assert adb("shell", "cmd role get-role-holders android.app.role.SMS").strip() == pkg.encode()
assert b"android.permission.READ_CALL_LOG: granted=true" in adb("shell", "dumpsys package "+pkg)

def frame(name, seq="", wait=1.5):
    if seq:
        keys(*("KEYCODE_"+k if k.isdigit() else k for k in seq.split()))
    pic = shot("mail17-"+name,wait).resize((240,320),Image.Resampling.NEAREST)
    assert b"org.retro.nokia.Home" in adb("shell","dumpsys window | grep mCurrentFocus"),name
    return pic


adb("shell","am force-stop org.retro.nokia; am start -W -n org.retro.nokia/.Home; sleep 8")
frame("idle")
frame("main","DPAD_CENTER",3)
frame("messaging","1",3)
unread=frame("inbox","2",3)
reader=frame("reader","ENTER",3)
assert min(reader.getpixel((210,270)))>200, "Reader did not open"
frame("actions","F1")
frame("bottom","DPAD_UP")
details=frame("details","ENTER")
assert max(details.getpixel((210,270)))<160
frame("reader-return","BACK BACK")
seen=frame("seen","BACK",3)
assert has_icon(unread,469,0,51) and has_icon(unread,"unread",64,0)
assert has_icon(seen,470,0,51)
frame("list","F1")
marked=frame("marked","DPAD_UP ENTER")
assert has_icon(marked,227,200,50)
frame("markopts","F1")
unmarked=frame("unmarked","DPAD_UP ENTER")
assert not has_icon(unmarked,227,200,50)
# On this fictional fixture there may be another unread entry lower in the list.
# Check the status envelope survives until the final unread SMS is opened.
if has_icon(unmarked,"unread",64,0):
    assert not has_icon(seen,469,0,51)
    for i in range(1,8):
        other=frame("next"+str(i),"DPAD_DOWN")
        y=51+min(i,3)*60
        if has_icon(other,469,0,y):
            frame("other-reader","ENTER",2)
            cleared=frame("cleared","BACK",3)
            assert has_icon(cleared,470,0,y)
            assert not ImageChops.difference(other,cleared).crop((215,23,240,46)).getbbox(), "Lost Inbox selection"
            if not has_icon(cleared,"unread",64,0):
                break
    else:
        raise AssertionError("Fixture should have at most eight Inbox records")
else:
    assert not has_icon(seen,"unread",64,0)
frame("return","BACK BACK BACK")
log=frame("log","DPAD_CENTER 3 1",3)
assert any(has_icon(log,i,0,51) for i in (458,459,460))
frame("logoptions","F1")
frame("logback","BACK BACK")
assert has_icon(frame("missed","2",3),665,0,51)
frame("end","BACK BACK BACK")
print("Checked Inbox and Log. Compare the synthetic record screens.")
