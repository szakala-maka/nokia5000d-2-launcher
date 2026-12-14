# RM-362 firmware workbench for Windows x64

This separate development tool runs the original ARM and Thumb code from a supplied Nokia update. The Android launcher runs independently. **Normal startup is incomplete.** You can inspect firmware-drawn diagnostic screens and measure UI layouts. There is no interactive standby, main menu or keypad yet.

## Start

1. Download the [Windows workbench ZIP](https://github.com/szakala-maka/nokia5000d-2-launcher/releases/download/v0.5.0-shell-preview/RM362-Firmware-Workbench-v0.5.0-x64.zip) and extract the entire folder.
2. Extract your own Nokia update separately. Keep the matching files together. For example, use `rm362__03.50.mcusw`, `rm362__03.50.ppm_ej` and `rm362__03.50.image_ej_blu`. Version 05.45 uses region EL. Choose the colour before opening the MCU. Only original, trusted files should be used.
3. Open **Start RM362.cmd**, choose **Open .mcusw** and select the MCU file. The loader checks the MCU hash, A2 records and decoded image. It loads the adjacent language and content images for boot. Firmware is excluded from the download.
4. Choose **test** under Battery ID, then **Cold boot**. The emulator starts a new machine with a volatile copy of flash. The original software selects Test mode. Try **local** for Local mode. The **normal** setting currently reaches a white LCD. **Resume** advances the existing machine by up to 512 idle events. Save the captured LCD as a PNG or export a JSON trace.
5. The **LCD diagnostics** tab runs individual drawing routines in fresh CPU instances. **Layout tables** runs and checks the guest layout routines. Select a row to highlight a rectangle. These outlines are drawn by the workbench. See [layout measurements](layout.md) for screen assignments and the two sets of IDs.

## Captures from cold boot

The left capture shows the 03.50 Test mode boot. The right shows 05.45 Local mode. Both come from the emulated LCD bus.

![03.50 Test mode](screens/firmware-test.png) ![05.45 Local mode](screens/firmware-local.png)

## What executes

The A2 loader applies the DCT4 word transform, pins both MCU builds by SHA-256 and starts execution at the big-endian ARM branch at `0x01000100` targeting `0x01080000`. Guest code initializes hardware, sets up vectors, issues flash commands, starts tasks and sends pixels through the LCD ports. Flash writes are discarded on each cold boot. There is no phone connection or firmware flashing.

| Component | Current model |
|---|---|
| UPP8M | Unicorn 2.1.4 ARM926 in big-endian mode. This instruction set is a superset of the handset's ARM7TDMI. Timing and exception delivery are approximate. |
| ROM | Selected ROM service returns and a copy routine at 0x00840000. The update omits the silicon ROM and per-device data. Some service calls are no-ops. |
| Memory | 32 MiB flash, decoded MCU view, raw alias, volatile Intel-style NOR commands, 4 MiB PSRAM and estimated on-chip memory ranges |
| Power and interrupts | Partial UEMCLite CBUS, GPIO loopback, battery ADC, power key, CTSI masks, timer compare and ARM IRQ entry. The scheduler runs until observed idle points. |
| DSP | High-level MDI mailbox with two 350-word rings, presence and clock responses. The Lead3 DSP program does not run. Many requests lack replies. |
| LCD | DCS windows and pixel transfers through 0x03400000 and 0x03400020. ID reads return zero so the firmware uses its fallback driver. The full window starts at (2,1). Boot diagnostic text appears two pixels left and one pixel above the isolated rendering. Actual panel alignment remains unverified. |

The emulator lacks full SIM, HAZE, RF, audio, Bluetooth, camera, keypad and power-management hardware. Startup timing, product configuration and chip identities remain approximate. No booted UI screenshot has been used to claim menu parity. The [launcher screenshots](screens/menu.png) come from Android. Measured frame and cell rectangles in the launcher come from the original firmware routines run in isolation.

## Reproduce

From the extracted Windows kit, run the following in PowerShell.

```powershell
.\runtime\python.exe .\source\window.py C:\RM362\rm362__03.50.mcusw --battery test --verify test.json
.\runtime\python.exe .\source\check.py C:\RM362\rm362__03.50.mcusw
```

The checks compare guest diagnostics against bitmap decoding, exercise every RGB565 value at both pixel positions, compare both layout banks to a second decoder, and cold boot three battery conditions. These are regressions for the current model. They cannot establish accuracy against physical hardware.

For source builds use Windows x64 CPython 3.12 with Tcl/Tk, a virtual environment and Unicorn 2.1.4. The packager needs a new destination directory. It verifies the corresponding Unicorn source archive before bundling it.

```powershell
python -m pip install unicorn==2.1.4
python tools/rm362/window.py
Invoke-WebRequest https://codeload.github.com/unicorn-engine/unicorn/tar.gz/refs/tags/2.1.4 -OutFile unicorn-2.1.4.tar.gz
python tools/rm362/package.py build/RM362-Firmware-Workbench-v0.5.0 unicorn-2.1.4.tar.gz
```

## References

- [Nokia service manual](https://www.manualslib.com/manual/3273054/Nokia-Rm-362.html?page=150) and [model-specific schematics](https://archive.org/download/Nokia_Service_Documents/5000+5000d-2+RM-362+RM-363.zip/) for the chipset and display.
- [ngfxe RM-362 research](https://github.com/defteame/ngfxe/blob/1d85f1e290adb6e08c26973f227fe7f7f15a2117/src/product-catalog/data/dct4/5000-rm362/facts.yaml), [UPP ROM](https://github.com/defteame/ngfxe/blob/1d85f1e290adb6e08c26973f227fe7f7f15a2117/src/emulator/libs/nodes/ngfxe-node-upp/src/bootrom.rs) and [DSP models](https://github.com/defteame/ngfxe/tree/1d85f1e290adb6e08c26973f227fe7f7f15a2117/src/emulator/libs/dsp) for family-level behavior.
- [TriX HWemu](https://github.com/g3gg0/TriX/tree/master/plugins/TriX_HWemu) for earlier UPP hardware registers and [nokia-recomp](https://github.com/sp00nznet/nokia-recomp/blob/3470247/recompiler/dct4decrypt.py) for the DCT4 matrices. See the [MIT notice](../tools/rm362/DCT4-LICENSE.txt).
- The workbench scripts under tools/rm362 are licensed under [GPL version 2](https://www.gnu.org/licenses/old-licenses/gpl-2.0.html). The ZIP includes the scripts, the Unicorn license and corresponding source, and runtime notices.
