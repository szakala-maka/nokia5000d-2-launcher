"""Compare the fixture and device-free ARM guest call panels at LCD scale."""
from pathlib import Path
from PIL import Image, ImageChops, ImageStat
import argparse
import subprocess
import time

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


# Label rectangles exclude the animated progress strips and calling dots.
TEXT = {
    "incoming": (28,213,220,272), "silenced": (28,213,220,272),
    "waiting": (28,213,220,272), "outgoing": (28,210,97,270),
    "active": (28,220,230,280), "muted": (28,220,230,280),
    "held": (28,220,230,280), "filled": (5,162,232,288), "tones": (5,162,232,288),
}


def ink(image, box, color):
    # Grey softkey ink alternates in the low blue bits on the guest LCD.
    crop = image.crop(box)
    channel = crop.convert("L") if color == 0 else crop.getchannel("R")
    return channel.point(lambda v: 255 * (v == color))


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
        if name in TEXT:
            assert ink(firmware, TEXT[name], 0).tobytes() == ink(trial, TEXT[name], 0).tobytes(), name
        if name in ("options", "answer-options", "mark", "number-options"):
            for i in range((bottom - top) // 32):
                y = top + 7 + 32*i
                box = (5, y, 210, y+32)
                color = 255 if i == 0 else 206
                expected = ink(firmware, box, color)
                assert expected.histogram()[255] > 100
                assert expected.tobytes() == ink(trial, box, color).tobytes(), (name, i)
        softkeys = (0, 294, 240, 320)
        assert ink(firmware, softkeys, 206).tobytes() == ink(trial, softkeys, 206).tobytes(), name
        if output:
            pair = Image.new("RGB", (488, 320), "#191d23")
            pair.paste(firmware)
            pair.paste(trial, (248, 0))
            output.mkdir(exist_ok=True, parents=True)
            pair.save(output / f"call-{name}.png")


def capture(serial, directory):
    """Use only the separately installed fixture and fictional call scenes."""
    def adb(*args):
        return subprocess.check_output(["adb", "-s", serial, *args], timeout=90)

    if b"Nokia5000Preview" not in adb("emu", "avd", "name").splitlines():
        raise ValueError("This capture requires the dedicated Nokia5000Preview AVD")
    directory.mkdir(exist_ok=True, parents=True)
    for scene, *_ in SCENES:
        result = adb("shell", "am", "start", "-S", "-W", "-n",
                     "org.retro.nokia.fixture/org.retro.nokia.PhonePreview", "--ei", "scene", str(scene))
        if b"Status: ok" not in result:
            raise RuntimeError(f"Unable to open preview scene {scene}")
        time.sleep(1.3)
        if b"PhonePreview" not in adb("shell", "dumpsys window | grep mCurrentFocus"):
            raise RuntimeError("The call fixture lost focus")
        (directory/f"{scene}.png").write_bytes(adb("exec-out", "screencap", "-p"))
        print("Captured", scene, flush=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--guest", type=Path, default=Path("build/call-lcd"))
    parser.add_argument("--android", type=Path, default=Path("build/phone-preview"))
    parser.add_argument("--output", type=Path)
    parser.add_argument("--capture", metavar="SERIAL", help="capture the installed preview fixture first")
    args = parser.parse_args()
    if args.capture:
        capture(args.capture, args.android)
    check(args.guest, args.android, args.output)
