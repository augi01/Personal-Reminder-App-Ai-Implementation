# Google Sign In Setup

This is the one time setup so the app can sign in with my personal Google account and read the Kyut Reminders calendar straight from Google.

The app does not contain any client ID or secret. Google identifies the app by its package name and its signing fingerprint. I register those once in Google Cloud Console, using my personal account. My school and business accounts are not part of this setup. They stay connected to my assistant, which reads them and writes the important reminders into the Kyut Reminders calendar.

## What I need

- My personal Google account, the one that owns the Kyut Reminders calendar
- Android Studio with this project open
- About 15 minutes

## Step 1. Create a Google Cloud project

1. Go to console.cloud.google.com and sign in with my personal account.
2. At the top, open the project picker and choose New Project.
3. Name it Kyut Reminder and create it.
4. Make sure the new project is selected before continuing.

## Step 2. Enable the Google Calendar API

1. In the left menu, open APIs and Services, then Library.
2. Search for Google Calendar API.
3. Open it and click Enable.

## Step 3. Set up the OAuth consent screen

1. In APIs and Services, open OAuth consent screen.
2. Choose External as the user type and create it.
3. App name: Kyut Reminder.
4. User support email: my personal email.
5. Developer contact email: my personal email.
6. Save and continue through the scopes page. No scopes need to be added here.
7. On the test users page, add my personal email as a test user.
8. Save. The app stays in testing mode. That is fine for personal use.

Important: while the app is in testing mode, Google expires the sign in grant after about 7 days. When that happens, the app will ask me to sign in again in Settings. It takes a few taps. Publishing the app would remove the expiry, but publishing needs Google verification, which is not needed for a personal project.

## Step 4. Get the SHA-1 fingerprint

The debug build on my laptop is signed with a debug key. Google needs its SHA-1 fingerprint.

Option A, from Android Studio:

1. Open the Gradle panel on the right side.
2. Open Tasks, then android, then run the signingReport task.
3. In the output, find the debug variant and copy the SHA1 line.

Option B, from the terminal:

```text
keytool -list -v -keystore "%USERPROFILE%\.android\debug.keystore" -alias androiddebugkey -storepass android -keypass android
```

Copy the SHA1 fingerprint from the output.

If I later build a release APK with my own signing key, I need to add that key SHA-1 as well, or sign in will fail on the release build.

## Step 5. Create the Android OAuth client

1. In APIs and Services, open Credentials.
2. Click Create Credentials, then OAuth client ID.
3. Application type: Android.
4. Name: Kyut Reminder Android.
5. Package name: com.augi.kyutreminder
6. SHA-1 certificate fingerprint: paste the fingerprint from Step 4.
7. Click Create.

No client ID needs to be copied into the code. Creating this client is what lets Google trust the app.

## Step 6. Sign in inside the app

1. Run the app on my phone.
2. Open Settings, scroll down, and open More settings.
3. Under Google account, tap Sign in with Google.
4. Pick my personal account and allow calendar access. Google may warn that the app is not verified. That is expected for a personal test app. Choose Continue.
5. The app syncs right away. Tasks from the Kyut Reminders calendar should appear, with alarms armed.

## If sign in fails

- Wrong account: the Kyut Reminders calendar is on my personal account. Signing in with the school account will find no calendar.
- SHA-1 mismatch: the fingerprint in Google Cloud must match the key that signed the installed app. Debug and release builds use different keys.
- Access blocked or not a test user: my personal email must be added as a test user in Step 3.
- Sign in expired: testing mode grants last about 7 days. Sign in again in Settings.
