# Home Security App

An Android app for monitoring and controlling a smart home security system. Sensors in the house (gas, motion, temperature, door lock) report to Firebase. The app shows live alerts, sends push notifications when something happens, and lets the family control the hardware remotely, for example opening the door or closing the gas valve.

Built as a team capstone project with **Kotlin** and **Jetpack Compose** on top of **Firebase**.

<!--
## Screenshots

Put your screenshots in docs/screenshots/ and remove this comment block.

| Login | Rooms | Alerts | Family |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/login.png" width="200"> | <img src="docs/screenshots/rooms.png" width="200"> | <img src="docs/screenshots/alerts.png" width="200"> | <img src="docs/screenshots/family.png" width="200"> |
-->

## Features

- **Accounts:** register and log in with a username, reset your password by email, and edit your profile (username, email, password). Passwords must pass strength checks.
- **Family sharing:** create a family, invite members with a 6-digit invitation code, see who is in the family, and remove members (owner only) or leave.
- **Rooms and devices:** every family gets its rooms (Kitchen, Corridor, Entrance) and the sensors installed in each.
- **Remote control:** open the door, silence the alarm, and open or close the gas valve from the phone.
- **Alerts:** a history of every sensor event (gas leak, motion, high temperature, door unlocked), newest first.
- **Push notifications:** instant notifications for gas leaks, motion, and high temperature, with an on/off switch in Settings.
- **Light and dark theme**

## How it works

```mermaid
flowchart LR
    HW["Sensors and actuators<br/>(gas, motion, temperature, door, valve)"]
    RTDB[("Firebase<br/>Realtime Database")]
    CF["Cloud Functions"]
    FS[("Cloud Firestore")]
    FCM["Firebase Cloud<br/>Messaging"]
    APP["Android app"]

    HW -- "sensor values (/sensors)" --> RTDB
    RTDB -- "on change" --> CF
    CF -- "alert record" --> FS
    CF -- "push notification" --> FCM
    FCM --> APP
    FS -- "alerts, users, families, rooms" --> APP
    APP -- "commands (/komut)" --> RTDB
    RTDB -- "command" --> HW
```

1. The hardware writes sensor readings to the Realtime Database under `/sensors`.
2. Cloud Functions (`functions/index.js`) watch those values. When a sensor is triggered (gas detected, motion, temperature ≥ 50 °C, door unlocked), they write an alert to Firestore and send a push notification to the `alerts` topic.
3. The app reads alerts, users, families, and rooms from Firestore.
4. Buttons in the app write a command to `/komut` (for example `kapi_ac` to open the door or `vana_kapat` to close the gas valve), and the hardware acts on it.

## Tech stack

| Area | Technology |
|---|---|
| Language | Kotlin |
| UI | Jetpack Compose, Material 3, Navigation Compose |
| Authentication | Firebase Authentication (email and password) |
| Database | Cloud Firestore (app data), Firebase Realtime Database (hardware communication) |
| Backend | Cloud Functions for Firebase (Node.js 22) |
| Notifications | Firebase Cloud Messaging |
| Build | Gradle (Kotlin DSL) with a version catalog |

## Getting started

### Requirements

- **Android Studio Ladybug Feature Drop (2024.2.2) or newer.** The project uses Android Gradle Plugin 8.8, which older versions cannot open.
- An Android device or emulator running **Android 7.0 (API 24)** or newer.

You don't need to install a JDK or Gradle yourself: Android Studio ships with a JDK, and the Gradle wrapper downloads the right Gradle version.

### Run the app

1. Clone the repository:
   ```bash
   git clone https://github.com/Kevemito0/HomeSecurityApp.git
   ```
2. In Android Studio, choose **File › Open** and select the `HomeSecurityApp` folder.
3. Wait for the Gradle sync to finish. Android Studio creates `local.properties`, which holds your SDK path, by itself.
4. Pick a device and press **Run ▶**.

The app is already connected to the project's Firebase backend through `app/google-services.json`, so you can register an account and start using it right away.

### Using your own Firebase project (optional)

1. Create a project in the [Firebase console](https://console.firebase.google.com/) and add an Android app with the package name `com.example.capstone`.
2. Download `google-services.json` and replace `app/google-services.json` with it.
3. Enable **Authentication › Email/Password**, **Cloud Firestore**, and **Realtime Database**.
4. Deploy the Cloud Functions and the Firestore security rules with the [Firebase CLI](https://firebase.google.com/docs/cli). Cloud Functions requires the Blaze plan.
   ```bash
   cd functions && npm install && cd ..
   firebase deploy --only functions,firestore:rules
   ```
5. Set Realtime Database rules that let your hardware write `/sensors` and read `/komut`, and let signed-in users write `/komut`.

## Project structure

```
app/src/main/java/com/example/capstone/
├── MainActivity.kt           # Entry point, navigation, top and bottom bars
├── authElements.kt           # Login, register and reset-password screens
├── RoomScreen.kt             # Rooms and remote-control buttons
├── DeviceScreen.kt           # Devices in a room
├── AlertsScreen.kt           # Alert history
├── Gaser.kt                  # Family: members, invitation codes, join and leave
├── Settings.kt               # Settings and logout
├── ProfileEditScreen.kt      # Edit username, email and password
├── NotificationPrefs.kt      # Notification on/off setting
├── MyFirebaseMessagingService.kt  # Shows incoming push notifications
└── ui/theme/                 # Colors, typography, theme
functions/index.js            # Cloud Functions: sensor alerts and notifications
firestore.rules, database.rules.json, storage.rules  # Firebase security rules
rules-tests/                  # Tests for firestore.rules on the Firestore emulator
```

### Security rules

`firestore.rules` makes sure that:

- users can read and edit only their own profile,
- only members of a family can see the family, its members and its rooms,
- only the family owner can rename the family or remove members,
- joining a family needs an unused invitation code for that family, and each code works only once,
- the list of users or invitation codes can't be downloaded in bulk,
- sensor alerts can only be written by Cloud Functions.

The family actions (create, join, leave, remove a member) each run as a single batched write, so the rules can check them as a whole and the data is never left half-updated.

To run the rules tests on the Firestore emulator (needs Node.js and Java):

```bash
cd rules-tests
npm install
npm test
```

### Firestore data model

| Collection | Contents |
|---|---|
| `UsersTest/{uid}` | Username, email, `familyId`, `inFamily` |
| `Families/{familyId}` | Family name, owner, creation date |
| `Families/{familyId}/members/{uid}` | Member name, email, role, join date |
| `Rooms/{familyId}` | The family's rooms. Each room has a subcollection of devices. |
| `invites/{id}` | Invitation code, family, whether it has been used |
| `sensorAlerts/{id}` | Sensor values, what triggered the alert, timestamp |

## Team

Built as a capstone project by a team of three. See the [contributors](https://github.com/Kevemito0/HomeSecurityApp/graphs/contributors) page.
