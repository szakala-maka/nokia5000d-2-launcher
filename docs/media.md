# Music player, Radio and Voice recorder

Use the D-pad and physical softkeys. These screens use the Nokia control images as key indicators. The left image in each pair is the RM-362 03.50 EJ guest. The right image is the Android launcher at the same logical resolution.

## Music player

Select **Options > All songs** to choose a track. The three original songs are available on a fresh install. Import audio under **Gallery > Music files**. **Now playing** shows the current queue.

- Centre or 5 plays and pauses. Left and Right or 1 and 3 change tracks.
- Up and Down or 2 and 8 adjust the player's own level. Use 4 and 6 to seek.
- Options toggles repeat, shuffle and mute. These settings affect the current player. Back closes it.

![Empty player](screens/compare-media-player.png)
![Options](screens/compare-media-options.png)
![Song list](screens/compare-media-songs.png)
![Playing the first song](screens/compare-media-play.png)

## Radio

Choose **No** at the initial search prompt to use the local dial. Left and Right tune from 87.5 to 108.0 MHz. Centre switches the dial off and on. Choose **Options > Set frequency**, enter 1080 and press Centre for 108.0 MHz. **Save station** stores the first preset. **Stations** then offers up to 20 local presets and options to rename or delete them.

The launcher cannot control a phone's FM tuner through a standard Android API. **Search all stations** and **Settings** offer an external radio app or a station website. Listening, volume and scanning depend on that app and device hardware. The local dial and level do not control the external app.

![Radio](screens/compare-media-radio.png)
![Radio options](screens/compare-media-radio-options.png)
![Frequency editor](screens/compare-media-frequency.png)

## Voice recorder

Opening **Media > Voice recorder** leaves the microphone closed. Select Record to request access. Centre again stops and saves. While recording, use Left or Right to select Pause and Centre to pause or resume. Options opens the recordings list or selects voice or music quality. Leaving the recorder ends recording.

![Idle recorder](screens/compare-media-recorder.png)
![Recorder options](screens/compare-media-rec-options.png)
![Quality](screens/compare-media-quality.png)

The launcher stores private AAC files at 32 or 96 kbps as Voice000.m4a and subsequent numbers. The firmware showed an AMR filename. Older launcher recordings remain available. Uninstalling removes private recordings.

## Checks

On a dedicated 480 × 640 Nokia5000Preview AVD, run `python tools/media_smoke.py emulator-5570`. It checks player entry, playback, pause, mode controls, volume, seek, recorder navigation without microphone access and radio controls. The desktop checks in `tools/tests` cover queue order, radio frequencies and preset handling, recorder timing and file creation. Audio quality, physical microphone input and FM hardware require handset testing.
