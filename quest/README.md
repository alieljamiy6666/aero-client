# Aero Client for Meta Quest (the APK)

`AeroClient-Quest.apk` (on each release) is a small Android app made by Meta's Bubblewrap tool
(`tools/quest_apk.py`, run by GitHub Actions). It opens Aero Client in its own window on a Meta Quest 2, 3 or 3S.
Press **Enter VR** in the game (or VR in the pause menu) to play in VR.

## Installing it on a Quest

1. Turn on **Developer Mode** for your headset in the Meta Horizon app on your phone (in your headset's settings
   there; it needs a free Meta developer account).
2. Install **SideQuest** on a computer, plug in the headset with a USB cable and allow USB debugging in the headset.
3. Drag `AeroClient-Quest.apk` onto SideQuest (or use its "Install APK file" button).
4. In the headset, open the app library and pick **Unknown Sources** (in the menu at the top), then Aero Client.

A new version installs right over the old one: your worlds and settings stay.

## About `aero-client-quest.keystore`

This is the key the APK is signed with. **It's kept in the project on purpose** (the owner chose this), so every
build is signed the same way and updates install over the old version without uninstalling. It is not a password to
any account. Because anyone can see it, the signature only means "built from this project", not who built it:
get Aero Client only from this project's releases or its SideQuest page.

- Alias: `aeroclient`, password: `aeroclient-quest`
- SHA-256: `9B:83:2C:92:A0:0C:AF:45:24:2B:8C:7C:3B:EF:87:EC:E3:89:A7:B6:F8:20:27:EC:F1:1A:4D:46:F6:04:DF:81`

The app runs in "2D" mode (a window). Without Digital Asset Links the Quest may show a thin bar with the web
address at the top of the window; everything still works. (Hiding it needs an `assetlinks.json` file with the
SHA-256 above at `https://alieljamiy6666.github.io/.well-known/assetlinks.json`, which is the owner's user site.)

## Making the app open without the browser bar

The Quest only trusts the website as the app's own when `https://alieljamiy6666.github.io/.well-known/assetlinks.json`
exists (it has to be at the top of the domain, not under `/aero-client/`). Without it the app still works, but it opens
like a web page with the address bar. To set it up:

1. Make a new public GitHub repository named exactly `alieljamiy6666.github.io`.
2. Put `quest/assetlinks.json` in it as `.well-known/assetlinks.json`, and add an empty file named `.nojekyll`
   (so GitHub Pages serves the `.well-known` folder).
3. Turn on GitHub Pages for it (Settings > Pages > Deploy from a branch > main). The Aero Client site at
   `/aero-client/` keeps working the same.
