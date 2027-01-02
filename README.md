# Personal Reminder App / AI Implementation (Muse)

This is a personal Android reminder app that I am building for a problem I have as a student.

Last semester, I sometimes submitted tasks late because I did not notice assignments posted in Google Classroom. I also do not always have mobile load, so a normal online notification is not enough for me. I need reminders that are saved on my phone first, then alarm me even when I have no internet.

This is a personal project. I am building it to solve my own problem and to learn native Android development properly.

## What the app does

The app is planned to work with my personal AI assistant. The assistant watches my school email, class calendars, and important personal email. When a new task appears, routine work can be prepared for me in a separate chat. The app then reminds me to review it before the deadline.

The app itself is the alarm and reminder surface on my phone. It syncs reminders while I am on Wi-Fi, stores them locally, and fires alarms offline.

I still review and submit my own school work. The app does not submit anything for me.

## Features

- Home screen with a working analog clock and upcoming reminders
- Calendar screen for seeing deadlines and events by date
- Add screen for manual reminders
- Tasks screen for checking finished work and stopping alarms
- Settings screen for alarm sound and autopilot rules, with permissions, test alarm, and calendar sync tucked into a collapsible More settings section at the bottom
- Profile initial avatar in the Home and Calendar headers, opens Settings
- Full screen alarm screen for urgent deadlines
- Alarm sounds: classic bell, gentle chime, or a custom file
- Custom alarm sound from my own files, copied into the app storage
- Toast messages that drop from the top of the screen
- Icon only bottom navigation with Add in the center
- Clean glass style design with pink and lavender colors
- Kyut mascot launcher icon from a PNG logo added with Android Studio Image Asset, shown on the home screen and as the app icon in notification cards
- Kyut mascot notification small icon, monochrome silhouette, no duplicate large icon tile

## Tech stack

- Kotlin
- Jetpack Compose
- Material 3
- Room local database
- Android Studio
- Google sign in inside the app, reading the Kyut Reminders calendar straight from the Google Calendar API, with phone calendar provider sync as fallback
- Always on background sync: a quiet foreground service polling every 2 minutes, an exact alarm wake chain every 3 minutes, and WorkManager every 15 minutes as backstop

I chose native Android instead of a web wrapped app because alarms, lock screen behavior, exact timing, and offline reliability are important for this project.

## How to run

1. Clone this repository.
2. Open the project folder in Android Studio.
3. Wait for Gradle sync to finish.
4. Connect an Android phone with USB debugging, or start an emulator.
5. Press Run.

The first Gradle sync needs internet because Android Studio will download the project libraries.

## Project structure

```text
app/src/main/java/com/augi/kyutreminder/
  MainActivity.kt
  data/
  alarm/
  sync/
  ui/
    home/
    calendar/
    add/
    tasks/
    settings/
    alarm/
    components/
    theme/
```

The files are split by screen and by concern. This keeps the project easier to read and easier to fix when I see a UI problem.

## Current status

Checkpoint 5 is Google sign in inside the app, so it reads the Kyut Reminders calendar straight from Google instead of waiting for the phone calendar sync. Checkpoint 6 is always on background sync, so new tasks import and arm without opening the app. Checkpoint 7 is the alarm pop-up without the extra banner, quiet status bar early warnings, and snooze updating the task.

Done so far:

- Native Kotlin and Jetpack Compose project setup
- Home, Calendar, Add, Tasks, Settings, and Alarm screens
- Working analog clock
- Sticky screen headers and sticky bottom navigation
- Toast messages from the top
- Real alarm scheduling with sound, vibration, snooze, and full screen pop up
- Local database with Room, so reminders are saved on the phone
- Add, mark done, remove, and undo reminders, with alarms armed and cancelled correctly
- Early warnings 1 day and 1 hour before a deadline
- Alarms restored after the phone restarts
- Sync from a Google calendar named Kyut Reminders, read through the phone calendar provider
- Imported tasks arm offline alarms, done tasks do not come back, deleted events are removed
- Removing a synced task deletes its calendar event too, and it does not sync back or duplicate
- Sync is automatic on app open, on resume, when the calendar changes, every 2 minutes through the always on watcher service, every 3 minutes through an exact alarm wake chain, and every 15 minutes through WorkManager as backstop. Sync now only forces it right away
- Calendar discovery scans every calendar on the phone and matches the Kyut Reminders name with fallbacks. If it is not found, Settings lists the calendars the phone sees with their sync flags, and warns when sync is off for the matched calendar
- Alarm takes the whole screen even when the phone is unlocked, through a foreground service
- Display over other apps workaround so Xiaomi and Redmi phones let the alarm screen open while the phone is in use, with a last alarm launch note in Settings
- Calendar pages between months with chevrons or swipe, with a Today button to jump back
- Full screen alarm design changes by category: school deep red, personal coral pink, government amber, company lavender, each with its own icon and label
- Google sign in with my personal account in Settings, under More settings. The app then syncs the Kyut Reminders calendar directly from the Google Calendar API. My school and business accounts stay with my assistant, which writes the important reminders into that calendar
- Phone calendar provider sync kept as fallback when signed out. Both paths share one import, so done and removed tasks do not come back on either path
- One time Google Cloud setup is documented in docs/google-signin-setup.md. No client ID or secret is stored in the app
- Always on background sync toggle in Settings, under More settings, on by default. Its service note is silent and hidden from the lock screen, and the last background sync time and result show in Settings
- Background sync only notifies when a brand new reminder arrives, one quiet status bar note. Sync runs with nothing new post nothing
- Honest limit: Android and especially Xiaomi and Redmi battery saving can still kill background work. Battery set to Unrestricted and autostart allowed make it reliable. Force stopping the app stops everything until the app is opened again, and no internet means sync waits for the next connection
- Alarm pop-up only, no banner. The loud notification only launches the alarm screen, then it is swapped for a quiet ongoing note in the shade with Snooze and Done. If the screen cannot open, the loud notification stays so the alarm is never hidden
- Early warnings 1 day and 1 hour before are status bar only now, no banner and no sound
- Snoozing updates the task. Tasks and Home show a Snoozed until chip with the next ring time, the snooze survives reboot and sync, and it clears when the alarm rings again or the task is done

Next checkpoints:

- Verify pop-up only alarms and snooze on the phone, locked and unlocked
- Verify the cleaned More settings cards and the new glass date and time pickers on the phone
- Final polish and APK build

## Notes

This app is made for my personal use. It is not a school submission system and it does not turn in work for me. It only helps me notice deadlines early, review prepared work, and submit on time.

More settings is four aligned glass cards with short hints instead of long paragraphs. Picking a date or time in Add reminder uses in-app pickers that match the rest of the app, on a nearly opaque sheet with a dim scrim and exact minutes from 00 to 59.

Custom alarm songs play to the end before repeating. Imported sound files are copied into the app, so the original file can be deleted safely.

## App icon

The launcher logo is a PNG added with Android Studio Image Asset. Right click res, choose New, then Image Asset, pick the kyut PNG, keep the name ic_launcher, and finish. Studio generates the mipmap sizes and adaptive icon files. Commit those generated files from the laptop. The notification card uses this app icon on the left. The small status bar icon stays a simple silhouette because Android tints small icons.
