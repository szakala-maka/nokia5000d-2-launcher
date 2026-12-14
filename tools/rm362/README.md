RM-362 Windows firmware workbench • Development build

Extract the entire ZIP, open Start RM362.cmd, choose blu and open your extracted Nokia 5000 .mcusw. Keep the matching .ppm_ej and .image_ej_blu (03.50) or .ppm_el and .image_el_blu (05.45) in the same directory. To use a different content colour, choose the variant before opening the MCU. Firmware is not included. No Android SDK, Python installation or phone connection is required.

To boot Series 40, choose normal and click Cold boot. Allow time for the simulated SIM to time out. Wait for the status bar to show Ready after each action. At "Start up phone without SIM card?" press Enter. The Nokia startup screen and first-time flash initialization may take a few minutes. Press Enter to dismiss the headphone prompt, F2 to exit Date and time settings and Enter to dismiss the confirmation. At standby press Enter for Menu.

Use arrows and Enter to navigate. F1 and F2 are the left and right softkeys. Backspace also works for the right softkey. Use the number row for digits. The emulator advances in batches and pauses for input. Press Space to let a timer, notification or animation advance. If you get stuck, Cold boot starts fresh. The emulated flash, clock and settings do not persist across boots. Test and Local battery IDs boot service screens. The DSP interface supplies limited replies without sound. No live mobile network, SIM, Bluetooth, camera, microphone or FM radio. The emulated headset is a known artifact. Some apps may stall or reset.

The LCD diagnostics tab calls the drawing routines separately. Layout tables runs the original lookup routines and compares them against an independent reader. The outline preview is a host drawing. Choose a template, then select a zone to highlight its bounds. For the labelled grid use bank 0, template 0x1281 on 03.50 or 0x006E on 05.45.

Command line verification from the extracted directory
runtime\python.exe source\window.py "C:\path\rm362__03.50.mcusw" --verify result.json

The emulator scripts here are licensed under GPL version 2, see COPYING.txt. The DCT4 matrices carry the MIT notice in source/DCT4-LICENSE.txt. Unicorn 2.1.4 and its corresponding source are included. CPython and Tk notices are under runtime/LICENSE.txt and runtime/tcl. The bundled runtime contains an isolated subset of the Python standard library. See https://github.com/szakala-maka/nokia5000d-2-launcher/blob/main/docs/firmware.md for the model, limitations and build steps.
