# AA Proxy Companion

An Android companion app for **aa-proxy-rs**, designed to configure, manage and extend your Android Auto setup from your phone or compatible in-car interface.

## Features

- Device configuration, connection management and software updates.
- Android Auto integration, Bluetooth fallback and direct IP connections.
- EV model configuration, battery information and trip computer.
- Video overlay editor with dynamic data and multiple display support.
- SDR UI profiles and display injection settings.
- WASM Store, plugin integration, MediaTap and camera OCR tools.
- Device backup and restore, logs and crash reports.

Feature availability depends on your aa-proxy-rs version, device and vehicle setup.

## Getting started

1. Set up a compatible aa-proxy-rs device and connect it to Android Auto.
2. Install the AA Proxy Companion APK on an Android device running Android 10 or later.
3. Open the app and grant the permissions required for the features you use.
4. Open **Settings** and configure your connection. For a direct connection, enable **Direct connection** and enter the IP address of your aa-proxy-rs device. Use `127.0.0.1` only when the service runs on the same Android device; otherwise use its reachable LAN or custom IP address.
5. Open **Config** to check the connection and manage your device. Configure Bluetooth fallback if required by your setup.

Only configure or test in-car features while safely parked.

## Build from source

### Requirements

- Android Studio compatible with Android Gradle Plugin 8.6.1
- JDK 17
- Android SDK Platform 35 and SDK Platform-Tools
- Internet access for the initial Gradle dependency download

The included Gradle Wrapper uses Gradle 8.9. The project is written primarily in Kotlin with Jetpack Compose.

### Setup

Clone this repository and open its root directory in Android Studio. Let Android Studio install any missing SDK components and create `local.properties`.

The current build configuration requires signing properties. For a personal development build, use your own keystore or create one with the JDK:

```bash
keytool -genkeypair -v \
  -keystore "$HOME/companion-dev.jks" \
  -alias companion-dev \
  -keyalg RSA -keysize 2048 -validity 3650
```

Add the following entries to the root `local.properties`, keeping the existing `sdk.dir` entry. Replace the example values with your own absolute path and credentials.

```properties
KEYSTORE_PATH=/absolute/path/to/companion-dev.jks
KEYSTORE_PASSWORD=<your-keystore-password>
KEY_ALIAS=companion-dev
KEY_PASSWORD=<your-key-password>
```

Keep your keystore and passwords private. Never commit signing files or `local.properties`.

### Build and install

Run from the repository root:

```bash
chmod +x gradlew
./gradlew :app:assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`. To install it on a connected Android device with USB debugging enabled:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

For a locally signed release build, run `./gradlew :app:assembleRelease`. Release APKs are generated under `app/build/outputs/apk/release/`.

Personal builds use your own signing identity and are not official releases. Some features may require the official build. Android will not install an update over an existing app signed with an incompatible key; back up any important data before replacing an existing installation.

### Project structure

| Directory | Purpose |
| --- | --- |
| `app/` | Main Companion application |
| `bootstrap/` | Lightweight Companion installer and updater |
| `gradle/` | Gradle Wrapper and build support |

To build the optional bootstrap module, run `./gradlew :bootstrap:assembleDebug`. It uses the same application ID as the main app and is not intended to be installed alongside it. Use the official bootstrap for installing official releases.

## Contributing

Bug reports, suggestions and non-commercial contributions are welcome. When reporting an issue, include the Companion version, aa-proxy-rs version, Android version, connection mode and steps to reproduce. Remove personal information and credentials from logs before sharing them.

Keep changes focused and test connection-related changes on a compatible device before submitting a pull request.

## License

The original project code for which the project authors hold the necessary rights is licensed under the [Creative Commons Attribution-NonCommercial-ShareAlike 4.0 International License (CC BY-NC-SA 4.0)](https://creativecommons.org/licenses/by-nc-sa/4.0/).

You may share and adapt this work for non-commercial purposes, provided that appropriate credit is given and adaptations are distributed under the same or a compatible license. Commercial use requires separate permission from the relevant rights holder.

Third-party components remain subject to their respective licenses and copyright notices. This license does not grant rights to third-party code or assets outside the authors' authority.

See [LICENSE](LICENSE) for the full license terms.

---

An independent project. Not affiliated with or endorsed by Google or Android Auto.
