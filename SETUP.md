# QuickEvac setup (do once)

1. Android Studio > Open > the QuickEvac folder. Wait for Gradle to finish.
2. Firebase console: create a project, add an Android app with package `com.example.quickevac`.
3. Authentication > Sign-in method: turn on Email/Password.
4. Realtime Database: create it (Singapore region), then paste `database.rules.json` into the Rules tab and Publish.
5. AFTER creating the database, download `google-services.json` and put it in the `app` folder.
6. Google Cloud console: enable "Maps SDK for Android", create an API key, then add this line to `local.properties`:
   MAPS_API_KEY=your_key
7. Sync Gradle and Run on a real phone.

## Make yourself admin
Sign up in the app. In Realtime Database open users > your user id and add `role` = `admin`.
Then in the app: Profile > Admin panel > Add assembly area (stand at the spot, or type the latitude and longitude).
Tap an area to show its QR code. Scan it from a second phone, or screenshot and print it.

## Known limits
- Notifications appear while the app is running. Alerts sent when it is closed need Firebase Cloud Messaging.
- The map line is straight. "Show walking route" opens Google Maps for real directions.
- Photos are small previews and voice notes are 15 seconds, so they fit in the free database.

## Before uploading to GitHub
`local.properties` is already ignored. Never commit API keys or passwords.
