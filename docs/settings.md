# Profiles and display settings

The left side shows the 03.50 EJ firmware running from cold boot in the [Windows workbench](firmware.md). The right side shows the 0.9.0 Android launcher, captured at 480 × 640 and reduced to 240 × 320. Blue Impressions is active on both. Android retains its own date, clock, mobile signal and automatic time setting.

| Screen | Firmware left · Android right |
|---|---|
| Profile actions | ![Profile actions comparison](screens/compare-set-actions.png) |
| General | ![General comparison](screens/compare-set-general.png) |
| Message alert tone | ![Message alert tone comparison](screens/compare-set-message.png) |
| Timed profile | ![Timed profile comparison](screens/compare-set-expiry.png) |
| Silent | ![Silent comparison](screens/compare-set-silent.png) |
| Profile name | ![Profile name comparison](screens/compare-set-rename.png) |
| Themes | ![Themes comparison](screens/compare-set-themes.png) |
| Tone settings | ![Tone settings comparison](screens/compare-set-tones.png) |
| Incoming call alert | ![Incoming call alert comparison](screens/compare-set-call-alert.png) |
| Ascending | ![Ascending comparison](screens/compare-set-ascending.png) |
| Alert for | ![Alert for comparison](screens/compare-set-all-calls.png) |
| Display settings | ![Display settings comparison](screens/compare-set-display.png) |
| Standby font colour | ![Standby font colour comparison](screens/compare-set-palette.png) |
| Screen saver | ![Screen saver comparison](screens/compare-set-saver.png) |
| Date and time | ![Date and time comparison](screens/compare-set-date-time.png) |
| Change format | ![Change format comparison](screens/compare-set-format.png) |
| Date | ![Date comparison](screens/compare-set-date.png) |
| Time | ![Time comparison](screens/compare-set-time.png) |

## Profiles

From the default menu choose **4 → 1**. General, Silent, Meeting, Outdoor, My style 1 and My style 2 each have Activate, Personalise and Timed. The initial values follow the six firmware profiles. Timed accepts a local expiry time. It restores the previous profile on the next launcher update at or after that time, even if Android restarted the launcher. An earlier time of day means tomorrow.

Use Up and Down to move between fields. Left and Right cycle choices. Centre saves. On the profile name field use Left or Right to open the editor. General has a fixed name. In Ringing tone, choose Open Gallery and press Centre to browse the bundled tones. The left softkey plays the selected tone. **Settings → Tones** edits the active profile.

Keypad and end-of-list sounds use synthesized samples, independent of Android touch sounds. Use media volume and a normal ringer mode. Select Tones and press Down seven times for the keypad level. Left and Right set 0 through 3. Press Save. Application tones affects the three bundled games when opened. Timed changes during gameplay take effect on the next launch. Profile names and alert preferences stay in the launcher. Android controls notifications, vibration, incoming calls, system volume, caller filtering and system ringtones. For system audio use **Tones → Options → Android sound settings**.

## Display

Use **4 → 4 → 2** for the 49-colour palette. Arrows move, Centre applies and Default restores the theme colour. All 49 samples taken inside the swatches match the corresponding firmware capture. Standby uses the choice for the clock, operator, profile, date and softkeys. The navigation icons follow the standby key assignments. The three font size choices affect the top-level Messaging, Contacts and Web lists.

The screen saver runs only while standby is visible and the device is awake. Image plays the theme animation where available. Slide set cycles four bundled pictures. Analogue and digital clocks are native interpretations. Time-out is measured in seconds. A key dismisses the preview. Android handles sleep, notification and external screen saver settings where supported. The Video clip entry opens Android screen saver settings. Operator logo remains unavailable.

The date format, separator, time format and standby visibility live under **4 → 5 → 2**. Starting with 0.11.1 the weekday and date appear below the operator by default. The Date comparison above uses that build. An explicitly saved Off setting survives an upgrade. Android owns the clock, time zone and automatic time settings.

## My shortcuts

Choose **Settings > My shortcuts**. Both selection keys and all four navigation directions can be reassigned. Each picker has 52 entries in the order seen on 03.50 EJ. A direction can be empty. Choose Application list for Android Apps. The optional active standby bar keeps Down for moving into that bar. Some shortcuts open Android settings or the closest local tool, such as Voice recorder for New audio msg. MMS delivery remains unavailable.

The following pairs show firmware on the left and Android on the right.

![Shortcuts](screens/compare-set-shortcuts.png)
![Navigation key](screens/compare-set-navigation.png)

## Call and Phone

**Call** starts with the original nine entries. Anykey answer accepts digits, star, hash and directions on the ringing screen. Speed dialling works by holding a digit from 2 to 9 on standby. An unassigned key opens assignment. The launcher still asks before placing a call. Call duration display and Summary after call are independent. All four switches default to Off. Network options open Android settings or show the SIM notice. Automatic redial remains unavailable.

![Call settings](screens/compare-set-call.png)
![Anykey answer](screens/compare-set-anykey.png)

**Phone** starts with Language settings, Memory status, Automatic keyguard, Security keyguard, Help text activation, Start-up tone and Prepaid tracker. The Android app defaults and Net monitor follow. Language is English. Free memory comes from Android. Category sizes estimate local data and packaged content, excluding shared documents. Prepaid tracking is unavailable. Help appears after 14 seconds on supported rows. The start-up sound uses the bundled Nokia tune as an approximation at the first Home launch within two minutes of device boot. Silent modes suppress it.

![Phone settings](screens/compare-set-phone.png)
![Memory status](screens/compare-set-memory.png)

**Keypad lock** prevents accidental keys in launcher standby. Press Centre then star to lock or unlock. Automatic keyguard accepts a minutes and seconds delay. This lock does not protect data. The Security keyguard row opens Android device security settings.

![Keypad lock](screens/compare-set-lock.png)
![Unlock hint](screens/compare-set-help.png)
![Set delay](screens/compare-set-delay.png)

## Checks

`tools/shortcuts_smoke.py emulator-5570` checks keyguard, unassigned speed dial, Calendar, shortcut assignment and persistence, Android Apps, Call and Phone settings and a four-second automatic lock. It assumes default settings on the isolated AVD.

`tools/settings_smoke.py emulator-5570` uses the dedicated Nokia5000Preview AVD with default profiles and layout. It changes and restores the General alert, checks colour selection and the analogue saver, exercises Timed across a restart and waits for expiry. It leaves the launcher on General with theme colours. `tools/tests/ProfileChecks.java` covers the next minute, next day, year rollover and two daylight saving transitions. Physical Qin F22 keys, speaker output and external settings activities still need device verification.
