# Graphics and sound recovery

Run `python tools/graphics.py` from the repository root with Pillow installed. After [extracting the content images](content.md), run `python tools/stage.py` to update the selected app assets. Run the font tool separately. Raw results live in the local build directory.

The A2 container has a big-endian header length. Type 0x14 records contain a ten-byte header and a payload length in bytes 6–8. Removing the headers leaves a big-endian PPM with an ANIM chunk. The 1,296 records index 952 named NFIM resources and 344 legacy objects. Only the NFIM objects are rendered by this decoder. The original resource ID and local image number are different. See the generated index.tsv.

The BMP0 blocks contain tiled UCL NRV2B streams. The three pixel types are ARGB, RGB565 and 55X5 with a one-bit mask. The decoder recovers 1,307 frames and 16 complete MIDI sequences. Theme members with ordinary file extensions sometimes use the same NFIM container. Decode them by signature before using them on Android. Theme screen savers with frame tables are converted to looping GIFs.

## Legacy status graphics

After `tools/earlier.py`, use `python tools/status_art.py` from the project root. This decodes four legacy ANIM records from the 03.50 EJ PPM. The separate Windows tool generated the [standby reference](screens/firmware-standby.png) by booting the firmware. Its Blue Impressions LCD pixels supply the palette and verify the opaque masks.

| Record | Object | Size | LCD origin | Visible mask pixels checked |
|---|---|---|---|---|
| 995 | Antenna | 10 by 22 | 2, 0 | 81 |
| 992 | Four battery frames | 24 by 22 | 38, 0 | 340 for the full frame |
| 370 | Wired headset | 27 by 22 | 64, 0 | 217 |
| 993 | Four signal bars | 5 by 22 each | Starting at 14, 0 | No reception in the captured guest |

The 12-byte frame directory contains relative offsets to the encoded image and its one-bit mask. Type 9 stores a prefix table, type 14 uses runs, and the type 13 reader recognises only the two short bars in this build. Their dot colour is inferred from the taller bars. Signal positions and battery thresholds are estimates. The Android launcher reads Android battery and signal levels. It shows the wired headset symbol when Android reports wired headphones or a headset. The guest has a known false headset indication on boot. Bluetooth uses the recovered Bluetooth list symbol as an approximation.

## Colour and clock checks

Blue Impressions specifies `0xcccccc` for normal text and `0xffffff` for highlighted text in `theme_descriptor.xml`. The LCD path quantises normal text to (206, 207, 206) or (206, 207, 207) depending on the pixel position. Android uses the former. Disabling Android's default keyboard focus highlight on the full-screen View restores the expected foreground and wallpaper brightness.

The time on the captured standby screen occupies y = 11 through 32. `tools/menu_fonts.py` rasterises Nokia Digi into a 45-pixel field using a 10-pixel advance per digit and 5 for the colon. For a regression check, run `python tools/check_status.py` after the default 480 by 640 smoke test. It checks the original antenna and battery masks against Android screenshots, samples the selected and unselected text and verifies the clock height.
