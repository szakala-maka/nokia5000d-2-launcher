Nokia 5000d-2 launcher for Windows

This kit runs the included Android APK in Google's Android Emulator. It recreates
the Series 40 interface in native Android code using the original Nokia art and
fonts. It cannot boot Nokia firmware or flash a phone.

First run

1. On a Windows x64 PC, enable hardware virtualization and Windows Hypervisor
   Platform if needed. Install Android Studio from https://developer.android.com/studio
   and complete its SDK setup. In SDK Manager > SDK Tools, install Android SDK
   Command-line Tools (latest). If the SDK is installed outside the default folder,
   set ANDROID_HOME to its location.
2. Extract this ZIP to a writable folder. Open "Start Nokia.cmd". The script
   looks for Android Emulator, Platform-Tools and the Android 36 default x86_64
   image. If any are missing it asks before installing those packages via
   Google's sdkmanager. Review the licenses in that window. Allow several GB
   of disk space. The emulator and Android image are separate Google downloads.
3. Wait for the 480 x 640 Android window to start. First boot can take several
   minutes. Keep the command window open for the keyboard controls below.
   No Google account, phone, SIM or Nokia firmware file is needed.

Keys

Focus the command window to send these keys to the virtual device.
Arrows move, Enter selects and F1 / F2 are the left and right softkeys.
Press 0-9, * or # to type. Backspace deletes. Esc cancels or exits a game.
C sends the Call key. Android can intercept Call and End. Press F12 to close
the keyboard helper. Close the emulator window to shut down Android.
For responsive games, focus the Android window and use its hardware keyboard
directly. If the emulator intercepts function keys, switch back to the console.

From standby press Enter for Menu. Press 8, 1, then 1, 2 or 3 for Backgammon II,
City Bloxx or Snake III. Press Up on standby for Android apps.

Storage and troubleshooting

The kit creates Nokia5000Preview under %LOCALAPPDATA%\Nokia5000Preview.
That folder contains the virtual phone, its local data, boot.log and error.log.
Keep it for the next run. Closing the preview preserves saves. Deleting that
folder after shutdown removes all your virtual phone data.
The default emulator port is 5576. If it is busy, use another free even port
with Run-Nokia.ps1 -Port 5578 in PowerShell. No existing phone is targeted.
For acceleration help see https://developer.android.com/studio/run/emulator-acceleration

This is an unofficial preservation project. Nokia, Android and the bundled
software and artwork belong to their respective owners.
https://github.com/szakala-maka/nokia5000d-2-launcher
