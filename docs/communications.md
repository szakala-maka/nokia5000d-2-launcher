# Calling and messaging on the physical keypad

## Before switching

This preview supports voice calls and single-recipient SMS. **Keep your current messaging app as the default if you need MMS, group messages or RCS.** The launcher cannot download MMS content. A new MMS notice triggers an alert and the app retains up to 32 notification records in its private storage. Switching apps later may not recover the content.

Open **Menu → Settings → Phone**. Choose **Default phone app** or **Default SMS app**, select **Nokia 5000** and approve the Android prompt. Home, Phone and SMS are independent selections. To switch back, choose **Default apps** on either screen. Without these roles, calls and messages open in another app for completion.

Allow call and message notifications. Android 14 and later may also require **Full-screen alerts** for incoming calls on a locked screen. Android controls ringing, emergency calls, SIM availability and access to contacts and history. Check incoming calls on your device before relying on this preview. Manufacturer key handling, lock-screen presentation and carrier delivery need testing on the Qin F22.

## Phone

* Type digits on standby. Press the green key or **Options → Call**, then confirm. Centre opens a contact editor with the number filled in. Enter + by pressing * twice at the start. Use Left and Right to move the cursor and Clear to remove a digit.
* Centre answers an incoming call. The right softkey rejects it. During a call, Centre toggles mute when supported. Options includes audio output, hold and switching calls when available. Digits, * and # send tones. Leave the tone screen with Back before pressing the right softkey to end the call.
* For an existing call, use its Android notification. The green key on standby also attempts to reopen the call. The call window blocks screenshots to keep caller details private.
* **Names → Options** offers search, favourites and new contacts. Saving asks for confirmation. Editing affects one number and the associated name. Use Android's editor for linked accounts and other fields. **Log → All calls → Options** provides search and call filters. Lists load 24 entries per page.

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

The following Android screens use synthetic test data.

![Names](screens/comm-names.png) ![Contact](screens/comm-person.png)
![Inbox](screens/comm-inbox.png) ![Call history](screens/comm-history.png)
