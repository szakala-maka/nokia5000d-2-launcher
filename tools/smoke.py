"""Check a signed installation on a dedicated Android emulator. Saves local screenshots."""
import io
from pathlib import Path
import subprocess as sp
import time
import sys
from PIL import Image, ImageChops

serial=sys.argv[1]
folder=Path('build/screens')
folder.mkdir(exist_ok=True,parents=True)

def adb(*args):
    return sp.check_output(['adb','-s',serial,*args],timeout=90)

def keys(*names):
    adb('shell','input','keyevent',*names)

def shot(name,wait=1):
    time.sleep(wait)
    data=adb('exec-out','screencap','-p')
    image=Image.open(io.BytesIO(data)).convert('RGB')
    image.save(folder/(name+'.png'))
    assert image.getextrema()[0][1]-image.getextrema()[0][0]>50,name
    print(name,image.size,flush=True)
    return image

def has_icon(frame,number,x,y):
    """Check all fully opaque artwork pixels on a native-size LCD capture."""
    image=Image.open("app/src/main/assets/art/%s.png"%number).convert("RGBA")
    solid=[(a,b) for a in range(image.width) for b in range(image.height) if image.getpixel((a,b))[3]==255]
    return len(solid)>20 and all(frame.getpixel((x+a,y+b))==image.getpixel((a,b))[:3] for a,b in solid)

def main():
    adb('shell','am','force-stop','org.retro.nokia')
    adb('shell','am','start','-W','-n','org.retro.nokia/.Home')
    idle=shot('standby',11)
    assert b'org.retro.nokia' in adb('shell','dumpsys window | grep mCurrentFocus'), 'Launcher lost focus'
    keys('DPAD_CENTER')
    grid=shot('menu',3)
    def content(im):
        w,h=im.size
        return im.crop((0,h//6,w,h*9//10))
    assert ImageChops.difference(content(idle),content(grid)).getbbox(), 'Menu did not open'
    titles=set()
    for digit,title in enumerate(['messaging','contacts','log','settings','gallery','media','organiser','applications','web'],1):
        keys('KEYCODE_'+str(digit))
        menu=shot(title)
        w,h=menu.size
        titles.add(menu.crop((w//8,round(w*25/240),7*w//8,round(w*45/240))).tobytes())
        assert ImageChops.difference(content(grid),content(menu)).getbbox()
        keys('BACK')
    assert len(titles)==9, 'Repeated submenu titles'
    keys('KEYCODE_7','KEYCODE_5','KEYCODE_2','PLUS','KEYCODE_3','EQUALS')
    shot('calculator')
    keys('ESCAPE','BACK','KEYCODE_8','KEYCODE_3')
    shot('android')
    keys('BACK','BACK','BACK','KEYCODE_1','KEYCODE_2','KEYCODE_3')
    shot('dial')
    assert adb('shell','pidof','org.retro.nokia').strip()
    print('Inspect the screenshots in',folder)

if __name__=='__main__':
    main()
