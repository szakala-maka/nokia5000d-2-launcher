"""Pair original Settings LCDs with tools/system_settings_smoke.py captures."""
from pathlib import Path
from PIL import Image, ImageChops, ImageStat

SCREENS = {
    "sync19/replay": "sync switch first options uncheck op2 unmarkAll copyTo copyFrom transfer transferOptions pcEdit serverSettings",
    "connect19/lcd": "connectivity bluetooth power paired visibility packet-data connection gprs-modem access-points last-access-point edit-active alias alias-options",
    "enhance19/reference": "enhancements-charger charger charger-profiles lights headphones profiles",
    "security19/lcd": "configuration configurations personal add restore restore-end security barring outgoing group-row codes module users authority",
}


def main():
    out = Path("build/system-pairs")
    out.mkdir(exist_ok=True, parents=True)
    for folder, names in SCREENS.items():
        for name in names.split():
            guest = Image.open(f"build/{folder}/{name}.png").convert("RGB")
            app = Image.open(f"build/screens/set19-{name}.png").convert("RGB")
            assert guest.size == (240,320) and app.size == (480,640)
            app = app.resize(guest.size,Image.Resampling.NEAREST)
            pair = Image.new("RGB",(488,320),"#191d23")
            pair.paste(guest)
            pair.paste(app,(248,0))
            pair.save(out / ("settings-"+name+".png"))
            # Skip variable network and time indicators. Softkey differences count.
            diff = ImageChops.difference(guest,app).crop((0,22,240,320))
            error = sum(ImageStat.Stat(diff).mean)/3
            print(name, "mean absolute channel difference", round(error,2))


if __name__ == "__main__":
    main()
