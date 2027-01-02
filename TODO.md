# Kyut Reminder fix list

Saved 2027-01-01 evening. Augi closed his laptop; fix these next session before new features.

## 1. Alarm pop-up must not also show a banner (built 2027-01-02, needs phone verification)
- Built: the loud high importance notification is only the launcher, it carries the full screen intent that opens AlarmActivity locked or unlocked. The moment AlarmActivity is showing, it asks AlarmService to swap the foreground notification under the same id 1001 for a quiet ongoing version on the new low importance alarm_ringing channel, no banner, no notification sound, Snooze and Done actions kept. Fallback path with no service posts the quiet version directly. If the activity fails to open, the loud version stays as the fallback, so the alarm is never silent or hidden.
- Built: reminder warnings 1 day and 1 hour before moved to the new low importance warnings channel. Status bar only, no banner, no sound, tap opens Tasks, category color and icon kept. Warning ids stay 4000 plus reminder id, distinct from alarm 1001, armed 1002, and sync watcher 1003.
- Verify on Redmi unlocked and locked: pop-up with no banner over it, quiet note in the shade with working Snooze and Done, early warning sitting in the status bar only.

## 2. Snooze must update the task (built 2027-01-02, needs phone verification)
- Built: snoozedUntilMillis column on the reminder, database version 3 with a migration that keeps old data. Snooze from the alarm screen and from the notification action both save the exact ring time scheduleSnooze armed. Original due time never changes. Snooze length unchanged, 1 hour, 1 minute for the test alarm.
- Built: Tasks and Home show a "Snoozed until ..." chip while the snooze is in the future, Home sorts by ring time and the next card shows the snooze time. Calendar rows append the snoozed note.
- Built: snooze clears on Done, on remove the row is deleted, and when the snoozed alarm fires the receiver clears only an arrived snooze, never a fresh one. Sync import preserves snooze state on update unless the title or due time changed. Boot re-arms at the snooze time, not the original due time.
- Verify on the phone: snooze a real alarm, check the chip in Tasks and Home, reboot and confirm it still rings at the snooze time, mark done and confirm the chip is gone.

## Background sync (built 2027-01-02, needs phone verification)
- Augi chose always on sync. Built in three layers: quiet foreground service polling every 2 minutes (specialUse type, because Android 15 caps dataSync at 6 hours a day), exact alarm wake chain every 3 minutes that syncs and restarts the service, and the existing 15 minute WorkManager backstop.
- Settings toggle under More settings, on by default, with last background sync time and result.
- Verify on the Redmi: close the app, add a Kyut Reminders event, confirm import and alarm arm within about 2 to 3 minutes without opening the app. Check the watching notification, battery use, and swipe away from recents.
- Phone settings still matter: battery Unrestricted and autostart allowed, or MIUI can kill the watcher. Force stop stops everything until the app opens again. Offline sync waits for connection.
- Drawbacks to watch: permanent quiet notification, small battery and data use from polling, and Google sign in expiry in testing mode still needs a manual sign in about weekly.

## Custom alarm song loop (fixed 2027-01-02, needs phone verification)
- Imported mp4 song cut and repeated after about 7 to 10 seconds. Cause: MediaPlayer isLooping with mp4 container timestamps can loop early. Fix: completion driven restart, whole file plays then repeats, escalating volume kept across repeats, error falls back to system alarm once.
- Custom sound import copies the file into filesDir/sounds, so deleting the original file is safe. Settings now says so.
- Verify: ring with the imported song, confirm it plays to the end before repeating.

## More settings and pickers cleanup (built 2027-01-02, needs phone verification)
- Augi said More settings was messy and misaligned with too many words and dead buttons. Rebuilt as four glass cards (Alarm permissions, Background sync, Google account, Calendar sync) on the same 22dp padding as the rest of Settings. Rows are label left, status or action right, same height, dividers between. Long paragraphs cut to one line hints. The signed in row that looked tappable but did nothing is now a plain status row. All working functions kept: permission fixes, test alarm, sign in and out, background sync toggle and last check, calendar permission, sync now, diagnostics when the calendar is missing.
- Add screen Pick date and Pick time no longer open the old system dialogs. New in-app glass pickers in ui/components/Pickers.kt: month grid with chevrons, today ringed in lavender, picked day coral, past days dimmed; time grid with AM and PM toggle, hour 1 to 12, minutes in five minute steps, live preview. Presets, validation, and the DUE preview are unchanged.
- Verify on the phone: More settings alignment and row taps, date picker month moves and past day block, time picker AM and PM conversion at 12, saved reminder due time matches the preview.
- Picker fix 2027-01-02: sheet is now nearly opaque with a dim scrim (was too transparent to read), and minutes are exact 00 to 59 in a scrollable grid with minus and plus steppers, so times like 2:43 can be set. Verify on the phone.

## Notification icon and wording (built 2027-01-02, needs phone verification)
- Notifications showed the default Android icon because small icons were android.R.drawable system icons. New monochrome mascot silhouette res/drawable/ic_notification_kyut.xml (white horn and face, eyes cut out) now used for every notification small icon and alarm action icon in NotificationHelper and SyncWatcherService. The launcher icon is already the mascot adaptive icon, and MIUI lock screen cards use the app icon, so the new build fixes the lock screen icon too. Large icon skipped, not needed.
- Wording made professional and friendly: watcher note now "Kyut Reminder is active" / "New reminders sync automatically.", Tasks header "Your reminders, sir", status "Ready" instead of "Armed" or "Working", toasts say reminder is set instead of alarms re-armed, alarm eyebrow "A REMINDER FOR YOU, SIR". Channel ids and code names unchanged on purpose so user channel settings are kept.
- Verify on the phone: lock screen and shade show kyut icon, watcher note wording, Tasks header.

## Watcher note silent, icon hardened, new reminder notes (built 2027-01-02, needs phone verification)
- Augi screenshot: watcher note wording was fixed but MIUI card still showed the default Android robot, and the sync note popped up again about every 10 minutes. He only wants important notifications, like a new reminder arriving, not sync status.
- Icon: adaptive background is now a solid color resource instead of a gradient shape drawable, which some MIUI launchers fail to render and fall back to the default icon. Added mipmap-anydpi launcher and round icons next to the v26 ones. Manifest icon and roundIcon verified. Notification small icon stays the kyut silhouette, watcher note tinted coral.
- Watcher note truly silent: new sync_watcher_quiet channel at minimum importance (old sync_watcher channel deleted, because Android keeps the importance a channel was born with), silent, only alert once, hidden from the lock screen, ongoing. Posted once per service life, cached notification reused on wake chain restarts and poll ticks, flag reset on destroy.
- Important only: SyncResult now carries newReminders (title and category) for brand new imports only. Background paths (watcher service, wake chain, WorkManager) post one quiet status bar note, "New reminder, sir: title", tap opens Tasks. Nothing new means no notification. App open and manual Sync now never post it. Updates and removals never notify.
- Verify on the phone: home screen and lock screen show kyut icon, watcher note never pops or shows on lock screen over an hour, a new kyut reminder with the app closed posts exactly one quiet note, and a sync with nothing new posts nothing.

## MIUI icon proper fix (built 2027-01-02, needs phone verification)
- Augi screenshot still showed the default Android robot in MIUI notification cards after the adaptive icon hardening. Adaptive mipmap icons are apparently not rendering on his MIUI, so the launcher icon is now a plain layer list drawable: res/drawable/ic_launcher.xml (pink rounded tile, mascot inset 18 percent each side) and ic_launcher_round.xml (pink circle). Manifest icon and roundIcon point at the drawables, not the mipmaps. Adaptive mipmap files stay in the repo harmless but unused.
- Every notification builder also sets a large icon: NotificationHelper.kyutLargeIcon renders the launcher drawable to a 192px bitmap, used by alarm, warning, armed, and new reminder notes, and by the sync watcher note. MIUI cards show the large icon, so kyut appears even if the app icon lookup falls back.
- Watcher note rechecked: sync_watcher_quiet channel at minimum importance, old sync_watcher channel deleted on build, silent, only alert once, secret visibility off the lock screen, showWhen false, posted once per service life with the cached notification reused.
- Verify on the phone after reinstall: home screen icon is kyut, lock screen and shade cards show kyut not the robot, watcher note stays silent and off the lock screen.

## Icon do it right (built 2027-01-02, needs phone verification)
- Augi circled the left icon in MIUI notification cards: still the default Android robot, and the right large icon was a pink tile with a tiny mascot. The left card icon is the application launcher icon, so the manifest points back to the adaptive mipmaps: icon @mipmap/ic_launcher, roundIcon @mipmap/ic_launcher_round. Adaptive icons live only in mipmap-anydpi-v26 (the non-v26 mipmap-anydpi pair was removed locally; snapshot push cannot delete it remotely, so delete those two files in the repo if the build complains), solid pink background #FFD6E7.
- Mascot foreground redrawn big: face x 24 to 84, y 31 to 84 on the 108 canvas, gold horn above it, larger eyes and cheeks, so kyut fills the tile and reads clearly at card size.
- Removed setLargeIcon from every notification and deleted the kyutLargeIcon helper, so the duplicate pink tile on the right of the card is gone. Small icon stays the kyut silhouette.
- Verify on the phone after reinstall: left icon in notification cards and home screen show the big kyut face on pink, no robot, no right-side pink tile.

## Icon PNG cleanup (2027-01-02)
- Augi will add the kyut logo PNG through Android Studio Image Asset: right click res, New, Image Asset, choose the PNG, name ic_launcher, finish, then commit the generated mipmap files from his laptop.
- Removed unused layer list drawables res/drawable/ic_launcher.xml and ic_launcher_round.xml locally. Parent should delete those two paths remotely.
- Kept the current adaptive icon files as a placeholder so the project still builds before Image Asset runs. Image Asset overwrites them. Manifest stays icon @mipmap/ic_launcher and roundIcon @mipmap/ic_launcher_round.
- Kept res/drawable/ic_notification_kyut.xml. Small notification icons must be a simple silhouette because Android tints them. The PNG app icon is what shows on the home screen and on the left of notification cards.
- Code tidy with no behavior change: removed dead cancelArmedNotification, lastCalendarName, and lastCalendarSyncOn helpers, and simplified saveSyncState to only save the last sync time.
- Verify after Image Asset and reinstall: home screen logo is the PNG, notification card left icon is the PNG, no duplicate tile on the right.
