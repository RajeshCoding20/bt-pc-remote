# HANDOFF: read this first in a new Claude Code session

Written 2026-12-07, updated 2026-12-12 (Round 5 complete). It records what has been
built, fixed and verified, how it works, and how to test, so a new session
does not need to re-investigate or re-test any of it.

Also read: `CLAUDE.md` (project rules), `TODO.md` (agreed plan),
`CHANGELOG.md` (history), `running_method.md` (build/install guide).

---

## 1. How the user wants to work

- **Plan before changing code** when asked for a plan, and wait for approval.
- **Test on the real phone** with logcat or screenshot evidence. "It
  builds" is not proof.
- **Report results before committing.** Commit and push only when the user
  says "push".
- **Push to both remotes:** `origin` (bt-remote) and `public-origin`
  (bt-pc-remote), branch `main`.
- **Commit messages** end with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- **Never copy code** from the jqssun/android-bt-remote or Atharok/BtRemote
  repos.
- **Communication:** the user writes short, informal messages; reply in
  plain, simple language.

## 2. Current state

- **Rounds 1-5 are done** (see CHANGELOG.md). 5a-5d are pushed; 5e is
  committed/pushed when the user says "push".
- **Round 5 (per-tab polish)** ran as one commit per step, all optional
  items included (agreed 2026-12-08). 5a-5d were reviewed by the
  code-reviewer subagent, 5e by the `/code-review` skill (point it at
  `D:/bt-remote`: run without a path it reviews the session's start
  folder, which isn't this repo):
  - 5a Keyboard: Ctrl/Alt/Shift/Win sticky row, F1-F12, Start (Win), hint.
  - 5b Send Text: Paste/Clear, speed chip, send preview, Options sheet
    (Send Text settings moved out of Settings), "Send in 3 s" countdown.
  - 5c Media: big Vol -/+ with hold-to-repeat, phone volume buttons
    control the PC, Stop, seek (arrow keys), Fullscreen (F).
  - 5d Present: huge Prev/Next, F5 / Shift+F5, Black/White, laser pointer
    on the pad, elapsed clock, keep screen on, volume buttons turn slides.
  - 5e System: groups Open (Show desktop, File Explorer, Settings, Run,
    Screenshot, Task Manager), Session (Lock, Switch user, Sign out) and
    Power (Sleep, Hibernate, Restart, Shut down); all Session/Power
    buttons one outlined style; one per row from 1.5x font.
- **Round 6 (fewer tabs)** plan approved 2026-12-13 (decisions in
  TODO.md Round 6). 6a (5 tabs, Controls tab, Settings behind a gear) is
  pushed (`83cf1f3`). 6b (Touchpad quick keys: Esc, Tab, ⌫, Ctrl+C,
  Ctrl+V) is pushed (`d3906f9`). 6c (Shortcuts: new starter list swapped
  in only for untouched old lists, grid of tiles, long-press to edit,
  floating Add, F1–F12 in the key picker) is pushed (`9c2744e`). 6d
  (Settings → Behavior & look: vibrate on presses, keep screen on
  Never/While connected, theme System/Light/Dark; dark launch window, no
  white flash) is pushed.
  That finishes Round 6.
- **Round 7 (accessibility)** plan approved 2026-12-13 (decisions in
  TODO.md Round 7): 7a labels, 7b TalkBack and touchpad (Move pointer
  mode), 7c contrast, 7d largest font. 7a-7d are done, so Round 7 is finished. Round 8 (release prep)
  plan approved 2026-12-13 (TODO.md Round 8); 8a to 8f are done; only 8g
  is left, deferred until the Play Console account and closed test exist.
  Store texts, Play Console answers and graphics are in store/. Landscape testing: set
  accelerometer_rotation 0 and user_rotation 1 or 3 AFTER launching the
  app; a launch from the home screen turned auto-rotate back on here. Launch can be
  checked frame by frame: screenrecord on the phone, then the ffmpeg that
  comes with Python's imageio_ffmpeg package. GitHub CLI installed at
  "C:\Program Files\GitHub CLI\gh.exe", signed in with gist scope. Testing the release build: `assembleRelease`, then
  zipalign and apksigner from build-tools 36.0.0 with the debug key at
  `D:\.android\.android\debug.keystore` (alias androiddebugkey,
  password android). Same key as debug builds, so it installs over them
  and keeps the data; reinstall the debug APK afterwards. Release strips
  Log.d/i/w, so check state from the screen, not logcat. Before sending
  keys to the PC, open a test window and confirm it is in front
  (scratchpad `fg.ps1`), so nothing types into another window.
  The user turns the phone's Bluetooth off overnight: turn it on to test
  and off again after. Turning it on can leave Samsung's keyboard
  service stuck; a phone restart (`adb reboot`, with the user's OK)
  fixes it. Still open from Round 7: listening to TalkBack speak (7a/7b).
  Large-font check method (7d): `settings put system font_scale 2.0`
  plus `wm density 540` (the largest Display size here: keeps the
  screen 320dp wide), then a dump per screen and a script that lists
  clickable nodes under 48dp (scratchpad `small.py`; items cut by a
  scroll edge show up too, ignore those). Restore with font_scale 1.0
  and `wm density reset`. Swipe the tab row from x=850, not near the
  edge: an edge swipe is Back and leaves the app.
  Contrast check method (7c): screenshot + uiautomator dump per screen,
  a script compares each labelled node's text/icon colour to its
  background (scratchpad `contrast.py`; re-create if cleared). Thin
  icons can read low from edge pixels; check the darkest pixels.
  The test phone's settings before 6c's swap are backed up at
  C:\Users\mahes\AppData\Local\Temp\claude\s\267736513333\scratchpad\backup_app_settings.preferences_pb
  (scratchpad; may be cleared).
- **Never actually shut down, restart, hibernate, sign out or switch user
  on the PC in tests.** The user deferred all of these (and the 5e review
  fixes: Hibernate's closing Escs, buttons disabled during a sequence) to
  one final verification pass right before the Play Store release; see
  TODO.md Round 8. Don't ask to test them before then.
- **Still open from earlier rounds:** macOS and Linux layouts untested;
  the layout row on the wizard's last step (needs a fresh pairing);
  Round 8 verification that the System power/session actions fire.

## 3. Test environment

- **Phone:** Samsung S24 Ultra, Android 16, adb serial `RZCY91XZA0A`.
  Package `com.btpcremote`.
- **PC:** this same Windows laptop is the paired HID host. Its Bluetooth
  name is RAJESHMAHESH. So effects on the PC can be checked directly from
  here:
  - Screenshots land in `%USERPROFILE%\Pictures\Screenshots`.
  - Running processes: `Get-Process`.
  - Keystrokes typed into Notepad.
- **adb:** `D:/AndroidSDK/platform-tools/adb.exe`.
- **Build:** run `./gradlew.bat -q assembleDebug` from `D:\bt-remote`.
- **Install:** `adb install -r app/build/outputs/apk/debug/app-debug.apk`.
- **In Git Bash,** set `MSYS_NO_PATHCONV=1`, or `/sdcard/...` paths get
  mangled.

### Helper script (re-create it in the scratchpad as `ui.sh`, then `source` it)

```bash
A=/d/AndroidSDK/platform-tools/adb.exe
S=<scratchpad dir>
export MSYS_NO_PATHCONV=1
dump() { $A shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; $A shell cat /sdcard/u.xml | tr '>' '\n'; }
tap_text() {   # tap first node whose text or content-desc equals $1
  local b=$(dump | grep -E "(text|content-desc)=\"$1\"" | head -1 | grep -o 'bounds="[^"]*"' | sed -E 's/bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]"/\1 \2 \3 \4/')
  [ -z "$b" ] && { echo "not found: $1"; return 1; }
  set -- $b; $A shell input tap $(( ($1+$3)/2 )) $(( ($2+$4)/2 )); sleep 1.2
}
shot() { $A exec-out screencap -p > "$S/$1.png"; }
swipe_up() { $A shell input swipe 540 1900 540 700 400; sleep 0.8; }
# count real key presses sent (non-release keyboard reports)
presses() { $A logcat -d -v time -s BluetoothHidManager | grep "sendKeyboardReport: modifiers" | grep -v "keyCodes=00 00 00 00 00 00 00 00"; }
```

### Navigation gotchas

- **Tabs (since 6a):** Touchpad, Keyboard, Send Text, Shortcuts,
  Controls, all visible at 1x font. At 1.3x font and up the row scrolls:
  swipe the tab row itself first. Media / Present / System are sections
  of Controls: `tap_text Controls; tap_text Present`.
- **Settings:** the gear in the top bar (content-desc "Settings"); Back
  returns. `tap_text Settings` finds the gear.
- **Notification:** to expand it, run
  `cmd statusbar expand-notifications`, then tap the "Expand" content-desc
  (or the chevron at about 963,442). Action buttons only show when
  expanded.
- **Send Text speed** is the "Speed: ..." chip (Fast = default). The Send
  Text options and the "Send in 3 s" countdown are in its Options sheet,
  not in Settings. Check both before timing tests.
- **Volume buttons** are taken by the Media and Present tabs (switches on
  those tabs). Test them with `input keyevent 24/25`; `--longpress` gives
  only one repeat, so it can't show a real hold.
- **Tab row at large font:** swipe the tab row itself
  (`input swipe 900 470 100 470 300`), then `tap_text`.
- **Screen-on check:** `dumpsys window | grep mHoldScreenWindow` shows
  the app's window while Present is open, `null` otherwise (the flag name
  itself isn't in the dump).
- **TalkBack can't be tested by adb taps** (found in 7a). With TalkBack
  on, `input tap` acts as a real press, not "read this item", so a tap
  on a key sends it to the PC. The speech log (SamsungTTS) scrambles
  short phrases. So check labels with uiautomator dumps with TalkBack
  off, and ask the user to listen for actions, headings and
  announcements. Google TalkBack is
  `com.google.android.marvin.talkback/com.google.android.marvin.talkback.TalkBackService`;
  turning it on via `settings put secure enabled_accessibility_services`
  opens its tutorial. Afterwards restore with
  `settings delete secure enabled_accessibility_services` and
  `accessibility_enabled 0` (both were unset/0 on the test phone).
  Each time Google TalkBack starts it asks "Allow Android Accessibility
  Suite to send you notifications?" (set to Don't allow on 2026-12-13,
  but a single Don't allow still lets it ask again). The prompt covers
  the app and Back doesn't close it: run
  `am force-stop com.google.android.permissioncontroller; sleep 0.4;
  screencap -p ...` in one `adb shell` call to catch the app before it
  comes back. Take one dump per check; a second dump may see the prompt.
- **adb can't do two touches at once** (e.g. hold the pad and tap a tab):
  an `input tap` during an `input swipe` just ends the swipe.

### PC-side test scripts (scratchpad; re-create if it was cleared)

- `keylog.ps1` + `keys.sh <name> <secs>`: a TopMost WinForms window that
  logs every KeyDown ("Control+L", "[ShiftKey down]", "MediaPlayPause",
  "VolumeMute"...) and suppresses it; `keys.sh` reads phone commands from
  stdin (run each with `< /dev/null`) and prints the log. It writes a
  `.ready` file saying fg/bg: if "NOT RUN (not in front)", just retry.
  F24 at the start of every log is the script focusing itself.
- `vol.ps1`: prints the PC's master volume and mute via Core Audio COM.
  Leave the PC at the volume you found (it was 80%).
- `fgwin.ps1`: prints the foreground window's title, class and process,
  for hotkeys that open windows (Win+R, Start).
- `closefg.ps1 -Class <class>`: WM_CLOSE to the foreground window only if
  its class matches (CabinetWClass = Explorer, `#32770` = Run,
  ApplicationFrameWindow = Settings). Doesn't work on Task Manager (it
  runs elevated, so Windows blocks the message): close it with Alt+F4
  from the phone's Keyboard tab instead.
- **The secure desktop (Ctrl+Alt+Del screen) can't be seen** from scripts
  or screenshots; ask the user to watch the PC. In 5e the Keyboard tab
  (Ctrl once, Alt once, Delete quick key, Down arrow, Esc) sent it.
- **The remote can be found switched off** ("Remote off" chip) after a
  previous session; tap "Turn on" first.

### Toggling this PC's Bluetooth radio (no admin needed)

To simulate the PC going away, use a PowerShell script built on WinRT
`Windows.Devices.Radios.Radio`: `RequestAccessAsync`, `GetRadiosAsync`,
pick the radio with Kind = Bluetooth, then `SetStateAsync('Off'|'On')`.
The script isn't in the repo; write it to the scratchpad (`radio.ps1`).
Turn the radio back on afterwards. When it comes back, the PC often
reconnects to the phone by itself.

`tap_text` takes a regex: escape `( )`, and write `&` as `&amp;`.

### Other useful adb commands

| What | Command |
|---|---|
| Doze test | `dumpsys battery unplug` + `dumpsys deviceidle force-idle`. Undo: `dumpsys deviceidle unforce`, `dumpsys battery reset` |
| Bluetooth off/on | `cmd bluetooth_manager disable` / `enable` |
| Clear the Samsung HID wedge | `am force-stop com.android.bluetooth` |
| Font scale | `settings put system font_scale 2.0` (reset to 1.0) |
| Landscape | `settings put system accelerometer_rotation 0` + `user_rotation 1`. Reset: `accelerometer_rotation 1` |
| Wakelock check | `dumpsys power \| grep BtPcRemote:work` |

Always restore the phone settings after testing.

## 4. Architecture (as of now)

- **`service/BtRemoteHidService`** (LifecycleService, foreground,
  connectedDevice type):
  - Owns `BluetoothHidManager` and `SettingsRepository`.
  - Attaches `HidBridge` and `RemoteSession`.
  - Builds the single notification. It combines connection state, send
    progress and Jiggler state, with updates throttled to 400 ms. Actions:
    Pause/Resume/Stop sending and Stop jiggler, sent as service intents.
  - Holds a PARTIAL_WAKE_LOCK only while busy (sending or Jiggler on), in
    10-minute slices renewed every 9 minutes.
- **`hid/BluetoothHidManager`:**
  - The `connectionState` StateFlow is the single source of truth.
  - managerScope runs on Main.
  - Handles Bluetooth on/off (500 ms settle on STATE_ON, closes the proxy
    on off).
  - Guards `registerApp` with a flag, and errors after a 3 s confirm
    timeout ("Phone's Bluetooth keyboard service is stuck — restart your
    phone").
  - Reconnect uses backoff and ignores duplicate DISCONNECTED callbacks.
- **`hid/HidBridge`:** a process-wide singleton the UI uses to send
  reports. `pressKeyComboPaced` puts a 20 ms gap between press and release,
  for system hotkeys.
- **`session/RemoteSession`** (object): the Jiggler loop and the Send Text
  typing loop, plus all their state as StateFlows. It runs on the service's
  scope, so it survives the UI being swiped away. AppViewModel only
  delegates to it.
- **`ui/touch/MotionAccumulator`:** carries sub-pixel remainders, truncates
  symmetrically, and splits movement beyond ±127. Used by the Touchpad
  drag, the ScrollStrip and the MiniTouchpadStrip.
- **`ConnectionState.Error`** has an `ErrorKind`: BLUETOOTH_OFF,
  NO_BLUETOOTH, NO_PERMISSION, NOT_SUPPORTED, SERVICE_STUCK or
  CONNECTION_LOST (which carries the device). Never parse `message`.
- **NOT_SUPPORTED** is raised when no HID_DEVICE proxy arrives within 5 s
  (`getProfileProxy` returns true even on phones without the profile).
- **Disconnect:** `BluetoothHidManager.disconnect()` sets
  `userDisconnectedAddress`, so its DISCONNECTING/DISCONNECTED go straight
  to Idle with no reconnect. A connect by us or by the PC clears it.
- **`ui/ConnectionStatusChip.kt`:** `connectionFix()` picks the one fix for
  a state. The chip, the NotConnectedBar and the ConnectToComputerEmptyState
  all use it. The bar and empty state follow the state 800 ms late, so the
  Idle at launch doesn't flash.
- **Devices** is a route (`DEVICES_ROUTE`), not a tab:
  `ui/screens/DevicesScreen.kt`. Settings only links to it.
- **Pairing wizard** is a route (`PAIR_ROUTE`):
  `ui/screens/PairingWizardScreen.kt`. It detects a new pairing by checking
  the bonded list every second; it doesn't rely on the broadcast (see
  below). It treats a PC as connected only if that PC wasn't already
  connected when visibility started.
- **ACTION_BOND_STATE_CHANGED is not delivered to this app** on the S24 /
  Android 16. Proven with `dumpsys activity broadcasts history`: the app
  isn't in the delivery list, while adapter STATE_CHANGED (same receiver)
  is delivered. Don't build features on the bond broadcast; poll
  `bondedDevices` / `bondState` instead.
- **`ui/components/SettingRows.kt`:** shared Material 3 rows
  (SwitchListItem, ChoiceListItem, SliderListItem, StepperListItem). Use
  them for any new settings rows.
- **Navigation:** a tab row by default, or a dropdown menu in "Menu"
  navigation style. Since 6a: 5 `AppDestination`s; the row is a fixed
  `TabRow` below 1.3x font, a `ScrollableTabRow` above. Settings is
  `SETTINGS_ROUTE` (full screen behind the gear), like Devices/Pair.
  `ui/screens/ControlsScreen.kt` hosts Media/Present/System as sections
  (segmented switch); the open section is `AppViewModel.controlsSection`.
  Only the open section is composed, so volume-key capture and
  keep-screen-on follow it.
- **Round 5 additions:**
  - `hid/StickyModifiers.kt`: the Keyboard tab's OFF/ONCE/LOCKED
    modifiers. KeyboardScreen sends everything through one queue
    (Mutex) and releases held modifiers on tab leave / ON_STOP.
  - `session/SendTiming.kt`: Send Text's gaps, countdown and the time
    estimate (unit-tested); RemoteSession's loop uses the same constants.
  - `ui/PhoneVolumeKeys.kt`: MainActivity.dispatchKeyEvent hands volume
    buttons to the open tab (`CapturePhoneVolumeKeys`); the handler gets
    (up, repeat) and returns whether it used the press.
  - `ui/screens/SendTextOptionsSheet.kt`: the Send Text settings sheet.
  - Media's hold-to-repeat: the press state drives the repeats; onClick
    always sends once (so cancelled presses can't break the next tap).

## 5. Fixed and verified (don't re-test unless the code changes)

| Item | Fix | Verified how |
|---|---|---|
| Bug 5: BT off/on stuck at "Failed to register HID app" | Proxy closed on off, single registerApp, 3 s timeout leads to an actionable error | Logcat showed exactly one registerApp per BT-on, including quick 3–4× toggles. The Samsung native wedge (no app fix; needs a BT process restart or phone reboot) is a platform limit; the user accepted it |
| Reconnect loop / duplicate DISCONNECTED | State-based guards | Logcat, with PC Bluetooth turned off and on |
| Bug 9: touchpad rounding | MotionAccumulator | 100 × 1 px steps at 0.3× speed gave exactly +30 / −30 (old code gave 0). Fast moves split into 127-sized reports |
| Bug 10: Jiggler and Send Text die on swipe from Recents | Moved into RemoteSession in the service | After the swipe: 750/750 keystrokes sent, Jiggler nudges kept firing every 30 s |
| Notification Pause/Resume/Stop and Stop jiggler | Service intents | Pause gave 0 keys over 6 s, Resume continued, Stop halted, wakelock released |
| Wakelock held only while busy | — | Seen in `dumpsys power` while the Jiggler was on; "released" in logcat when it stopped |
| Screenshot button "does nothing" | Now Win+Shift+S (snipping overlay). Win+PrtScn did work but saved silently | PC: the SnippingTool process started when tapped on the phone |
| System page text clutter | "Windows only" plus an ⓘ dialog | Screenshot reviewed |
| Settings layout, switch cut-offs, dropdown nav | Round C | Screenshots, including landscape and 2× font |
| Round 1 step 1a: Disconnect doesn't auto-reconnect; unpaired saved PC cleared; real drop still reconnects; gives up as CONNECTION_LOST | See CHANGELOG | Logcat. PC Bluetooth toggled from this laptop with the WinRT Radio API (see below) |
| Round 1 step 1b: Devices screen, chip actions, bar, empty state, Forget | See CHANGELOG | Screenshots + logcat, including 2× font |
| Round 1 step 1c: pairing wizard | See CHANGELOG | Real re-pair by the user (unpaired on both sides, paired using only the wizard): logcat showed "new PC connected" 3 s after the PIN. The "paired but not connected" fallback hasn't been seen yet |
| Unpair detection | Bond checked on drop, before each retry, on resume | Unpaired in Android settings while connected: one retry abandoned 2 s later, saved PC cleared, empty state shown. Normal drop still reconnects; Bluetooth off keeps the saved PC |
| Round 1 step 1d: onboarding, hints | See CHANGELOG | Fresh install (pm clear): 3 screens, permissions, hand-off to wizard. Existing install skips it. Notifications bar and battery card seen while connected; battery buttons open the right pages |
| Emulator check: Android 9, 11, 17 | Permission label fixed for Android 9–11 | API 30: no prompts, service registers, wizard visibility works, notification shown. API 28 (emulator has no Bluetooth): onboarding, "No Bluetooth" state, foreground service + notification. API 37 with HID Device turned off (root setprop): "Not supported" after 5 s, help box. AVDs `bt_api28`/`bt_api30` live in `D:\.android\.android\avd`: start with `ANDROID_AVD_HOME` set to that and `-skin 1080x2280` |
| PC keyboard layouts (Round 2) | Tables for US, UK, German, French, Spanish, Italian, US-International; shortcuts translated by letter | 2026-12-08, Windows 11: each layout added temporarily, every character the app offers typed from the phone into a test window and compared - all 7 exact (after dropping Ÿ on French/US-Intl). German and French Ctrl+Z undo; French Ctrl+Y doesn't. Layouts removed afterwards |
| Wizard took headphones for the new PC | Snapshot taken only once visible and readable; non-PC classes ignored; both permissions requested | Reproduced by revoking the permission and granting it from the wizard: "bonded baseline taken: 4 device(s)", nothing flagged |
| Round 5 steps 5a-5d | See CHANGELOG (each entry lists its tests) | Key logger on the PC, PC volume read via Core Audio, screenshots at 1x and 2x font |
| Round 5 step 5e: System tab | See CHANGELOG | Win+D/E/I/R, Task Manager, Screenshot checked by the PC's front window; Ctrl+Alt+Del + Down lands on Switch user (user watched, Enter not sent); dialogs' Cancel sends 0 reports; 1x and 2x font |

**Known limitations the user accepted:**
- The wakelock test ran on USB power (USB can keep the CPU awake).
- "Overwrite" breaks mid-word at the largest font size.
- "Right Click" truncates at the largest font size.

**Never verified:** that Lock, Sleep, Sign out, Switch user (its final
Enter), Hibernate, Shut down and Restart actually fire on the PC. This is
deliberately deferred to the final pass before release (TODO.md Round 8),
as are the 5e review fixes (Hibernate's Escs, disabled buttons during a
sequence: built, build clean, not seen working). Hibernation is
off on the test PC (`powercfg /a`), so Hibernate does nothing there.

## 6. Decisions already made (don't re-ask)

- **No automatic clipboard reading.** Send Text is paste-into-box-then-send.
- **Tilt-to-move, gyro sensitivity and the Phone/Laptop toggle** are future
  ideas only (CLAUDE.md "Future ideas").
- **Bug 5 Samsung wedge:** a single 3 s timeout, then "restart your phone".
  No retry loop.
- **Mouse movement counts in dp** since Round 4 (1.4 cursor steps per dp
  at Mouse speed 1.0x), so speed is the same on every phone.
- **Send Text Paste** appends the clipboard to the end of the box, read
  only on that tap.
- **Phone volume buttons:** Media = PC volume, Present = up next / down
  previous, both on by default with a switch on the tab; normal phone
  volume on other tabs or when not connected.
- **Laser pointer** = Ctrl+L while a finger is on the Present pad, Ctrl+A
  on lift; off by default (those keys mean other things outside a
  PowerPoint slideshow).
- **System power actions:** Sign out / Hibernate / Restart / Shut down go
  through Win+X -> U -> I/H/R/U (English letters; the ⓘ box says so).
  Switch user is Ctrl+Alt+Del -> Down -> Enter (Lock is selected first;
  confirmed by the user on Windows 11). All five ask first; Lock and
  Sleep don't. No brightness control. Hibernate ends with Esc, Esc (closes
  the menu if H matched nothing); the others don't (Esc could cancel the
  "apps are preventing shutdown" screen). The System buttons are disabled
  while a sequence runs (`AppViewModel.systemSequenceRunning`).
- **Round order is fixed in TODO.md:** 1 connection overhaul, 2 keyboard
  layout, 3–6 the remaining review items, 7 accessibility, 8 release prep.
