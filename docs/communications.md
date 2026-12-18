# Calling and messaging on the physical keypad

## Before switching

This preview supports voice calls and single-recipient SMS. **Keep your current messaging app as the default if you need MMS, group messages or RCS.** The launcher cannot download MMS content. A new MMS notice triggers an alert and the app retains up to 32 notification records in its private storage. Switching apps later may not recover the content.

Open **Menu → Settings → Phone**. Choose **Default phone app** or **Default SMS app**, select **Nokia 5000** and approve the Android prompt. Home, Phone and SMS are independent selections. To switch back, choose **Default apps** on either screen. Without these roles, calls and messages open in another app for completion.

Allow call and message notifications. Android 14 and later may also require **Full-screen alerts** for incoming calls on a locked screen. Android controls ringing, emergency calls, SIM availability and access to contacts and history. Check incoming calls on your device before relying on this preview. Manufacturer key handling, lock-screen presentation and carrier delivery need testing on the Qin F22.

## Phone

* Type digits on standby. Press the green key or **Options → Call**, then confirm. Centre opens a contact editor with the number filled in. Enter + by pressing * twice at the start. Use Left and Right to move the cursor and Clear to remove a digit.
* Centre answers an incoming call. The right softkey rejects it. During a call, Centre toggles mute when supported. Options includes loudspeaker or handset, audio output, hold, and switching calls when available. Digits, * and # send tones. Leave the tone screen with Back before pressing the right softkey to end the call.
* For an existing call, use its Android notification. The green key on standby also attempts to reopen the call. The call window blocks screenshots to keep caller details private.
* **Names → Options** offers search, favourites and new contacts. Saving asks for confirmation. Editing affects one number and the associated name. Use Android's editor for linked accounts and other fields. **Log → All calls → Options** provides search and call filters. Lists load 24 entries per page.

### Call screens in 0.14.0

Incoming, outgoing and connected calls now use separate animations. The caller appears in the lower part of the display. The space above is reserved for a contact picture, the mute indicator or another line. A picture requires an existing Contacts grant and a matching Android thumbnail. The duration is based on the time Android reports the call connected. The right softkey reads **End call** so the call can be ended even if Android intercepts a physical End key.

![Incoming](screens/call-incoming.png) ![Calling](screens/call-outgoing.png) ![Connected](screens/call-active.png) ![Muted with loudspeaker](screens/call-muted.png)

![Call options](screens/call-options.png) ![Sending tones](screens/call-tones.png) ![Held with a second line](screens/call-held.png)

These are Android renders with synthetic caller data. The separate test app in `tools/phone-preview` uses the same drawing code and has no phone permissions. The production call window still blocks screenshots. To build the test app, run `gradlew -I tools/phone-preview/preview.gradle :app:assembleDebug` and install the debug APK on a test device. Run `adb shell am start -S -W -n org.retro.nokia.fixture/org.retro.nokia.PhonePreview --ei scene 0` for the first picture. Scenes 0 through 6 follow the order above.

The 03.50 firmware guest has no SIM or network. A normal test number produced an emergency-only notice. A separate offline attempt in the isolated ARM model showed the handset indicator and End call label. No network call was made. The incoming, outgoing and connected assignments to bank 0 templates `0x113e`, `0x118b` and `0x1770` are inferred. Their caller fields, full-width 12-pixel animation zones and 100-pixel mute image fit the original artwork. The caller strip colour, wording, exact key assignments and photo placement still need comparison with a connected handset.

PPM records 185, 186 and 187 contain 36, 36 and 45 frames respectively, all 100 ms long. The artwork matches across both supplied builds. `tools/stage.py` packs the frames into three PNG strips. `tools/call_art.py` decodes EJ legacy indicators 19 and 46 after the 03.50 graphics extraction.

## Text messages

* Press Left on standby or choose **Messaging → Create message → Message**. Enter a number or use Add for contacts. Press Down to write. Repeated presses on 2–9 cycle letters. Use * for symbols and # to change input mode. Hold Clear to clear a field.
* Use Options for templates, preview, contact details and drafts. Save a draft before leaving Home. Drafts are private to the launcher. New texts allow 1,000 characters, and the editor preserves longer imported messages up to 4,000. The counter shows remaining characters and estimated SMS segments.
* Centre on the text field asks for confirmation when Nokia 5000 is the SMS default. Android needs a default SMS SIM. Multiple segments may incur multiple charges. Submission and Sent items do not guarantee delivery. Check Outbox for failures before retrying.
* Reading an incoming SMS marks it read when the launcher is the default SMS app. The message menu offers Reply, Forward and confirmed individual deletion for unlocked Inbox and Sent items. Text notifications omit sender and message content. Quick replies require review.

## Comparisons

The left side shows the 03.50 EJ firmware on the Windows workbench. The right shows the Android emulator. Time, operator, date visibility and input differ. The Android recipient field starts in number mode. E-mail uses Android. The insertion strip is visual reference for unsupported MMS features. The call screen uses Nokia artwork and Android Telecom states. It has no matching live network capture from the firmware.

![Standby number](screens/compare-comm-dial.png)
![Long number](screens/compare-comm-long.png)
![Create message](screens/compare-comm-create.png)
![New text message](screens/compare-comm-empty.png)
![Typing](screens/compare-comm-typed.png)
![Options](screens/compare-comm-message-actions.png)


### Inside folders and contacts in 0.12.0

Names now lists each contact once. Centre opens Details. Scroll to a phone number and press Centre to request a call, or open Options to send a message or edit that number. The new contact form supports last and first names, mobile and home numbers. Contact photos use Nokia's placeholder.

Opening an Inbox row goes straight to the message. Centre replies when the sender is a phone number. Up and Down scroll by line. Left and Right scroll by page. Options includes forwarding, message details and **Save message**. This creates a separate copy in **Messaging > Saved items > Saved messages**. Removing that copy leaves the Android SMS intact. Deleting the original SMS leaves the saved copy intact. Copies and drafts are local to the app and are lost on uninstall.

The next pairs compare 03.50 EJ on the left with Android on the right. The original guest phone book contains a single test contact. The Templates list follows the observed order of all eleven entries.

![Names](screens/compare-comm-names.png)
![Contact details](screens/compare-comm-person.png)
![New contact](screens/compare-comm-new-contact.png)
![Empty Inbox](screens/compare-comm-empty-inbox.png)
![Saved items](screens/compare-comm-folders.png)
![Templates](screens/compare-comm-templates.png)
![Preview](screens/compare-comm-preview.png)

The guest has no live network. The populated inbox, SMS header and call details below use synthetic Android records. Their layouts are inferred from the firmware's two-line template rows, message preview, detail forms and original status icons. The unread and opened envelope images below reflect actual read state. A sender name requires contact access. Private calls omit the number and call action.

![Inbox](screens/comm-inbox.png) ![Open message](screens/comm-reader.png) ![Options](screens/comm-reader-options.png)

![Call history](screens/comm-history.png) ![Call details](screens/comm-call-detail.png)

To repeat the screen checks, use a dedicated Nokia5000Preview AVD with a synthetic contact, SMS and call record, plus the corresponding read permissions. Run `python tools/communications_smoke.py emulator-5570`. The separate `comms_smoke.py` checks composer and role entry points.
