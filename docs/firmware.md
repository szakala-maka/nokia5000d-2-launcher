# RM-362 firmware workbench for Windows x64

This separate development tool runs the original ARM and Thumb code from a supplied Nokia update. The Android launcher runs independently. Both tested Blue Impressions updates reach the original standby and main menu. The emulator advances the hardware in batches, pausing between keys. It has no persistent flash or audio output.

## Start

1. Extract the separately distributed Windows workbench ZIP, or follow the source build steps below. GitHub release assets are Android APKs only.
2. Extract your own Nokia update separately. Keep the matching files together. For example, use `rm362__03.50.mcusw`, `rm362__03.50.ppm_ej` and `rm362__03.50.image_ej_blu`. Version 05.45 uses region EL. Choose the colour before opening the MCU. Only original, trusted files should be used.
3. Open **Start RM362.cmd**, choose **Open .mcusw** and select the MCU file. The loader checks the MCU hash, A2 records and decoded image. It loads the adjacent language and content images for boot. Firmware is excluded from the download.
4. Choose **normal** under Battery ID, then **Cold boot**. The emulator starts a new machine with a volatile copy of flash. Wait for the bottom status line to say **Ready** after each action. The LCD starts white while the phone tries to find a SIM.
5. Press **Enter** at the no-SIM prompt. Allow a few minutes on slower machines for the logo and first-time flash initialization. Press **Enter** at the headphone prompt, **F2** at Date and time settings and **Enter** to dismiss the confirmation. Press **Enter** from standby for Menu.

Use the arrow keys, Enter, F1 and F2 for the D-pad, centre and softkeys. Backspace also activates the right softkey. Use the number row for digits. Space advances 40 events for animations and notifications. Use the first tab for keyboard control. Save the captured LCD as a PNG or export a JSON trace. If a sequence stalls, cold boot starts over.

Choose **test** or **local** for a service screen. The **LCD diagnostics** tab runs individual drawing routines in fresh CPU instances. **Layout tables** runs and checks the guest layout routines. Select a row to highlight a rectangle. These outlines are drawn by the workbench. See [layout measurements](layout.md) for screen assignments and the two sets of IDs.

## Captures from cold boot

These are original 03.50 firmware frames from a normal boot with blue content. The headset indication is a hardware modeling artifact. The phone starts with its default 2008 date.

![SIM prompt](screens/firmware-sim.png) ![Standby](screens/firmware-standby.png) ![Menu](screens/firmware-menu.png)

![Media selected](screens/firmware-media-focus.png) ![Web](screens/firmware-web.png)

![Settings](screens/firmware-settings.png) ![Profiles](screens/firmware-profiles.png) ![Applications](screens/firmware-applications.png)

The left capture shows the 03.50 Test mode boot. The right shows 05.45 Local mode. Both come from the emulated LCD bus.

![03.50 Test mode](screens/firmware-test.png) ![05.45 Local mode](screens/firmware-local.png)

## Offline call captures

The separate source tool `tools/rm362/call_lcd.py` boots the verified 03.50 EJ blue image and feeds fictional call events to the original applications. It has no connection to a modem or to Android. The in-memory no-SIM editor provides entry to the outgoing application. The tool supplies the normal call mode, fictional number 555 and connected or held state to the guest. The ARM code draws the LCD. In the incoming experiment the wake key also opens Camera underneath the panel. This explains the rotated text behind the incoming overlay in the [comparisons](communications.md#call-screens).

Use the source environment with Unicorn 2.1.4 and Pillow. Put the three extracted blue files under `build/0350` or pass the MCU location with `--mcu`. Each command starts a new cold boot and saves 240 by 320 PNGs under `build/call-lcd`.

```powershell
python tools/rm362/call_lcd.py outgoing
python tools/rm362/call_lcd.py editors
python tools/rm362/call_lcd.py hold
python tools/rm362/call_lcd.py silence
python tools/rm362/call_lcd.py answer-options
python tools/rm362/call_lcd.py waiting
```

The guest receives incoming events 0x0103 followed by 0x0105 or 0x0106. Outgoing and connected applications receive matching 0x010E and 0x010F data. Calls use the original dispatch return site at 0x014DD364. This verifies rendering and some key actions only. The model can reset during further transitions such as call release. There is no live SIM or call audio.

For the Android half, save full 480 by 640 fixture screenshots named by scene number in `build/phone-preview`, e.g. `0.png`. Run `python tools/phone-preview/check.py --output build/call-pairs` to check the sixteen panels and make side-by-side images. The error thresholds allow for timing, glyph rasterisation and colour conversion. The check excludes the operator, wallpaper and softkeys. Review the pairs for wording and control order.

The editors replay enters 5 during a simulated connected call, opens Options, clears the number, adjusts volume and opens Send DTMF. It enters 567 and opens the marking menu without transmitting anything. Run `python tools/call_overlay_art.py` after the outgoing and editors captures and the graphics extraction to regenerate the volume and unmute sprites.

Run `python tools/rm362/names_lcd.py` with the same environment for the original phonebook. The script uses keypad input to enter two fictional contacts in guest RAM, select their numbers and names, open Options and filter the list. The resulting LCD frames are in `build/names-lcd`.

## Offline Inbox, Drafts and Log

Run these experiments from the project root using the same 03.50 EJ blue files and Python environment as the offline call captures. Each run starts a fresh guest. The output directories are `build/mail-lcd` and `build/log-lcd`.

```powershell
python tools/rm362/mail_lcd.py drafts
python tools/rm362/mail_lcd.py inbox
python tools/rm362/log_lcd.py
```

Drafts uses only the keypad. Inbox intercepts the single 0xAA02 storage request at 0x017CF880 and sets bytes 13 and 16 of the request to 1 and 4. The guest stores it as an unread Inbox message. Opening it produces a 0xAA0E read update. Its original To field still says 555. This exercises the message store and renderer without testing radio reception.

Log feeds three fictional, undated entries through the guest database routine at 0x018973B3. A hook at 0x0189749C selects dialled, missed and received types. The guest draws the rows, options and number page and handles the keys. Timestamps, duration and normal network ordering remain unverified. See the [side-by-side comparisons](communications.md#inbox-saved-messages-and-log-in-0170).

## Offline recipient and symbol captures

Use the same 03.50 EJ files and Python environment. These runs use the guest keyboard and fictional contact records. The symbol tool also reads the symbol and smiley strings from guest RAM.

```powershell
python tools/rm362/recipient_lcd.py
python tools/rm362/source_lcd.py
python tools/rm362/source_lcd.py --names
python tools/rm362/glyph_lcd.py
python tools/sms_symbols.py
```

The first replay saves two contacts and exercises Match, unmatched prefixes, replacement, held digits and the number picker. Its captures are under `build/recipient18/replay`. The next two runs capture Add and Send from Names under `build/source18`. The guest did not show a new menu on Add, even after 300 further timer events.

The symbol replay under `build/glyph18` reconstructs 41 symbols and 16 three-character smileys. Guest codes 0xF700 and 0xF706 insert a space and a line feed. The extractor combines captures with the cursor in different cells to recover the foregrounds and crops the input-mode indicators. See the [editor comparisons](communications.md#recipient-matching-and-smileys-in-0180).

## What executes

The A2 loader applies the DCT4 word transform, pins both MCU builds by SHA-256 and starts execution at the big-endian ARM branch at `0x01000100` targeting `0x01080000`. Guest code initializes hardware, sets up vectors, issues flash commands, starts tasks and sends pixels through the LCD ports. Flash writes are discarded on each cold boot. There is no phone connection or firmware flashing.

| Component | Current model |
|---|---|
| UPP8M | Unicorn 2.1.4 ARM926 in big-endian mode. This instruction set is a superset of the handset's ARM7TDMI. Timing and exception delivery are approximate. |
| ROM | Selected ROM service returns and a copy routine at 0x00840000. The update omits the silicon ROM and per-device data. Some service calls are no-ops. |
| Memory | 32 MiB flash, decoded MCU view, raw alias, volatile Intel-style NOR commands, 4 MiB PSRAM and estimated on-chip memory ranges |
| Power and interrupts | Partial UEMCLite CBUS, GPIO loopback, battery ADC, power key, CTSI masks, timer compare and ARM IRQ entry. The scheduler runs until observed idle points. |
| DSP | High-level MDI mailbox with two 350-word rings, presence, clock and silent MIDI control responses. The Lead3 DSP program does not run. Many requests lack replies. |
| Keypad | UIF switch matrix on 0x06010400 and 0x0601040C. The guest handles keypad IRQ, debounce, scanning and release. One key at a time. |
| LCD | DCS windows and pixel transfers through 0x03400000 and 0x03400020. ID reads return zero so the firmware uses its fallback driver. The full window starts at (2,1). Boot diagnostic text appears two pixels left and one pixel above the isolated rendering. Actual panel alignment remains unverified. |

The emulator lacks full SIM, HAZE, RF, audio, Bluetooth, camera and power-management hardware. It may hang or reset on untested screens. Startup timing, product configuration and chip identities remain approximate. The [launcher screenshots](screens/menu.png) come from Android. Firmware screens above provided the reference for correcting template placement, font sizing, labels and Back navigation.

On 03.50, the simulated SIM switch in UEM status bit 2 permits two card activation attempts. The guest completes its timeout path around interrupt 4012 and requests confirmation. Sending the centre switch at row 0, column 2 accepts the prompt. After the logo, missing DSP MIDI abort acknowledgements originally caused reset reason 27. The mailbox now acknowledges the observed MIDI control requests. Payloads and timing remain estimates.

## Reproduce

From the extracted Windows kit, run the following in PowerShell.

```powershell
.\runtime\python.exe .\source\window.py C:\RM362\rm362__03.50.mcusw --battery test --verify test.json
.\runtime\python.exe .\source\check.py C:\RM362\rm362__03.50.mcusw
```

The checks compare guest diagnostics against bitmap decoding, exercise every RGB565 value at both pixel positions, compare both layout banks to a second decoder, and cold boot three battery conditions. Normal mode sends the key sequence through the keypad registers and prints the final menu hash. Repeating the boots with the blue content images reproduced these 240 x 320 RGB frames.

| Version | SHA-256 of Menu before the selection number appears |
|---|---|
| 03.50 | `ed13cd0b9e69e8a77b684d4f72154fb0f717c55ae54035117333a6ff6bc5ca10` |
| 05.45 | `3ec1239c02602c6311682fcfa07e18594b6d314f16f450fe0525e4404bac0af9` |

These are regressions for the current model. They cannot establish accuracy against physical hardware.

For source builds use Windows x64 CPython 3.12 with Tcl/Tk, a virtual environment and Unicorn 2.1.4. The packager needs a new destination directory. It verifies the corresponding Unicorn source archive before bundling it.

```powershell
python -m pip install unicorn==2.1.4
python tools/rm362/window.py
Invoke-WebRequest https://codeload.github.com/unicorn-engine/unicorn/tar.gz/refs/tags/2.1.4 -OutFile unicorn-2.1.4.tar.gz
python tools/rm362/package.py build/RM362-Windows-0.6.0 unicorn-2.1.4.tar.gz
```

## System settings replays

Use a fresh guest for each of the following scripts. They use keypad input with the extracted 03.50 EJ MCU under `build/0350` and the local Python workbench environment. They never write the firmware files.

```powershell
$env:PYTHONPATH="build/arm-tools;tools/rm362"
.venv/Scripts/python.exe tools/rm362/sync_lcd.py
.venv/Scripts/python.exe tools/rm362/connect_lcd.py
.venv/Scripts/python.exe tools/rm362/enhance_lcd.py
.venv/Scripts/python.exe tools/rm362/security_lcd.py
```

All take the same route from standby with Return, Left, Return. Phone switch starts a search after Done. The model has no Bluetooth controller. Use `connect_lcd.py --pairing --output build/connect19/pairing` for the separate pairing prompt. The offline SIM and simulated headset affect which options are available. See the [paired screens](settings.md#system-settings).

## Calendar replays

These scripts start separate offline 03.50 EJ sessions at 09:00 on Saturday 1 March 2008. They enter fictional notes with the keypad. The host clock stays unchanged.

```powershell
$env:PYTHONPATH="build/arm-tools;tools/rm362"
.venv/Scripts/python.exe -B tools/rm362/calendar_fields_lcd.py
.venv/Scripts/python.exe -B tools/rm362/calendar_entries_lcd.py
.venv/Scripts/python.exe -B tools/rm362/calendar_repeat_lcd.py
```

The first writes all six forms and the keys between screens to `build/fields21`. The second saves a reminder and a meeting, opens details and exercises editing, copying, moving and deletion in `build/entries21`. The third checks repeat choices, weekday marks and the end date in `build/repeat21/replay`. See [the Android comparisons](organiser.md#calendar).

## References

- [Nokia service manual](https://www.manualslib.com/manual/3273054/Nokia-Rm-362.html?page=150) and [model-specific schematics](https://archive.org/download/Nokia_Service_Documents/5000+5000d-2+RM-362+RM-363.zip/) for the chipset and display.
- [ngfxe RM-362 research](https://github.com/defteame/ngfxe/blob/1d85f1e290adb6e08c26973f227fe7f7f15a2117/src/product-catalog/data/dct4/5000-rm362/facts.yaml), [UPP ROM](https://github.com/defteame/ngfxe/blob/1d85f1e290adb6e08c26973f227fe7f7f15a2117/src/emulator/libs/nodes/ngfxe-node-upp/src/bootrom.rs) and [DSP models](https://github.com/defteame/ngfxe/tree/1d85f1e290adb6e08c26973f227fe7f7f15a2117/src/emulator/libs/dsp) for family-level behavior.
- [TriX HWemu](https://github.com/g3gg0/TriX/tree/master/plugins/TriX_HWemu) for earlier UPP hardware registers and [nokia-recomp](https://github.com/sp00nznet/nokia-recomp/blob/3470247/recompiler/dct4decrypt.py) for the DCT4 matrices. See the [MIT notice](../tools/rm362/DCT4-LICENSE.txt).
- The workbench scripts under tools/rm362 are licensed under [GPL version 2](https://www.gnu.org/licenses/old-licenses/gpl-2.0.html). The ZIP includes the scripts, the Unicorn license and corresponding source, and runtime notices.
