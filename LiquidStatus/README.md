# Liquid Status

An independent Android Java project inside NovaLab. It aims to combine Samsung/Android status information with an iOS-inspired Liquid Glass appearance.

## Prototype 0.1

- Java Android app, package `com.liquidstatus`
- System-wide overlay using Android's overlay permission
- Live clock, battery percentage, network transport (Wi-Fi/cellular), and Bluetooth enabled state
- Shizuku binder/permission diagnostic in the app
- Separate GitHub Actions APK build

## Important limitations in this first build

This is an early overlay prototype, not yet a full replacement for the Android status bar. It does **not** hide the original status bar. Shizuku is checked, but no undocumented system command is run to disable system UI. This avoids leaving the phone without a status bar if a device-specific command fails.

Call state, signal strength, notification icons, alarm, silent/vibrate, and refined iOS-style glyphs are planned for later iterations with the required Android permissions and tests.

## Build

Run the **Build Liquid Status APK** workflow from GitHub Actions. Download the `LiquidStatus-debug` artifact and install the APK on the phone.
