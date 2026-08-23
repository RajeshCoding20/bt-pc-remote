# Project: Bluetooth PC Remote (Android)

## What this app does
Turns an Android phone into a Bluetooth HID (keyboard + mouse + trackpad) remote
control for a PC/laptop. No companion app needed on the target computer — it
pairs as a standard Bluetooth keyboard/mouse, same as the jqssun/android-bt-remote
and Atharok/BtRemote open-source apps, but this is a **fresh project built from
scratch**, not a fork or reuse of that codebase.

## Core requirements

### 1. Always-connected Bluetooth
- Bluetooth connection must run in a foreground Service so it survives the user
  switching to other apps (WhatsApp, etc.)
- Persistent notification shows connection status
- Auto-reconnect on drop, no manual unpair/repair needed
- Must avoid the classic bug where the UI shows "connected" but the HID
  connection is actually dead — build state handling correctly from the start
  rather than patching it later

### 2. Phone Mode / Laptop Mode toggle
- Toggle switch at top of app
- **Phone Mode**: normal phone behavior, copy/paste stays on the phone only
- **Laptop Mode**: user manually pastes copied text into an in-app text field
  (like the Claude/ChatGPT message box) and taps Send
- On Send, the app converts the text to keystrokes and sends them over
  Bluetooth HID, character by character, as if typed on a real keyboard
- **Decision made**: do NOT attempt automatic/background clipboard reading —
  Android 10+ restricts background clipboard access for privacy reasons, and
  auto-read is unreliable/permission-fragile. Manual paste-into-box-then-send
  is the deliberate, reliable design, not a fallback.
- Must correctly handle capitals, numbers, symbols; skip or warn on characters
  that can't be represented as HID keystrokes (emojis, accented characters)
- Phase 1 = phone → laptop text sending only. Laptop → phone is a future phase,
  not part of this build.

### 3. Feature tabs
- **Touchpad**: cursor move, scroll, click, right-click, tilt-to-move via gyro
- **Keyboard**: full keyboard for typing directly
- **Shortcuts**: user-defined custom key combinations, saved
- **Media controls**: play/pause, volume, next/previous track
- **System Control**: lock, sleep, restart, shutdown — Windows only for now
- **Presentation mode**: next/prev slide, pointer control
- **Settings**: mouse speed, scroll speed, gyro sensitivity, saved/paired devices

### 4. Platform compatibility
- Touchpad, Keyboard, Shortcuts, Media, Presentation: Windows, macOS, Linux
- System Control (shutdown/restart/lock): Windows only for now

### 5. Ground rules
- Fresh project from scratch — do not copy code from android-bt-remote or
  BtRemote repos
- 100% free — no paid tier, no locked features
- Built with Android Studio (Kotlin), Bluetooth HID Device profile
  (`BluetoothHidDevice` API), similar architecture pattern to standard
  Android HID remote apps (foreground service + Compose UI)

## Reference context
The user evaluated jqssun/android-bt-remote (a fork of Atharok/BtRemote) first,
reviewed its source and patches for privacy/safety, and successfully built it
as a learning/testing step. This new project is a separate, original build
inspired by that experience, not a continuation of it.
