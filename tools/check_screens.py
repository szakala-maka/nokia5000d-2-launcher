"""Verify fixed LCD regions after settings_smoke and organiser_smoke on Blue Impressions."""
from pathlib import Path
from PIL import Image, ImageChops


def frame(name):
    with Image.open(Path("build/screens") / (name+".png")) as im:
        assert im.size==(480,640)
        return im.convert("RGB").resize((240,320),Image.Resampling.NEAREST)


def pair(name):
    with Image.open(Path("docs/screens") / ("compare-"+name+".png")) as im:
        assert im.size==(484,320)
        return im.crop((0,0,240,320)).convert("RGB"),im.crop((244,0,484,320)).convert("RGB")


def compare(name, bounds=(0,46,240,320)):
    _,android=pair(name)
    diff=ImageChops.difference(android,frame(name)).crop(bounds)
    assert diff.getbbox() is None, (name,diff.getbbox())


for screen in ("set-actions","set-general","set-silent","set-themes","set-tones",
               "set-call-alert","set-ascending","set-all-calls","set-display",
               "set-palette","set-saver","org-new-note","org-five","org-scientific",
               "org-loan","org-categories"):
    compare(screen)

# Exclude blinking cursor, system time, live durations and today's date.
compare("org-freezing",(0,70,100,172))
compare("org-timer",(0,161,240,250))
compare("org-split",(0,50,36,94))
compare("org-alarm",(0,46,240,172))

guest,_=pair("set-palette")
android=frame("set-palette")
for row in range(7):
    for col in range(7):
        point=(16+col*31,65+row*34)
        assert guest.getpixel(point)==android.getpixel(point),point
print("20 Android screen regions and 49 firmware colour samples passed")
