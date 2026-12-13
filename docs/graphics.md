# Graphics and sound recovery

Run `python tools/graphics.py` from the repository root with Pillow installed. After [extracting the content images](content.md), run `python tools/stage.py` to update the selected app assets. Run the font tool separately. Raw results live in the local build directory.

The A2 container has a big-endian header length. Type 0x14 records contain a ten-byte header and a payload length in bytes 6–8. Removing the headers leaves a big-endian PPM with an ANIM chunk. The 1,296 records index 952 named NFIM resources and 344 legacy objects. Only the NFIM objects are rendered by this decoder. The original resource ID and local image number are different. See the generated index.tsv.

The BMP0 blocks contain tiled UCL NRV2B streams. The three pixel types are ARGB, RGB565 and 55X5 with a one-bit mask. The decoder recovers 1,307 frames and 16 complete MIDI sequences. Theme members with ordinary file extensions sometimes use the same NFIM container. Decode them by signature before using them on Android. Theme screen savers with frame tables are converted to looping GIFs.

The standby display, status bar and page navigation are reconstructed. The launcher uses the original grid icons, list icons, backgrounds, highlights, fonts, sounds and wallpapers. PPM images 112 and 113 are wait-spinner frames. There is no evidence for treating them as page transitions. No MCU instructions are executed. This is a reconstruction from data resources, not a recovered implementation of the MCU menu code.
