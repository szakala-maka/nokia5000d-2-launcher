<img src="assets/icon.svg" width="64" height="64" alt="">

# Nokia 5000d-2 Native Launcher

An unofficial Android Home app based on Nokia 5000d-2 RM-362 V 03.50 EJ (11 April 2008), with additional themes and media from V 05.45 EL. The interface is drawn by Android using the handset's artwork and fonts. The device firmware and modem do not run on the phone.

**[Download a signed preview APK](https://github.com/szakala-maka/nokia5000d-2-launcher/releases)** for Android 8.0 or later. Open Nokia 5000 like any app to try it. To use it as Home, choose **Menu → Options → Default home app**. Choose your previous launcher there to switch back.

<p>
  <img src="docs/screens/standby.png" width="23%" alt="Standby">
  <img src="docs/screens/menu.png" width="23%" alt="Main menu">
  <img src="docs/screens/profiles.png" width="23%" alt="Profiles">
  <img src="docs/screens/applications.png" width="23%" alt="Applications">
</p>

## Windows firmware emulator for RM-362

The [Windows x64 firmware workbench](https://github.com/szakala-maka/nokia5000d-2-launcher/releases/download/v0.5.0-shell-preview/RM362-Firmware-Workbench-v0.5.0-x64.zip) runs Nokia ARM code from your extracted 03.50 EJ or 05.45 EL update. Extract the ZIP and open **Start RM362.cmd**. Select the MCU and choose **test** or **local** for a visible diagnostic boot. **Normal startup still shows a white LCD. Standby, menus and the keypad are unfinished.** Read the [setup instructions and limitations](docs/firmware.md).

The Android launcher uses the [measured layout rectangles](docs/layout.md) for the frame, status indicators, softkeys, menu cells and several lists. The firmware routines returned the same dimensions for nine corresponding templates across both builds. Matching templates to screens and positioning text still involve interpretation. The four images above show the Android app.

## Older Windows Android preview

Get the [Windows preview ZIP](https://github.com/szakala-maka/nokia5000d-2-launcher/releases/download/v0.4.0-shell-preview/Nokia-5000d-2-Windows-Preview-v0.4.0.zip). Extract it and open **Start Nokia.cmd**. The kit includes a signed APK, a PowerShell setup script and a keyboard helper. It uses Google's Android Emulator with a dedicated 480 x 640 virtual device. This is how the launcher screenshots are tested. The kit cannot boot a Nokia firmware image.

Windows x64, hardware virtualization and the Android SDK are required. Install [Android Studio](https://developer.android.com/studio) and Android SDK Command-line Tools (latest). Setup offers to install any missing emulator packages from Google. See [Windows instructions](tools/windows/README.txt) for prerequisites, troubleshooting and save locations.

On first launch, dismiss Android's full-screen tip. If the Android 36 image reports that Bluetooth keeps stopping, close the error and turn off Bluetooth in the virtual device's Settings. The launcher and local games work with Bluetooth off.

## Controls

The launcher is designed for a physical keypad like the Qin F22. Version 0.4.0 removes touch navigation, swipes and on-screen keypads. Use an external keyboard on a touchscreen-only phone. Check that the keys work before making this your default Home app.

| From | Action |
|---|---|
| Standby | Centre opens Menu. Left softkey opens Go to. Right softkey opens Names |
| Standby | Up opens Android apps. Left writes a message. Right opens the camera. Digits start dialling |
| Active standby | Down focuses the shortcut bar. Left and Right move. Centre opens. Back leaves the bar |
| Main menu or lists | D-pad moves. Centre selects. Press 1 to 9 for numbered entries |
| Softkeys | Menu or F1 is the left softkey. Back or F2 performs the displayed right action |
| Editing | Press 2 to 9 repeatedly for letters, 0 for space and 1 for punctuation. Use * for symbols and # for case and numbers |
| Editing | Centre accepts. Clear deletes. Hold Clear to erase the field. Options includes Cancel. Escape cancels on a keyboard |
| Calculator | Up adds, Down subtracts, Left multiplies, Right divides. Centre evaluates. # enters decimals and * opens functions |
| Converter | * enters decimals and # changes sign |
| Games | D-pad, centre, numbers and softkeys. Hold Back or press Escape to exit |

Settings includes nine bundled themes and custom wallpaper. New installations start with Blue Impressions and a dotted standby background reconstructed from a handset photograph. To restore the original blue wallpaper open **Settings → Display → Wallpaper → Theme default**. Explicit theme and wallpaper choices survive upgrades. All seven content images specify the labelled grid and the same first ten Go to entries. The grid order, header, scrolling and softkeys follow handset photos. The UI expands vertically on tall screens. Choose **Menu → Options → Main menu view → Single** for the large icons found in 03.50.

The Applications screen has Games and Collection folders. Their sizes reflect the packaged game suites and collection icons. Find Android apps under Options or in Collection. Profile selection changes the label on standby. Personalise opens Android sound settings. System audio modes are not changed automatically.

**Applications → Games** opens Backgammon II, City Bloxx and Snake III. The [compatibility layer](docs/jme.md) runs only these three bundled games using their translated original code and artwork. The 240 x 320 game display is scaled proportionally and centred with no controls over the artwork. Bluetooth multiplayer, SMS and network services are unavailable.

Messaging includes drafts, templates and an optional inbox. Contacts, call logs, received messages and the voice recorder request access only when used. Android may restrict call and SMS history. Android handles final calls, sending messages, contact writes, camera capture, FM hardware, web pages, downloads and system settings. A compatible installed app is required. Opera Mini and Download! are handoffs. Alarm delivery uses the system Clock. The in-app countdown needs the launcher to stay running.

Gallery includes the bundled wallpapers, clip art, frames and sounds. Use Browse to choose personal files. Drafts, notes, calendar entries, recordings and settings stay local. The launcher requests no network permission. The English multi-tap editor has no predictive dictionary. App panels and dialogs are reconstructions. Android may intercept Call, End or Menu depending on the device.

## Build

Use JDK 17 and the Android SDK with platform 36. Run `gradlew.bat :app:assembleDebug` on Windows or `./gradlew :app:assembleDebug` on Unix. The APK is written under `app/build/outputs/apk/debug/`. The curated resources are already present. No firmware download or device flashing is required.

Research notes cover the [03.50 comparison](docs/03.50.md), [05.45 content images](docs/content.md), [typography](docs/typography.md) and [graphics](docs/graphics.md). The optional extraction scripts require Python 3.12 and Pillow. Use your own RM-362 images. Original firmware files, build directories, private keys and research dumps are excluded from the published tree.

Nokia and the bundled software, fonts, media and artwork belong to their respective owners. This independent preservation project is unaffiliated with Nokia.
