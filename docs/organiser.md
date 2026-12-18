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

## Calendar

Press **Right** from standby or **Menu → Organiser → Calendar**. Highlight a date and press **View** to open the day. An empty day offers **Add**. On a populated day use **Options → Make a note**. The month and week screens also offer **Make a note** under Options.

Use **Up** and **Down** to move between fields. Type the digits in the highlighted segment, or use **Left** and **Right** to select a segment or change a choice. On a full date, **Options → Select day** opens the month picker. Centre saves the form. When the right key says **Clear**, it removes text. To leave a changed form without saving, move to a date field, press **Cancel**, then choose **No**.

| Note | What to enter |
|---|---|
| Reminder | Text and date. Turning the alarm off hides its time. |
| Meeting | Subject, location, start and end dates and times. The initial alarm leads the start by 15 minutes. |
| Call | Name, phone number, date and time. Search from an empty name or number field. Use detail on a saved number offers calling, messaging and copying. |
| Birthday | Name, day and month, and an optional birth year. |
| Anniversary | Name, occasion, day and month, and an optional year. |
| Memo | Subject, start date and end date. |

Birthday and Anniversary repeat annually. The other four types offer **Never**, **Daily**, **Weekly**, **Monthly** and **Yearly**. For a weekly meeting, select **Weekly**, set the interval, move to **Repeat days** and press Right. Mark weekdays with Centre and press **Done**. Change **Repeat indefinitely** to **No** to enter an inclusive end date. The launcher skips missing dates such as 31 April and non-leap 29 February.

**Editing, moving and deleting a repeating entry affects the entire series.** Copy creates an independent entry. Bulk deletion selects entries by their starting dates and warns when this includes a series. Entries live in the launcher. Android Calendar sync is unavailable. Use [Phone switch](settings.md#system-settings) to transfer them between installations.

### Alerts

Allow notifications for Calendar alerts. Android controls the sound and delivery time through the Calendar and Calendar (silent) channels. The app requests boot broadcasts to rebuild its schedule after a restart. It also checks for clock and time zone changes and reschedules after edits, transfers and restores. A delayed wakeup can recover pending reminders from the previous six hours in the same time zone.

Use Android Clock for time-critical alarms. Calendar uses inexact Android wakeups. A test reminder on the Android 16 virtual device arrived about 55 seconds late. No physical Qin F22 sound or power-management tests have been performed.

### Calendar comparisons

The original 03.50 EJ LCD is on the left. The native Android 0.21.0 screen is on the right. The firmware starts on 1 March 2008 at 09:00. Android visits that date through **Go to date**. It treats the selected date as a different day and proposes 09:00 instead of 09:30. For the saved notes we entered 09:30 on Android. The clocks, radio indicators, some gradients, scrollbars and cursors differ.

The 42 initial field positions averaged 3.14 levels of absolute difference per RGB channel on a 0–255 scale. This comparison uses each 240 × 320 screen below the 22-pixel status bar, including the softkeys. A separate keypad check saved a meeting for Mondays and Saturdays through 10 March, restarted the app and opened each day from 1 to 15 March. The meeting appeared on 1, 3, 8 and 10 March.

| Screen | Firmware left and Android right |
|---|---|
| New note | ![New note](screens/calendar-new-note.png) |
| Reminder date | ![Reminder date](screens/calendar-reminder-date.png) |
| Meeting with a location | ![Meeting with a location](screens/calendar-meeting-filled.png) |
| Call phone number | ![Call phone number](screens/calendar-call-second-text.png) |
| Optional birth year | ![Optional birth year](screens/calendar-birthday-year-of-birth.png) |
| Anniversary occasion | ![Anniversary occasion](screens/calendar-anniversary-occasion.png) |
| Memo with alarms off | ![Memo with alarms off](screens/calendar-memo-alarm-off.png) |
| Weekly repeat | ![Weekly repeat](screens/calendar-r2.png) |
| Monday and Saturday selected | ![Monday and Saturday selected](screens/calendar-mark.png) |
| Repeat until 10 March | ![Repeat until 10 March](screens/calendar-ten.png) |
| Month with two notes | ![Month with two notes](screens/calendar-two-month.png) |
| Day with two notes | ![Day with two notes](screens/calendar-two-saved.png) |
| Meeting and alarm bell | ![Meeting and alarm bell](screens/calendar-meeting-detail.png) |
| Repeating meeting | ![Repeating meeting](screens/calendar-det.png) |
| Copy note | ![Copy note](screens/calendar-day-copy.png) |

## Evidence and limits

Calculator 1.7 and Converter 1.41 run as native Android code. The six calculator graphics and 32 converter graphics are original MIDlet resources. The calculator approximates the grey bands of the firmware display. The calculator artwork reflects the physical navigation key. It has no touch targets. Converter uses the original historical currency constants until edited. There is no live rate service.

The Calendar and alarm form use resources from the theme descriptors. The firmware supplied the pencil, Abc and 123 symbols and two note icons through LCD captures. The remaining note icons and several controls come from PPM resources. Run `tools/organiser_art.py` from the repository root with the decoded EJ and EL content and graphics present to regenerate these assets.

The [Calendar replays](firmware.md#calendar-replays) cover the 42 initial field positions, saved reminders and meetings, and a weekly meeting ending on 10 March. Time rounding near midnight, missing dates, whole-series changes and multi-day headings use launcher conventions. Use detail handles a Call entry's number. Prediction and direct calendar-to-calendar sending are unavailable. Android handles sharing.

Android Clock owns system alarms, snooze, alarm cancellation and background timers. Its support for requested days and silent alarms varies by device. The native countdown needs the launcher process to remain running. Lap timing and named results follow the observed split timing screen and use inferred layouts. Screen transitions and text metrics can still differ from the handset.

## Verification

After the three Calendar replays, run `tools/calendar_art.py --check` to compare the bell and repeat icons with the LCD pixels. Run `tools/calendar_smoke.py emulator-5570` on Nokia5000Preview with the default layout, Blue Impressions and 1–15 March 2008 empty. It saves the comparison pairs in `build/calendar21`. It creates and removes fictional entries on the test device. CalendarChecks and CalendarAlertChecks cover saved data, intervals, leap years, time changes and delayed reminders.

Run `tools/organiser_smoke.py emulator-5570` on the dedicated Nokia5000Preview AVD with the default layout, empty Notes, standard calculator mode and no active timers or stopwatch results. It exercises the keypad, edits the alarm without saving, sets a local countdown and stops it, and selects calculator and converter modes. Captures go to `build/screens`. The test uses Go to date in Calendar to visit March 2008 without changing Android time.

The JVM checks in `tools/tests` cover arithmetic, calculator key sequences, stopwatch timing and conversion pairs. Compile them with Java 17, the compiled app classes and Android 36's android.jar. Run `tools/check_apk.py APK` against the extracted EJ content to check packaged resources.
