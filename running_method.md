# Running BT PC Remote — Build, Install & Pair Guide

**Audience for this file:** any AI assistant (Claude, ChatGPT, Copilot, etc.)
guiding a human through building and running this project from scratch, and
also any human doing it manually.

**How to use this file if you are an AI assistant:** work through the
numbered sections in order. Each numbered step contains exactly one
command (or one manual action) for the user to run. After giving a step,
**stop and wait for the user to paste back the actual terminal/phone
output before giving the next step.** Do not chain multiple untested
commands together. Compare their output against the "expected output" /
"success looks like" text under that step — if it doesn't match, jump to
the relevant entry in Section 6 (Troubleshooting) instead of guessing.

Do not skip steps because they seem obvious — verification commands exist
specifically to catch environment problems (wrong JDK, missing SDK, USB
mode) before they turn into confusing build/install failures later.

---

## 1. PREREQUISITES

Verify each of these before opening the project. Run each check command,
wait for output, confirm it matches "expected" before moving to the next.

### 1.1 JDK (Java Development Kit)

This project's `compileOptions`/`kotlinOptions` target Java 17 bytecode, so
**JDK 17 or newer** is required to build it (JDK 21 LTS is known-good — this
project has been built successfully with JDK 21.0.6). Android Studio ships
its own bundled JDK (usually JBR 17+), which is used automatically when
building from inside the IDE — a separate system JDK install is only
required for building from the command line (`gradlew`).

**Command:**
```
java -version
```

**Expected output (example — exact build numbers will vary):**
```
java version "21.0.6" 2025-01-21 LTS
Java(TM) SE Runtime Environment (build 21.0.6+8-LTS-188)
Java HotSpot(TM) 64-Bit Server VM (build 21.0.6+8-LTS-188, mixed mode, sharing)
```
Any `17.x`, `21.x` (or later LTS) output is fine. If the command is not
found, or the major version is below 17, install a JDK (Temurin 21 LTS or
Android Studio's bundled JBR) before continuing.

**→ Wait for the user's actual output here before proceeding to 1.2.**

### 1.2 Android Studio

Needed for the IDE workflow (Section 2) and to install/manage the Android
SDK, emulators, and SDK Platform-Tools (which provides `adb`).

- Download: https://developer.android.com/studio
- Any recent stable release works (this project was built with an
  AGP-8.13-compatible Android Studio release — Narwhal 3/2025.1.3 or
  newer).
- During first-run setup, let it install the **Android SDK**,
  **Android SDK Platform-Tools**, and **Android SDK Build-Tools** — these
  are required, not optional, extras.

**Verification (after install, from a terminal):**
```
adb --version
```
If `adb` is not recognized, Platform-Tools either isn't installed or isn't
on PATH — see Section 6 troubleshooting or add
`<Android SDK path>/platform-tools` to PATH manually. On Windows the SDK is
typically at `C:\Users\<you>\AppData\Local\Android\Sdk`.

**Expected output (example):**
```
Android Debug Bridge version 1.0.41
Version 34.0.x-xxxxxxx
```

**→ Wait for the user's actual output here before proceeding to 1.3.**

### 1.3 Git

Needed to clone/pull the project.

**Command:**
```
git --version
```

**Expected output (example):**
```
git version 2.4x.x
```

**→ Wait for the user's actual output here before proceeding to Section 2.**

### 1.4 A physical Android phone (recommended over an emulator)

This app talks to real Bluetooth HID hardware — a phone is strongly
recommended over an emulator, since Android emulators generally don't
support the Bluetooth HID Device profile used here. Minimum Android
version: **Android 9.0 (API 28)**, because the `BluetoothHidDevice` API this
app depends on requires API 28+.

---

## 2. PROJECT SETUP

### 2.1 Get the project onto the machine

If cloning fresh:
```
git clone <repo-url> bt-remote
```
If the folder already exists (as it does here, at `D:\bt-remote`),
skip cloning and just confirm the folder is present.

**→ Wait for confirmation the folder exists / clone finished before
proceeding.**

### 2.2 Expected folder structure

At the project root you should see:
```
bt-remote/
├── app/
│   ├── build.gradle.kts          (module-level Gradle config — package name, SDK versions, dependencies)
│   ├── proguard-rules.pro
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/btpcremote/  (all Kotlin source)
│       └── res/                  (strings, icons, themes)
├── build.gradle.kts              (root-level Gradle config)
├── settings.gradle.kts
├── gradle.properties
├── gradle/
│   ├── libs.versions.toml        (dependency version catalog)
│   └── wrapper/                  (Gradle wrapper — do not need Gradle installed separately)
├── gradlew / gradlew.bat         (Gradle wrapper scripts — use these, not a system `gradle`)
├── local.properties              (machine-specific — see 2.3, not committed to git)
└── .gitignore
```

If `app/`, `build.gradle.kts`, `settings.gradle.kts`, or `gradlew` are
missing, something is wrong with the clone/checkout — stop and
investigate before continuing.

### 2.3 `local.properties`

This file is **machine-specific and not tracked in git** (it's in
`.gitignore`). It must exist at the project root and contain exactly one
line pointing at the local Android SDK install:

```
sdk.dir=C\:\\Users\\<your-username>\\AppData\\Local\\Android\\Sdk
```
(On macOS/Linux the path looks like `sdk.dir=/Users/<you>/Library/Android/sdk`
or `sdk.dir=/home/<you>/Android/Sdk`, with forward slashes, no escaping
needed.)

**If this file does not exist:** opening the project in Android Studio for
the first time will auto-generate it correctly — just let Android Studio
finish its initial Gradle sync. If building from the command line before
ever opening Android Studio, create the file manually with the correct SDK
path for that machine.

### 2.4 Opening in Android Studio

1. Android Studio → **Open** → select the project root folder
   (`bt-remote`, the one containing `settings.gradle.kts`).
2. Wait for the initial **Gradle sync** to finish (progress bar at the
   bottom of the window). This can take several minutes on first open —
   it downloads the Gradle distribution (version 8.13, via the wrapper),
   Android Gradle Plugin 8.13.0, Kotlin 1.9.24, and all Compose/AndroidX
   dependencies listed in `gradle/libs.versions.toml`.
3. **Expected success:** the bottom status bar shows "Gradle sync finished"
   (or similar) with no red error banner at the top of the editor.

**→ Wait for the user to confirm sync finished (or paste the error) before
proceeding to Section 3.**

---

## 3. BUILD COMMANDS

These use the Gradle wrapper (`gradlew`), so no separate Gradle install is
needed — it downloads/uses exactly Gradle 8.13 automatically.

All commands below are run from the project root
(`D:\bt-remote` in this environment).

### 3.1 Build a debug APK

**Windows (PowerShell or cmd):**
```
.\gradlew.bat assembleDebug
```
**macOS/Linux:**
```
./gradlew assembleDebug
```

This can take a few minutes on the very first run (downloads
dependencies); subsequent runs are much faster (incremental).

**Success looks like**, ending with:
```
BUILD SUCCESSFUL in <N>s
<N> actionable tasks: <N> executed, <N> up-to-date
```
Deprecation warnings (lines starting with `w:` about `ImageVector`s being
deprecated, e.g. "Use the AutoMirrored version at
Icons.AutoMirrored.Filled.X") are **pre-existing, cosmetic, and expected**
— they are not errors and do not affect the build.

**Common failure signatures and what they mean:**
| Output contains | Meaning | Fix |
|---|---|---|
| `FAILURE: Build failed with an exception` + `* What went wrong:` + `e: ... .kt: ... error:` | Real Kotlin compile error | Read the file:line reference, fix the code |
| `SDK location not found` | `local.properties` missing/wrong | Recheck Section 2.3 |
| `Gradle build daemon disappeared unexpectedly` + a `hs_err_pid*.log` file appears in the project root | The Gradle **daemon** JVM crashed (commonly an out-of-memory in the daemon process itself, not a code error) — an environment/resource issue, not a build error | Delete the stray `hs_err_pid*.log` / `replay_pid*.log` files it leaves behind, then re-run the same command with `--no-daemon` appended (e.g. `./gradlew --no-daemon assembleDebug`) |
| `Unable to strip the following libraries, packaging them as they are: libdatastore_shared_counter.so.` | Harmless informational message from the native-library-stripping step | Ignore — not an error |

### 3.2 Where the APK lands

After a successful `assembleDebug`, the APK is at:
```
app/build/outputs/apk/debug/app-debug.apk
```
(i.e. `D:\bt-remote\app\build\outputs\apk\debug\app-debug.apk` in
this environment).

**→ Wait for the user to confirm `BUILD SUCCESSFUL` (or paste the failure)
before proceeding to Section 4.**

---

## 4. INSTALL COMMANDS

### 4.1 Enable Developer Options + USB debugging on the phone (one-time)

1. Phone → **Settings → About phone**.
2. Find **Build number**, tap it **7 times** in a row (a "You are now a
   developer" toast confirms it). Location varies slightly by
   manufacturer (sometimes under "About phone → Software information").
3. Go back to **Settings → System → Developer options** (or just
   **Settings → Developer options**, depending on manufacturer).
4. Enable **USB debugging**.

### 4.2 Connect the phone via USB

1. Plug the phone into the PC with a **data-capable** USB cable (some
   cables are charge-only — if the phone never shows up in the next step,
   try a different cable first).
2. Pull down the phone's USB notification and make sure the USB mode is
   set to **File Transfer / MTP** (not "Charging only" / "No data
   transfer").
3. A dialog should appear on the phone: **"Allow USB debugging?"** with an
   RSA key fingerprint. Tap **Allow** (checking "Always allow from this
   computer" avoids repeating this every time).

### 4.3 Verify adb sees the device

**Command:**
```
adb devices -l
```

**Success looks like:**
```
List of devices attached
<serial-number>       device product:<x> model:<y> device:<z> transport_id:<n>
```
The key thing to check is the second column says **`device`** — not
absent, and not `unauthorized`.

**If the list is empty:** see Section 6.1 (Troubleshooting).
**If it says `unauthorized`:** the phone's "Allow USB debugging?" dialog
hasn't been accepted yet (or the request expired) — check the phone
screen for the dialog and tap Allow, then re-run this command.

**→ Wait for the user's actual `adb devices -l` output before proceeding.
Do not proceed to install until the device shows as `device`.**

### 4.4 Install the APK

Two equivalent options:

**Option A — via adb directly (works with just the built APK file,
no need to reopen the project):**
```
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
(`-r` reinstalls over an existing install, keeping app data — omit it for
a completely fresh install, or add `-r` back to update-in-place.)

**Option B — via Gradle (builds and installs on the connected device
in one step):**
```
.\gradlew.bat installDebug
```
(macOS/Linux: `./gradlew installDebug`)

**Success looks like:**
```
Success
```
(Option A) or `BUILD SUCCESSFUL` (Option B).

**Common failure:** `adb: no devices/emulators found` → re-check Section
4.3 first. `INSTALL_FAILED_UPDATE_INCOMPATIBLE` → the phone already has a
build signed differently (rare unless mixing debug/release builds) —
uninstall the existing app first (`adb uninstall com.btpcremote`), then
retry.

**→ Wait for the user's actual install output before proceeding to
Section 5.**

---

## 5. PAIRING THE PHONE WITH A PC AS A BLUETOOTH HID DEVICE

This app makes the phone act as the Bluetooth **peripheral** (like a
keyboard/mouse), so pairing is initiated the same way you'd pair any
Bluetooth keyboard.

1. Open the app on the phone. Make sure Bluetooth is turned on
   (Settings → Bluetooth). If the app's status chip says "Remote off",
   tap it to turn the remote back on.
2. Tap the status chip at the top right (or Settings → Devices) to open
   the **Devices** screen, then tap **"Make phone discoverable"** under
   "Pair a new PC". This makes the phone briefly **discoverable** so a PC
   can find it during a scan.
3. On the target **Windows PC**: **Settings → Bluetooth & devices → Add
   device → Bluetooth**.
4. Windows scans for nearby devices. The phone should appear in the list
   by its device name (e.g. its model name — the exact label depends on
   the phone's Bluetooth device name setting).
5. Tap/click the phone's entry in the list. Windows will show a **PIN /
   passkey confirmation** — the same number should appear on **both** the
   PC screen and the phone screen.
6. **Confirm the PIN on both devices** (usually a "Yes"/"Match" button on
   each). This step is what actually completes Bluetooth **bonding** — it
   is easy to accidentally dismiss or miss this prompt, especially on the
   phone side, which is the single most common cause of pairing silently
   failing (see Section 6.2).
7. Once confirmed, Windows should show the device as **"Connected"** (or
   "Paired") in the Bluetooth device list, and the app should update its
   top-bar / status indicator to reflect a connected state.

**→ At this point, ask the user to confirm the app shows "Connected" (or
paste what it actually shows) before considering pairing complete.**

---

## 6. TROUBLESHOOTING

These are the most common real issues encountered, written generically so
they apply beyond this specific project's history.

### 6.1 USB dropping / `adb devices -l` shows nothing (or the device disappears mid-session)

This is usually a USB **connection-layer** issue, not a build or code
problem. Work through these in order, re-running `adb devices -l` after
each:

1. **Check the phone screen** for an "Allow USB debugging?" dialog that's
   waiting for a tap — this is the single most common cause. Any USB
   reconnect, PC reboot, or adb server restart can re-trigger this
   prompt, and if it's missed the device silently drops off the list
   with no error printed on the PC side.
2. **Check the USB mode** on the phone's pulled-down USB notification —
   it must be **File Transfer/MTP**, not "Charging only". Some phones
   silently reset this back to charging-only after a reconnect.
3. **Try a different USB cable and/or port.** Many cables are
   charge-only and simply don't carry a data line at all — this looks
   identical to a permissions problem but isn't fixable in software.
4. **Restart the adb server:**
   ```
   adb kill-server
   adb start-server
   adb devices -l
   ```
   Occasionally the daemon itself gets into a bad state (e.g. reports
   "device unauthorized" with `$ADB_VENDOR_KEYS` warnings, or fails to
   start at all on the first attempt) — a kill/start cycle usually clears
   it. If `start-server` fails once, simply retrying it once more often
   succeeds (a transient port-binding race).
5. If the device still doesn't appear at all (not even `unauthorized`),
   physically unplug and replug the cable.

### 6.2 Windows shows "Connected" but the HID connection isn't actually working (bond never completed)

This is a genuinely confusing failure mode because **Windows' Bluetooth
UI can say "Connected" even when the underlying pairing/bonding never
actually finished** — it reflects a stale or partial OS-level state, not
the real link status. Symptoms: the app never leaves a
"Connecting…"/"Waiting for PC" state, or keystrokes/mouse movement never
arrive on the PC, despite Windows' Bluetooth settings page saying
"Connected".

**Root cause pattern seen repeatedly:** the PIN/passkey confirmation step
(Section 5, step 6) was missed, dismissed, or timed out on one side (often
the phone side) — so the pairing attempt reverted from "bonding" back to
"not bonded" internally, even though Windows' device list already showed
an optimistic "Connected"/"Paired" label.

**Fix — redo pairing from scratch, deliberately, watching both screens:**
1. On the Windows PC: **Settings → Bluetooth & devices**, find the
   phone's entry, click it, and **Remove device**.
2. On the phone: forget/unpair the PC in the phone's Bluetooth settings
   too, if it's listed there.
3. Repeat Section 5 from step 2 ("Pair New Device") end to end, and this
   time **explicitly watch for and confirm the PIN prompt on both
   screens** — don't assume it auto-confirms.
4. Confirm success by checking the app's own connection indicator (not
   just Windows' Bluetooth settings page), since that's the one place
   that reflects the real HID link state rather than the OS's
   possibly-stale summary.

### 6.3 App won't stay connected / keeps reconnecting after being closed and reopened, or after a rebuild

If the app was reinstalled (or its `applicationId`/package name changed
between builds), Android treats it as an entirely new app — all of its
own saved settings (last-connected device, custom shortcuts, etc.) reset
to defaults, **but the underlying OS-level Bluetooth bond/pairing is
untouched**, since bonding lives in the phone's Bluetooth stack, not in
the app's own data. Re-pairing from scratch is usually not needed after a
plain reinstall of the *same* package — only reconfiguring the app's own
in-app settings again. If reconnection still doesn't happen automatically,
try manually reconnecting to the paired device from the app's Devices
screen once — after that, auto-reconnect on future launches should resume
working on its own.

---

## End of guide

If a step's actual output doesn't match what's described above and none
of Section 6 covers it, capture the **exact** command run and its
**exact** output/error text before trying anything else — vague
descriptions like "it didn't work" are much harder to diagnose than the
literal terminal output.
