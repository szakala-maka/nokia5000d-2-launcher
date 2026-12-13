<img src="assets/icon.svg" width="64" height="64" alt="">

# Nokia 5000d-2 Native Launcher

An unofficial Android Home app based on Nokia 5000d-2 RM-362 V 03.50 EJ (11 April 2008), with additional themes and media from V 05.45 EL. The interface is drawn by Android using the handset's artwork and fonts. The device firmware and modem do not run on the phone.

**[Download a signed preview APK](https://github.com/szakala-maka/nokia5000d-2-launcher/releases)** for Android 8.0 or later. Open Nokia 5000 like any app to try it. To use it as Home, choose **Menu → Options → Default home app**. Choose your previous launcher there to switch back.

## Controls

| From | Action |
|---|---|
| Standby | Tap Menu or press the centre key. Use Go to for shortcuts and Names for contacts |
| Standby | Swipe up or press Up for Android apps. Press a digit or choose Go to → Enter number to dial |
| Main menu | Tap an icon, use the D-pad and centre, or press 1–9. Options changes the menu view |
| Lists | Tap a row, swipe vertically, or use the keypad. Back returns one level |
| Keypad | Menu or F1 is the left softkey. Back or F2 is the right softkey |

Settings includes nine bundled themes and custom wallpaper. The green variant starts selected. All seven content images specify the labelled grid and the same first ten Go to entries. The arrangement of the nine main icons, some layout details and navigation are reconstructed. The UI expands vertically on tall screens. Choose **Menu → Options → Main menu view → Single** for the large icons found in 03.50.

**Applications → Games** opens Backgammon II, City Bloxx and Snake III. The [compatibility layer](docs/jme.md) runs only these three bundled games using their translated original code and artwork. The D-pad and numeric keypad are available on screen. Android Back leaves a game. Bluetooth multiplayer, SMS and network services are unavailable.

Messaging includes drafts, templates and an optional inbox. Contacts, call logs, received messages and the voice recorder request access only when used. Android may restrict call and SMS history. Android handles final calls, sending messages, contact writes, camera capture, FM hardware, web pages, downloads and system settings. A compatible installed app is required. Opera Mini and Download! are handoffs. Alarm delivery uses the system Clock. The in-app countdown needs the launcher to stay running.

Gallery includes the bundled wallpapers, clip art, frames and sounds. Use Browse to choose personal files. Drafts, notes, calendar entries, recordings and settings stay local. The launcher requests no network permission. Some app panels, text entry and confirmation dialogs differ from the handset.

## Build

Use JDK 17 and the Android SDK with platform 36. Run `gradlew.bat :app:assembleDebug` on Windows or `./gradlew :app:assembleDebug` on Unix. The APK is written under `app/build/outputs/apk/debug/`. The curated resources are already present. No firmware download or device flashing is required.

Research notes cover the [03.50 comparison](docs/03.50.md), [05.45 content images](docs/content.md), [typography](docs/typography.md) and [graphics](docs/graphics.md). The optional extraction scripts require Python 3.12 and Pillow. Use your own RM-362 images. Original firmware files, build directories, private keys and research dumps are excluded from the published tree.

Nokia and the bundled software, fonts, media and artwork belong to their respective owners. This independent preservation project is unaffiliated with Nokia.
