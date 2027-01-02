# Kyut Reminder fix list

Saved 2027-01-01 evening. Augi closed his laptop; fix these next session before new features.

## 1. Alarm pop-up must not also show a banner
- When the full-screen alarm pops up, a heads-up banner notification also appears. Augi wants pop-up only, no banner.
- Reminder warnings (1 day / 1 hour before) should go to the status bar only, no banner either.
- Likely fix: alarm notification channel importance / fullScreenIntent behavior so the notification does not heads-up when the activity launches; cancel or downgrade the notification once AlarmActivity is showing. Heads-up reminder kind should use a lower-importance channel (status bar only).
- Verify on Redmi unlocked and locked.

## 2. Snooze must update the task
- When Augi snoozes an alarm, the task in Tasks should show it was snoozed and show the new snooze time.
- Likely fix: store snoozedUntilMillis on the reminder (Room migration), update on snooze from alarm screen and notification action, show "Snoozed until ..." in Tasks/Home, clear on Done or when the snoozed alarm fires.
- Snooze should also add another alarm entry/time to the task view so he can see the next ring.

## Background sync (built 2027-01-02, needs phone verification)
- Augi chose always on sync. Built in three layers: quiet foreground service polling every 2 minutes (specialUse type, because Android 15 caps dataSync at 6 hours a day), exact alarm wake chain every 3 minutes that syncs and restarts the service, and the existing 15 minute WorkManager backstop.
- Settings toggle under More settings, on by default, with last background sync time and result.
- Verify on the Redmi: close the app, add a Kyut Reminders event, confirm import and alarm arm within about 2 to 3 minutes without opening the app. Check the watching notification, battery use, and swipe away from recents.
- Phone settings still matter: battery Unrestricted and autostart allowed, or MIUI can kill the watcher. Force stop stops everything until the app opens again. Offline sync waits for connection.
- Drawbacks to watch: permanent quiet notification, small battery and data use from polling, and Google sign in expiry in testing mode still needs a manual sign in about weekly.
