"""Verify the Blue Impressions standby date and toggle on the dedicated AVD."""
from smoke import adb, keys, shot
import time
from PIL import Image, ImageChops

assert b'Nokia5000Preview' in adb('emu','avd','name')

def frame(name,wait=1):
    return shot(name,wait).resize((240,320),Image.Resampling.NEAREST)

def restart(name):
    adb('shell','am force-stop org.retro.nokia; am start -W -n org.retro.nokia/.Home')
    return frame(name,8)

def open_date():
    keys("ENTER")
    time.sleep(1)
    keys("KEYCODE_4","KEYCODE_5","KEYCODE_2","KEYCODE_1")

def toggle(choice):
    open_date()
    frame("set-date")
    keys("ENTER","KEYCODE_"+choice,"BACK","BACK","BACK","BACK","BACK")

def mask(im):
    area=im.crop((0,47,165,70))
    return {(x,y) for y in range(area.height) for x in range(area.width)
            if area.getpixel((x,y))==(255,255,255)}

date=adb('shell','date "+%a %d-%m-%Y"').decode().strip()
idle=restart("standby")
expected=Image.new("L",(240,320))
sheet=Image.open("app/src/main/assets/font/menu.png").getchannel("A")
x=2
for ch in date:
    i=ord(ch)-32
    l,t=i%16*32,4*193+i//16*32
    expected.paste(255,(x-3,41,x+29,73),sheet.crop((l,t,l+32,t+32)))
    x+=sheet.getpixel((i,5*193-1))
assert mask(expected.convert('RGB')) <= mask(idle), date
toggle("2")
hidden=restart("date-hidden")
assert len(mask(hidden))<30, "Date still visible"
toggle("1")
restored=restart("date-restored")
assert not ImageChops.difference(idle,restored).crop((0,47,165,70)).getbbox()
open_date()
frame("set-date")
keys("BACK","BACK","BACK","BACK","BACK")
print("Verified",date,"and persistent Hide / Show")
