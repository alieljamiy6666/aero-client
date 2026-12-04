# Testing Aero Client

This is how Aero Client 1.0.0 was tested in Step 19, what was found and
fixed, and a checklist for the things that need a real person, a real
device or the real server.

## How it's tested

- **In real browsers, on every build.** After GitHub builds the web version,
  a second job (`browser-tests` in `.github/workflows/build.yml`) opens it in
  **Chrome, Edge, Firefox and WebKit** (WebKit is the engine inside Safari).
  It clicks through the name screen, the welcome guide, the title screen and
  Aero Settings, makes a singleplayer world, and measures the frame rate with
  the Low-end preset off and on. Any page error fails loudly in the log, and
  the log has a results table plus small screenshots. The script is
  `tests/browser/smoke.mjs`. GitHub's computers have no graphics card, so
  these frame rates are a "very slow computer" worst case.
- **Joining Youth Center SMP for real** is a separate, hand-started test: on
  the Actions tab, press *Run workflow* and tick *join_featured*. It joins
  the server once in Chrome. It never runs on its own, so the server doesn't
  get a test player on every build.
- **The desktop version** (same game code) was used for everything else:
  settings, profiles, screens at different sizes, and a 30-minute run.

## Results

### Browsers

| Browser | Starts | WebGL | Errors | Title screen & menus | Live server status |
| --- | --- | --- | --- | --- | --- |
| Chrome | yes | 2 | 0 | OK | OK (real icon, players, message) |
| Edge | yes | 2 | 0 | OK | OK |
| Firefox | yes | 2 | 0 | OK | OK |
| WebKit (Safari's engine) | yes | 2 | 0 | OK | OK |

All four load Aero Client with no errors, show the welcome guide and title
screen correctly, and get Youth Center SMP's real icon, player count and
message of the day from the server.

Browser-only behavior found: after the name screen, the browser version also
shows Eaglercraft's **"Default Username Detected"** screen when you keep the
random name. That's Eaglercraft's own screen (it warns that random names may
be taken on big servers). It's one extra click for a brand-new player.

### Frame rate, Low-end preset off and on

Desktop version, busy test spawn (from Step 14), normal settings:

| Setup | FPS | Draw calls per frame |
| --- | --- | --- |
| Stock Eaglercraft | 12 | 1,043 |
| Aero Client defaults | 12 | 792 |
| Aero Client, Low-end preset | 41 | 449 |

Browser numbers from GitHub's computers (software graphics) are in the
`browser-tests` log of each build.

### 30-minute run

The desktop version ran for 30 minutes on a test world with 24 Aero modules
on, while a script kept it busy: 58 rounds of summoning and removing mobs,
walking, turning, opening and closing the Aero menu and the HUD editor,
pressing module keys (pop-ups), chat messages, day/night changes and F2
screenshots.

- **Memory:** after each clean-up it stayed between 165 and 223 MB, and was
  at 190 MB at both minute 16 and minute 30. No leak.
- **Frame rate:** the same at the end as at the start (6-7 FPS on the test
  computer, which has no graphics card). It dropped for a while in the
  middle only because other test games were left running on the same
  computer; once they were closed it went straight back.
- **Crashes / errors:** none from Aero Client.

### Settings and profiles

Tested automatically inside the game:

- Saving: changes are saved and still there after a restart.
- 13 kinds of broken settings files (empty, not JSON, cut in half, wrong
  types everywhere, missing profile, bad module values, bad colors, bad
  profile names, 50 profiles, a newer version, 20,000 nested brackets): the
  game never crashed, always started with usable settings, and every value
  was back in range. Whenever a file couldn't be used, it was kept as a
  backup. With 50 profiles, the first 8 are kept (the limit).
- Importing 11 kinds of bad profile codes: the 8 that aren't real profiles
  are refused with a clear message. The 3 real profiles with odd names (too
  long, blank, a number) are added under a safe name. A real export imports
  back as a copy.
- Switching profiles: each profile keeps its own module settings.
- The 8-profile limit, duplicate names and empty names are refused.

### Screen sizes

Every Aero screen (title, welcome guide, What's New, credits, Aero Settings,
keybinds, profiles, cosmetics, screenshots, server info, server list, Aero
menu, HUD editor, in-game HUD) was checked at:

- 320x240, the smallest size Minecraft allows
- 480x270 and 683x325 (laptops and Chromebooks)
- 960x540 and 1920x1080 (a big screen with a small GUI scale)

## Bugs found and fixed

1. **Title screen, small screens:** the logo overlapped the player card. The
   logo now moves below the card, or gets a little smaller.
2. **Title screen, small screens:** "Resources copyright Mojang AB" ran into
   the credit line. It now says "© Mojang AB" when space is tight.
3. **Aero Settings, smallest screens:** the Done button was cut off the
   bottom. The screen now packs its buttons tighter there.
4. **Server Info, singleplayer:** the game's own small TPS text sat on top of
   the Server Info box. Server Info now shows the TPS itself (instead of
   "Players: 1"), and the small text is hidden while it's on.
5. **Screenshots:** with "Also Download" on, F2 gave a pop-up *and* a chat
   line. Now it's just the pop-up ("Downloaded too").
6. **Pop-ups in a bottom corner** could cover the hotbar on narrow screens.
   They now stay above it.
7. **Settings backup:** if the saved settings were readable but unusable,
   they were replaced without a backup. They're now always backed up first.
8. **Desktop version only:** closing any menu logged "GLFW Error: Invalid
   key 0" for keys with nothing set and for mouse buttons. Those are skipped
   now.
9. **Keybinds list:** Zoom (C) showed as a red clash with Minecraft's
   Creative "Save Toolbar" key, which is harmless. It's now a grey note, not
   a clash.

## Checklist for a real person

Things that need a real device or the real server. Tick them off as you go.

### Devices and browsers

- [ ] Chromebook: open the website, play a world for 10 minutes, check the
  FPS with the Low-end preset off and on (Right Shift → gear → Low-end
  Preset).
- [ ] Safari on a Mac or iPad (real Safari, not just its engine).
- [ ] Chrome or Edge on Windows, with sound on: music, click sounds, pop-up
  sound (Notifications → Sound).
- [ ] The offline download (`Aero_offline.html`): open it from the
  computer's files and check that it starts.

### Youth Center SMP, one game at a time

Join with the Join button on the title screen, then for each game:

- [ ] **Parkour:** Toggle Sprint and Keystrokes work while jumping; the FPS
  counter stays steady.
- [ ] **Bedwars:** Nametags show team colors; Hit Color and Combo Counter
  work in fights; Armor Status updates when you buy armor; the shop menu
  opens normally.
- [ ] **KitPvP:** Old Animations, Hit Color, Combo Counter and the custom
  crosshair work in a 1v1 duel; CPS Counter counts clicks.
- [ ] **Floor is Lava:** with lots of particles, Particle Limit keeps the
  FPS up; nothing else looks wrong.
- [ ] **OneBlock:** breaking blocks quickly doesn't drop the FPS
  (Particle Limit, Smart Chunk Updates).
- [ ] **Pillars of Fortune:** random items show correctly in Armor Status
  and the hotbar.
- [ ] Everywhere: chat (timestamps, stacking, mentions of your name), rank
  prefixes in chat and the tab list, Auto GG at the end of a game, the
  Playing Status card, and F2 screenshots.
