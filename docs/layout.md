# RM-362 layout rectangles

[The layout reader](../tools/rm362/layout.py) runs three big-endian Thumb entry points in Unicorn. The firmware selects a profile at `0x0142A14C`, opens a template at `0x0142A20C` and reads each zone at `0x0142A2AE`. The reader checks the decoded MCU's SHA-256 before execution. These addresses apply to 03.50. The 05.45 entry points are `0x014557F0`, `0x01455898` and `0x0145593A`, with the profile directory at `0x01A08FB4` and the active bank at `0x0306421C`.

## Reproduce the checks

From the repository root, use Python with Unicorn (tested with 2.1.4) and your extracted update file. The importable reader itself only needs the standard library and Unicorn. If you already have the decoded image beginning at `0x01000000`, pass its bytes directly to `read_layouts`.

```python
from tools.rm362.flash import Firmware
from tools.rm362.layout import read_layouts

mcu = Firmware.load("build/0350/rm362__03.50.mcusw").mcu
banks = read_layouts(mcu)
print([(len(bank), sum(map(len, bank.values()))) for bank in banks])
print(banks[0][0x1281])
```

Each bank maps integer template IDs to ordered lists of `(zone_id, slot, x, y, width, height)`. Coordinates are signed. Some templates contain zero-sized entries or overlapping alternatives. Preserve them and the empty template `0x1552` in bank 1.

| Bank | Selector used | Templates | Rectangles | Example scrollbar in template `0x75` |
|---|---|---:|---:|---|
| 0 | 1 | 604 | 5,526 | Right edge at x = 225 |
| 1 | 25 | 587 | 5,210 | Left edge at x = 0 |

The profile directory at `0x019F3598` contains eight 16-byte entries and a zero terminator. The last seven entries share the second pair of table pointers. The selected index is checked at `0x03062D54`. The reader probes each index from 1 to the last decoded template in each bank and follows the returned cursor to zero.

An independent decoder walks the table using header lengths. The pointers at offsets 4 and 8 of each profile identify the zone and rectangle tables. Each four-byte header contains its own word index, a one-byte count and a flag byte. Each following record contains a 16-bit zone ID, a variant byte and a slot byte. The rectangle starts at byte offset `4 * (zone_id + 2 * variant - 1)` from the rectangle table. The ROM stores width before height. The routine returns height before width. The reader checks all IDs and all six fields, including record order, before returning. Both methods agreed on all 10,736 rectangles in 03.50. Repeating the checks on 05.45 gave 612 templates with 5,640 zones and 595 templates with 5,324 zones.

Comparing the ordered bounds of all zones in bank 0 gives the following unique matches across versions. The identifiers change between builds.

| Layout | 03.50 | 05.45 |
|---|---|---|
| Frame | 0x75 | 0x62D |
| Labelled cell | 0x1281 | 0x6E |
| Plain cell | 0x13CF | 0x1BC |
| Profiles | 0x130F | 0xFC |
| List | 0x127E | 0x6B |
| Applications | 0x17E3 | 0x5D4 |
| Detail | 0x1654 | 0x441 |
| Popup | 0xA14 | 0xFD5 |
| Single | 0x16F7 | 0x4E6 |

## Android rendering

[Screen.java](../app/src/main/java/org/retro/nokia/Screen.java) uses bank 0 coordinates in a 240 × 320 logical display. The firmware supplies the bounds in this table. The launcher assigns the roles using the [handset references](03.50.md), [booted UI](firmware.md) and asset sizes. The isolated routines do not tell us which template a running application chooses.

| Template | Zone IDs | Bounds as x, y, width, height | Launcher use |
|---|---|---|---|
| `0x75` | `0x5D`, `0xD8`, `0xF7` | (0, 0, 240, 46), (0, 48, 224, 244), (225, 48, 15, 244) | Header, list and scrollbar |
| `0x75` | `0x38`, `0x41`, `0x4A` | (2, 0, 10, 22), (13, 0, 24, 22), (38, 0, 24, 22) | Antenna, signal and battery slots |
| `0x75` | `0x76`, `0x7F`, `0x86` | (0, 294, 80, 26), (80, 294, 80, 26), (160, 294, 80, 26) | Softkey backgrounds |
| `0x75` | `0x91`, `0xAA`, `0xBD` | (2, 298, 76, 22), (82, 294, 76, 26), (162, 298, 76, 22) | Softkey labels |
| `0x1281` | `0x1D9`, `0x1DE` | (0, 0, 74, 61), (0, 63, 74, 18) | Grid icon and label within a cell |
| `0x13CF` | `0x1D9` | (0, 0, 74, 61) | Grid without labels |
| `0x93` | `0x156` | (0, 48, 240, 244) | Full-width content area |
| `0x16F7` | `0x1342`, `0x133F` | (35, 10, 170, 170), (20, 184, 200, 32) | Single view within full-width content |
| `0x127E` | `0x1D6`, `0x1D3` | (0, 0, 46, 60), (46, 0, 178, 60) | Main menu List view |
| `0x130F` | `0x661` | (0, 0, 224, 34) | Profiles row |
| `0x17E3` | `0x167C`, `0x1679`, `0x1676` | (1, 8, 43, 43), (44, 0, 180, 30), (44, 30, 180, 30) | Candidate Applications folder, name and size before checking the booted screen |
| `0x1654` | `0x11A0`, `0x119A`, `0x119D` | (2, 2, 43, 43), (47, 0, 177, 28), (47, 28, 177, 20) | Icon, title and detail in other lists |
| `0xA14` | `0xD9B`, `0xD9E` | (2, 176, 236, 114), (10, 182, 220, 102) | Folder opening popup and interior |

All nine grid images measure 74 × 61. A booted 03.50 capture places three columns at x = 0, 74 and 148. Earlier estimates used 75-pixel intervals. It places labelled rows at y = 48, 129 and 210, and uses a 61-pixel step without labels. The guest grid scroll thumb has a 61-pixel height. The blue highlight itself measures 74 × 80. The 03.50 Main menu view list offers List, Grid and Grid with labels. The Single artwork remains in the extracted resources. Font sizes, baselines, status artwork, scrolling behavior and animation timing remain reconstructions. Android expands the content area on taller displays and keeps keypad navigation. The app uses fixed coordinates and requires no MCU or Unicorn at runtime.


## Normal boot observations

| Original 03.50 LCD | Android launcher |
|---|---|
| ![Firmware menu](screens/firmware-menu.png) | <img src="screens/menu.png" width="240" alt="Android menu"> |
| ![Firmware profiles](screens/firmware-profiles.png) | <img src="screens/profiles.png" width="240" alt="Android profiles"> |
| ![Firmware applications](screens/firmware-applications.png) | <img src="screens/applications.png" width="240" alt="Android applications"> |
| ![Firmware standby](screens/firmware-standby.png) | <img src="screens/standby.png" width="240" alt="Android standby"> |

The Android captures use a 480 by 640 test device. Its clock, operator, signal and battery indicators reflect Android state. The Nokia boot has no SIM. The first menu frame shows an ellipsis until the selection number appears after a short delay.

The [03.50 captures](firmware.md#captures-from-cold-boot) show the original grid with Apps. abbreviated, a centred Gallery selection, and a 60-pixel Settings list. Profiles has 34-pixel rows. Its right softkey returns to Settings. In Applications the label starts near x = 60. The handset displays 685 kB and 677 kB for its original suites. The native launcher uses those historical size labels.

The menu font sheet is built by running `python tools/menu_fonts.py` after `tools/earlier.py`. It rasterizes monochrome ASCII from the original fonts at logical display resolution. The inferred sizes use CNDS 16 for grid text, STSB 20 for titles and outer softkeys, STSB 24 for the centre key and RGLR 24 for large list entries. The app lays out live strings and falls back to native Android type for other characters.


## Keypad comparisons in 0.7.1 and 0.11.1

Each pair shows the **booted 03.50 EJ LCD on the left** and **Android on the right**. The standby pair uses Android 0.11.1 and a firmware capture after the operator and date appeared. The remaining pairs use 0.7.1. The emulator ran Blue Impressions with no SIM. The Android test device used its own clock and telephony state. Android screenshots were reduced from 480 by 640 to LCD size using nearest-neighbour sampling. The [status graphics and colour checks](graphics.md#legacy-status-graphics) cover the default Blue Impressions theme. Signal bars and a carrier name appear on Android, while the firmware reports no SIM and a simulated headset. Text spacing, background quantisation and some icons still differ.

| Menu | Original and Android |
|---|---|
| Standby | ![Standby comparison](screens/compare-standby.png) |
| Messaging | ![Messaging comparison](screens/compare-messaging.png) |
| Contacts | ![Contacts comparison](screens/compare-contacts.png) |
| Log | ![Log comparison](screens/compare-log.png) |
| Gallery | ![Gallery comparison](screens/compare-gallery.png) |
| Last Gallery folder | ![Last Gallery folder comparison](screens/compare-gallery-end.png) |
| Media | ![Media comparison](screens/compare-media.png) |
| Organiser | ![Organiser comparison](screens/compare-organiser.png) |
| Games | ![Games comparison](screens/compare-games.png) |
| Collection | ![Collection comparison](screens/compare-collection.png) |
| Go to | ![Go to comparison](screens/compare-goto.png) |
| Main menu view | ![Main menu view comparison](screens/compare-views.png) |
| List view | ![List view comparison](screens/compare-menu-list.png) |

To repeat the comparison, boot the blue 03.50 update following [the workbench guide](firmware.md). Press Enter at standby, use arrows to highlight each item, then Enter to select it. Press F2 to return. In Gallery press Up from the first row to reach Received files. In Applications open each folder. Open Go to with F1 from standby. In Menu press F1, Enter to see the three views, then Up twice and Enter for List. On a dedicated Android test device run `tools/smoke.py SERIAL` and `tools/menu_smoke.py SERIAL` with the default layout. The latter briefly edits the menu and restores it. Screenshots are saved in `build/screens`.

The firmware's first nine entries occupy the labelled grid. The guest exposed Net monitor at position ten after scrolling. Availability on a production handset is unverified. The Android counterpart is optional and limited to operator and data totals. Go to offers a subset of the firmware shortcut catalogue. Historical dates and sizes in Games and Collection describe the original installation.
