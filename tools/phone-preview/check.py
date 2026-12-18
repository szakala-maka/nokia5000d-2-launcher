"""Compare the fixture and device-free ARM guest call panels at LCD scale."""
from pathlib import Path
from PIL import Image, ImageChops, ImageStat
import argparse

SCENES = [
    (0, "alert", "incoming", 209, 292),
    (1, "normal-out", "outgoing", 204, 292),
    (2, "normal-active", "active", 214, 283),
    (3, "muted", "muted", 214, 283),
    (4, "options", "options", 54, 292),
    (5, "filled", "filled", 158, 292),
    (6, "hold-ind", "held", 214, 283),
    (10, "silence", "silenced", 209, 292),
    (11, "answer-options", "answer-options", 150, 292),
    (12, "waiting", "waiting", 209, 292),
    (13, "number", "number", 168, 290),
    (14, "tones", "tones", 158, 292),
    (15, "volume", "volume", 96, 292),
    (16, "unmuted", "unmuted", 162, 292),
    (17, "mark", "mark", 214, 292),
    (18, "number-options", "number-options", 54, 292),
]


def check(guest, android, output):
    for scene, source, name, top, bottom in SCENES:
        firmware = Image.open(guest / (source + ".png")).convert("RGB")
        trial = Image.open(android / f"{scene}.png").convert("RGB")
        assert trial.width * 4 == trial.height * 3 and firmware.size == (240, 320)
        trial = trial.resize(firmware.size, Image.Resampling.NEAREST)
        # Compare only the panel. Network, wallpaper and battery state differ.
        # The animated strips and Calling dots can be on different frames.
        diff = ImageChops.difference(firmware, trial).crop((0, top, 240, bottom))
        error = sum(ImageStat.Stat(diff).mean) / 3
        print(f"{name} mean absolute channel error {error:.2f} / 255")
        assert error < (14 if scene in (0, 1, 10, 12) else 7), name
        if output:
            pair = Image.new("RGB", (488, 320), "#191d23")
            pair.paste(firmware)
            pair.paste(trial, (248, 0))
            output.mkdir(exist_ok=True, parents=True)
            pair.save(output / f"call-{name}.png")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--guest", type=Path, default=Path("build/call-lcd"))
    parser.add_argument("--android", type=Path, default=Path("build/phone-preview"))
    parser.add_argument("--output", type=Path)
    args = parser.parse_args()
    check(args.guest, args.android, args.output)
