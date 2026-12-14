# Organiser and Converter

The left side of each pair shows the [Windows workbench](firmware.md) running the original 03.50 EJ firmware with Blue Impressions. The right side shows the native Android launcher on a 480 × 640 Android 16 virtual device, reduced to LCD size with nearest-neighbour sampling. The clocks, radio state, day selected for the alarm and saved timer duration are independent. The comparisons use the same keypad actions where possible.

| Screen | Firmware left · Android right |
|---|---|
| Alarm time | ![Alarm time comparison](screens/compare-org-alarm.png) |
| Repeat days | ![Repeat days comparison](screens/compare-org-days.png) |
| Month view | ![Month view comparison](screens/compare-org-month.png) |
| Week view | ![Week view comparison](screens/compare-org-week.png) |
| Calendar note types | ![Calendar note types comparison](screens/compare-org-new-note.png) |
| Notes editor | ![Notes editor comparison](screens/compare-org-editor.png) |
| Set timer | ![Set timer comparison](screens/compare-org-timer.png) |
| Note for timer | ![Note for timer comparison](screens/compare-org-timer-note.png) |
| Split timing | ![Split timing comparison](screens/compare-org-split.png) |
| Standard calculator | ![Standard calculator comparison](screens/compare-org-five.png) |
| Scientific calculator | ![Scientific calculator comparison](screens/compare-org-scientific.png) |
| Loan calculator | ![Loan calculator comparison](screens/compare-org-loan.png) |
| Converter categories | ![Converter categories comparison](screens/compare-org-categories.png) |
| Fahrenheit to Celsius | ![Fahrenheit to Celsius comparison](screens/compare-org-freezing.png) |

## Physical keys

From standby press Centre for Menu. These numbers assume the original grid order.

| Keys | Actions |
|---|---|
| 7 → 1 | Type four digits for alarm time. Up and Down move between fields. Left and Right change choices. Set Repeat to On and move to Repeat days to mark days. Centre on the alarm form sends the request to Android Clock. Back discards edits. |
| 7 → 2 | Arrows select a date. In month view, * and # change month. In week view they change week. 0 returns to today. Options opens the six note types, view switch, date navigation, settings and to-do list. |
| 7 → 3 or 4 | Add a local task or note. Use the number keys to type and Centre to save. Options on a saved note includes editing, deleting and Android sharing. Use detail copies the text. |
| 7 → 5 | In Standard, type 2, Up, 3, Centre to get 5. Options changes calculator mode. In Scientific use * to switch button pages. In Loan enter three values, highlight the unknown and press Centre. A period of one month at 12% annual interest on 1000 gives a payment of 1010. |
| 7 → 6 | Type six digits for hours, minutes and seconds. Centre accepts the duration. Enter an optional note and press Start. The Clock softkey on the first prompt opens an Android timer for background delivery. |
| 7 → 7 | Select Split timing or Lap timing. Centre starts and records marks. Right stops. Save names the result. Options allows resuming or resetting. |
| 8 → 2 → 2 | Wait for the Converter splash screen. The default pair converts 32 Fahrenheit to 0 Celsius. Up and Down reverse direction. Centre selects a category and pair. Options manages exchange rates and custom conversions. |

## Evidence and limits

Calculator 1.7 and Converter 1.41 run as native Android code. The six calculator graphics and 32 converter graphics are original MIDlet resources. The calculator approximates the grey bands of the firmware display. The calculator artwork reflects the physical navigation key. It has no touch targets. Converter uses the original historical currency constants until edited. There is no live rate service.

The Calendar and alarm form use resources from the theme descriptors. The firmware supplied the pencil, Abc and 123 symbols and two note icons through LCD captures. The remaining note icons and several controls come from PPM resources. Run `tools/organiser_art.py` from the repository root with the decoded EJ and EL content and graphics present to regenerate these assets.

Calendar note types share a local editor. Recurring calendar events and reminder delivery are unavailable. Android Clock owns system alarms, snooze, alarm cancellation and background timers. Its support for requested days and silent alarms varies by device. The native countdown needs the launcher process to remain running. Lap timing and named results follow the observed split timing screen and use inferred layouts. Screen transitions and text metrics can still differ from the handset.

## Verification

Run `tools/organiser_smoke.py emulator-5570` on the dedicated Nokia5000Preview AVD with the default layout, empty Notes, standard calculator mode and no active timers or stopwatch results. It exercises the keypad, edits the alarm without saving, sets a local countdown and stops it, and selects calculator and converter modes. Captures go to `build/screens`. The test uses Go to date in Calendar to visit March 2008 without changing Android time.

The JVM checks in `tools/tests` cover arithmetic, calculator key sequences, stopwatch timing and conversion pairs. Compile them with Java 17, the compiled app classes and Android 36's android.jar. Run `tools/check_apk.py APK` against the extracted EJ content to check packaged resources.
