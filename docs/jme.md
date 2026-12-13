# Bundled Java ME games

The host adapts the [Sony Ericsson launcher runtime](https://github.com/szakala-maka/sony-ericsson-launcher/tree/58fc3f402cfdbfe02a00570cd34c17f54316f901/native-shell/src/main/java/dev/k770/nativeui/jme). Its [build file](https://github.com/szakala-maka/sony-ericsson-launcher/blob/58fc3f402cfdbfe02a00570cd34c17f54316f901/native-shell/build.gradle) describes a prepared suite containing a DEX file, the original manifest and game resources. The referenced preparation script was absent from that revision. The Nokia build tool implements this step locally.

| String extra `app` | Game | Version | Classes |
| --- | --- | --- | ---: |
| `gammon` | Backgammon II | 2.57 | 44 |
| `bloxx` | City Bloxx | 1.0.25 | 17 |
| `snake` | Snake III | 1.5 | 37 |

## Integration

Register `org.retro.nokia.jme.JmeActivity` as a private activity with `android:exported="false"`, `android:process=":games"`, portrait orientation and configuration handling for orientation, screen size and keyboard changes. Launch with an explicit intent, for example

```java
startActivity(new Intent(this, org.retro.nokia.jme.JmeActivity.class)
        .putExtra("app", "snake"));
```

Keep shrinking and obfuscation disabled for this package. The DEX files refer to the Java API names directly. Each activity loads only a bundled asset in a fresh class loader. Its private cache copy becomes read-only before the first byte is written. Finishing the activity terminates the dedicated games process after cleanup so game threads cannot keep running in the launcher. Android processes in the same application share a UID. The runtime relies on the three fixed inputs and does not provide a sandbox for third-party code.

## Regenerating the suites

With Python 3.12, JDK 17 on PATH and Android SDK platform 36 plus build-tools 36.0.0 under `ANDROID_HOME`, run from the project root

```powershell
python -B tools/jme/prepare.py
```

The script verifies the SHA-256 of each original EJ JAR in `build/0350/content/ej_gre/fs/predefjava/predefgames/`. It compiles the host with javac and D8, remaps MIDP, Nokia UI, Bluetooth, messaging and System constant-pool references, then checks class and member references against each suite, the host and Android. D8 produces a separate DEX for each game, preserving duplicate obfuscated names across games. D8 ignores old inner-class metadata entries without enclosing methods in City Bloxx and Snake III. Each directory under `app/src/main/assets/jme/` contains `metadata.properties` and `suite.jar`. Android builds use these prepared assets directly.

## Controls and limits

- Tap the display or OK to select. The two bars beside Up correspond to the left and right softkeys. Use 123 and D-pad to switch layouts. C deletes a character in text fields.
- Hardware directions, center or Enter, F1 or Menu, F2, digits, star and pound map to handset input. Android Back or Escape exits the activity.
- Each game gets private record stores under `files/jme/<app>/rms/`. The shim reports an English Nokia 5000d-2 environment. It renders a 240 × 320 screen. High-level forms and font metrics are approximations. The numeric keypad does not emulate multi-tap alphabetic typing.
- The host blocks connections, SMS, external actions, vibration and light changes. Backgammon's original permission-denial path disables remote matches. Audio uses Android's available MediaPlayer codecs. None of these three archives references M3G.
- To check a build on Android, start each game from the launcher, navigate past its splash screen, enter gameplay, pause and resume, then exit and reopen. Check both softkeys, saved progress, input repeat and audio. Runtime failures use the log tag `NokiaJme`.
