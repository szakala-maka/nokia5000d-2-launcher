"""Reproduce the 03.50 startup resources and disabled application-menu selection."""
from pathlib import Path
from hashlib import sha256
from PIL import Image
import argparse

parser=argparse.ArgumentParser(description=__doc__)
parser.add_argument("--check",action="store_true")
args=parser.parse_args()
assets=Path("app/src/main/assets")
startup=Path("build/startup22")
score=(startup/"wakeup.mid").read_bytes()
assert sha256(score).hexdigest()=="ead12d740f9fb87e313d759b2a07404cffb80d2a799e9bdf178a57d4154a7f8e"
assert score==Path("build/0350/graphics/4.mid").read_bytes()
logo=Image.open(startup/"startup.png").convert("RGB")
assert sha256(logo.tobytes()).hexdigest()=="d2521a08dcf2580da36e0496c906dd6f3d04922b589053e9cb0b1fa3547c0cc1"
# Focused Delete folder. Preserve the edge columns, repeat the two-pixel LCD
# pattern in the interior to remove the foreground label.
bar=Image.open("build/apps22/reference/opt2.png").convert("RGB").crop((3,93,223,125))
for x in range(2,184,2):
    bar.paste(bar.crop((184,0,186,32)),(x,0))
for name,pic in [("art/suite-disabled.png",bar),("startup/startup.png",logo)]:
    path=assets/name
    if args.check:
        assert Image.open(path).convert("RGB").tobytes()==pic.tobytes(),name
    else:
        path.parent.mkdir(parents=True,exist_ok=True)
        pic.save(path)
dest=assets/"startup/wakeup.mid"
if args.check:
    assert dest.read_bytes()==score
else:
    dest.write_bytes(score)
print("Wakeup MIDI, 240x320 start-up and disabled highlight verified")
