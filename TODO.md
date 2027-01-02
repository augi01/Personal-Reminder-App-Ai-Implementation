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
