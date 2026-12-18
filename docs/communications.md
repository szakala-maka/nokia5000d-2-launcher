# Calling and messaging on the physical keypad

## Before switching

This preview supports voice calls and single-recipient SMS. **Keep your current messaging app as the default if you need MMS, group messages or RCS.** The launcher cannot download MMS content. A new MMS notice triggers an alert and the app retains up to 32 notification records in its private storage. Switching apps later may not recover the content.

Open **Menu → Settings → Phone**. Choose **Default phone app** or **Default SMS app**, select **Nokia 5000** and approve the Android prompt. Home, Phone and SMS are independent selections. To switch back, choose **Default apps** on either screen. Without these roles, calls and messages open in another app for completion.

Allow call and message notifications. Android 14 and later may also require **Full-screen alerts** for incoming calls on a locked screen. Android controls ringing, emergency calls, SIM availability and access to contacts and history. Check incoming calls on your device before relying on this preview. Manufacturer key handling, lock-screen presentation and carrier delivery need testing on the Qin F22.

## Phone

* Type digits on standby. Press the green key or **Options → Call**, then confirm. Centre opens a contact editor with the number filled in. Enter + by pressing * twice at the start. Use Left and Right to move the cursor and Clear to remove a digit.
* Centre answers. The right softkey first silences an incoming call and then changes to Reject. Options silences ringing and opens Loudspeaker, Answer, Send message and Reject where available. Send message opens a composer and requires a separate send action.
* During a call, Centre opens Menu. Exit returns to the call. Right on the D-pad opens Calendar. Up and Down adjust Android call volume. The right softkey switches speaker and handset, unmutes a muted call or resumes a held call.
* **End a connected call with the red key or Options > End call.** Some Android devices intercept the red key. An ongoing call notification also provides an end action. Hold, mute and audio routes depend on Telecom capabilities.
* Digits during a connected call open **Options / Save / Clear**. Use Left and Right to edit the number. Press Centre to save it or choose **Options > Send DTMF** to use it for tones. The green key requests another call with confirmation.
* For an automated phone menu, choose **Options > Send DTMF**. Enter the digits or use Search to pick a contact number. **Digits are visible on screen.** Centre sends only when labelled DTMF. Stop cancels the rest of the sequence. Leaving the call screen during playback also cancels it. Mark text, Mark all, Copy, Cut marked and Paste use a temporary buffer private to the editor.
* For an existing call, use its Android notification. The green key on standby also attempts to reopen the call. The call window blocks screenshots to keep caller details private.
* **Names → Options** offers search, favourites and new contacts. Saving asks for confirmation. Editing affects one number and the associated name. Use Android's editor for linked accounts and other fields. **Log → All calls → Options** provides search and call filters. Lists load 24 entries per page.

### Call screens

Each pair shows the **03.50 EJ firmware on the left** and the **Android renderer on the right**. Both use a fictional caller. The Android examples use the 0.20.0 renderer and the [original menu glyphs](typography.md). The firmware runs offline with simulated call events. On incoming calls the key that wakes the guest also opens Camera underneath. Android uses the current theme wallpaper to avoid exposing the preceding app or a private Gallery photo on the lock screen.

| State | Firmware and Android |
| --- | --- |
| Incoming | ![Incoming](screens/call-incoming.png) |
| Silenced | ![Silenced](screens/call-silenced.png) |
| Incoming options | ![Incoming options](screens/call-answer-options.png) |
| Waiting | ![Waiting](screens/call-waiting.png) |
| Calling | ![Outgoing](screens/call-outgoing.png) |
| Connected | ![Connected](screens/call-active.png) |
| Muted | ![Muted](screens/call-muted.png) |
| Connected options | ![Options](screens/call-options.png) |
| Held | ![Held](screens/call-held.png) |

The solid softkey masks agree across all 16 comparisons, including blank keys during volume and unmute notices. All 20 rows sampled across the four Options menus match at full text coverage. The solid black text masks also agree inside the tested caller, status and DTMF rectangles. The check excludes the moving progress strip and trailing Calling dots.

The firmware selected templates 0x113E for incoming calls, 0x118B for outgoing calls and 0x0C38 for a connected call. The panels start at LCD rows 209, 204 and 214 respectively. The 12-pixel strip animates while ringing and dialling. The connected panel shows In call without the strip. Timing, colour quantisation, network, headset and battery indicators can differ. The timer, summary and photo positioning remain approximations. The Android layout extends vertically for tall screens.

### In-call editors and volume

The offline guest is on the left. The Android test app on the right renders the same fictional call with the production drawing code.

| State | Firmware and Android |
| --- | --- |
| Number entry | ![Edit a number](screens/call-number.png) |
| Options with a number | ![Number options](screens/call-number-options.png) |
| Search for tones | ![Empty Send DTMF form](screens/call-tones.png) |
| Enter tones | ![Typed tones](screens/call-filled.png) |
| Mark text | ![Marking options](screens/call-mark.png) |
| Voice volume | ![Volume](screens/call-volume.png) |
| Unmuted | ![Unmute confirmation](screens/call-unmuted.png) |

The firmware had no modem. The Android implementation uses 150 ms tones with a 100 ms gap. The volume scale maps the available Android voice range to ten bars. Notice timing and tone timing are approximations.

These additional Android examples show the optional timer and summary.

![Timer](screens/call-timer.png) ![Summary](screens/call-summary.png)

See [offline call captures](firmware.md#offline-call-captures) for the firmware procedure. For Android, build the separate permission-free test app with `gradlew -I tools/phone-preview/preview.gradle :app:assembleDebug` and install the debug APK on a test device. Run `adb shell am start -S -W -n org.retro.nokia.fixture/org.retro.nokia.PhonePreview --ei scene 0`. Scenes 0 through 7 show incoming, outgoing, connected, muted, options, tone entry, held and summary. Scenes 9 through 12 show the timer, silence, incoming options and waiting. Scenes 13 through 18 show number entry, empty Send DTMF, volume, unmuted, marking and number options. The published call activity keeps screenshot protection enabled.

With the separate test APK installed on Nokia5000Preview, run `python tools/phone-preview/check.py --capture emulator-5570 --output build/call-pairs`. This opens each fictional scene, checks the visible panel against `build/call-lcd` and saves the pairs. Omit `--capture` to recheck saved screens offline.

The virtual Android modem checks covered incoming calls, answer by digit, silence, rejection, mute, unmute, tone entry, Menu and return, end and summary dismissal. A real network, physical keypad, simultaneous calls, headset audio and locked-device behavior still need testing.

## Text messages

* Press Left on standby or choose **Messaging → Create message → Message**. Type a name and choose Match, or hold the digits for a number and press Down to write. Repeated presses on 2–9 cycle letters. Use * for symbols and # to change input mode. Hold Clear to clear a field.
* Use Options for templates, preview, contact details and drafts. In the text field, Mark text starts a selection. Move the cursor to extend it. Centre copies the selection, and Options offers Cut marked. Paste uses the editor's temporary buffer. Save a draft before leaving Home. Drafts are private to the launcher. New texts allow 1,000 characters, and the editor preserves longer imported messages up to 4,000. The counter shows remaining characters and estimated SMS segments.
* Centre on the text field asks for confirmation when Nokia 5000 is the SMS default. Android needs a default SMS SIM. Multiple segments may incur multiple charges. Submission and Sent items do not guarantee delivery. Check Outbox for failures before retrying.
* Reading an incoming SMS marks it read when the launcher is the default SMS app. The message menu offers Reply, Forward and confirmed individual deletion for unlocked Inbox and Sent items. Text notifications omit sender and message content. Quick replies require review.

### Recipient matching and smileys in 0.18.0

* To write to a contact, press Left on standby. In **To**, type the start of the displayed name with the keypad. Centre now says **Match**. A single contact with one number fills the address and puts the cursor in Text. Multiple numbers open a filtered Names list. Press Select, choose a number and press Select again. A miss shows Names without a filter.
* For a phone number, **hold each digit** or press **# three times** from Abc to reach 123. You can also hold # and choose Number mode. Press **Down** to go straight to Text. Centre on a typed number opens Names, as in the firmware.
* Press Up from Text to highlight the recipient. Clear removes the whole highlighted entry. Typing replaces it. The displayed semicolon and brackets are formatting. The SMS destination is the number alone. Only one recipient is supported.
* From Names, choose **Options > Send message > Message**. Select the mobile or home number if the contact has both. To copy a name or number into the body, use **Options > Insert contact detail** in Text.
* In Text, press **\*** for symbols. Press it again for smileys. Navigate with the D-pad or 2, 4, 6 and 8. Centre or 5 inserts the selection. The sixteen faces use three-character sequences such as `:-)`. Clear deletes one character, so a face becomes ordinary text as you edit it. SMS length and billing use the underlying text.

The 03.50 EJ images on the left and the Android captures on the right use fictional contacts. The Android phonebook includes one extra record. Caret phase, status icons, font rasterisation and colour conversion can differ. The guest showed no visible response to Add in an empty field. Android opens Names from Add and requests contact access there if needed. No contact permission is needed to type a number and press Down. Flash and Audio message show availability notices.

| Action | Firmware and Android |
| --- | --- |
| New message | ![Empty To](screens/sms-new.png) |
| Enter Ad | ![Typed prefix](screens/sms-ad.png) |
| Match | ![Resolved contact](screens/sms-match.png) |
| Select recipient | ![Selected label](screens/sms-up.png) |
| No matching name | ![Names](screens/sms-miss.png) |
| Hold # | ![Mode menu](screens/sms-heldhash.png) |
| Number mode | ![Digits](screens/sms-numdigits.png) |
| Contact with two numbers | ![Filtered picker](screens/sms-mamat.png) |
| Mobile | ![First number](screens/sms-pick.png) |
| Home | ![Second number](screens/sms-pickhome.png) |
| Use home number | ![Resolved home number](screens/sms-homechosen.png) |
| Send from Names | ![Send menu](screens/sms-viaNames.png) |
| Choose Home from Names | ![Number choice](screens/sms-home.png) |
| Start writing | ![Composer from Names](screens/sms-resolved.png) |
| Symbols | ![Symbols](screens/sms-syma.png) |
| Smileys | ![Smileys](screens/sms-smilea.png) |
| Insert face | ![Three characters](screens/sms-insert01.png) |

See [offline replays](firmware.md#offline-recipient-and-symbol-captures). For Android, use the isolated Nokia5000Preview AVD with read access to two fictional contacts, Ad Tggm (mobile 555) and Mat Ad (mobile 5550, home 5551), sorted given name first. Leave Phone and SMS roles with the stock apps. Run `python tools/recipient_smoke.py emulator-5570`, then `python tools/compare_recipient.py`. The latter outputs 17 comparisons and reports per-channel errors for the selected regions. Neither test sends an SMS.

## Earlier comparisons

The left side shows the 03.50 EJ firmware on the Windows workbench. The right shows the Android emulator. Time, operator, date visibility and input differ. These older images show number mode. Version 0.18.0 starts in Abc. E-mail uses Android. The insertion strip is visual reference for unsupported MMS features. The call screen uses Nokia artwork and Android Telecom states. It has no matching live network capture from the firmware.

![Standby number](screens/compare-comm-dial.png)
![Long number](screens/compare-comm-long.png)
![Create message](screens/compare-comm-create.png)
![New text message](screens/compare-comm-empty.png)
![Typing](screens/compare-comm-typed.png)
![Options](screens/compare-comm-message-actions.png)


### Names and contact menus in 0.16.0

Press a digit in Names to start an inline search. Repeated presses cycle letters. The search matches the start of the displayed name. Clear removes a letter. Back closes the empty box. Choose View all on an unsuccessful search to reset it.

Options changes when the name or a number is selected. Mark and Mark all track selection across pages. Android Contacts handles account operations, group creation, deletion and additional fields. These actions depend on the installed contact editor. Send business card asks before sharing the full vCard. The ordinary Copy number action uses Android's clipboard.

The firmware phonebook on the left and the Android phonebook on the right use different fictional contacts. Their clocks, operator status, contact data and number of fields differ. Extra Android actions below the original number options change the scrollbar height.

| State | Firmware and Android |
| --- | --- |
| Names | ![Names](screens/names-names.png) |
| Options | ![Names options](screens/names-options.png) |
| Search | ![Inline search](screens/names-search.png) |
| No matches | ![No matches](screens/names-miss.png) |
| Contact details | ![Card](screens/names-card.png) |
| Number selected | ![Number menu](screens/names-number-options.png) |
| Name selected | ![Name menu](screens/names-name-options.png) |
| View name | ![Name field](screens/names-name-view.png) |

Run `python tools/names_smoke.py emulator-5570` on a dedicated Nokia5000Preview with a fictional phonebook and read access to contacts. The test saves LCD captures locally.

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

## Inbox, saved messages and Log in 0.17.0

**Inbox** shows the unread count in Messaging and a small envelope in the status bar when SMS read access is available. Press Centre to open a message. The default SMS app can mark it read. In the reader, Centre replies to a phone number. Up and Down scroll by line. Left and Right scroll by page. Press Options, Up, Select for Message details.

**Save message** copies a device SMS to a folder in Saved items. The original remains in Android. Mark and Mark all select messages on the current provider page, up to 24 at once. Centre toggles each check. Under Options, Save marked copies the selection. Only individual, unlocked SMS messages can be deleted from the device, with confirmation and the default SMS role.

**Drafts and templates** are local. In New text message, choose Options > Save message > As draft message, To folder or As template. Drafts opens the editor with Centre. Options > View shows the message paper. Move transfers a draft or local copy to another folder. Under Saved items, Options > Add folder creates a folder. You can rename and delete your own folders. Deleting a folder also deletes its local copies after confirmation. Uninstalling removes all local messages and custom templates. The eleven built-in templates stay read-only.

**Call history** opens from the green key on standby when there is no ongoing call, or via Log > All calls. Centre requests a call with confirmation for callable numbers. Choose Options > View to see the number. Back returns to the highlighted option. Delete opens Android call history for review. The launcher does not write the call log.

The [offline guest](firmware.md#offline-inbox-drafts-and-log) is on the left. The signed Android build is on the right. All records are fictional. The guest message had a recipient and no sender. Android uses the sender or a permitted contact name where available. The guest Log records had no timestamps. The date format, sender headings, SMS size estimates and unread missed-call count on Android are adaptations. This earlier version starts in number mode. Available Android actions and list lengths also differ.

| Screen | Firmware and Android |
| --- | --- |
| Messaging | ![Unread count](screens/mail-count.png) |
| Inbox | ![Unread message](screens/mail-inbox.png) |
| Open message | ![Message paper](screens/mail-reader.png) |
| Reader options | ![Reply options](screens/mail-reply.png) |
| Read message | ![Read envelope](screens/mail-seen.png) |
| Inbox options | ![Message actions](screens/mail-options.png) |
| Editor | ![Text fields](screens/mail-editor.png) |
| Editor options | ![Editor commands](screens/mail-edit-options.png) |
| Save message | ![Choose a destination](screens/mail-save.png) |
| Drafts | ![Draft list](screens/mail-drafts.png) |
| Saved messages | ![Marked messages](screens/mail-mark.png) |
| All calls | ![All calls](screens/log-all.png) |
| Missed calls | ![Missed calls](screens/log-missed.png) |
| View | ![Number view](screens/log-view.png) |

### Repeating the Android comparisons

Use a dedicated Nokia5000Preview AVD with fictional data only. The scripts save screenshots locally. Pass the emulator serial as the first argument to each script.

* `tools/communications_smoke.py` needs a named contact, an Inbox SMS and a callable test log entry, plus read access to contacts, SMS and call history.
* `tools/mail_smoke.py` also needs the SMS role, a new unread virtual SMS and a missed call. Use at most eight synthetic Inbox entries. The test opens unread messages and checks envelope changes and selection marks.
* `tools/folders_smoke.py` writes an address-free draft, moves it into Saved items, creates a folder and checks a custom template after restart.

After the firmware and Android runs, use `python tools/compare_communications.py` for 14 side-by-side pairs in `build/communications-pairs`. It reports mean absolute differences per colour channel on matching regions of six screens.
