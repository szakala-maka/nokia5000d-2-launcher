RM-362 Windows firmware workbench • Development build

Extract the entire ZIP, open Start RM362.cmd, choose blu and open your extracted Nokia 5000 .mcusw. Keep the matching .ppm_ej and .image_ej_blu (03.50) or .ppm_el and .image_el_blu (05.45) in the same directory. To use a different content colour, choose the variant before opening the MCU. Firmware is not included. No Android SDK, Python installation or phone connection is required.

For a visible first boot, choose test or local under Battery ID and press Cold boot. The Nokia MCU starts at its ARM reset branch and selects the corresponding service screen. Flash changes stay in RAM. Normal battery startup still shows a white LCD. Press Resume to run more interrupts. No interactive Nokia menus or keys yet.

The LCD diagnostics tab calls the drawing routines separately. Layout tables runs the original lookup routines and compares them against an independent reader. The outline preview is a host drawing. Choose a template, then select a zone to highlight its bounds. For the labelled grid use bank 0, template 0x1281 on 03.50 or 0x006E on 05.45.

Command line verification from the extracted directory
runtime\python.exe source\window.py "C:\path\rm362__03.50.mcusw" --verify result.json

The emulator scripts here are licensed under GPL version 2, see COPYING.txt. The DCT4 matrices carry the MIT notice in source/DCT4-LICENSE.txt. Unicorn 2.1.4 and its corresponding source are included. CPython and Tk notices are under runtime/LICENSE.txt and runtime/tcl. The bundled runtime contains an isolated subset of the Python standard library. See https://github.com/szakala-maka/nokia5000d-2-launcher/blob/main/docs/firmware.md for the model, limitations and build steps.
