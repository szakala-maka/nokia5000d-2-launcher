<img src="assets/icon.svg" width="64" height="64" alt="">

# Nokia 5000d-2 Native Launcher

An unofficial Android Home app based on Nokia 5000d-2 RM-362 V 03.50 EJ (11 April 2008), with additional themes and media from V 05.45 EL. The interface is drawn by Android using the handset's artwork and fonts. The device firmware and modem do not run on the phone.

**[Download a signed preview APK](https://github.com/szakala-maka/nokia5000d-2-launcher/releases)** for Android 8.0 or later. Open Nokia 5000 like any app to try it. To use it as Home, choose **Menu → Settings → Phone → Default home app**. Choose your previous launcher there to switch back.

<p>
  <img src="docs/screens/standby.png" width="23%" alt="Standby">
  <img src="docs/screens/menu.png" width="23%" alt="Main menu">
  <img src="docs/screens/profiles.png" width="23%" alt="Profiles">
  <img src="docs/screens/applications.png" width="23%" alt="Applications">
</p>

## Windows firmware emulator for RM-362

The [Windows x64 firmware workbench](docs/firmware.md) runs Nokia ARM code from your extracted 03.50 EJ or 05.45 EL update. It is built separately. GitHub prerelease downloads are Android APKs only.

The Android launcher uses the [measured layout rectangles](docs/layout.md) for the frame, status indicators, softkeys, menu cells and several lists. The firmware routines returned the same dimensions for nine corresponding templates across both builds. Cold boot now reaches standby and interactive menus. Comparing [firmware captures](docs/firmware.md#captures-from-cold-boot) with Android corrected grid, list and softkey placement. [Menu and call text](docs/typography.md) uses 4,234 glyph records captured from the running 03.50 firmware. Android lays out each string as it changes. The four images above show the Android app.

## Controls

The launcher is designed for a physical keypad like the Qin F22. Version 0.4.0 removes touch navigation, swipes and on-screen keypads. Use an external keyboard on a touchscreen-only phone. Check that the keys work before making this your default Home app.

| From | Action |
|---|---|
| Standby | Centre opens Menu. Left softkey opens Go to. Right softkey opens Names |
| Standby | Up opens Camera. Down opens Names. Left writes a message. Right opens Calendar. Digits start dialling |
| Keypad lock | Press Centre then * on standby. Repeat to unlock. The Android screen lock stays separate |
| Active standby | Down focuses the shortcut bar. Left and Right move. Centre opens. Back leaves the bar |
| Main menu or lists | D-pad moves. Centre selects. Press 1 to 9 for numbered entries |
| Names | Press a digit to start a multi-tap prefix search. Centre opens Details |
| Connected call | Digits edit a number. Use Options > Send DTMF, enter digits and press Centre to send the tones |
| Softkeys | Menu or F1 is the left softkey. Back or F2 performs the displayed right action |
| Editing | Press 2 to 9 repeatedly for letters, 0 for space and 1 for punctuation. Use * for symbols and # for case and numbers |
| Editing | Centre accepts. Clear deletes. Hold Clear to erase the field. Options includes Cancel. Escape cancels on a keyboard |
| Calculator | Up adds, Down subtracts, Left multiplies, Right divides. Centre evaluates. # enters decimals and * opens functions |
| Converter | Up and Down change direction. Centre chooses the units. # enters decimals and * changes sign |
| Games | D-pad, centre, numbers and softkeys. Hold Back or press Escape to exit |

Settings includes nine bundled themes and custom wallpaper. New installations use the original Blue Impressions wallpaper. For the dotted background from the handset photograph, open **Settings → Display → Wallpaper → Dots on black**. Explicit theme and wallpaper choices survive upgrades. All seven content images specify the labelled grid and the same first ten Go to entries. The grid order, header, scrolling and softkeys follow handset photos and the booted 03.50 firmware. The UI expands vertically on tall screens. Menu options include **List**, **Grid** and **Grid with labels**. To rearrange the menu, choose **Options > Organise**, select Move, use the D-pad and confirm with OK. Choose Done and Yes to save. The Go to menu has Select options and Organise. The firmware exposed a tenth Net monitor item during simulated boot. Enable its Android counterpart under **Settings > Phone**. It shows the operator and mobile data totals since boot.

Standby shows the weekday and date below the operator. To show or hide it, choose **Menu → Settings → Date and time → Date and time format → Date → Date on standby scr.** The date order and separator are in the same Date menu.

The Applications screen has Games and Collection folders. The size labels reproduce the original 03.50 folder readings. Both folders start with Nokia.com. Select **Applications > Android Apps** or press **Menu, 8, 3** to find installed apps. To put this list on a direction key, go to **Settings > My shortcuts > Navigation key**, choose a direction and select **Application list**. Find Calculator in Organiser.

Use **Applications → Options** to change the view, sort, search or add folders. Select a game and open **Options → Details** to see its original version and vendor. [See the firmware comparisons](docs/preloads.md#applications-and-startup), including the start-up picture. To replay it with Nokia’s Wakeup tune, choose **Settings → Phone → Start-up tone → Preview** with sound enabled.

**Settings → Profiles** supports Activate, Personalise and Timed. Profiles control launcher key sounds and the bundled games' sound setting at launch. In Settings > Tones, move down seven times to Keypad tones. Choose 0 to 3 with Left and Right, then press Save. The synthesized beeps use Android media volume and respect silent and vibrate modes. **Silent leaves Android calls and notifications unchanged.** Use Tones → Options → Android sound settings to change system sounds. Display includes the original 49-colour standby selector. Display → Options contains Active standby, Operator name, Main menu view and Brightness. See the [settings comparisons](docs/settings.md).

Under **Settings > Sync and backup**, choose Phone switch to transfer Calendar, tasks and Notes with a file. Choose Options > Launcher backup to save a private copy of selected launcher data. **Uninstalling removes that copy.** See the [transfer instructions and system settings comparisons](docs/settings.md#system-settings) for Bluetooth, packet data, accessory profiles, security and restore options.

Press **Right** from standby to open [Calendar](docs/organiser.md#calendar). Choose **Options → Make a note** for Reminder, Meeting, Call, Birthday, Anniversary or Memo. The launcher stores notes and repeat schedules locally. Calendar alerts use Android notifications and can arrive late.

**Organiser** also includes Notes, tasks, split and lap timing, a countdown and three calculator modes. **Applications → Collection → Converter** has the 58 original conversions and supports custom pairs. Currency rates are historical and can be edited. See the [firmware comparisons and keypad guide](docs/organiser.md).

**Applications → Games** opens Backgammon II, City Bloxx and Snake III. The [compatibility layer](docs/jme.md) runs only these three bundled games using their translated original code and artwork. The 240 x 320 game display is scaled proportionally and centred with no controls over the artwork. Bluetooth multiplayer, SMS and network services are unavailable.

**Phone and SMS are optional Android defaults.** In Settings > Phone, choose Default phone app or Default SMS app, then Nokia 5000. Read the [calling and messaging guide](docs/communications.md) before switching. The preview handles voice calls and single-recipient SMS. **MMS content, RCS and video calls are unsupported.** Keep your current SMS app if you depend on them.

Dial from standby. The green key or Options > Call starts a call request. Centre saves a contact. Press Left on standby to write an SMS, type the number or select Add, then press Down for the text. Profiles and roles are independent. Android handles carrier services, notifications, emergency calls and ringing. The launcher can also open the configured phone and SMS apps when it has neither role.

In the [message editor](docs/communications.md#recipient-matching-and-smileys-in-0180), type a contact name and press Match. For a number, hold each digit or press # three times to switch from Abc to 123, then press Down for Text. Press * for symbols and again for smileys.

Inbox opens directly into the message reader. Options can save a private copy under Saved items. Messaging includes local folders, drafts, custom templates and eleven original English templates. Press the green key on standby for recent calls or an ongoing call. See [Inbox and Log comparisons](docs/communications.md#inbox-saved-messages-and-log-in-0170) and [contact cards](docs/communications.md#names-and-contact-menus-in-0160). Contacts supports editing names and numbers, groups and speed dial assignments. To use a saved speed dial, hold 2 to 9 on standby or type the digit and open Options. History lists use 24-entry pages. The packet data timer is unavailable. Android may restrict permissions for contacts, call logs, SMS and the voice recorder. Android handles FM hardware, web pages, downloads and system settings. A compatible installed app is required. The [Opera Mini start page and Download! catalogue](docs/preloads.md) work locally. Android opens live pages and the system downloads folder. Alarm delivery uses the system Clock. The in-app countdown needs the launcher to stay running.

The [call screens](docs/communications.md#call-screens) follow captures from the running 03.50 firmware using simulated calls. Centre answers. The right softkey silences ringing, then changes to Reject. During a call, Centre opens Menu and the right softkey switches audio or unmutes. **End a connected call with the red key or Options > End call.** Settings > Call includes Anykey answer, Speed dialling, Call duration display and Summary after call.

**Media > Music player** opens the original idle display. Choose **Options > All songs** to play. Radio includes a local dial and presets. Reception requires an installed FM app. Voice recorder asks for microphone access when you select Record. See the [media controls and comparisons](docs/media.md).

**Media > Camera** and **Media > Video** open a native keypad viewfinder. Press Centre to capture, Left or Right to switch mode and Up or Down to zoom where supported. For video, Centre pauses or resumes and Back stops recording. Gallery > Images and Video clips include your private captures. Use **Options > Save a copy** before uninstalling. See the [camera and playback screens](docs/camera.md).

Gallery includes the bundled wallpapers, clip art, frames and sounds. Use Gallery > Options > Browse files to choose personal files. Settings > Rest. factory sett. asks before resetting launcher appearance and shortcut preferences. It preserves personal content. Drafts, notes, calendar entries, recordings and settings stay local unless you explicitly export or share them. The launcher requests no network permission. The English multi-tap editor has no predictive dictionary. App panels and dialogs are reconstructions. Android may intercept Call, End or Menu depending on the device.

## Build

Use JDK 17 and the Android SDK with platform 36. Run `gradlew.bat :app:assembleDebug` on Windows or `./gradlew :app:assembleDebug` on Unix. The APK is written under `app/build/outputs/apk/debug/`. The curated resources are already present. No firmware download or device flashing is required.

Research notes cover the [03.50 comparison](docs/03.50.md), [05.45 content images](docs/content.md), [typography](docs/typography.md) and [graphics](docs/graphics.md). The optional extraction scripts require Python 3.12 and Pillow. Use your own RM-362 images. Original firmware files, build directories, private keys and research dumps are excluded from the published tree.

Nokia and the bundled software, fonts, media and artwork belong to their respective owners. This independent preservation project is unaffiliated with Nokia.
