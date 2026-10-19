# MVP acceptance checklist

## Automated

- `testDebugUnitTest`: score endpoints, interpolation, all valid measurement values, monotonicity, clamping, unavailable sentinels, bar boundaries, technology priority, and NR-to-LTE fallback.
- `lintDebug`: Android API compatibility, permissions, and Android resource/code checks.
- `assembleDebug` and `assembleDebugAndroidTest`: app and instrumentation APK compilation.
- Wi-Fi unit tests: RSSI endpoints and sentinel rejection; disconnects discard old readings; local-only fallback; capability changes preserve sample age; bands; separation from cellular selection.
- `connectedDebugAndroidTest`: screen displays score/dBm/note/bars; SIM selection; permission CTA behavior; no-SIM state; Wi-Fi without phone permission; RSSI/band display; default-dark theme toggle; large-font settings access.

## Physical phone (Samsung A57, Android 16)

Complete these on the phone; emulator measurements are synthetic.

1. **Fresh install:** no phone permission until you tap the CTA. Deny once, retry, then allow. Check denial twice and the route through app settings. Revoke permission in settings and return; app must show the permission state without crashing.
2. **Single SIM:** carrier name, measurement type, bars, score, and dBm display. Verify score against the documented formula. Move to a place with weaker reception and wait for modem updates. Bars and score must move together.
3. **Two active SIMs:** ensure both appear, including an active eSIM when available. Switch repeatedly; the old number must disappear immediately. Each sample must come from the selected subscription. Confirm the system mobile-data SIM remains unchanged. Check an idle second SIM; if Android cannot supply it, the app must show unavailable rather than another SIM’s reading.
4. **No SIM / disabled profile:** remove or disable SIMs. The list and selected SIM must update. Disable the selected SIM while the app is open, then enable it again.
5. **Airplane mode / no coverage:** enable airplane mode while open, return from network settings, and disable it. Bars/digits must clear and monitoring must recover. Check no coverage separately; emergency-only or unregistered cellular state must not retain a previous strong reading.
6. **4G / 5G:** where both are available, check transitions. Label NR only if Android supplies a valid NR sample. LTE fallback must be labeled RSRP/4G, even when the system status bar says 5G.
7. **Lifecycle:** background/foreground repeatedly, lock/unlock, and rotate. No crash, duplicate subscriptions, or previous-SIM sample. Reported age must reflect the modem timestamp, including an old initial sample.
8. **Usability:** portrait, landscape, small display, and large system font. Content must scroll and every SIM/control must remain reachable. Check TalkBack announces the score, bar count, and SIM selection.
9. **No data connection:** turn off mobile data and Wi-Fi. Signal monitoring should still work when the modem reports readings. Wi-Fi calling does not count as cellular network registration.
10. **Wi-Fi:** deny phone permission, connect to Wi-Fi, and select Wi-Fi. Expect RSSI/percentage/band without a phone/location/nearby-device prompt. Disconnect and disable Wi-Fi; the meter must clear and distinguish both states. Reconnect to another router. Check a router without internet and a VPN connection. Walk away from the router and wait for Android callbacks; strength must follow RSSI changes.
11. **Source/theme:** rapidly switch Cellular/Wi-Fi while Android sends network changes; a reading must never appear under the wrong source. Change to light mode, force-stop/reopen, then switch back to dark. Both source and theme must persist; fresh installs default to dark. Check dark status/navigation bars, About-dialog scrolling, landscape, large text, and TalkBack selection.

## Release work after MVP validation

- Choose the permanent app ID before Play Store publication.
- Create a release signing key and keep its secrets outside Git.
- Confirm current Play Store requirements, supported devices, store listing, and privacy disclosures.
- Record device-specific behavior discovered in the checklist before expanding support or adding history/speed tests.
