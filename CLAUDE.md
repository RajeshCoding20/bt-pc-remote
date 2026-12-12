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

### 2. Send Text (phone → PC text typing)
- Dedicated **Send Text** tab: the user pastes copied text into an in-app
  text box (like the Claude/ChatGPT message box) and taps Send
- On Send, the app converts the text to keystrokes and sends them over
  Bluetooth HID, character by character, as if typed on a real keyboard
- Sending runs in the foreground service (not the UI), so it keeps going if
  the app is backgrounded or swiped from Recents; the notification shows
  progress with Pause/Resume and Stop actions
- Optional typing speed, pause, erase mode, code-editor mode, auto-scroll
  and auto-clear settings
- **Decision made**: do NOT attempt automatic/background clipboard reading —
  Android 10+ restricts background clipboard access for privacy reasons, and
  auto-read is unreliable/permission-fragile. Manual paste-into-box-then-send
  is the deliberate, reliable design, not a fallback.
- Must correctly handle capitals, numbers, symbols; skip or warn on characters
  that can't be represented as HID keystrokes (emojis, accented characters)
- Phase 1 = phone → laptop text sending only. Laptop → phone is a future phase,
  not part of this build.

### 3. Feature tabs
Five tabs since Round 6: Touchpad, Keyboard, Send Text, Shortcuts and
Controls (Media, System Control and Presentation are its three sections).
Settings opens from a gear icon in the top bar (it also holds vibration,
keep screen on and theme, applied at the root in MainActivity).
- **Touchpad**: cursor move, scroll strip, left/right click, quick-keys bar
- **Keyboard**: full keyboard for typing directly; "Show mini touchpad"
  switch (also on Send Text) for moving/clicking without leaving the tab
- **Shortcuts**: user-defined key combinations, saved; a grid of tiles
  (tap sends, long-press edits). Starter list in `DefaultShortcuts`
- **Media controls**: play/pause, volume, next/previous track
- **System Control**: Jiggler at the top (keeps the PC awake; runs in the
  service, works on any PC; the notification's Stop button turns it off),
  then lock, sleep, restart, shutdown — Windows only for now
- **Presentation mode**: next/prev slide, pointer control
- **Send Text**: see section 2
- **Settings**: PC keyboard layout, mouse speed, scroll speed, Jiggler
  interval, Send Text options, appearance, saved/paired devices

### 4. Platform compatibility
- Touchpad, Keyboard, Send Text, Shortcuts, Media, Presentation: Windows, macOS, Linux
- System Control (shutdown/restart/lock): Windows only for now

### 5. Ground rules
- **Project rules come first.** This project's way of working (plan →
  wait for approval → test on the real phone → commit and push only when
  the user says "push"; work on `main`, no worktrees or feature branches)
  takes priority over any plugin or skill workflow (e.g. Superpowers'
  brainstorming, TDD, worktree or branch-finishing steps). Use those
  skills only where they fit inside these rules.
- Fresh project from scratch — do not copy code from android-bt-remote or
  BtRemote repos
- 100% free — no paid tier, no locked features
- Built with Android Studio (Kotlin), Bluetooth HID Device profile
  (`BluetoothHidDevice` API), similar architecture pattern to standard
  Android HID remote apps (foreground service + Compose UI)

## Future ideas (NOT implemented)
These appeared in earlier versions of this spec but are not in the app today.
Do not describe them as current features; build them only if explicitly asked.
- **Tilt-to-move**: moving the cursor by tilting the phone (gyroscope)
- **Gyro sensitivity** setting (only meaningful with tilt-to-move)
- **Phone Mode / Laptop Mode toggle** at the top of the app — replaced by the
  always-available Send Text tab

## Reference context
The user evaluated jqssun/android-bt-remote (a fork of Atharok/BtRemote) first,
reviewed its source and patches for privacy/safety, and successfully built it
as a learning/testing step. This new project is a separate, original build
inspired by that experience, not a continuation of it.
