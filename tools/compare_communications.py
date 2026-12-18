"""Compare synthetic offline 03.50 and Nokia5000Preview captures at LCD size."""
from pathlib import Path
from PIL import Image, ImageChops, ImageStat

PAIRS = [
    ("mail-count", "mail-lcd/messagesd", "mail17-messaging"),
    ("mail-inbox", "mail-lcd/inboxd", "mail17-inbox"),
    ("mail-reader", "mail-lcd/openD", "mail17-reader"),
    ("mail-reply", "mail-lcd/viewerD", "mail17-actions"),
    ("mail-seen", "mail-lcd/readD", "mail17-seen"),
    ("mail-options", "mail-lcd/optionsD", "mail17-list"),
    ("mail-editor", "mail-lcd/body", "folders17-body"),
    ("mail-edit-options", "mail-lcd/opts", "folders17-opts"),
    ("mail-save", "mail-lcd/savewhere", "folders17-savewhere"),
    ("mail-drafts", "mail-lcd/drafts", "folders17-drafts"),
    ("mail-mark", "mail-lcd/mark", "folders17-mark"),
    ("log-all", "log-lcd/logall", "mail17-log"),
    ("log-missed", "log-lcd/missed", "mail17-missed"),
    ("log-view", "log-lcd/view", "comm-call-detail"),
]

# Only compare regions with matching text and state. Exclude live fields and scroll thumbs.
REGIONS = {
    "mail-reader": (2, 55, 222, 292),
    "mail-reply": (3, 61, 223, 285),
    "mail-options": (0, 48, 224, 292),
    "mail-edit-options": (3, 61, 223, 285),
    "mail-save": (3, 189, 223, 285),
    "log-view": (3, 48, 27, 72),
}


def compare(out):
    out.mkdir(exist_ok=True, parents=True)
    for name, guest, shot in PAIRS:
        arm = Image.open(f"build/{guest}.png").convert("RGB")
        phone = Image.open(f"build/screens/{shot}.png").convert("RGB")
        assert arm.size == (240, 320) and phone.size == (480, 640)
        phone = phone.resize(arm.size, Image.Resampling.NEAREST)
        pair = Image.new("RGB", (488, 320), "#191d23")
        pair.paste(arm)
        pair.paste(phone, (248, 0))
        pair.save(out / (name + ".png"))
        if name in REGIONS:
            delta = ImageChops.difference(arm, phone).crop(REGIONS[name])
            print(name, "mean absolute RGB error", *(round(v, 2) for v in ImageStat.Stat(delta).mean))


if __name__ == "__main__":
    compare(Path("build/communications-pairs"))
