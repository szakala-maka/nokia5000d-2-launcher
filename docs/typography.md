# RM-362 typography and English UI text

## Original menu text in 0.20.0

Each comparison shows **03.50 EJ firmware on the left, Android 0.19.0 in the middle and Android 0.20.0 on the right**. The emulator ran Blue Impressions. Android captures are from the signed APKs on the same 480 × 640 test device, sampled at the 240 × 320 LCD size. The operator, clock and battery depend on the device. The guest menu shows an ellipsis before its counter settles.

![Main menu comparison](screens/type-menu.png)

![Settings comparison](screens/type-settings.png)

The signed app matched the solid text masks of 11 sampled labels, including Gallery, Apps., Profiles, the selection number and both Settings softkeys. Mean absolute RGB channel difference from the firmware fell from 2.54 to 1.40 on Menu and from 3.18 to 1.36 on Settings, on a 0–255 scale. The measurement includes all pixels from row 22 through 319. It includes the artwork and softkeys. Android blends partial coverage into its own canvas, so colour rounding at edges can still differ from the original RGB565 display.

Across 46 additional Settings comparisons the mean difference fell from 3.99 to 2.82. All 46 moved closer to the firmware. These samples include all six branches in the [system settings checks](settings.md#system-settings). Security and Authority certificates retain the largest differences because the virtual Android SIM and trust store supply different data.

The first image below shows the original negative bearing on the A in Access points and Activate. The second shows the corrected start position of Add new device at x = 28. Android retains an Options shortcut for system Bluetooth settings.

![Access points comparison](screens/type-access-points.png)

![Paired devices comparison](screens/type-paired.png)

### Seven font roles

The offline tool boots the original firmware, follows the font handles seen at `0x013D5412` and asks the original Thumb routine at `0x013F419F` for individual glyphs. Two independent runs produced identical metrics and masks for all 4,234 records. A separate trace checked 292 calls during normal screen drawing, covering 110 distinct glyphs. The launcher loads only a PNG and a compact metric table for these roles. It composes names, numbers, times and other changing text at runtime.

| Role | Handle | Face | Glyph records | Example pen position |
|---|---|---|---:|---|
| Labelled grid | 0x1009 | CNDS | 736 | Centred at x = 37, 111 or 185, y = 125, 206 or 287 |
| Title and side softkeys | 0x1411 | STSB | 752 | Title x = 2, y = 39. Keys y = 316 |
| Centre softkey | 0x1811 | STSB | 752 | Centre x = 120, y = 315 |
| List rows and in-call labels | 0x1801 | RGLR | 661 | First Settings row x = 48, y = 72 |
| Detail and item number | 0x1401 | RGLR | 661 | Selection number ends at x = 239, y = 39 |
| Small status time | 0x1001 | RGLR | 661 | Right edge x = 240, y = 16 |
| Standby time | 0x1219 | DIGI | 11 | Start x = 195, y = 32 |

The descriptor gives height, distance above the pen, width, mask type and signed left and right bearings. Each row packs two four-bit samples per byte with the high nibble first. Each glyph advances by its width plus both bearings. At the start of a line, a negative bearing adds a small inset. Including that inset when centring fixes the one-pixel difference seen in Answer, Activate and Add. Mid-word negative bearings remain intact. The Android drawing API in `MenuType` takes the row immediately below the guest pen as its baseline argument.

The clock uses 10 pixels per digit and 5 for the colon. The independent [clock check](../tools/rm362/clock_lcd.py) sets seven times with simulated keys and hides the clock to obtain the background. Replaying the four-bit masks with the guest colour arithmetic matched all 7,560 RGB samples. That check covers the offline Blue Impressions clock. On Android the status test checks the actual time's five cells and the packed coverage of every digit.

### Reproduce the comparison

Use the [firmware workbench](firmware.md) dependencies and run `tools/earlier.py` to prepare your own 03.50 image and face tables. From the project root in PowerShell, run

```powershell
$env:PYTHONPATH="build/arm-tools;tools/rm362"
.venv/Scripts/python.exe tools/rm362/font_lcd.py
.venv/Scripts/python.exe tools/rm362/clock_lcd.py
.venv/Scripts/python.exe tools/menu_fonts.py
```

The first tool writes LCD captures and seven JSON exports under `build/font-lcd`. The last packs `font/menu.png` and `font/menu.bin`. Neither the JSON files nor the firmware workbench is needed to build Android from the repository. For a signed-build comparison, follow [compare_type.py](../tools/compare_type.py) to preserve the old captures before the upgrade, then repeat the same Android key sequences. Use [the call preview](communications.md#call-screens) for fictional call states.

## TrueType fallback and 05.45 extraction

Run `.venv/Scripts/python.exe tools/typography.py` from the repository root.
The only nonstandard dependency is Pillow. The input is the local
`RM-362 v.05.45 5000/rm362__05.45.ppm_el` dated 11 December 2008.
Its SHA-256 is `d6b418a4d7ac21fa93f44a428bee90a0bf0b65ed864e6990efaa852986e91607`.

### Recovered 05.45 fonts

The five VFNT resources are intact TrueType files. Each starts 64 bytes into
its subchunk. All use 2,048 units per em. The script preserves the original
bytes and checks each table checksum and the whole-font sum `0xB1B0AFBA`.

| Tag | Family from the font | Glyphs | Bytes | Output directory |
| --- | --- | ---: | ---: | --- |
| DIGI | Nokia Digi | 160 | 56,664 | app/src/main/assets/font |
| CNDS | Nokia Sans Cn S40 | 930 | 182,184 | build/typography |
| RGLR | Nokia Sans S40 | 925 | 196,664 | app/src/main/assets/font |
| STSB | Nokia Sans Title SemiBold S40 | 929 | 183,424 | app/src/main/assets/font |
| SBNL | Nokia Sans Title SemiBold S40A | 1,199 | 382,496 | build/typography |

Filenames use the tag followed by `.ttf`. These sizes describe the 05.45 extraction. Running `tools/typography.py` writes its three selected fonts directly to the asset directory. Run `tools/earlier.py` afterwards to stage the 03.50 files used by the launcher. Their combined size is 382,980 bytes before compression. They provide fallback and other text sizes. The OPTI subchunk maps code point ranges to
faces. For example, it associates ASCII letters with CNDS, RGLR and STSB
and only a subset with DIGI. SBNL covers additional scripts including Arabic.
The extractor records per-face hashes, metrics and hinting ranges in
`build/typography/report.json`. These files come from the supplied firmware.
Check redistribution rights before publishing the fonts or an APK containing them.

## Drawing fallback text on a 240 × 320 logical canvas

`NokiaFont(Context)` loads the three app assets once. Use `width(s, size, bold)`
for layout and `draw(canvas, s, x, baseline, size, bold, color)` for a single
line. The renderer uses RGLR for regular and STSB for bold. For numeric time,
use `clockWidth(s, size)` and `drawClock(canvas, s, x, baseline, size, color)`.
Draw AM/PM and longer labels separately in a text face if needed.
Coordinates and font sizes are logical pixels. The baseline is the alphabetic
baseline. A shared Paint is used on the drawing thread.

The following are suggested starting sizes. The PPM did not establish the
original size for each screen. Widths and ink bounds below are Pillow measurements
of these files. Use the Android methods for actual alignment on device.

| Use | Face and size | Sample | Advance | Top and bottom relative to baseline |
| --- | --- | --- | ---: | ---: |
| List row | RGLR 16 | Settings | 56 | −10 to +3 |
| Large row | RGLR 18 | Applications | 94 | −11 to +3 |
| Softkey | STSB 16 | Options | 48 | −10 to +2 |
| Heading | STSB 20 | Settings | 65 | −14 to +3 |
| Clock | DIGI 36 | 12:45 | 89 | −30 to 0 |
| Clock | DIGI 42 | 08:39 | 103 | −36 to 0 |

`build/typography/specimen.png` compares monochrome rendering on the left with
grayscale on the right. All five fonts' gasp tables request grayscale through
8 pixels per em, grid fitting alone from 9 to 24 and both above 24. The Android
renderer enables hinting and antialiasing to keep strokes legible across device
scales. Rasterization, kerning and fallback for missing glyphs depend on Android.
A line containing unsupported characters or combining marks goes through Android text shaping. The comparison above covers the seven fixed menu roles in the offline guest. Physical handset output remains unverified.

## English strings

`build/typography/english.json` contains 7,589 slots in storage order after
the language name. There are 285 empty slots and 5,784 distinct nonempty
strings. Duplicates, original capitalization, percent placeholders, line breaks,
soft hyphens and Unicode controls are preserved. The indices below are
zero-based JSON array positions. They establish wording only. They do not
establish menu order, enabled features or a binding to a particular softkey.

| EN00 positions | Text in the same order |
| --- | --- |
| 3469, 6902, 6904 | Go to, Menu, Names |
| 6909, 6918, 6876, 6890 | Options, Select, Back, Exit |
| 3417, 3461, 3462, 3463 | Main menu view, Grid, Grid with labels, List |
| 2787, 2786, 6068, 1643 | Messaging, Contacts, Log, Settings |
| 3467, 3459, 1787, 3470 | Gallery, Media, Organiser, Applications |
| 2788, 6772, 6773 | Web, SIM services, SIM servs. |
| 6528–6532 | Silent, Meeting, Outdoor, Pager, General |
| 4910, 4911 | Analogue clock, Digital clock |

`build/typography/common.json` separately holds 201 shared COMM slots,
including `abc2` at 15, `Invalid date` at 26 and `Saved` at 45. The app
does not need these reference JSON files in its assets.

### Decoding and validation

1. Remove the DCT4 envelope and 10-byte flash headers. Check addresses,
   header sums and payload sums before assembling the contiguous PPM.
2. Read big-endian aligned chunks from PPM offset `0x44`. Verify TEXT
   at `0x44` and VFNT at `0x2baaf0` by summing their 32-bit words after
   the checksum field. Offsets refer to reconstructed PPM bytes.
3. COMM uses one-byte UTF-16 code unit counts ending in `FF` and UTF-16BE
   payloads. EN00 starts with a 512-byte dictionary after its 16-byte header.
   Slots 0–74 are BMP literals. Resolve the pairs in slots 254 down to 75.
   The last pair `4B FF` gives the literal count and escape code. An escaped
   code unit is stored as `FF` followed by two big-endian bytes.
4. Each EN00 length byte accounts for itself and that many encoded bytes.
   Stop when their total accounts for the complete remaining subchunk.
   The first entry expands to `English` and a NUL. The other entries consume
   exactly 86,121 bytes. The first is “Default profile selected” and the
   last is “Lets you modify the connection settings.”

The script validates selected string boundaries and loads all fonts with
Pillow. Re-extraction reproduced the same English JSON byte for byte. Flipping
the last flash payload byte in memory triggered a checksum error. Standalone
compilation of NokiaFont.java against the Android 35 SDK passed.
