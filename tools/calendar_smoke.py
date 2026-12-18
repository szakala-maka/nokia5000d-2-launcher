"""Exercise Calendar on a dedicated Nokia5000Preview with 1-15 March 2008 empty.

Use tools/rm362/calendar_fields_lcd.py, calendar_entries_lcd.py and calendar_repeat_lcd.py first.
Only named test entries on the historical dates below are removed.
"""
from pathlib import Path
from PIL import Image, ImageChops, ImageStat
from smoke import adb, keys, shot
from menu_fonts import load, render
import time

assert b"Nokia5000Preview" in adb("emu","avd","name").splitlines()
faces=load()
out=Path("build/calendar21")
out.mkdir(parents=True,exist_ok=True)
fields=Path("build/fields21/lcd")
entries=Path("build/entries21")
arrows={"Left":"DPAD_LEFT","Right":"DPAD_RIGHT","Up":"DPAD_UP","Down":"DPAD_DOWN","Return":"ENTER"}


def press(seq):
    if seq:
        keys(*(arrows.get(k, "KEYCODE_"+k if k.isnumeric() else k) for k in seq.split()))


def capture(name,seq="",source=entries):
    press(seq)
    im=shot("cal21-"+name,.65).resize((240,320),Image.Resampling.NEAREST)
    if source:
        original=Image.open(source/(name+".png")).convert("RGB")
        pair=Image.new("RGB",(488,320),"#191d23")
        pair.paste(original)
        pair.paste(im,(248,0))
        pair.save(out/(name+".png"))
        diff=ImageChops.difference(original,im).crop((0,22,240,320))
        error=sum(ImageStat.Stat(diff).mean)/3
        print("  mean error",round(error,3),flush=True)
        assert error<13,(name,error)
    return im


def check_text(im,text,role,x,y,color=255):
    mask=render(faces[role],text,x,y)
    box=mask.getbbox()
    expected=mask.crop(box).point(lambda p:255*(p==255))
    actual=im.crop(box).getchannel("R").point(lambda p:255*(p==color))
    assert expected.tobytes()==actual.tobytes(), text


def visit():
    adb("shell","am force-stop org.retro.nokia; am start -W -n org.retro.nokia/.Home")
    time.sleep(11)
    press("Right")
    time.sleep(2)
    press("F1 3")
    adb("shell","input keyevent --longpress BACK")
    capture("month","0 1 0 3 2 0 0 8 Return")


def walk_fields():
    for line in Path("build/fields21/keys.tsv").read_text().splitlines()[1:]:
        name,seq=line.split("\t")
        capture(name,seq,fields)
        if name=="memo-exit": break


def walk_entries():
    check_empty(capture("empty","Return"))
    for key in ["Right","Right","Left","Left"]:
        pic=capture("empty",key,None)
        check_empty(pic)
    capture("make","Return")
    capture("reminder","Return")
    capture("named","6 2 8")
    # Match the 09:00 guest's next half hour without changing the Android clock.
    result=capture("saved","Up 0 9 3 0 Return")
    check_text(result,"Mat",4,26,95)
    capture("day_options","F1")
    capture("day_last","Up")
    capture("one_month","F2 F2")
    capture("month_opts","F1")
    capture("one_day","F2 Return")
    capture("details","Return")
    capture("detail_opts","F1")
    capture("edit","F2 Return")
    capture("edit_type","4")
    capture("edit_save","Return")
    capture("edit_day","F2")
    capture("meeting","F1 Return Down Return")
    capture("meeting_filled","2 3 2 Down 6 2 7")
    saved=capture("two_saved","Down Down 0 9 3 0 Return")
    check_text(saved,"Ada",4,26,118)
    capture("two_down","Down")
    capture("two_month","F2")
    capture("two_day","Return")
    capture("meeting_detail","Return")
    capture("meeting_opts","F1")
    left=capture("after_delete","F2 F1 Return Return")
    check_text(left,"GMat",4,26,95)
    capture("day_copy","F1 7")
    copied=capture("copy_saved","0 2 Return")
    check_text(copied,"GMat",4,26,95)
    capture("day_move","F1 5")
    moved=capture("move_saved","0 3 Down Right Return")
    check_text(moved,"GMat",4,26,95)
    capture("no_alarm_detail","Return")
    capture("empty","F2 F1 2 Return")
    capture("empty","Left")
    original=capture("original","Left",None)
    check_text(original,"GMat",4,26,95)
    capture("empty","F1 2 Return")
    press("F2 F2")


def walk_repeat():
    repeat=Path("build/repeat21/replay")
    visit()
    empty=capture("empty","Return")
    check_empty(empty)
    press("F2 F1 Return Down Return 6 2 Down Down Down 0 9 3 0 Down Down Down Down Down Down")
    capture("repeat","Up Up Up",repeat)
    for i in range(1,10):
        capture("r"+str(i),"Right",repeat)
    for name,seq in [
        ("week","Left Left Down"), ("days","Down"), ("right","Right"),
        ("mark","Return"), ("done","F2"), ("ind","Down Right"), ("until","Down"),
        ("alarm","Down"), ("no-alarm","Right"), ("silent","Right"), ("asoff","Left"),
        ("ten","Up 1 0"), ("save","Return"), ("det","Return"),
    ]:
        capture(name,seq,repeat)
    visit()
    for i in range(1,16):
        im=capture("march-"+str(i),"Return" if i==1 else "Right",None)
        if i in (1,3,8,10):
            check_text(im,"Ma",4,26,95)
        else:
            check_empty(im)
    im=capture("march-first","Left "*14,None)
    check_text(im,"Ma",4,26,95)
    check_empty(capture("empty","F1 2 Return"))
    check_empty(capture("march-last","Right "*9,None))
    press("F2 F2")


def check_empty(im):
    label="(no notes)"
    x=112-sum(faces[3][c][3] for c in label)//2
    check_text(im,label,3,x,70,206)


visit()
walk_fields()
walk_entries()
walk_repeat()
print("Calendar forms, edits, move, copy, repeat, persistence and cleanup passed")
