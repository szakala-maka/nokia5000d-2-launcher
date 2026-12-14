# Web and preinstalled applications

The original 03.50 firmware is on the left in each comparison. The signed Android build is on the right. Android supplies the current time, signal and battery values.

![Web](screens/compare-pre-web.png)
![Bookmarks](screens/compare-pre-bookmarks.png)
![Address](screens/compare-pre-address.png)
![Web settings](screens/compare-pre-web-settings.png)

The firmware showed seven Web rows. Its Web address editor has a 512-character limit. The launcher retains legacy bookmarks and supports folders. Last web addr. lasts until the process exits. Android controls live page rendering, cookies and cache.

## Android screens

![Applications](screens/pre-applications.png) ![Opera Mini](screens/pre-opera.png)
![Download!](screens/pre-download.png) ![Collections](screens/pre-suites.png)

Applications adds Android Apps in position 3. Use Search to filter the list. The original Games and Collection keypad positions are unchanged.

The firmware workbench reached Opening Download! and timed out trying to start Opera Mini. The screens inside these apps are native adaptations based on their supplied JARs. The launcher does not use a vintage proxy, make store purchases or install suites.

* **Opera Mini 4.0.10** uses the original splash geometry, red skin and presets. Use Left and Right on the search row to change providers. Digits 1 to 9 open Speed Dial. Local history is off by default. Android handles browsing and may retain its own history.
* **Download! 3.2.8** uses the original skin and artwork. After accepting the offline notice, choose No at the update prompt. Browse six local applications using Left and Right, search and save favourites. My downloads opens Android Downloads.

Run the scripts in tools named opera_art.py and download_art.py after extracting 03.50 EJ Blue. The APK checker verifies 186 application resources, including the decoded images. The preloads_smoke.py script expects a dedicated default-layout preview AVD. Pass --first-use on a new install.
