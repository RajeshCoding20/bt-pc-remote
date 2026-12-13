# Changelog

What changed in each round of work, newest first. Upcoming work is
tracked in [TODO.md](TODO.md).

---

## 2026-12-13: Round 8, step 8f: store pack, version 1.0.0

- **Version 1.0.0** (versionCode stays 1: nothing has been uploaded yet).
  About shows "Version 1.0.0".
- **`store/listing.md`**: Play title "BT PC Remote: Keyboard & Mouse"
  (30/30), short description (72/80), full description (1,927/4,000) by
  tab, saying System controls are Windows-only and the rest works on Mac
  and Linux too; "No data collected"; category Tools; privacy policy link.
- **`store/play-console-answers.md`**: Data safety (collects and shares
  nothing, and why), ads (none), app access (no login, with a note for
  reviewers), content rating, target audience (18+), the foreground
  service declaration text (connected device) and a permissions table.
- **`store/screenshots.md`**: which 8 screenshots to take and how
  (connected, dark theme, no personal details).
- **`store/icon-512.png`** and **`store/feature-graphic.png`** (1024x500,
  a simple draft) from the 1024 px `app Logo.jpg`.
- **Sparkle removed** from the logo everywhere it's used: the app icon
  (launcher, themed and older-Android images), the splash (same image)
  and the store icon. It looked like Google Gemini's watermark for
  generated images. `app Logo.jpg` is left as the untouched original.

## 2026-12-13: Round 8, step 8e: landscape and camera cutout

Landscape on a phone (screen under 480 dp tall) used to leave the tabs
almost no room: the title bar, banner and tab row took most of the height,
and the Touchpad tab showed no pad at all. Portrait is unchanged.

- **Tabs down the left side** in landscape (a navigation rail) instead of
  across the top. Hidden, like the tab row, while typing on Send Text.
- **Touchpad**: the pad gets the full height, with Left/Right Click (and
  the arrow buttons, when on) in a column beside it.
- **Shortcuts**: Add moves into the heading row next to Edit mode, so the
  floating button doesn't sit over the few tiles that fit.
- **Camera hole**: everything stays clear of it when it's at the side.
- Checked on the phone, both ways round: every tab and Controls mode;
  Media and Keyboard scroll to the rest; Add opens its dialog and is a
  separate control from the Edit mode switch; Send Text with the keyboard
  up; the content ends before the camera hole; Settings, Devices and Help
  already worked. Portrait Touchpad and Shortcuts look as before. 63 unit
  tests pass. Not checked: landscape with Menu navigation or large fonts.

## 2026-12-13: Round 8, step 8d: splash screen and icons

- **Splash screen** (Android 12+): the logo on its own navy tile, on the
  same background colour the app then draws (light or dark), instead of
  the logo on a plain grey that didn't match the app.
- **No blank frames at launch**: the splash now stays up until settings are
  read (at most 1 second), then the app appears directly. Before, a
  blank grey screen showed for a moment in between.
- **Themed icon** (Android 13+): a one-colour version of the logo, used
  when the phone's launcher tints app icons to match the wallpaper.
- **Status bar icon**: its own icon, the logo filling the space without
  the small sparkle (which showed as a stray dot). Before, it used the
  full launcher image, so the logo came out tiny.
- **Bigger logo in the app icon**: the Bluetooth sign and arrow are 25%
  larger (about 70% of the visible icon instead of 56%), still well
  inside the area no launcher crops (102 px of 132 px from the centre at
  the largest size). The small sparkle stays where it was, since it
  already sits at the edge.
- Checked on the phone: launch recorded frame by frame in dark and light
  mode; status bar icon in a screenshot; the new icon in the app list and
  on the splash; launcher and themed icons previewed down to 48 px.
  Android 9 to 11 keep the plain launch window (no phone here to test
  a change). 63 unit tests pass; release build OK.

## 2026-12-13: Round 8, step 8c: Help screen

- **Help screen** with five short answers: the PC doesn't see the phone,
  connected but nothing types, wrong characters (keyboard layout), the
  Samsung "keyboard service is stuck" problem, and which computers work
  (System controls and Windows shortcuts are Windows-only; the rest is a
  standard Bluetooth keyboard and mouse).
- Buttons straight to the fix: Pair a new PC, Open Devices, and Keyboard
  layout (opens Settings at the top, where the layout row is).
- Reached from a new "Help" row in Settings (section now "Help & about")
  and a "More help" button in the connection problem dialog.
- Checked on the phone: all sections show; each button opens the right
  screen and Back returns; fits at 2.0x font, no target under 48 dp.
  Not seen on the phone: the dialog's "More help" button (the dialog only
  appears for a stuck service, an unsupported phone or no Bluetooth).
  The Mac and Linux statement follows the plan; Mac and Linux are still
  untested (see HANDOFF).

## 2026-12-13: Round 8, step 8b: About screen and privacy policy

- **Privacy policy published** as a public GitHub Gist (not in the
  source repo, which is going private):
  https://gist.github.com/RajeshCoding20/047962c92d0417e8b2d9a032633ad172
  It says the app has no internet access and collects nothing, lists what
  stays on the phone (and that Android's own backup may copy settings),
  the clipboard (read only on Paste) and each permission. Its contact line
  is still a placeholder to fill in before release.
- **About screen**, from a new "About" row at the bottom of Settings: app
  name, version (read from the installed app), one line on what it does,
  "No data collected", and a Privacy policy row that opens the Gist in the
  browser (a message with the address if there's no browser).
- Checked on the phone: the version shows 0.1.0; the row opens the Gist
  (Firefox, never signed in to GitHub, shows the policy directly; the
  phone's Chrome showed a GitHub sign-in page instead, apparently from
  old GitHub login data there; fetched from the PC without signing in,
  the page returns the policy); Back returns to Settings; fits at 2.0x
  font.

## 2026-12-13: Round 8 plan; step 8a: release build checked

- **Round 8 plan** recorded in TODO.md: 8a release build, 8b About,
  8c Help, 8d splash and icon, 8e edge to edge, 8f store pack; 8g (the
  power-button check) waits until there's a Play Console account and the
  closed test has run. Store title "BT PC Remote: Keyboard & Mouse". The
  privacy policy lives in a public GitHub Gist, not the repo (which is
  going private).
- **Release build with R8 shrinking** built (2.8 MB, no errors), signed
  with the debug key for testing only, installed on the phone over the
  debug build (settings and pairing kept).
- Opened every tab, all three Controls sections, Settings and Devices: no
  crash, one process throughout. Saved shortcuts, the paired PC's name and
  the keyboard layout loaded.
- Real input from the release build: a drag on the touchpad moved the
  PC's pointer (278,634 → 374,634, then back left and down); Send Text
  typed "btpcr8a" into a test window on the PC and the Keyboard tab's
  Enter submitted it, received exactly.
- No shrink-rule or code changes were needed. The app has no reflection
  or JSON libraries; shortcuts are saved as plain text.
- Not checked on the release build: the System actions (deferred to 8g),
  Media keys, the pairing wizard.
- During testing the phone's Bluetooth (off overnight) was turned on and
  hit the Samsung "keyboard service stuck" state; a phone restart cleared
  it. Afterwards: debug build reinstalled, Bluetooth off again.

## 2026-12-13: Round 7, step 7d: largest font size

Checked every tab, Controls section, Settings, Devices and the Send Text
options at font size 2.0 plus the largest Display size (density 540, a
320dp-wide screen), then again at normal size. From font size 1.3 up
(`ui/LargeFont.kt`, shared by all screens):

- **Top bar:** the "Connected" chip took half the bar and cut the title
  to "BT ..." (and "Settings" to "Set..."). At large font it shows a
  Bluetooth icon in the state's colour instead (different icon per
  state; TalkBack still reads the words; disconnected tabs also say it in
  their "Not connected" bar). The chip is now a real 48dp target at every
  size (it was about 44x40dp). The app name still ends "BT PC Re..." at
  2.0x with the largest Display size; screen titles fit.
- **Shortcuts:** the title split as "Short / cuts"; Edit mode now drops to
  its own line.
- **Controls:** "Pres..." / "Syst...": the segmented bar becomes three
  chips that wrap.
- **Media:** "Vol −" / "Vol +" lost their − and +; the label now wraps.
- **Present:** "Start slideshow" broke mid-word; the two start buttons
  and Black / White / End go one per line. The pad hint is centred.
- **Touchpad:** "Right Click" was cut to "Right"; the click buttons grow
  taller and wrap. The hint on the pad ran off the bottom; only its first
  line shows at large font.
- **Send Text options and Settings choices** (Erase mode, Keep screen on,
  Theme, Navigation style...): "Over / write" and "Erase to e..." are gone;
  each option is its own radio row at large font.
- **Keyboard:** on a 320dp-wide screen Home / End / Page / Undo / Redo
  shrank to about 39dp wide; they move under the arrow pad when there's
  no room beside it (any font size). F-key and quick-key chips grow
  taller instead of clipping.
- Measured: every fully visible button is at least 48 dp on all screens
  checked. Not checked: dialogs (shortcut editor, connection help), the
  pairing wizard, onboarding, landscape, Menu navigation style, TalkBack
  with large font.
- Phone restored to font size 1.0 and its normal Display size.

## 2026-12-13: Round 7, step 7c: contrast

- **Measured from screenshots** (no Accessibility Scanner): every labelled
  item on every tab, Controls section, Settings and Devices, in dark and
  light theme; a script compares each item's text/icon colour with what's
  behind it (text 4.5:1, icons 3:1).
- **Dark theme already passed** everywhere (351 items).
- **Light theme: Material You blue too light.** The test Samsung's palette
  gives primary #387AFF: 3.67:1 on the background, white on it 3.80:1
  (tab labels, section titles, text buttons, Left/Right Click, Next...,
  81 items). Now any accent role (primary, secondary, tertiary, error)
  under 4.5:1 against the background or its "on" colour is darkened (light
  theme) or lightened (dark theme) just enough, keeping its hue
  (`ui/theme/Contrast.kt`). On the test phone: #2F69DE, 4.72:1, white on
  it 4.89:1. Roles that pass are unchanged.
- The same check covers the built-in colours used on Android 9-11, so the
  dark theme's error red (#B00020, about 2.6:1) gets lightened.
- **Shortcut tiles:** the icon on orange and yellow swatches is black (white
  was 2.4:1 and 2.0:1); other colours keep white icons.
- **Pairing wizard sketch:** "← pick this" and its border use a fixed light
  blue (6.3:1 on the dark sketch); the light theme's primary was 2.3:1.
- Undo/Redo keys: 7.2:1 (fine since Round 5). The scroll strip's chevrons
  measured low only from edge pixels; their real colour is 6.6:1.
- **Tested on the phone:** light theme re-measured after the fix, all pass;
  dark spot-checked (61 items), unchanged; Emoji tile icon black on yellow;
  theme left on System. 63 unit tests pass (6 new). **Not checked:**
  dialogs, the Send Text options sheet, onboarding, the wizard on screen
  (by calculation only), other phones' palettes, Android 9-11 on an
  emulator (unit test only).

## 2026-12-13: Round 7, step 7b: TalkBack and the touchpad

- **Arrow buttons that move the pointer** (← ↑ ↓ → under the pad on the
  Touchpad tab). A tap moves the cursor like 10 dp of finger travel (scaled
  by Mouse speed); holding keeps it moving (every 30 ms after 0.4 s).
  Shown when **Settings → Mouse & Jiggler → "Arrow buttons to move the
  pointer"** is on (off by default), and always while TalkBack is on, since
  TalkBack takes the pad's drag gestures. Follows TalkBack being switched
  on or off live.
- **The pad is one TalkBack item, "Touchpad":** double-tap left-clicks;
  "Right-click on the PC" and "Double-click on the PC" are in TalkBack's
  Actions menu. The Left Click / Right Click buttons already had clear
  labels.
- Media's hold-to-repeat moved to a shared `ui/RepeatOnHold.kt`, used by
  the volume buttons and the arrow buttons (no change to Media).
- **Tested on the phone:** the switch shows/hides the buttons; a tap moved
  the PC cursor about 16-19 px, a 1.5 s hold about 670 px (read on the
  PC). With the switch off: buttons shown while Google TalkBack was on
  (screenshot), gone after it was turned off; a temporary log showed the
  app seeing TalkBack on/off right away. Build clean, unit tests pass.
  **Not verified:** what TalkBack speaks for the pad's actions and the
  arrow buttons.

## 2026-12-13: Round 7, step 7a: screen-reader labels

- **⌫ quick key** reads "Backspace" to TalkBack.
- **Scroll strip** is one TalkBack item with "Scroll up on the PC" and
  "Scroll down on the PC" in TalkBack's Actions menu (3 wheel notches
  each). Its two arrow labels, which did nothing, are gone.
- **Mini touchpad strip** has a label; double-tap with TalkBack on sends a
  left click.
- **Shortcut tiles** announce "send <keys> to the PC" (or "change <name>"
  in Edit mode).
- **"Edit mode"**: tapping the words flips the switch too (the whole row
  is one switch).
- **Announced changes:** the status chip, and Send Text's countdown (read
  once, not every second), "Paused", "Sent ..." and send errors.
- **Headings:** the top bar title, the Shortcuts title, Settings/Devices/
  Send Text options section titles and System's group names.
- The 23 `contentDescription = null` icons were reviewed: all sit next to
  their own text, so they stay. The pairing wizard's "← pick this" reads
  "pick this one".
- **Tested on the phone** (uiautomator, TalkBack off): "Backspace" label,
  the scroll strip as one node, the mini touchpad's label and click, the
  Edit mode words flip it on and off. Build clean, unit tests pass.
  **Not verified:** what TalkBack speaks (actions, headings,
  announcements). adb taps act as real presses with TalkBack on and its
  speech can't be read from the log; see HANDOFF.md.

## 2026-12-13: Round 6, step 6d: new settings

- **Settings → "Behavior & look"** (was "Appearance") now has:
  - **Vibrate on presses** (on by default). Off stops every vibration the
    app makes; it's one switch at the app's root, so every button and key
    follows it.
  - **Keep screen on: Never / While connected** (Never by default; a short
    link drop that's reconnecting still counts as connected). Present
    still keeps the screen on while it's open either way; the two don't
    turn each other off.
  - **Theme: System / Light / Dark** (System by default). Material You
    colors stay. The status-bar icons follow the app's theme, so they stay
    readable on a forced Light or Dark.
  - Navigation style (Tabs / Menu), as before.
- **No more white flash at launch in dark mode.** The launch window was
  always light (true before 6d too), so dark-mode users saw a white
  flash of about a quarter second. There's now a dark version of it, and
  on Android 12+ the app tells Android its theme choice, so a forced Light
  or Dark gets the right launch window too. The app also waits for the
  saved settings (a split second) before drawing, so it never draws the
  wrong theme first.
- **Tested on the phone:** the defaults show as above. Light, Dark and
  System each look right and survive a restart. Recorded cold launches
  (frame by frame): Dark, and System on a dark phone, stay dark with no
  white frame; Light, and System on a light phone, come up light.
  Vibration: Android's log showed one haptic request per tap with it on,
  none with it off (Touchpad's Esc and a Shortcuts tile), still off after
  a restart. Keep screen on, checked with Android's screen-hold report:
  While connected holds on Touchpad and Settings and after a restart,
  releases on Disconnect, holds again on reconnect; Never holds only on
  Present. Phone left on the defaults. 57 unit tests pass.

## 2026-12-13: Round 6, step 6c: Shortcuts

- **New starter shortcuts:** Task View (Win+Tab), Alt+Tab, Close window
  (Alt+F4), New tab (Ctrl+T), Reopen closed tab (Ctrl+Shift+T), Emoji
  (Win+.), Desktop left and Desktop right (Ctrl+Win+← / →). Copy, Paste,
  Cut, Undo and Select All are gone (they're on Keyboard), and so are
  Lock screen and Show desktop (Controls → System).
- **Existing installs:** the new list replaces the saved one only if it's
  still exactly the old starter list (same shortcuts, names, keys, icons,
  colors and order). Anything changed, added, removed or reordered keeps
  the user's own list. An empty list stays empty.
- **A grid of tiles**, 2 across (1 across at 1.5x font and up). Each tile
  shows its icon, name and keys ("Ctrl+Shift+T"). Tap sends; **long-press
  edits**. Edit mode adds ‹ › (move earlier/later) and a bin to each tile.
  On narrow screens (or a large Display size) Edit mode switches to one
  column, so those buttons aren't squeezed off the tile (code review find;
  checked at 360 dp wide).
- **"Add" is a floating button**, always on screen however long the list.
- The edit dialog's key list gains **F1–F12** (needed to show and save
  Alt+F4), and its Ctrl/Shift/Alt/Win row scrolls, so Win no longer gets
  squeezed to nothing at large font sizes.
- New icons for the starters: Task View, Close, New tab, Reopen (history),
  Emoji, and left/right chevrons.
- **Tested on the phone and PC:** the phone's untouched old list was
  swapped on first launch. Key logger got Ctrl+T, Ctrl+Shift+T, Alt+F4;
  Task View opened (foreground "Task View"), Emoji opened the emoji panel
  (screenshot), Desktop right/left moved to the next desktop and back.
  Long-press and Edit-mode taps open the editor and send nothing; ‹ › move
  a tile and back; Close window's editor shows Alt + F4. Screenshots at 1x
  and 2x. 57 unit tests pass (8 new ones on when the list is swapped).

## 2026-12-13: Round 6, step 6b: one home for the editing keys

- **Keyboard is the home** of Select all, Cut, Copy, Paste, Undo and Redo.
  Unchanged there.
- **Touchpad's quick-keys row** is now Esc, Tab, ⌫, Ctrl+C and Ctrl+V. It
  drops Ctrl+A, Undo and Redo, and keeps Copy and Paste because selecting
  by dragging and then copying is what the touchpad is used for. The row
  now fits on the screen without scrolling.
- (Send Text's edit row went in 5b; the Shortcuts tab's Copy/Paste/Cut/
  Undo/Select All starters are replaced in 6c.)
- **Tested on the phone and PC:** the Touchpad row shows exactly those
  five; a key logger on the PC got Escape, Tab, Ctrl+C and Ctrl+V from
  them; the Keyboard tab's row and Undo/Redo/Cut/Copy/Paste buttons are
  unchanged. 49 unit tests pass.

## 2026-12-13: Round 6, step 6a: fewer tabs

- **8 tabs are now 5:** Touchpad, Keyboard, Send Text, Shortcuts and
  **Controls**. All five fit across the screen, so the tab row no longer
  needs swiping. (A scrolling row can't fit five on a phone: it gives
  every tab at least 90 dp. The row now shares the width, with smaller
  labels. At large font sizes, 1.3x and up, the labels can't fit, so it
  scrolls as before.)
- **Controls** holds Media, Present and System, picked with a Media |
  Present | System switch at the top. It reopens on the section you used
  last (until the app is closed; a fresh start opens Media). Each section
  works as its tab did: the phone's volume buttons change the PC's volume
  on Media and turn slides on Present, and do nothing to the PC on System;
  the screen stays on only while Present shows; the Present clock keeps
  counting on other sections and tabs.
- **Settings is a gear icon** in the top bar. It opens full screen with a
  back arrow, like Devices.
- The "Menu" navigation style lists the same five, with Settings behind
  the gear there too.
- Media's switch now reads "...while Media is open" instead of "on this
  tab".
- **Code review fix:** each section keeps its own state while another one
  shows. Before the fix, Present's "Laser pointer while moving" switch
  turned itself off after a visit to Media or System. Checked: laser on →
  Media → Present, still on.
- **Tested on the phone and PC:** all five tab labels visible at 1x;
  gear → Settings → Devices → back → back; volume buttons on each section
  checked with the PC key logger (Media: VolumeUp/VolumeDown, Present:
  Page Down/Page Up, System: nothing reached the PC); the screen-on hold
  (`mHoldScreenWindow`) present on Present, null on System; the clock
  showed 0:22 after about 19 s on other sections and tabs, then reset;
  Controls reopened on Media after a visit to Touchpad; Menu style showed
  the five items, then set back to Tabs. At 2x font the switch's icons ran
  into the labels; fixed by showing labels only from 1.3x, and checked
  again. 49 unit tests pass.

## 2026-12-12: Round 5, step 5e: System tab (Round 5 complete)

- **Three groups under "Windows only":** Open, Session and Power.
- **Open** (one tap): **Show desktop** (Win+D, moved here from Present),
  **File Explorer** (Win+E), **Settings** (Win+I), **Run** (Win+R), plus
  Screenshot and Task Manager as before.
- **Session:** Lock, **Switch user** (new) and Sign out.
- **Power:** Sleep, **Hibernate** (new), Restart and Shut down.
- **Restart and Shut down look the same now**, like every Session and
  Power button: outlined, told apart by icon and text. Before, Restart was
  pink and Shutdown red, so color was the only difference.
- **Switch user** presses Ctrl+Alt+Del, then Down and Enter: the second
  entry on that screen (the Win+X menu has no Switch user). **Hibernate**
  uses the Win+X power menu (H), like Sign out (I), Restart (R) and Shut
  down (U).
- **Switch user, Sign out, Hibernate, Restart and Shut down ask first**,
  each with its own question ("Hibernate the PC?"...). Sleep and Lock
  don't, as before.
- **The ⓘ box explains the limits:** the power-menu letters are the
  English ones (another Windows display language may pick a different
  entry or nothing); Hibernate needs hibernation turned on on the PC (it's
  off on many, including the test PC); if switching users is turned off
  on the PC, the second Ctrl+Alt+Del entry is Sign out instead. The box
  now scrolls, so it fits at large font sizes.
- **At large font sizes** (1.5x and up) the buttons go one per row, so
  labels no longer break mid-word ("Hibern/ate", "Manag/er" at 2x).
- **The tab scrolls**, since it has more buttons.
- **Code review fixes:**
  - Hibernate presses Esc twice afterwards. When Hibernate isn't in the
    power menu, H matched nothing and left the Win+X menu open, where a
    later U, R or I typed from the app would have shut down, restarted or
    signed out without asking. (Only after Hibernate: after Restart or
    Shut down an Esc could cancel Windows' "apps are preventing shutdown"
    screen.)
  - Hibernate's text now says it must be shown in the PC's power menu
    (Power Options → "Choose what the power buttons do"), which is off by
    default even with hibernation on.
  - Switch user's dialog warns that it signs out (and closes apps) on PCs
    where switching users is turned off.
  - The System buttons are disabled while a multi-step sequence is still
    sending (about 1-2 s), so a quick second tap (e.g. Show desktop) can't
    close the menu and send the rest of the keys into another window.
  - Not changed: the keys after Ctrl+Alt+Del are sent blind after 1.5 s,
    as the power menu's always were; there's no way to see the PC's
    screen.
  - The Escs and the disabled buttons only show during a real sequence,
    so they're built but not yet seen working; checked in the final pass
    before release with the other power actions (TODO.md Round 8).
- **Tested on the phone and PC:** Show desktop showed the desktop (a
  second tap brought the windows back); File Explorer, Run, Settings,
  Task Manager and the snipping overlay each opened, checked by the PC's
  front window, and were closed again. With the user watching,
  Ctrl+Alt+Del opened with Lock selected and Down moved to Switch user
  (Enter was not sent; Esc closed it). Each of the five confirm dialogs
  showed the right text, and Cancel sent nothing (0 key reports; a key
  logger on the PC saw nothing). Checked at normal and 2x font size.
  **Not tried for real** (they'd sign out, switch user or turn the PC
  off): Switch user's Enter, Sign out, Hibernate, Restart and Shut down;
  Lock and Sleep weren't re-run (they send the same keys as before). 49
  unit tests pass.

## 2026-12-08: Round 5, step 5d: Present tab

- **Huge Previous / Next buttons** (Page Up / Page Down, which PowerPoint,
  Google Slides and PDF viewers understand). Next is the bigger one.
- **Start slideshow (F5)** and **From this slide (Shift+F5)**.
- **Black (B)** and **White (W)** blank the screen (press again to come
  back), and **End (Esc)** stops the slideshow.
- **Phone volume buttons turn slides** while this tab is open (a switch on
  the tab, on by default): up = next, down = previous. Holding a button
  turns one slide, not many. The phone's own volume doesn't change.
- **Laser pointer while moving** (a switch, off by default): PowerPoint's
  laser pointer shows while your finger is on the pointer pad (Ctrl+L),
  and the normal arrow comes back when you lift it (Ctrl+A). Only for a
  running PowerPoint slideshow; elsewhere those keys do other things.
  The arrow is also put back if the drag is cut off (e.g. leaving the tab
  mid-drag).
- **Elapsed time clock.** Starts with Start slideshow (if connected), pauses with End,
  has its own start/pause and reset, and keeps counting if you visit
  another tab.
- **The phone's screen stays on** while the Present tab is open.
- **"Pointer surface" is now "Move mouse pointer"**, and it moves at the
  same speed as the Touchpad tab (it used to move one pixel per pixel).
- **Removed** Win+D, Alt+Tab and "Pause/Resume" (which was really the B
  key). Win+D comes back on the System tab as "Show desktop" in step 5e.
- **Tested on the phone and PC** with a key logger: F5, Shift+F5, Page Up,
  Page Down, B, W, Esc; volume up gave Page Down and volume down Page Up,
  a long press only one, and the phone's volume stayed the same; a drag
  with the laser on sent Ctrl+L, then Ctrl+A on lift; the clock started
  with F5, paused with End, kept counting on another tab and reset; the
  screen-on hold was there on Present and gone on System. Checked at
  normal and 2x font size. Not tried in real PowerPoint. Leaving the tab
  in the middle of a laser drag couldn't be simulated with adb (it can't
  hold one finger down and tap elsewhere); that path is covered in code.

## 2026-12-08: Round 5, step 5c: Media tab

- **Big Vol − / Vol + buttons**, with Mute between them. Hold one to keep
  changing the volume (repeats start after 0.4 s). A press that's
  cancelled, e.g. by sliding off the button, never blocks the next tap.
- **Phone volume buttons change the PC's volume** while the Media tab is
  open (a switch on the tab, on by default). The phone's own volume stays
  as it is. On other tabs, with the switch off, or when not connected,
  the buttons work as normal.
- **Stop, seek back and seek forward.** Seek presses the ← / → keys in the
  player window on the PC (hold to keep seeking); how far it jumps depends
  on the player (5 s on YouTube, 10 s on Netflix), which the tab says.
- **Fullscreen (F)** presses F, which most players (YouTube, Netflix, VLC)
  use for fullscreen.
- **Smaller disc picture**, so the controls fit without scrolling. It no
  longer redraws while it isn't spinning.
- **Tested on the phone and PC:** a Vol − tap lowered the PC's volume one
  step (80% to 78%), holding Vol + for 1.5 s raised it nine steps; the
  phone's volume buttons changed the PC's volume and not the phone's, and
  changed the phone's again with the switch off and on the Shortcuts tab;
  a tap after a press that slid off the button still worked.
  A key logger on the PC saw ←, → (held 1 s: 5 presses), F, Play/Pause,
  Stop, Next, Previous and Mute. The PC was left at 80%, unmuted. Checked
  at normal and 2x font size.

## 2026-12-08: Round 5, step 5b: Send Text tab

- **No more row of edit icons** under the box (Select all, Cut, Copy,
  Paste, Backspace, Undo, Redo). They sent keys to the PC, but sat right
  under the phone's text box, so it was unclear which one they edited.
- **Paste and Clear box** buttons instead. Paste adds the phone's
  clipboard text to the end of the box; the clipboard is read only when
  you tap Paste. Clear box empties the box and sends nothing to the PC.
- **Speed chip** ("Speed: Fast") instead of the switch and slider. Tap it
  to pick Fast (the default) or 30, 20, 10, 5 or 2 characters a second.
- **Preview before sending**, under the controls: how many characters will
  be typed, roughly how long it takes, and in red any characters the PC's
  layout can't type (they're skipped), e.g. "2 character(s) can't be typed
  on the PC's Italian layout and will be skipped: '`' '~'".
- **Options** button opens a sheet with the Send Text settings, which
  moved here from Settings: erase mode, line breaks as Shift+Enter, code
  editor mode, pause on space, auto-scroll, auto-clear. Your saved choices
  are kept.
- **"Send in 3 s"** (new, in Options, off by default): after Send, the app
  waits 3 seconds so you can click into the right window on the PC. The
  tab and the notification count down ("Typing starts in 3 s…"); Pause
  holds the countdown (Resume starts the 3 seconds again), and Stop
  cancels it with nothing typed.
- **Small things:** if the clipboard has no text, Paste says so; a box
  with nothing typeable says "Nothing here can be typed on the PC".
- **Tested on the phone and PC** with a key logger window: Paste after
  copying with the phone's own menu; speed picker (40 characters at 10/s
  shown as "about 4 s"); "Hi there" sent with the countdown (3.9 s in
  total, typed correctly) and the notification showing the countdown;
  Stop during the countdown typed nothing; 400 characters at Fast all
  arrived in 6.7 s, shown as "about 7 s"; the untypeable warning on the
  Italian layout; Pause during the countdown, then Resume, counted 3 s
  again before typing; Settings without the Send Text sections; 2x font
  size. 49 unit tests pass (8 new, for the time estimate).

## 2026-12-08: Round 5, step 5a: Keyboard tab

- **Ctrl / Alt / Shift / Win row** under the Live keyboard box. Tap once:
  the next key only. Tap twice: locked (lock icon), held down on the PC
  until tapped again, so Alt+Tab can walk through windows and Shift+arrows
  select. While one is on, the next key typed on the phone keyboard, or a
  quick key, arrow or F-key, is sent as a shortcut (Ctrl+C, Alt+F4,
  Win+R...) and doesn't go into the box. That includes the shortcut
  buttons (Ctrl+A, Cut/Copy/Paste...): Shift + Paste sends Ctrl+Shift+V.
  A locked modifier goes down on the PC together with its first key, not
  when tapped, so locking and unlocking Win or Alt without using it does
  nothing (it used to open Start or the menu bar). Everything is released
  when you leave the tab or the app goes to the background, so the PC is
  never left with Ctrl or Alt held down. Every key on this tab is sent
  through one queue, so quick taps can't overtake each other. At very large font sizes the row wraps
  onto two lines instead of cutting "Shift" short.
- **F1–F12** and **Start (Win)** (the Windows key on its own) in a
  scrolling row.
- **The box's hint is visible before you tap it:** "Live keyboard: type
  here and each key goes straight to the PC". (The old label hid it.)
- **Undo / Redo never look disabled.** They step back through what you
  typed in the box, as before; with nothing to step back through, they
  send Ctrl+Z / Ctrl+Y so the PC app undoes.
- **Tested on the PC** with a key logger window: Ctrl+C, Shift+X with
  Shift locked, Alt+Backspace and plain Backspace from the phone
  keyboard; Ctrl+F1; Shift+Right twice; Tab; Ctrl+Z / Ctrl+Y; locked Ctrl
  released when the phone went to the home screen and when switching to
  the Touchpad tab; Shift locked + Paste gave Ctrl+Shift+V. Win+R opened
  the Run box, Start (Win) opened Start, and locking then unlocking Win
  without a key opened nothing. Typing on the real Samsung keyboard after
  a shortcut stayed in step with the box. The code-reviewer's "fix first"
  points (a release that could be lost when leaving the tab, buttons that
  skipped the modifiers, Win/Alt opening Start or menus on unlock) are
  fixed. Not tested: Gboard (not on this phone). Unit tests: 41, all
  passing (9 new).
- Docs: Rounds 3 and 4 marked done in TODO.md; HANDOFF no longer says
  mouse movement is in pixels.

## 2026-12-08: Round 4: touchpad gestures

- **New gestures on the Touchpad pad:**
  - Two fingers moving up/down scroll, with the same direction and
    Scroll speed setting as the scroll strip. Only when both fingers land
    together: a second finger arriving while the cursor is already moving
    is ignored, so a thumb brushing the pad doesn't start a scroll.
  - A quick two-finger tap right-clicks.
  - Holding one finger still for 0.4 s (fixed, the same on every phone)
    until it buzzes, then moving, drags
    with the left button held (move windows, select text); lifting
    releases the button.
  - Holding still and lifting without moving right-clicks. This is the
    old long-press right-click, now on lift, because until the finger
    moves or lifts there's no telling a drag from a right-click.
- **Scroll direction:** mouse-wheel style by default (fingers up scroll
  the page up), for both the strip and two fingers. New Settings switch
  **"Reverse scroll direction"** for phone style. (An old code comment
  claimed the strip was phone style; it wasn't, and is now correct.)
- **Cursor speed halved and made the same on every phone.** Finger
  movement used to count in screen pixels, so sharp screens (this
  Galaxy: 2.8 pixels per dp) moved the cursor much further for the same
  swipe, faster than a laptop trackpad. It now counts in dp, at 1.4 cursor
  steps per dp at Mouse speed 1.0x. Same for the mini touchpad and drags.
  Measured on the PC (Windows default pointer settings): a 300-pixel swipe
  moved the cursor ~172 → ~81 pixels slowly and ~270 → ~130 fast. The
  Mouse speed slider (0.2x-3.0x) still scales it.
- **Unchanged:** tap = left click, one-finger move, the scroll strip, the
  Left/Right Click buttons, the mini touchpad.
- **How it's built:** the gesture decisions live in one plain-Kotlin class
  (`TouchpadGestures`) with 16 unit tests; the pad feeds it touches and
  sends what it decides. Every movement report during a drag carries the
  held button. The button is released if the drag is cut off (leaving
  the tab, the app closing, or Android cancelling the touch).
- **Limits:** scrolling is up/down only (sideways would need a HID
  descriptor change and a re-pair) and has no momentum.
- **Code review (new code-reviewer subagent) found one serious bug,
  fixed before testing:** a touch cancelled by the system (edge swipe,
  palm rejection, screen off) wasn't seen as the end of the gesture, so a
  drag could leave the PC's left button held and the pad stuck. Now a
  cancel releases the button and sends no click. Also fixed: a second
  finger arriving just after the hold time no longer turns a hold into a
  two-finger gesture. Four tests added for those cases and for fingers
  lifting in either order.
- **Tested on the phone and PC** (a test window logging every mouse
  event):
  - tap → Left down/up; move → cursor moves, no button;
  - hold and lift → Right down/up;
  - hold then drag → Left down, moves with Left held, Left up;
  - a real Android touch cancel mid-drag → the app logged "left button
    up" and the PC's left button was not left held.
- **Hand test by the user on the phone:** everything works: two-finger
  tap and scroll, hold-then-drag, hold-and-lift, the second-finger rule
  and the new cursor speed. (Samsung blocks adb from faking multi-touch,
  so the two-finger gestures were tested by hand; the temporary log lines
  added for that are removed again.)
- Unit tests: 32 in total, all passing (2 new for the speed scaling).

## 2026-12-08: Round 3: mini touchpad label, Jiggler moved to System

- **"Keep mouse active" is now "Show mini touchpad"**, which is what it
  does. It's only offered on Keyboard and Send Text, and the whole row
  toggles it (before, only the switch itself responded). Shortcuts, Media,
  System and Present no longer show it: they're one-tap buttons with
  nothing to point at.
- **The Jiggler switch moved from Touchpad to the top of the System
  tab,** under "Keep PC awake". It sits above the "Windows only" group
  because it works on any PC. The touchpad gets the freed space.
- **Settings:** "Touchpad & mouse" is renamed "Mouse & Jiggler"; the
  Jiggler interval stays there.
- **CLAUDE.md:** the feature list now matches.
- **Tested on the phone:**
  - Each tab shows only what it should: the mini-touchpad switch on
    Keyboard and Send Text, the Jiggler on System, neither elsewhere.
  - Turning the Jiggler on from System: the notification showed
    "Jiggler on" with its Stop button, and the PC cursor moved.
  - Tapping Stop jiggler in the notification turned the System switch
    off and removed the button.
  - The mini touchpad opens on Keyboard; the Settings heading shows the
    new name.
  - Tapping the words "Show mini touchpad" opens and closes the strip on
    both Keyboard and Send Text.

## 2026-12-08: Round 2, step 2c: checked on real Windows layouts

- **How:**
  - Each of the six non-US layouts was added to Windows temporarily.
  - A debug-only test hook (not committed) typed every character the
    app offers for that layout from the phone into a test window on the
    PC, and the result was compared character by character.
- **Result:** US, UK, German, Spanish and Italian matched exactly on the
  first run.
- **Fixed:** French and US-International each had one miss, Ÿ (capital
  Y with diaeresis). Windows doesn't combine the dead key with capital
  Y on those layouts and types `¨Y` / `"Y` instead. Ÿ is now left out
  there, so the app warns about it instead of mistyping it (lowercase ÿ
  still works). After the fix, all 7 layouts matched exactly (94–185
  characters each). New unit test; 14 in total, all passing.
- **Shortcuts on the real PC:**
  - Ctrl+Z (Undo) worked on German and on French, where Z is in a
    different place than on US.
  - French Ctrl+Y correctly did nothing.
  - Ctrl+A couldn't be checked: the test window ignores it even on US.
- **Afterwards:** the test layouts were removed, so the PC is back to
  its own keyboard list. The test hook was deleted and the phone's
  setting was put back to US.

## 2026-12-07: Round 2, step 2b: PC keyboard layout setting

- **Settings → "PC keyboard layout"**, with a picker for US, UK, German,
  French, Spanish, Italian and US-International. The same row appears on
  the pairing wizard's last step, since a wrong layout silently mistypes.
- **Send Text and the Keyboard tab type with the chosen layout.** Each
  send uses one layout from start to finish.
- **Warnings name the layout,** e.g. "Skipped 2 character(s) the PC's
  Italian layout can't type: '`' '~'".
- **Shortcuts follow the layout.** Windows, macOS and Linux bind letter
  shortcuts by letter, so Ctrl+Z on a German PC is the key where US has
  Y. This is done in one place (`HidBridge.pressKeyCombo`), so it covers
  the built-in and custom shortcuts, the quick-keys bar, Presentation,
  Lock, Screenshot and the power menu. Keys with no plain character on
  the layout (F-keys, End, digits on French) keep their position, as
  Windows expects. Custom shortcuts stay saved in US terms, so nothing
  needs migrating.
- **Unit tests:** 13 in total, all passing (5 new ones for the shortcut
  translation).
- **Tested on the phone,** with the PC still on US:
  - Choosing German was saved, and Send Text logged "PC layout DE".
  - Sending `zya` typed `yza` on the PC. Those are the keys where German
    has z, y and a, so the setting reaches the keyboard.
  - 9 of 10 runs were exact. The first lost one character, most likely
    from the test tool itself: it tapped Alt to take focus, and Alt puts
    a window into menu mode, which swallows a key. After switching the
    tool to F24, 5 of 5 runs were exact.
  - The app was set back to US afterwards.
- **Not seen yet:** the layout row on the wizard's last step (it needs a
  fresh pairing).

## 2026-12-07: Round 2, step 2a: keyboard layout tables

- **Seven PC keyboard layouts as tables:** US, UK, German, French,
  Spanish, Italian and US-International (`hid/KeyboardLayouts.kt`),
  written from the published Windows layouts.
- **AltGr support:** a keystroke can now hold AltGr (sent as Right Alt),
  as well as Shift. Many layouts need it, e.g. German @ is AltGr+Q.
- **Dead keys:** a dead key typed on its own (German ^, US-International ')
  is sent as the dead key then Space, so it doesn't swallow the next
  letter.
- **Accented letters:** letters with their own key use it (ü on German, é
  on French). Others are composed from dead key + letter (ê on French, á
  on Spanish). What a layout can't type is still reported, never mistyped.
- The app still uses US everywhere until step 2b adds the setting.
- **First unit tests in the project** (`KeyboardLayoutsTest`, 8 tests,
  all passing):
  - US is unchanged.
  - Every layout types all printable ASCII, except Italian's missing
    ` and ~.
  - No two characters share a key.
  - Dead-key and accent sequences are right.
- **Tested on the phone:** Send Text typed all 94 printable ASCII
  characters into a capture window on the PC (US layout), and they
  arrived exactly as sent.

## 2026-12-07: Round 1 emulator check (Android 9, 11, 17)

- **Android 11 (API 30):** Bluetooth is granted at install, so the
  welcome screens ask for nothing, and there's no notifications row. The
  service registers, and the wizard's "Make phone visible" works without
  extra permissions, showing the countdown and the phone's name. The
  status notification shows.
- **Android 9 (API 28):** this emulator has no Bluetooth at all. The app
  doesn't crash: it shows "No Bluetooth" with a help button, and the
  service runs with its notification.
- **"Not supported" message** (Android 17 emulator with the Bluetooth
  keyboard service switched off): after 5 s the chip reads "Not
  supported", and the "What can I do?" box explains it.
- **Fix:** on Android 9–11 the permissions screen said "Nearby devices",
  which is the Android 12+ name. It now reads "Bluetooth (allowed at
  install)".

## 2026-12-07: Round 1, step 1d: onboarding, hints, unpair detection

- **Unpair detection.** If the PC is unpaired (for example in Android's
  Bluetooth settings), the app now notices right away instead of retrying
  for about a minute. It checks the pairing when the link drops, before
  every reconnect try, and when the app comes to the front. This doesn't
  rely on the bond broadcast, which this phone never delivers. With
  Bluetooth off, the saved PC is kept.
- **First-run screens** for new installs: what the app does, the
  permissions it needs and why (with Allow and "Open app settings"), then
  Pair a PC / My PC is already paired / Later. The permission popup no
  longer appears the moment the app opens. Existing installs skip this.
- **"Notifications are off" bar**, with Turn on and close buttons.
- **"Stay connected in the background" card** once connected, while
  battery optimization is on. It opens the app's system page (Battery →
  Unrestricted) or the dontkillmyapp.com guide for the phone's maker. The
  same is in a Battery row under Devices → Advanced.
- **Pairing wizard fixes**, found during a real re-pair:
  - The wizard noted the already-paired devices when it opened, but
    without the Nearby-devices permission (or with Bluetooth restarting)
    that list read as empty. A minute later it took the user's Philips
    headphones for the new PC and tried to connect to them. It now takes
    the snapshot only once the phone is visible and the list can be read,
    and never treats headphones, speakers, mice and other non-PCs as the
    new PC.
  - "Make phone visible" asked for only one of the two permissions it
    needs, so visibility failed ("Permission Denial") when the other was
    missing. It now asks for both.
  - The phone's name is re-read once the permission is granted.
  - The Connect button showed nothing when the PC refused, so it looked
    dead. It now says "Connecting…" and, if refused, suggests turning
    the PC's Bluetooth off and on.
- **Seen during the re-pair:** Windows refused the keyboard connection
  ("no resources available", L2CAP result 0x4) until the PC's Bluetooth
  was turned off and on. After that it connected at once.

## 2026-12-07: Round 1, step 1c: pairing wizard

- **Devices → "Pair a new PC"** opens a step-by-step wizard:
  - What to open on the PC (Windows, Mac, Linux), then "Make phone
    visible".
  - A live 2:00 countdown and the phone's own Bluetooth name in big text,
    with a note that "BT PC Remote" won't appear on the PC.
  - A simple drawn sketch of the PC's "Add a device" list.
  - A reminder to check the number matches on both screens and confirm on
    both.
  - It moves on by itself: "Paired… Connecting…", then "Connected to
    <PC>". If the PC pairs but doesn't connect within 8 s, the phone asks
    for the connection, and a Connect button appears.
  - When the countdown ends, it offers "Make visible again".
- The phone's name is shown only inside the wizard (agreed with the user).
- **Finding:** on the test phone (S24 Ultra, Android 16),
  ACTION_BOND_STATE_CHANGED is not delivered to this app at all. It's
  missing from the broadcast's delivery list, although the receiver is
  registered and BLUETOOTH_CONNECT is granted. The wizard therefore checks
  the paired list every second instead.
- **Tested with a real re-pair:** the PC and phone were unpaired on both
  sides, then paired again using only the wizard. It reached "Connected"
  by itself, with the PC connecting 3 s after the PIN was confirmed. Also
  tested: the countdown, the expired state, and no false "connected" or
  "paired" while the old PC stays connected.
- **Not seen yet:** the "paired but not connected" path, because the PC
  always connected by itself.

## 2026-12-07: Round 1, step 1b: Devices screen, tappable chip, empty state

- **New Devices screen**, opened by tapping the status chip, from the
  "not connected" bar, or via Settings → Devices:
  - Paired PCs with Connect or Disconnect, and **Forget**. Forget
    disconnects, drops the PC from the app, then opens Android's Bluetooth
    settings to unpair (apps can't unpair by themselves).
  - Only computers are listed. Headphones, speakers and mice are behind
    "Show all devices", with a note that they can't be controlled.
  - "Pair a new PC" moved here from Settings (the wizard comes in step 1c).
  - **Advanced:** "Remote enabled" is now "Use this phone as keyboard &
    mouse", with a plainer description.
- **The status chip is tappable** and has shorter labels:
  - Connected / Waiting for PC → opens Devices.
  - Bluetooth is turned off → Android's "turn on Bluetooth" prompt.
  - Bluetooth stuck / Not supported → a help box explaining why.
  - Connection lost → reconnects.
  - Remote off → turns the remote back on.
- **"Not connected" bar** above the tabs when a PC is saved but not
  connected, e.g. "Not connected to RAJESHMAHESH [Connect]", or the error
  with its fix button.
- **Empty state:** with no PC saved and nothing connected, the control tabs
  show "Connect to a computer" with a "Choose or pair a PC" button, instead
  of a bare touchpad. A blocking problem (Bluetooth off, remote off, …) and
  its fix show there first.
- Settings' Connection section is now a single "Devices" row.
- Tested on the phone:
  - Chip → Devices.
  - Disconnect → bar → Connect.
  - Bluetooth off → chip → "Allow" prompt.
  - The Samsung stuck state → help box.
  - Remote off → "Turn on".
  - Forget → Bluetooth settings opened → empty state → reconnect.
  - 2× font: the Devices row was squeezed, so its buttons moved under the
    name.

## 2026-12-07: Round 1, step 1a: connection states and Disconnect

- **Errors now have a type** (Bluetooth off, no permission, not supported,
  service stuck, connection lost), not just a message. Step 1b uses this
  to make the status chip do the right thing when tapped.
- **"Phone not supported" message.** If the phone never provides the
  Bluetooth keyboard service within 5 s, the app says "This phone doesn't
  support acting as a Bluetooth keyboard" instead of sitting on "Service
  off".
- **Disconnect button** for the connected PC. It doesn't trigger
  auto-reconnect.
- **Saved PC that isn't paired any more is forgotten** on startup. This
  covers a backup restored onto a new phone, and a PC unpaired while the
  app wasn't running.
- Tested on the phone:
  - Disconnect: no reconnect attempts in 45 s, and no "Reconnecting…" flash.
  - A fake saved address was cleared, with no connect attempt.
  - Turning the PC's Bluetooth off for 10 s still auto-reconnects.
  - Leaving it off for 100 s gives up after 5 tries with a "connection
    lost" error that names the PC.
- Not testable on this phone: the "not supported" message (the S24 has the
  service). Planned for an emulator check later in Round 1.

## 2026-12-07: System tab fixes

- **The Screenshot button now opens Windows' snipping tool** (Win+Shift+S).
  - Before, it sent Win+PrintScreen. Windows saved the file silently, with
    only a split-second screen dim, so users thought nothing happened.
  - Now the snipping overlay appears on the PC: drag to pick an area, and
    the capture is copied to the PC's clipboard.
  - Tested on the PC: tapping Screenshot on the phone opened the Snipping
    Tool.
- **Tidier System page.** The long explanation paragraph at the top was
  replaced by a short "Windows only" label and an ⓘ button. The button
  opens an "About these controls" box that explains:
  - that the controls work on Windows only;
  - how Screenshot works;
  - why Sign Out, Restart and Shutdown need the PC free of open menus or
    full-screen apps.

## 2026-12-07: UX review and plan

- Did a full feature/UX review of every screen on the phone.
- Added [TODO.md](TODO.md), the agreed overhaul plan, in this order:
  1. Connection overhaul (with onboarding)
  2. PC keyboard layout
  3. "Keep mouse active" rename and Jiggler move
  4. Touchpad gestures
  5. Per-tab polish
  6. Fewer tabs
  7. Accessibility
  8. Release prep

## 2026-12-06: Docs match the app (106b160)

- **CLAUDE.md:**
  - Describes the Send Text tab instead of the removed Phone/Laptop mode
    toggle.
  - Tilt-to-move, gyro sensitivity and the Phone/Laptop toggle moved to a
    "Future ideas (NOT implemented)" section.
- **running_method.md:** paths updated to `D:\bt-remote`, and versions
  updated to Gradle 8.13 / AGP 8.13.0.
- **Code cleanup:**
  - Removed the unused gyroscope feature declaration from the manifest.
  - Fixed a stale settings comment.

## 2026-12-06: Background work and touchpad precision (0937aa4)

- **Jiggler and Send Text keep running when the app is swiped away**
  (bug 10).
  - Problem: both used to stop when the app was removed from Recents. A
    750-character send stopped at 116, and the Jiggler sent nothing.
  - Fix: both now run inside the background service.
  - Tested: a 750-character send completed and the Jiggler kept nudging
    after the swipe.
- **Notification controls:**
  - While sending, the notification shows progress ("Sending text… X / Y")
    with Pause/Resume and Stop sending buttons.
  - While the Jiggler is on, it shows "Jiggler on" with a Stop jiggler
    button.
- **Wakelock:** the phone's CPU is kept awake only while sending or
  jiggling. It is renewed in 10-minute slices and released as soon as the
  work stops. The WAKE_LOCK permission was re-added.
- **Touchpad precision** (bug 9), on the touchpad, the scroll strip and
  the mini touchpad:
  - Slow drags now move the cursor. Before, tiny movements were rounded
    away to nothing.
  - Left/right drift is gone.
  - Fast flicks are no longer cut off at the maximum report size.

## 2026-12-06: UI fix round C (246c280)

- Settings reorganized into clear sections: Connection, Touchpad & mouse,
  Send Text: typing, Send Text: while sending, Appearance.
- Fixed switches that were cut off at the screen edge (Auto-clear, Pause on
  space, Auto-scroll, Jiggler).
- Keyboard tab alignment cleaned up.
- The menu navigation style is now a compact dropdown instead of a large
  side drawer.

## 2026-12-06: Bluetooth off/on fix (acf6ce9)

- **Turning the phone's Bluetooth off and on no longer leaves the app stuck
  on "Failed to register HID app"** (bug 5).
- **Status chip** shows "Bluetooth is turned off" instead of "Service off".
- **Samsung stuck-service error:** when the phone's Bluetooth keyboard
  service is stuck (a Samsung system issue), the app says so clearly:
  "restart your phone".
- **Auto-reconnect** no longer wastes retries on duplicate disconnect
  events, and no longer restarts after giving up.

## 2026-12-06: Fix round (eff367a)

- Landscape layout fix.
- Keyboard warning fix.
- Send Text Pause/Resume.
- First screenshot fix.
- Reconnect race fix.

## 2026-11-28: Android 16 target (1796e24)

- Upgraded to compileSdk/targetSdk 36 (AGP 8.13) for Play Store compliance.
- Added a release-signing scaffold.

## 2026-08: Initial builds (89fb3fc, 6394c0e)

- First version of the app.
- UI polish, launcher icon fix and HID logging.
