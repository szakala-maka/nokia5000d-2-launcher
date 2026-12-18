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

**Phone** starts with Language settings, Memory status, Automatic keyguard, Security keyguard, Help text activation, Start-up tone and Prepaid tracker. The Android app defaults and Net monitor follow. Language is English. Free memory comes from Android. Category sizes estimate local data and packaged content, excluding shared documents. Prepaid tracking is unavailable. Help appears after 14 seconds on supported rows.

On the first Home launch within two minutes of device boot, the launcher shows the [original startup image](preloads.md#applications-and-startup) and plays the 03.50 Wakeup MIDI. Start-up tone, the launcher profile and Android silent modes can suppress the sound. Use the left softkey in Start-up tone to preview. Any key dismisses the picture.

![Phone settings](screens/compare-set-phone.png)
![Memory status](screens/compare-set-memory.png)

**Keypad lock** prevents accidental keys in launcher standby. Press Centre then star to lock or unlock. Automatic keyguard accepts a minutes and seconds delay. This lock does not protect data. The Security keyguard row opens Android device security settings.

![Keypad lock](screens/compare-set-lock.png)
![Unlock hint](screens/compare-set-help.png)
![Set delay](screens/compare-set-delay.png)

## System settings

Each comparison below shows the original 03.50 EJ LCD on the left and Android 0.20.0 on the right. See [the text comparison](typography.md) for the previous release and the measurements. Android has a virtual SIM and its own clock, network indicators and certificate list. The offline Nokia has no SIM. Some font edges and icon scaling differ. Extra Options and Android softkeys provide access to system controls.

### Sync and backup

From the default menu press **4, 7**. In **Phone switch**, choose Synchronise, Copy to this or Copy from this. Centre toggles each check mark. Options lets you change all five or undo changes. With nothing marked, the right softkey becomes Back.

**To move organiser data**, mark Calendar or Notes, then choose Done. Calendar includes tasks. Use **Save organiser file** on the first phone and **Merge organiser file** on the other. Synchronise offers both actions. Review the number of additions before confirming. Exact duplicates are skipped. Calendar entries can differ by location, timing or repeat settings even if the title matches. Existing items stay in place.

Version 0.21.0 opens older organiser files. Files containing the new [Calendar](organiser.md#calendar) fields use format 2 and require 0.21.0 or later on the receiving phone. Other exports still use format 1. Merging Calendar entries also schedules their future reminders. Check Android notification settings on the receiving phone.

**The file contains readable text.** Save it somewhere private. A transfer file can contain up to 2,048 entries and 512 KiB. The Android file picker controls where it goes. The firmware would start a Bluetooth device search at this point. Nokia Bluetooth sync, PC Suite, remote SyncML and MMS transfer are unavailable. Contacts and system backup use Android settings. The PC sync screen accepts no credentials.

**To save a local copy**, choose **Sync and backup > Options > Launcher backup**. Choose Create backup, mark the categories and press Done. This keeps one private copy of selected launcher settings, calendar entries and tasks, notes, saved message folders and drafts, or bookmarks. Restore backup replaces the selected categories after confirmation. The backup excludes system SMS, Android contacts, media and wallpaper files. Uninstalling the app removes the private copy.

| Screen | Firmware left and Android right |
|---|---|
| Sync and backup | ![Sync and backup](screens/settings-sync.png) |
| Phone switch | ![Phone switch](screens/settings-switch.png) |
| Select data to synchronise | ![Select data to synchronise](screens/settings-first.png) |
| Selection options | ![Selection options](screens/settings-op2.png) |
| Unmarked items | ![Unmarked items](screens/settings-unmarkAll.png) |
| Copy from this | ![Copy from this](screens/settings-copyFrom.png) |
| Data transfer | ![Data transfer](screens/settings-transfer.png) |
| PC sync settings | ![PC sync settings](screens/settings-pcEdit.png) |
| Server synchronisation | ![Server synchronisation](screens/settings-serverSettings.png) |

### Connectivity

Open **4, 8**. Under Bluetooth, pairing, power, visibility and audio devices use Android settings. The launcher does not request nearby-device permissions or enumerate paired devices. Wi-Fi is under Options. In Packet data, the connection preference and ten editable access-point profiles are local to the launcher. Choose **Options > Android APNs** to manage the carrier connection where supported.

| Screen | Firmware left and Android right |
|---|---|
| Connectivity | ![Connectivity](screens/settings-connectivity.png) |
| Bluetooth | ![Bluetooth](screens/settings-bluetooth.png) |
| Paired devices | ![Paired devices](screens/settings-paired.png) |
| Visibility | ![Visibility](screens/settings-visibility.png) |
| Packet data | ![Packet data](screens/settings-packet-data.png) |
| GPRS modem | ![GPRS modem](screens/settings-gprs-modem.png) |
| Access points | ![Access points](screens/settings-access-points.png) |
| Wrap to slot ten | ![Wrap to slot ten](screens/settings-last-access-point.png) |
| Edit alias | ![Edit alias](screens/settings-alias.png) |

### Enhancements

Charger and Headphones each have a Default profile. The launcher applies it when the accessory is connected. Wired or USB headphones take priority, and manually activating a profile overrides the accessory choice until reconnection. These precedence rules are an Android adaptation. Charger > Lights > On keeps Home awake while visible and plugged in. Automatic leaves screen timeout to Android.

| Screen | Firmware left and Android right |
|---|---|
| Enhancements | ![Enhancements](screens/settings-enhancements-charger.png) |
| Charger | ![Charger](screens/settings-charger.png) |
| Lights | ![Lights](screens/settings-lights.png) |
| Headphones | ![Headphones](screens/settings-headphones.png) |
| Default profile | ![Default profile](screens/settings-profiles.png) |

### Configuration, Security and Restore

Configuration retains the personal account types. Android handles account setup, system updates and network access points. Security keeps the firmware's visible numbering, including the jump from 3 to 5. Android manages PINs, call restrictions and credentials. Authority certificates lists the public issuers trusted by this application. Select one to inspect its dates, issuer, owner, serial number and SHA-256 fingerprint.

**Restore settings only** asks before resetting launcher preferences. Personal data and the private backup remain. Restore all explains the limit. Neither action resets Android.

| Screen | Firmware left and Android right |
|---|---|
| Configuration | ![Configuration](screens/settings-configuration.png) |
| Personal accounts | ![Personal accounts](screens/settings-personal.png) |
| Application types | ![Application types](screens/settings-add.png) |
| Security settings | ![Security settings](screens/settings-security.png) |
| Call barring | ![Call barring](screens/settings-barring.png) |
| Outgoing calls | ![Outgoing calls](screens/settings-outgoing.png) |
| Access codes | ![Access codes](screens/settings-codes.png) |
| Security module | ![Security module](screens/settings-module.png) |
| Authority certificates | ![Authority certificates](screens/settings-authority.png) |
| Restore factory settings | ![Restore factory settings](screens/settings-restore.png) |

## Checks

`tools/system_settings_smoke.py emulator-5570` checks the six branches above with the physical keypad mappings on the dedicated preview AVD. Run `tools/compare_system_settings.py` after the [firmware replays](firmware.md#system-settings-replays) to produce all 46 pairs. The desktop organiser transfer tests use an org.json implementation on the classpath before the Android SDK stubs.

`tools/backup_smoke.py emulator-5570` requires the same clean test AVD without a private backup. It creates a settings backup, switches the launcher access-point slot, verifies persistence across restart, restores the old selection and deletes the test copy.

`tools/shortcuts_smoke.py emulator-5570` checks keyguard, unassigned speed dial, Calendar, shortcut assignment and persistence, Android Apps, Call and Phone settings and a four-second automatic lock. It assumes default settings on the isolated AVD.

`tools/settings_smoke.py emulator-5570` uses the dedicated Nokia5000Preview AVD with default profiles and layout. It changes and restores the General alert, checks colour selection and the analogue saver, exercises Timed across a restart and waits for expiry. It leaves the launcher on General with theme colours. `tools/tests/ProfileChecks.java` covers the next minute, next day, year rollover and two daylight saving transitions. Physical Qin F22 keys, speaker output and external settings activities still need device verification.
