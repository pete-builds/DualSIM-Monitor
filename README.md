# DualSIM Monitor

A small, private Android app that shows **which SIM is carrying your mobile data**, built for a phone with two active eSIMs (Google Fi and an AT&T MVNO such as Red Pocket), but not hardcoded to them.

- **Status-bar letter**: `F` for Google Fi, `A` for AT&T / Red Pocket, `?` when Android does not say. Any other SIM gets the first letter of the name you give it.
- **Colour-coded notification**: the expanded notification is filled blue (Fi) or green (AT&T), so it reads at a glance when you pull the shade down.
- **Dashboard**: one card per active SIM with registration, signal, 5G/LTE, and whether it is *preferred* for data versus *actually carrying* data, kept separate from whether the *internet* is on Wi-Fi or cellular.
- **Quick Settings tile** called "Data SIM".
- No root, no accounts, no analytics, no ads. The app has no `INTERNET` permission, so it cannot send anything off the device.

## Install

Debug or release APK, built from this repo or downloaded from a GitHub release:

```sh
adb install -r app-debug.apk            # USB debugging on, phone authorized
```

Or copy the APK to the phone, open it from Files, and allow "install unknown apps" for that file manager when asked.

Then open **DualSIM Monitor** and tap **Grant**. Add the tile: swipe down twice, tap the pencil, drag **Data SIM** in.

Build from a clean checkout (JDK 17 and the Android SDK with platform 37):

```sh
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

## Permissions, and why

| Permission | Why |
|---|---|
| `READ_PHONE_STATE` (runtime) | Android requires it to list your SIMs and to deliver the active-data-subscription, service-state and signal callbacks. Phone numbers and call history are not read. |
| `POST_NOTIFICATIONS` (runtime) | To show the status-bar indicator. |
| `ACCESS_NETWORK_STATE` | To see whether Wi-Fi or cellular is carrying the internet. |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` | To keep the indicator updating while the app is closed. |
| `RECEIVE_BOOT_COMPLETED` | To restore the indicator after a reboot or app update. |

No location, no Accessibility service, no overlay, no `INTERNET`. Settings (friendly names, on/off) live in app-private storage and are excluded from cloud backup and device transfer.

## How it decides

The app keeps three facts apart:

1. **Preferred data SIM**: `SubscriptionManager.getDefaultDataSubscriptionId()`, your choice in Settings.
2. **Active data SIM**: `TelephonyCallback.ActiveDataSubscriptionIdListener`, what Android is using now. They can differ (for example, automatic data switching). The status-bar letter follows the active one and never falls back to the preferred one.
3. **Internet transport**: `ConnectivityManager` default network, so Wi-Fi can be carrying traffic while the data SIM sits on standby.

Everything is callback driven; there is no polling. Registrations exist only while the service, dashboard or tile is in use.

## Limitations (please read)

- **The status-bar icon is always one colour.** Android renders notification icons as a single-colour silhouette and tints them itself. Apps cannot recolour the system signal bars; that needs root or a system build. Colour appears in the notification shade instead (blue and green notification).
- **The app cannot switch your data SIM.** Android has no unprivileged API for it. The notification and dashboard link to the system mobile-network settings.
- **Foreground service.** The indicator needs a foreground service (type `specialUse`), which is allowed to start from boot. Since Android 14 you can swipe that notification away; the service keeps running and the next change re-posts it. If you force-stop the app, Android will not restart it at boot until you open it again. You can also stop it from the "active apps" list.
- **Carrier recognition is best effort.** Google Fi and AT&T are recognised by Android's carrier id and by name (including Red Pocket). If your SIM shows under another name, tap **Rename**; you can set the name and the status-bar letter yourself.
- **Signal and technology can be blank.** Android may withhold values; the app shows "not reported" instead of guessing.
- **Which SIM carries cellular traffic while on Wi-Fi** is what Android reports as the active data subscription, not proof that packets are flowing on it.
- Android 14 (API 34) and newer. Built against Android 17 (API 37).

## Testing status

Unit tests cover carrier mapping, state transitions, and wording (`./gradlew :app:testDebugUnitTest`). UI, notification, tile, permission and reboot behaviour were exercised on an Android 17 emulator with a single SIM. The emulator cannot reproduce a Fi + Red Pocket dual-eSIM setup, so **behaviour on a real dual-eSIM phone is unverified until you run [docs/PIXEL-TEST-PLAN.md](docs/PIXEL-TEST-PLAN.md).**

## Releases

Pushing a tag like `v1.0.0` runs `.github/workflows/release.yml`, which tests, lints, builds the release APK and attaches it to a GitHub release. With the optional secrets `RELEASE_KEYSTORE_B64`, `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS` and `RELEASE_KEY_PASSWORD` it signs with your key; without them it uses the debug key (installable, but not suitable for a store).

## License

MIT
