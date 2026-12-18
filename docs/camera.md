# Camera and Gallery

Up on standby opens the camera by default. You can also use **Menu > Media > Camera** or **Video**. Camera access is optional. The Android system camera is available from Options on supported phones.

The original 03.50 firmware reached Camera on standby in the Windows workbench. Its viewfinder was rotated for landscape use. This launcher adapts the layout to the Qin keypad in portrait and uses Android camera hardware. The screens below show a synthetic test scene from the Android emulator.

![Camera](screens/camera-finder.png) ![Recording](screens/camera-record.png)

| Key | Action |
| --- | --- |
| Centre or 5 | Capture a photo, start video, pause or resume |
| Left or Right | Switch between photo and video |
| Up or Down | Zoom if the sensor supports it |
| Options | Select timer or quality, mute video or open the system camera |
| Back | Cancel the timer, stop and save video or exit the viewfinder |

The microphone is requested when starting video with sound enabled. To record without sound, choose **Options > Mute** in video mode. The photo timer offers 3, 5 and 10 seconds. Available resolutions depend on the Android camera. The original handset's night mode and image sequence are unavailable.

## Private captures

![Images](screens/camera-images.png) ![Image viewer](screens/camera-photo.png)

![Video clips](screens/camera-clips.png) ![Video player](screens/camera-movie.png)

Completed JPEG and MP4 files appear in Gallery. They stay in private app storage until you select **Options > Save a copy** and choose a destination. **Uninstalling or clearing app data removes private captures.** Delete asks for confirmation. Removing an imported document from the list leaves its source intact. The external system camera manages its own files.

Centre zooms a photo or pauses and resumes a clip. Left and Right seek by five seconds in video playback. The left softkey stops playback and resets the position. Back returns to the list.

## Verification

Android 16, 480 by 640, synthetic rear camera with microphone access denied. Captured a JPEG, recorded a muted clip with pause and resume, reopened both in Gallery and exported the video through the system picker. The copy contained one 1280 by 720 H.264 stream of 8.19 seconds. Physical sensors, audio recording, manufacturer key codes and unsupported formats still need device testing.
