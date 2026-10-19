# Signal Checker

A simple Android signal meter: choose **Cellular** or **Wi-Fi**, then see signal bars, a large percentage, and a dBm reading. **Dark mode is the default**, with a light-mode toggle. Your theme and selected source are remembered.

## First run on your phone

**Recommended: install [Android Studio](https://developer.android.com/studio) for your Mac.** It supplies the editor, Android SDK, and a bundled Java runtime. You can continue asking Codex to make changes; Android Studio handles building and running them.

1. Install Android Studio and complete the **Standard** setup. On an Apple silicon Mac, choose the Apple chip download.
2. Choose **Open** and select this `signal-checker` folder, which contains `settings.gradle.kts`. Do not create another project.
3. Allow the project to sync. If prompted, install **Android SDK Platform 36** and **Android SDK Build-Tools 36.0.0**. Use the bundled Gradle JDK (Java 17 or later supported by Gradle 9.3.1).
4. On your Samsung phone, open **Settings → About phone → Software information** and tap **Build number** seven times. Enter your PIN if asked. This enables **Developer options**.
5. Open **Settings → Developer options** and enable **USB debugging**. Connect the phone to your Mac with a data-capable USB cable and approve the debugging prompt on the phone.
6. Select your phone in Android Studio’s device selector and press **Run ▶** for the `app` configuration.
7. In the **Cellular** tab, tap **Allow phone access** and grant the Android phone permission. This is used to list your SIMs and read cellular status; the app does not make calls. The **Wi-Fi** tab works without this permission.
8. The app initially selects your mobile-data SIM. Tap another SIM to view its reading. This **does not change** your phone’s mobile-data SIM.

For Wi-Fi, connect your phone to a router and choose **Wi-Fi** in the app. It measures the connected Wi-Fi network, including a local network without internet access. The band (2.4 / 5 / 6 GHz where available) appears above the meter. Network names are omitted because Android treats them as location-sensitive information; no location access is requested.

Tap **Light** or **Dark** in the header to change the theme. Dark mode is used by default, regardless of the phone’s theme. Both the last source and theme survive app restarts.

Requires **Android 12 or later**. Android 16 is supported. Active physical SIMs and eSIMs are listed when Android exposes them. Disabled SIM profiles cannot be measured.

An emulator is useful for checking layouts and error states, but **a real phone is required to validate signal accuracy, 5G availability, and dual-SIM behavior**. Some phones do not provide a fresh reading for an idle second SIM.

### Installing a development APK directly

You can also install the debug APK on your phone without Android Studio. Transfer the APK, open it on the phone, and allow installation from that source if prompted. This is a development build, not a Play Store release. Future builds must use the same signing key to install as an update; if Android reports a signature mismatch, uninstall the previous development build first (this clears its app data).

## MVP behavior

- Four signal bars above a large **1–100%** estimated signal score.
- The underlying dBm reading and the measurement type immediately below it.
- The exact explanation: **“Closer to zero means stronger.”**
- Active SIM selection with carrier/profile names and a mobile-data SIM badge.
- Cellular / Wi-Fi source selector; connected-router RSSI and band in Wi-Fi mode.
- Dark mode by default, accessible light/dark colors, and saved display preferences.
- Automatic modem callbacks while the app is visible, with the measurement’s reported age.
- Explicit permission, no-SIM, airplane-mode, no-service, Wi-Fi-off, Wi-Fi-disconnected, waiting, and unavailable states. Missing readings show `—`, never a made-up `1%` or `0 dBm`.
- Phone runtime permission for cellular only. Wi-Fi uses Android’s normal Wi-Fi/network-state permissions. No internet permission, location permission, nearby-device runtime permission, scanning, analytics, backend, account, speed test, or background service.

## What the percentage means

There is no universal signal percentage. This app defines a practical **strength score**, not a proportion of physical radio power, call reliability, or internet speed. Strong signal can still coexist with congestion or interference. Wi-Fi and cellular scores use different scales and should not be treated as predictions of relative internet speed.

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
| Wi-Fi | RSSI | −90 dBm | −50 dBm |

These are product choices for the score. Values outside each Android measurement’s valid range, including Android’s unavailable sentinel, are rejected before conversion. The bars use the same score: 1–25% = one bar, 26–50% = two, 51–75% = three, 76–100% = four. No usable reading means four inactive bars.

When Android reports multiple technologies for the selected subscription, the app uses valid **NR → LTE → WCDMA → TD-SCDMA → GSM → CDMA** readings in that priority. It never compares unlike dBm measurements by their numeric magnitude. The network label describes the measurement used, rather than copying the status bar’s 5G icon. If NR is unavailable but LTE is reported, the screen labels the reading **4G / RSRP**. This does not claim the phone cannot use 5G.

Updates are controlled by Android and the radios, not a fixed polling interval. Cellular “Reported … ago” uses the modem timestamp. Wi-Fi uses when the connection callback first supplies a reading or its RSSI/band changes; unrelated capability changes do not make it appear fresh. An unchanged reading may therefore become old, even if reception is stable. A reading older than 30 seconds is explicitly labeled **Older reading**. The app never invents samples or resets age on a timer.

SIM/source switching immediately clears the previous sample and ignores callbacks from the previous selection. Only the chosen source is monitored. Monitoring and the reading-age timer pause in the background. Wi-Fi uses a passive `ConnectivityManager` callback with location data omitted, not deprecated connection-info polling. Connections do not have to be Android’s default internet route, so Wi-Fi readings can remain available with a VPN or when mobile data supplies internet. If Android exposes multiple Wi-Fi connections, an internet-capable one is preferred; local-only Wi-Fi is still supported. Wi-Fi 7 RSSI reflects Android’s reported link aggregation policy, not individual-link measurements.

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
- [Wi-Fi connection callbacks](https://developer.android.com/reference/android/net/wifi/WifiManager#getConnectionInfo())
- [Wi-Fi RSSI](https://developer.android.com/reference/android/net/wifi/WifiInfo#getRssi())
