# Web and preinstalled applications

The original 03.50 firmware is on the left in each comparison. The signed Android build is on the right. Android supplies the current time, signal and battery values.

![Web](screens/compare-pre-web.png)
![Bookmarks](screens/compare-pre-bookmarks.png)
![Address](screens/compare-pre-address.png)
![Web settings](screens/compare-pre-web-settings.png)

The firmware showed seven Web rows. Its Web address editor has a 512-character limit. The launcher retains legacy bookmarks and supports folders. Last web addr. lasts until the process exits. Android controls live page rendering, cookies and cache.

## Applications and startup

Open **Menu → 8**. The first two folders follow the original order. Android Apps stays at **3**. The firmware reports installed sizes in the list and different numbers in Details. For example, the original Games folder shows 685 kB in the list and 683 kB in Details. Memory status reports Android storage instead.

![Applications on the handset firmware and Android](screens/compare-app-applications.png)
![Games](screens/compare-app-games.png)

* **Options → Type of view** switches between List with details, List and Grid. In either list, Right enters a folder and Left returns to its parent. In Grid, use the arrows to move and the centre key to open.
* **Options → Search** in a list accepts multi-tap input. Clear removes one character and Back closes an empty search. The launcher retains numbered shortcuts for the visible rows. Other digits start a search directly.
* **Options → Add folder** creates a local folder. Mark items to review, move, copy or delete them together. These actions change launcher shortcuts. They leave the Android apps, original game files and saved progress intact. To bring back a removed program, choose **Options → Downloads → Restore applications** at the top level.
* **Options → Details** shows the installed program’s metadata. Use Up and Down to page through it. Back returns to the highlighted option.

![Backgammon II options](screens/compare-app-game-options.png)
![Backgammon II details](screens/compare-app-details.png)

**Options → Application settings** controls the current profile’s application tones, game lights and vibration. Its left softkey offers access settings for Opera Mini and Download! even though their original signed entries disable Application access. Network access controls whether the launcher can hand off to a browser or app store. The other categories record local choices only. Android permissions stay unchanged.

![Network access choices](screens/compare-app-network.png)

The original games use their translated code. Android draws the high-level lists with the selected theme and the phone’s menu glyphs. The offline firmware reached the two menus below and Converter. The City Bloxx and Opera Mini firmware probes timed out during opening. City Bloxx runs on Android. See [game controls and limits](jme.md).

![Backgammon II](screens/compare-app-backgammon.png)
![Snake III](screens/compare-app-snake.png)

**Settings → Phone → Start-up tone → Preview** replays the original static image. The firmware reads the U002 Wakeup MIDI into its playback buffer just before showing the hands. The launcher holds the picture for the score’s 4.61 seconds or until a key press. Android synthesizes the music, so instrument sounds can differ.

![Startup](screens/compare-app-startup.png)

To reproduce the comparisons, use the 03.50 EJ [firmware workbench](firmware.md) with the scripts in `tools/rm362` named `applications_lcd.py`, `suite_lcd.py`, `startup_lcd.py`, `game_menu_lcd.py` and `launch_lcd.py gammon`. Run `tools/application_art.py --check`. On the dedicated Blue Impressions preview run `tools/applications_smoke.py emulator-5570`, `tools/games_smoke.py emulator-5570` and then `tools/compare_applications.py`. The comparisons omit changing status information and the extra Android row. Startup uses the whole frame.

## Android screens

![Applications](screens/pre-applications.png) ![Opera Mini](screens/pre-opera.png)
![Download!](screens/pre-download.png) ![Collections](screens/pre-suites.png)

The firmware workbench reached Opening Download! and timed out trying to start Opera Mini. The screens inside these apps are native adaptations based on their supplied JARs. The launcher does not use a vintage proxy, make store purchases or install suites.

* **Opera Mini 4.0.10** uses the original splash geometry, red skin and presets. Use Left and Right on the search row to change providers. Digits 1 to 9 open Speed Dial. Local history is off by default. Android handles browsing and may retain its own history.
* **Download! 3.2.8** uses the original skin and artwork. After accepting the offline notice, choose No at the update prompt. Browse six local applications using Left and Right, search and save favourites. My downloads opens Android Downloads.

Run the scripts in tools named opera_art.py and download_art.py after extracting 03.50 EJ Blue. The APK checker verifies 186 application resources, including the decoded images. The preloads_smoke.py script expects a dedicated default-layout preview AVD. Pass --first-use on a new install.
