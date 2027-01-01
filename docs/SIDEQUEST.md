# Aero Client on SideQuest

Everything to paste into SideQuest's App Studio when making the Aero Client listing. Submit only after the APK
works well on your own headset: SideQuest reviews the first submit, and later updates go out without review.

## The files

- **APK:** `AeroClient-Quest.apk` from the newest release on GitHub
  (https://github.com/alieljamiy6666/aero-client/releases). Every release has a new one, signed with the same key,
  so it installs over the old version.
- **Banner:** `quest/sidequest-banner.png` (2048x370, the logo stays in the middle 500x300).
- **Icon:** `quest/sidequest-icon.png` (580x470). Both are made by `tools/sidequest_art.py` from the pixel logo.
- **Pictures:** screenshots taken in the headset (check them: no glitched blocks).

## Version and download

- **Version Code:** `40400` (4.4.0). Each release adds one step (4.4.1 is 40401); a bigger number tells SideQuest
  to update people.
- **Version Name:** `4.4.0`
- **App Download Url:** `https://github.com/alieljamiy6666/aero-client/releases/download/v4.4.0/AeroClient-Quest.apk`
  (change the version in the link for each release, or connect GitHub Releases on the listing).

## App details

- **Name:** Aero Client
- **Package name:** `io.github.alieljamiy6666.aeroclient`
- **Summary (one line):** A fast, fair-play Eaglercraft 1.12 client you can play in VR, with your hands.
- **Description:**

```
Aero Client is a fast, fair-play Eaglercraft 1.12 client. Play it in a window on your Quest, or press
Enter VR to play in VR at real size.

In VR:
- See the world in real 3D at real size. Look around, lean, crouch and walk around your room for real.
- Left stick walks. Right stick turns (snap or smooth) and scrolls the hotbar.
  A jumps, B sneaks, X opens your inventory, Y opens the pause menu.
- Point and pull the right trigger to break blocks or hit. The grip places and uses items.
  Reach is the same as with a mouse, so it's fair on servers.
- Your items are in your hands, and you can swing your sword to hit mobs.
- Your hotbar, hearts and food are on your wrist, like a watch. Touch a slot to pick it.
- Menus float in front of you on a big screen. Point at them with a laser and pull the trigger to click.
- The launcher works in VR too: each version's place is all around you in 3D, and Play keeps you in VR.
- Comfort settings: seated mode, left-handed, a comfort vignette while moving, snap turn angle,
  and height reset.

Also in Aero Client: over 100 mods you can turn on and off, friends and chat, hosting your world for
friends, replays, photo mode, and it plays with no internet once installed.

Made by AliEljamiy6666. Based on Eaglercraft 1.12 by PeytonPlayz595.
```

## Settings on the listing

- **Devices:** Quest 2, Quest 3, Quest 3S
- **Price:** Free
- **Comfort:** Moderate (the stick moves you; snap turning and the comfort vignette are on by default)
- **Play style:** Standing and seated (VR settings > Height > Seated)
- **Website / source:** https://github.com/alieljamiy6666/aero-client
- **Tags:** Games, Sandbox, Multiplayer, Building

## Making the listing, step by step

1. Test the APK on your own headset first (install it with SideQuest, then App Library > Unknown Sources).
2. Go to the Developer Portal: https://sdq.st/submit and make a new app.
3. Upload the banner and the icon, then fill in the fields from "App details" and "Version and download" above.
4. Turn on **Private Listing** while friends test it: you make invite keys to share, and you can take them back.
5. Add the headset screenshots, then pick the devices, the comfort level and Free from "Settings on the listing".
   The app isn't seated-only.
6. Press **Create Listing** at the top of the page to save, then send it for approval.
7. Later: connect **GitHub Releases** on the listing, so each new Aero release updates SideQuest by itself.

## Installing (for the listing's "how to install" text)

```
1. Turn on Developer Mode for your headset in the Meta Horizon app on your phone.
2. Plug your Quest into your computer and open SideQuest. Allow USB debugging in the headset.
3. Press Install on this page (or drag the APK onto SideQuest).
4. In the headset: App Library > Unknown Sources > Aero Client.
5. Press Enter VR in the game to play in VR.
```
