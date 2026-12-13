# RM-362 typography and English UI text

Run `.venv/Scripts/python.exe tools/typography.py` from the repository root.
The only nonstandard dependency is Pillow. The input is the local
`RM-362 v.05.45 5000/rm362__05.45.ppm_el` dated 11 December 2008.
Its SHA-256 is `d6b418a4d7ac21fa93f44a428bee90a0bf0b65ed864e6990efaa852986e91607`.

## Recovered fonts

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

Filenames use the tag followed by `.ttf`. The app packages 436,752 bytes of
font data before compression. The OPTI subchunk maps code point ranges to
faces. For example, it associates ASCII letters with CNDS, RGLR and STSB
and only a subset with DIGI. SBNL covers additional scripts including Arabic.
The extractor records per-face hashes, metrics and hinting ranges in
`build/typography/report.json`. These files come from the supplied firmware.
Check redistribution rights before publishing the fonts or an APK containing them.

## Drawing on a 240 × 320 logical canvas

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
Original handset pixel output has not been verified.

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
