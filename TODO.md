# TODO: UX overhaul plan

Agreed 2026-12-07 after a full feature/UX review of every screen on the
test phone (Samsung S24 Ultra, Android 16, connected to a Windows PC).
Work through the rounds in order. Before each round: read the relevant
code, plan, then implement. Test on the phone with logcat evidence and
report results before committing.

---

## Round order

1. **First-run and connection overhaul.** Also covers onboarding,
   permission and notification hints, the battery-optimization prompt, the
   "phone not supported" message and the Android 9–11 permission check.
2. **PC keyboard layout** setting for Send Text and Keyboard.
3. **Rename "Keep mouse active"** to "Show mini touchpad", keep it only on
   the tabs where it makes sense, and move the Jiggler to System.
4. **Touchpad gestures:** two-finger scroll, two-finger tap for right-click,
   tap-and-drag.
5. **Per-tab polish:**
   - Keyboard: modifier and F-key row.
   - Present: big Prev/Next, Start slideshow, black/white screen.
   - Media: big Volume buttons.
6. **Fewer tabs:**
   - Merge Media, Present and System into one Controls tab.
   - Move Settings to a gear icon.
   - Remove duplicated copy/paste/undo buttons.
   - Seed Shortcuts with useful defaults.
7. **Accessibility round.**
8. **Release prep.**

Rounds 3–6 are the remaining review items. Rounds 1, 2, 7 and 8 were set
explicitly; 3–6 keep the review's suggested order. Rounds 1–6 are done
(see CHANGELOG.md). Round 5 ran as steps 5a Keyboard,
5b Send Text, 5c Media, 5d Present, 5e System, one commit each, with all
optional items in (agreed 2026-12-08). The old "UI fixes a/c/d" have no record
beyond round C (done); treat them as covered by Round 5.

---

## Round 1: First-run and connection overhaul

Steps 1a (connection states, Disconnect, backup restore), 1b (Devices
screen, tappable chip, empty state, "Remote enabled" moved) and 1c
(pairing wizard) are done; see CHANGELOG.md. 1d (onboarding, hints) and
the unpair-detection fix are built and tested on the phone, and the
emulator check is done (Android 9, 11, 17). Round 1 is complete.

- ~~**New (found in 1c): unpair detection doesn't work on Android 16 /
  Samsung.**~~ Done (1d round): the bond state is checked when the link
  drops and before every reconnect try, and on every app resume. `BluetoothHidManager.handleBondStateChanged` relies on
  ACTION_BOND_STATE_CHANGED, which this phone never delivers to the app.
  So a PC unpaired outside the app isn't noticed until the next app start
  (1a's startup cleanup) or until 5 reconnect tries fail. Fix idea: check
  `device.bondState` before each reconnect try and stop if it's
  BOND_NONE.

- ~~**Empty state.**~~ Done (1b). When nothing is paired or connected, the app shows a
  "Connect to a computer" screen instead of a bare touchpad reading
  "Waiting for PC".
- ~~**Onboarding.**~~ Done (1d). About three short screens before the connection wizard:
  - what the app does ("your phone becomes a Bluetooth keyboard and mouse;
    nothing to install on the PC");
  - which permissions it needs and why;
  - then hand off to pairing.
- ~~**Devices screen**~~ Done (1b), separate from Settings, opened from the status chip:
  - Paired PCs, with Connect, **Disconnect** and **Forget**.
  - "Pair new PC".
  - Filter the list to computers (by Bluetooth device class). Headphones
    and speakers currently show up with a Connect button that can never
    work. Put everything else behind "Show all devices".
- ~~**Tappable status chip:**~~ Done (1b).
  - "Waiting for PC" opens Devices.
  - "Bluetooth is turned off" offers to turn Bluetooth on.
- ~~**Pairing wizard:**~~ Done (1c).
  - Make the phone discoverable, with a 2-minute countdown.
  - Show what the Windows "Add a device" dialog looks like.
  - Stress that the PC lists the phone's own Bluetooth name, not
    "BT PC Remote".
  - Remind the user to confirm the PIN on both screens.
  - Detect success and move on automatically.
- ~~**"Remote enabled"** moves to an Advanced section, with a plainer label.~~ Done (1b).
- ~~**"Phone not supported" message.**~~ Done (1a); seen on an API 37 emulator with the HID Device service switched off. Some phones have no Bluetooth HID
  Device profile, so `getProfileProxy` fails. Say plainly: "This phone
  doesn't support acting as a Bluetooth keyboard."
- **Permission and notification hints:**
  - ~~Android 13+: if notifications are denied, show a one-line hint.~~ Done (1d). Without
    them the user loses the status and the Pause/Stop controls.
  - ~~Android 9–11 (API 28–30): review the permission code paths~~ Done:
    emulator check passed on API 28 and 30 (see CHANGELOG).
    (location + BLUETOOTH/BLUETOOTH_ADMIN rather than BLUETOOTH_CONNECT).
    These have never been tested; so far only Android 16 has.
- ~~**Battery-optimization prompt.**~~ Done (1d): a card after connecting, and a row in Devices → Advanced. An optional prompt to exempt the app,
  with a vendor guide link. Samsung, Xiaomi and OnePlus kill foreground
  services, which leads to "disconnects overnight" reviews.
- ~~**Help entry for the Samsung stuck-service error (bug 5).**~~ Done (1b):
  tapping the "Bluetooth stuck" chip explains why restarting the phone fixes it.
- ~~**Backup restore.**~~ Done (1a). `allowBackup="true"` restores the last-connected
  device onto a new phone where it isn't paired. The first auto-connect
  must fail gracefully.

## Round 2: PC keyboard layout

Plan agreed 2026-12-07: layouts US, UK, German, French, Spanish, Italian,
US-International; composed accents included; temporary Windows layouts
allowed for testing (remove afterwards). 2a (tables, AltGr, dead keys)
and 2b (setting; Send Text, Keyboard tab and shortcuts use it) done.
2c (every character checked on real Windows layouts) done 2026-12-08;
Round 2 is complete. To re-check after changing a table: add a
debug-only broadcast hook to type exact text (adb `input text` can't
send non-ASCII), dump each layout's typeable characters, add the
Windows layouts, run, compare, then remove the hook and the layouts.
- Not checked: macOS and Linux layouts (only Windows was tested); the
  layout row on the wizard's last step (needs a fresh pairing).
- Later: the power menu's U/R/I letters depend on the Windows display
  language, not the layout (e.g. German Windows uses other letters).

- Add a setting for the PC's keyboard layout (US, UK, DE, FR, …). Send Text
  and Keyboard currently assume US, so @ " # £ and similar come out wrong
  on other layouts. That silently corrupts what Send Text types.

## Round 3: "Keep mouse active" and the Jiggler

Done 2026-12-08 (see CHANGELOG.md).

- **"Keep mouse active"** sounds like the Jiggler but actually opens a mini
  touchpad. Rename it to "Show mini touchpad", or replace it with a
  floating mouse button. Show it only on Keyboard and Send Text. It's
  currently on every tab, including Touchpad, Media and System.
- **Jiggler.** Move it from the top of Touchpad to System (or Controls),
  together with the "Jiggler interval" setting, which currently sits under
  Settings → Touchpad & mouse.

## Round 4: Touchpad gestures

Done 2026-12-08 (see CHANGELOG.md). Middle-click and horizontal scroll
were not built.

- Two-finger scroll on the pad.
- Two-finger tap for right-click.
- Tap-and-drag to drag or select. Currently there is no way to drag with
  the mouse.
- Optional: middle-click and horizontal scroll.
- Center the hint text on the pad, or fade it out after first use.

## Round 5: Per-tab polish

- ~~**Keyboard:**~~ Done in step 5a (see CHANGELOG.md).
  - Sticky Ctrl/Alt/Win/Shift modifier row.
  - F1–F12.
  - Win key on its own.
  - A placeholder for "Live keyboard" that explains keys go straight to
    the PC.
  - Undo/Redo keys look disabled (grey); restyle them.
- ~~**Send Text:**~~ Done in step 5b (see CHANGELOG.md).
  - Remove the editing-icon row. It is ambiguous: the same icons send keys
    to the PC on other tabs. Keep Paste-from-clipboard and Clear.
  - Replace the "Speed: default" switch with a speed chip and picker.
  - Before sending, show a preview: character count, estimated time and how
    many characters can't be typed.
  - Optional "Send in 3 s" countdown, so the user can focus the PC window.
  - Move the Send Text options from Settings into an options sheet on the
    tab.
- ~~**Media:**~~ Done in step 5c (see CHANGELOG.md).
  - Big Vol−/Vol+ with hold-to-repeat.
  - Optionally, the phone's volume keys control the PC on this tab.
  - Shrink or remove the disc art.
  - Add Stop, seek ±10 s and fullscreen (F).
- ~~**Present:**~~ Done in step 5d (see CHANGELOG.md).
  - Huge Prev/Next buttons, and the phone's volume keys as prev/next.
  - Start slideshow (F5 / Shift+F5).
  - Black screen (B) and white screen (W).
  - Laser pointer (hold to show; Ctrl+L in PowerPoint).
  - Elapsed timer.
  - Keep the phone screen on while this tab is open.
  - Remove Win+D, Alt+Tab and the unclear "Pause/Resume".
  - Rename "Pointer surface" to "Move mouse pointer".
- ~~**System:**~~ Done in step 5e (see CHANGELOG.md). Round 5 is complete.
  - Shorten the warning paragraph to "Windows only" plus an ⓘ for
    details (done 2026-12-07).
  - Restart and Shutdown are both dangerous; give them the same style and
    tell them apart by icon and text.
  - Add Hibernate, Switch user, File Explorer (Win+E), Settings (Win+I),
    Run (Win+R) and Show desktop.
  - Don't fake brightness control (none was added).

## Round 6: Fewer tabs, less duplication

Done 2026-12-13 (steps 6a-6d). Plan approved 2026-12-13, one commit per step: 6a tabs, 6b one home for
editing keys, 6c Shortcuts, 6d new settings. Decisions: tab row stays at
the top; the "Menu" navigation style stays; Touchpad's quick keys keep
Copy and Paste; the new starter shortcuts replace an install's list only
if it's still exactly the old default list; all three new settings now.

- ~~The 8 tabs overflow; only about 3.5 labels are visible at first. Merge
  Media, Present and System into one **Controls** tab.~~ Done in step 6a.
- ~~Settings becomes a gear icon in the top bar.~~ Done in step 6a.
- ~~Cut/Copy/Paste and Undo/Redo appear on Keyboard, Shortcuts and the
  quick-keys row. Pick one home for each: Keyboard; Touchpad's row keeps
  only Copy and Paste.~~ Done in step 6b (Shortcuts' starters in 6c).
- **Shortcuts** (step 6c):
  - ~~Replace the duplicate defaults (Copy, Paste, Cut, Undo, Select All,
    plus Lock screen and Show desktop, now on Controls → System) with
    Task View (Win+Tab), Alt+Tab, Alt+F4, Ctrl+T, Ctrl+Shift+T, Win+. and
    virtual desktop left/right. (Win+Shift+S is left out: it's System's
    Screenshot button.)~~ Done in step 6c.
  - ~~Show shortcuts as a 2–3 column grid.~~ Done in 6c (2 columns, 1 at
    1.5x font and up).
  - ~~Edit via long-press or a pencil icon, with an always-visible "+"
    button.~~ Done in 6c (long-press; floating Add button).
  - Tapping the words "Edit mode" doesn't flip its switch (only the switch
    does). Small; fold into Round 7.
  - Later: multi-step macros, drag to reorder, export/import, and Mac
    presets (Cmd instead of Win).
- ~~**Other settings to add** (step 6d): keep screen on (Never / While
  connected), haptic feedback on presses, theme override (System / Light /
  Dark).~~ Done in step 6d. (Natural vs reversed scrolling was done in
  Round 4.)

## Round 7: Accessibility

Plan approved 2026-12-13, one commit per step: 7a screen-reader labels,
7b TalkBack and the touchpad, 7c contrast, 7d largest font size.
Decisions: build the "Move pointer" mode (arrow buttons that step the
cursor, repeat while held), on automatically when TalkBack is on plus a
Settings switch; no Accessibility Scanner install, contrast is measured
from screenshots (light/dark, dynamic colours on/off).

- ~~**7a scope:** ⌫ reads "Backspace"; scroll strip is one node with Scroll
  up/down actions; mini touchpad strip gets a label and a Click action;
  shortcut tiles announce "Send <keys>"; the whole "Edit mode" row flips
  the switch; connection chip and Send Text progress announce changes
  (live region); section titles are headings; review all
  `contentDescription = null` icons.~~ Done in step 7a (TalkBack speech
  itself not yet heard; see CHANGELOG).
- ~~**7b scope:** the pad gets a label and Left/Right/Double click actions;
  Move pointer mode as above.~~ Done in step 7b (TalkBack speech not yet
  heard; see CHANGELOG).
- ~~**7c scope:** grey Undo/Redo, light-blue-on-light-blue buttons, the dark
  theme's error colour on Android 9–11 (#B00020 on dark, about 2.6:1).~~ Done in step 7c (see CHANGELOG).

- **Screen-reader labels.** There are 8 places with
  `contentDescription = null` (AppScreen, Shortcuts, System, Settings,
  Send Text, Media). Audit every icon-only control: the editing row, ⌫,
  the arrow pad and the media buttons.
- **TalkBack and the touchpad.** TalkBack makes the drag pad unusable by
  design. At minimum, give the Left/Right Click buttons clear labels.
  Optionally add an arrow-key "move pointer" mode.
- ~~**Color-only meaning.**~~ Restart vs Shutdown differed only by red vs
  pink; since step 5e all session and power buttons share one style and
  differ by icon and text. The status chip already has text, so it is OK.
- ~~**Contrast.** Run Accessibility Scanner on the grey Undo/Redo keys and
  the light-blue-on-light-blue buttons (target 4.5:1).~~ Done in step 7c.
- ~~**Largest font size.** Every button at least 48 dp, labels wrap instead
  of clipping. Fixes the deferred "Overwrite" mid-word break and the
  "Right Click" truncation.~~ Done in step 7d (see CHANGELOG). Round 7
  is finished apart from hearing TalkBack speak (7a/7b).

## Round 8: Release prep

Plan approved 2026-12-13, one commit per step:
- ~~**8a** release build works: build the R8-shrunk release, sign it with
  the debug key for testing only, install it and go through every tab;
  fix shrink rules if anything breaks.~~ Done in step 8a: nothing broke,
  no rule changes needed (see CHANGELOG).
- ~~**8b** About screen (version, privacy policy link, "no data collected").~~
  Done in step 8b (see CHANGELOG).
- ~~**8c** in-app Help (the four FAQ items below, plus System controls being
  Windows-only), reached from Settings and the error dialogs.~~ Done in
  step 8c (see CHANGELOG).
- ~~**8d** splash screen, themed (monochrome) icon, icon check at small sizes.~~
  Done in step 8d (see CHANGELOG).
- ~~**8e** edge to edge: landscape and camera cutout on every tab.~~ Done in
  step 8e (see CHANGELOG).
- ~~**8f** store pack in `store/`: title, short and full description, Data
  Safety answers, screenshot list; version 1.0.0.~~ Done in step 8f (see
  CHANGELOG). Still the user's: take the screenshots (connected, see
  `store/screenshots.md`).
- **8g** final power-button check, deferred: no Play Console account yet,
  and a new personal account needs a 14-day closed test with 12+ testers
  before production. Do 8g after that, just before going to production.

Decisions:
- Play Store title **"BT PC Remote: Keyboard & Mouse"** (30 chars); the
  app name stays "BT PC Remote".
- The **privacy policy lives in a public GitHub Gist, not the repo** (the
  bt-pc-remote repo is going private). Source text:
  `D:\bt-remote-privacy\PRIVACY.md`, outside the repo; its contact line is
  still the placeholder `CONTACT_EMAIL_HERE`, which the user fills in
  before publishing. Link the Gist page URL (not the Raw link) in the app
  and in Play Console. Published 2026-12-13 (account RajeshCoding20):
  https://gist.github.com/RajeshCoding20/047962c92d0417e8b2d9a032633ad172
  (`PRIVACY_POLICY_URL` in AboutScreen.kt). Edit it on the website or with
  `gh gist edit`; the address stays the same. Still to do before release:
  replace CONTACT_EMAIL_HERE in both the Gist and the local file.
- The user creates the release keystore and `keystore.properties`
  themselves; passwords never go through Claude. Use Play App Signing
  (the user's key is only the upload key).

- **Privacy policy.** Required for Bluetooth permissions. Add an About
  screen with version and privacy policy link.
- **Data Safety form:** "no data collected". Also a strength to state in
  the listing.
- **Splash screen.** Themed via core-splashscreen; none is defined today.
- **Icon and name:**
  - Check the icon at small sizes and as a themed (monochrome) icon on
    Android 13+.
  - Consider a more distinctive name plus a subtitle ("Bluetooth keyboard &
    mouse"), since "BT PC Remote" is generic in Play search.
- **In-app Help/FAQ:**
  - PC doesn't see my phone.
  - Connected but nothing types.
  - Wrong characters.
  - Samsung keyboard service stuck.
- **Listing text.** State clearly that System controls are Windows-only;
  the other tabs work on macOS and Linux.
- **Android 15+ edge-to-edge.** Check landscape and the camera cutout.
- **Final verification pass, right before the Play Store release** (the
  user decided 2026-12-12: not before). Check that Lock, Sleep, Sign out,
  Switch user, Hibernate, Shut down and Restart actually fire on the PC;
  they log the user out or turn the PC off, so only with the user's OK at
  the time. Include the 5e review fixes, which are built but not yet seen
  working:
  - Hibernate's two Escs close the Win+X menu when H matches nothing
    (with hibernation off, as on the test PC, this is a safe check).
  - The System buttons are disabled while a sequence is sending.
  - Hibernate with hibernation on and shown in the power menu.
  Already checked in 5e: Ctrl+Alt+Del opens with Lock selected and Down
  moves to Switch user (Enter not sent); every confirm dialog's Cancel
  sends nothing.
- **Crash visibility.** Use Play Console vitals; no crash-reporting SDK.
