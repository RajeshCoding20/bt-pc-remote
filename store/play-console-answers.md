# Play Console answers

Answers for the forms under Play Console → Policy and programs → App
content, and the foreground service declaration. Based on the app as of
version 1.0.0: no INTERNET permission, no ads, no analytics, no account.

## Data safety

| Question | Answer |
|---|---|
| Does your app collect or share any of the required user data types? | **No** |

With "No" the rest of the form is skipped, and the listing shows "No data
collected" and "No data shared with third parties".

Why that's correct:
- The app has no internet permission, so it can't send anything to the
  developer or anyone else.
- What you type and do goes over Bluetooth to **your own** computer. Play
  only counts data as "collected" when it leaves the device for the
  developer or a third party, so sending it to a device the user chose
  and paired doesn't count.
- Settings and shortcuts stay on the phone (Android's own backup may copy
  them to the user's Google account; that's Android's, not the app's, and
  isn't declared).
- Crash reports in Play Console come from Google Play itself, not from
  code in the app, so they aren't declared either.

## Privacy policy

https://gist.github.com/RajeshCoding20/047962c92d0417e8b2d9a032633ad172
(fill in `CONTACT_EMAIL_HERE` in the Gist first).

## Ads

**No**, the app doesn't contain ads.

## App access

**All functionality is available without special access** (no login).
Optional note for reviewers:

```
No account or login. To try it, pair the phone with a computer over Bluetooth: Settings > Devices > Pair a new PC in the app, then add a Bluetooth device on the computer. The phone then works as the computer's keyboard and mouse.
```

## Content rating

Questionnaire category: **All other app types** (utility). Answer **No**
to everything: no violence, sexual content, bad language, drugs,
gambling, user-generated content, user-to-user sharing, location
sharing or digital purchases. Expected rating: Everyone / PEGI 3.

## Target audience

Ages **18 and over** (simplest: avoids the Families policy; the app isn't
made for children). Not "appeals to children".

## News app / COVID-19 / Government / Financial / Health

All **No**.

## Foreground service declaration

The app runs a foreground service so the PC connection stays up while the
app is in the background or the screen is off.

- Type: **Connected device** (`connectedDevice`).
- Task description (paste):

```
Keeps the Bluetooth keyboard and mouse connection to the user's paired computer open while the app is in the background or the screen is off, so typing, pointer moves and "Keep PC awake" keep working. The service runs only while the user has the remote turned on, shows a notification the whole time, and the user can stop it from the app (Devices > Use this phone as keyboard & mouse).
```

- Play may ask for a short video of the feature: record the phone with
  the app connected, go to the home screen, and show the PC still
  responding (e.g. Keep PC awake moving the pointer). Upload it to
  YouTube as Unlisted and paste the link.

## Permissions used (for reference)

| Permission | Why |
|---|---|
| BLUETOOTH_CONNECT | Connect to and talk to the paired computer |
| BLUETOOTH_ADVERTISE | Make the phone visible while pairing a new PC |
| BLUETOOTH, BLUETOOTH_ADMIN (Android 11 and older only) | Same, on older Android |
| FOREGROUND_SERVICE, FOREGROUND_SERVICE_CONNECTED_DEVICE | Keep the connection up in the background |
| POST_NOTIFICATIONS | The connection notification (Android 13+) |
| WAKE_LOCK | Send Text typing and Keep PC awake keep running with the phone locked (held only while they run) |

None of these need an extra Play declaration form.
