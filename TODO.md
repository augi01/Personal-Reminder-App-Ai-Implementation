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

## Background sync (known, from earlier today)
- Imports often only happen when the app opens; MIUI defers background sync. Investigate autostart/battery settings first, then a lightweight always-on sync service if needed.
