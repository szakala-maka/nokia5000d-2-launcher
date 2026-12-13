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

def main():
    adb('shell','am','force-stop','org.retro.nokia')
    adb('shell','am','start','-W','-n','org.retro.nokia/.Home')
    idle=shot('standby',2)
    keys('DPAD_CENTER')
    grid=shot('menu')
    assert ImageChops.difference(idle,grid).getbbox()
    for digit,title in enumerate(['messaging','contacts','log','settings','gallery','media','organiser','applications','web'],1):
        keys('KEYCODE_'+str(digit))
        menu=shot(title)
        assert ImageChops.difference(grid,menu).getbbox()
        keys('BACK')
    keys('KEYCODE_7','KEYCODE_5','KEYCODE_2','PLUS','KEYCODE_3','EQUALS')
    shot('calculator')
    keys('BACK','BACK','BACK','DPAD_UP')
    shot('android')
    keys('BACK','KEYCODE_1','KEYCODE_2','KEYCODE_3')
    shot('dial')
    assert adb('shell','pidof','org.retro.nokia').strip()
    print('Inspect the screenshots in',folder)

if __name__=='__main__':
    main()
