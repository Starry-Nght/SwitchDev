<img src="public/logo.svg" width="64" height="64" alt="SwitchDev logo" />

# SwitchDev

Android APK (Kotlin, Jetpack Compose, Material 3) for quick-switching Developer Mode and USB Debugging.

## Features
- Main toggle turns Developer Options, USB Debugging (`adb_enabled`), and Wireless Debugging (`adb_wifi_enabled`) off together for banking-app compatibility.
- Quick Settings Tile (`DevModeTileService`) and 1-tap home screen widget (`DevModeWidget`).
- Extra toggles: USB Debugging, Show Taps (`Settings.System.show_touches`), Stay Awake while charging, Animator Duration Scale (`1.0x`, `0.5x`, `0x`).
- Auto-off timer (`15m`, `30m`, `60m`) via `AlarmManager` with countdown notification and Cancel action.
- Direct shortcuts to Developer Options and Wireless Debugging (API 30+), plus launcher app shortcuts.
- Optional Shizuku detection when `WRITE_SECURE_SETTINGS` is missing.
- Live status sync on `ON_RESUME` and via `ContentObserver` while open (no background polling).

## Build, Install, Grant
```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell pm grant com.devmodeswitch android.permission.WRITE_SECURE_SETTINGS
```

Note: `Show Taps` requires **Modify system settings** access on Android 6+. Turning Developer Mode off also disables USB Debugging and disconnects active ADB.
