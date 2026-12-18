"""Recover only the transport buttons from the 03.50 Voice recorder captures."""
from pathlib import Path

from PIL import Image

target = Path("app/src/main/assets/recorder")
target.mkdir(parents=True, exist_ok=True)

# The 42x42 QGN_VB_REC_* graphics are rounded. The running recorder uses
# rectangular buttons, with a green focus border and a distinct disabled Stop.
for frame, left, right, focus in (
    (13, "record", "disabled", 0),
    (37, "record", "disabled", 1),
    (40, "pause", "stop", 1),
    (43, "pause", "stop", 0),
):
    with Image.open(f"build/liverec14-{frame}.png") as lcd:
        if lcd.size != (240, 320):
            raise ValueError(f"Unexpected LCD size for frame {frame}")
        for column, name in enumerate((left, right)):
            x = 75 + 45 * column
            button = lcd.crop((x, 208, x + 45, 243))
            if column == focus:
                name += "-focus"
            button.save(target / f"{name}.png", optimize=True)
