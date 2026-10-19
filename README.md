# Signal Checker

A simple Android signal meter: open the app, choose an active SIM, and see its cellular signal as bars, a large percentage, and a dBm reading.

## First run on your phone

**Recommended: install [Android Studio](https://developer.android.com/studio) for your Mac.** It supplies the editor, Android SDK, and a bundled Java runtime. You can continue asking Codex to make changes; Android Studio handles building and running them.

1. Install Android Studio and complete the **Standard** setup. On an Apple silicon Mac, choose the Apple chip download.
2. Choose **Open** and select this `signal-checker` folder, which contains `settings.gradle.kts`. Do not create another project.
3. Allow the project to sync. If prompted, install **Android SDK Platform 36** and **Android SDK Build-Tools 36.0.0**. Use the bundled Gradle JDK (Java 17 or later supported by Gradle 9.3.1).
4. On your Samsung phone, open **Settings → About phone → Software information** and tap **Build number** seven times. Enter your PIN if asked. This enables **Developer options**.
5. Open **Settings → Developer options** and enable **USB debugging**. Connect the phone to your Mac with a data-capable USB cable and approve the debugging prompt on the phone.
6. Select your phone in Android Studio’s device selector and press **Run ▶** for the `app` configuration.
7. In Signal Checker, tap **Allow phone access** and grant the Android phone permission. This is used to list your SIMs and read cellular status; the app does not make calls.
8. The app initially selects your mobile-data SIM. Tap another SIM to view its reading. This **does not change** your phone’s mobile-data SIM.

Requires **Android 12 or later**. Android 16 is supported. Active physical SIMs and eSIMs are listed when Android exposes them. Disabled SIM profiles cannot be measured.

An emulator is useful for checking layouts and error states, but **a real phone is required to validate signal accuracy, 5G availability, and dual-SIM behavior**. Some phones do not provide a fresh reading for an idle second SIM.

### Installing a development APK directly

You can also install the debug APK on your phone without Android Studio. Transfer the APK, open it on the phone, and allow installation from that source if prompted. This is a development build, not a Play Store release. Future builds must use the same signing key to install as an update; if Android reports a signature mismatch, uninstall the previous development build first (this clears its app data).

## MVP behavior

- Four signal bars above a large **1–100%** estimated signal score.
- The underlying dBm reading and the measurement type immediately below it.
- The exact explanation: **“Closer to zero means stronger.”**
- Active SIM selection with carrier/profile names and a mobile-data SIM badge.
- Automatic modem callbacks while the app is visible, with the measurement’s reported age.
- Explicit permission, no-SIM, airplane-mode, no-service, waiting, and unavailable states. Missing readings show `—`, never a made-up `1%` or `0 dBm`.
- Phone permission only. No internet permission, location permission, analytics, backend, account, speed test, or background service.

## What the percentage means

There is no universal cellular signal percentage. This app defines a practical **strength score**, not a proportion of physical radio power, call reliability, or internet speed. Strong signal can still coexist with congestion or interference.

For a valid reading:

```text
score = round(1 + 99 × clamp((dBm − weak) / (strong − weak), 0, 1))
```

| Radio | Measurement | 1% at or below | 100% at or above |
|---|---|---:|---:|
| 5G NR | SS-RSRP | −120 dBm | −80 dBm |
| 4G LTE | RSRP | −120 dBm | −80 dBm |
| 3G WCDMA | RSCP | −115 dBm | −75 dBm |
| 3G TD-SCDMA | RSCP | −110 dBm | −70 dBm |
| 2G GSM | RSSI | −110 dBm | −70 dBm |
| CDMA | CDMA received power | −110 dBm | −75 dBm |

These are product choices for the score. Values outside each Android measurement’s valid range, including Android’s unavailable sentinel, are rejected before conversion. The bars use the same score: 1–25% = one bar, 26–50% = two, 51–75% = three, 76–100% = four. No usable reading means four inactive bars.

When Android reports multiple technologies for the selected subscription, the app uses valid **NR → LTE → WCDMA → TD-SCDMA → GSM → CDMA** readings in that priority. It never compares unlike dBm measurements by their numeric magnitude. The network label describes the measurement used, rather than copying the status bar’s 5G icon. If NR is unavailable but LTE is reported, the screen labels the reading **4G / RSRP**. This does not claim the phone cannot use 5G.

Updates are controlled by Android and the modem, not a fixed polling interval. “Reported … ago” uses the modem timestamp; the app never fabricates live samples. A reading older than 30 seconds is visually muted. SIM switching immediately clears the previous sample and ignores queued callbacks from the previous subscription. Monitoring is detached when the app is backgrounded and reattached when it returns.

## Development

Native **Kotlin + Jetpack Compose / Material 3**, with lifecycle-aware state and Android’s public telephony APIs. Android Gradle plugin 9.1.1, Gradle 9.3.1, Kotlin/Compose compiler 2.2.10, compile/target SDK 36, minimum SDK 31. Dependencies are pinned rather than floating.

Android Studio normally creates `local.properties` with your SDK path. For command-line builds, set `ANDROID_HOME` or create that ignored file yourself:

```properties
sdk.dir=/absolute/path/to/your/Android/sdk
```

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
# With a phone or supported emulator connected:
./gradlew connectedDebugAndroidTest
```

The APK is generated at `app/build/outputs/apk/debug/app-debug.apk`. The included GitHub Actions workflow builds, runs unit tests and lint, and uploads a development APK. Device instrumentation tests are run separately with a connected device.

See [the manual test checklist](docs/TESTING.md) before shipping a release. This initial MVP is not yet validated against every manufacturer’s modem or dual-SIM implementation.

## References

- [Subscription-specific signal callbacks](https://developer.android.com/reference/android/telephony/TelephonyCallback.SignalStrengthsListener)
- [Active SIM subscriptions and permissions](https://developer.android.com/reference/android/telephony/SubscriptionManager#getActiveSubscriptionInfoList())
- [LTE signal measurements](https://developer.android.com/reference/android/telephony/CellSignalStrengthLte)
- [5G NR signal measurements](https://developer.android.com/reference/android/telephony/CellSignalStrengthNr)
- [Run on a physical Android device](https://developer.android.com/studio/run/device)
