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

| Browser | Starts | WebGL | Game errors | Menus | Live server status | Singleplayer world |
| --- | --- | --- | --- | --- | --- | --- |
| Chrome | yes | 2 | 0 | OK | OK (real icon, players, message) | OK |
| Edge | yes | 2 | 0 | OK | OK | OK |
| Firefox | yes | 2 | 0 | OK | OK | OK |
| WebKit (Safari's engine) | yes | 2 | 0 | OK | OK | OK |

All four load Aero Client with no errors, show the welcome guide and title
screen correctly, get Youth Center SMP's real icon, player count and
message of the day from the server, and make and run a singleplayer world.

The only thing the browsers complained about was "pointer lock needs a
click": when a world opens, Eaglercraft tries to capture the mouse before
the player has clicked. The browser says no, and the next click captures
it, which is normal. Aero Client now catches that answer quietly so it
doesn't show up as an error.

**The offline file (Step 20):** every build, Chrome opens
`Aero_Client_Offline.html` straight from the disk with all internet blocked.
It starts with no errors, the title screen correctly shows Youth Center SMP as
"Offline", a new world runs (40 FPS on GitHub's computer), and after Save and
Quit the world is still in the list.

**The live site (Step 20):** after every deploy, the `deploy-site` job checks
that https://alieljamiy6666.github.io/aero-client/ serves every file.

**Joining Youth Center SMP for real (Chrome):** one click on the Join card
connected to `wss://YouthCenterSmp.eagler.host`. The player spawned, the
server's scoreboard and "Welcome to the Youth Center SMP" message showed,
AuthMe asked the new player to `/register`, and the Playing Status card
showed the server and the time played. 35.8 FPS on GitHub's computer, which
has no graphics card.

What a brand-new player sees in a browser, in order:

1. **Edit Profile** (pick a name and skin), then Done.
2. **Default Username Detected**, only if they kept the random name.
   Eaglercraft warns that random names may be taken on big servers.
3. **Important!** Eaglercraft's one-time notice that this client wasn't made
   by lax1dude, and that the version text on the title screen shows the
   credits.
4. Aero Client's **welcome guide** (3 pages, or Skip).
5. The title screen, where **Join Youth Center SMP** is one click.

Steps 2 and 3 are Eaglercraft's own screens and stay. Testing showed that
step 3's promise was broken since Step 18 (the version text opened "What's
New" instead of the credits). That's fixed: it opens the credits again, and
"What's New" is a button on the credits screen.

### Frame rate, Low-end preset off and on

Desktop version, busy test spawn (from Step 14), normal settings:

| Setup | FPS | Draw calls per frame |
| --- | --- | --- |
| Stock Eaglercraft | 12 | 1,043 |
| Aero Client defaults | 12 | 792 |
| Aero Client, Low-end preset | 41 | 449 |

In browsers, on GitHub's computers (no graphics card, so everything is drawn
by the processor; a real Chromebook does better), a fresh world, looking at
the same spot for both numbers:

| Browser | Default settings | Low-end preset |
| --- | --- | --- |
| Chrome | 48.9 | 50.0 |
| Edge | 46.9 | 48.1 |
| Firefox | 52.5 | 56.9 |
| WebKit (Safari's engine) | 22.9 | 33.9 |

The gain is small in Chrome, Edge and Firefox because a fresh world with
nothing going on is already easy to draw; the preset matters most in busy
places (see the table above). An earlier run seemed to show the preset
making WebKit slower. That was the test's fault: the first measurement was
looking at the empty sky, which draws nothing. The test now points the
camera the same way (`/tp`) before each measurement.

### 30-minute run

The desktop version ran for 30 minutes on a test world with 24 Aero modules
on, while a script kept it busy: 58 rounds of summoning and removing mobs,
walking, turning, opening and closing the Aero menu and the HUD editor,
pressing module keys (pop-ups), chat messages, day/night changes and F2
screenshots.

- **Memory:** measured every 2 minutes right after a clean-up, it stayed
  between 161 and 218 MB, and was 186 MB at minute 16 and 184 MB at
  minute 30. No leak.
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

## Version 1.1.0 (Step 21): the speed modules

Tested in the desktop runtime on the same test computer (no graphics card,
1166x518), in a new world with the seed `aero21`, looking out over the Roofed
Forest at 1500, 1500 with render distance 8. On this computer the slowest part
is handing the many separate drawings to the (software) graphics, not drawing
pixels, so modules that save pixels or triangles gain less here than on a real
Chromebook or laptop graphics chip.

| Module | What was measured | Result |
| --- | --- | --- |
| Faster Chunk Loading | Time for the whole visible world to be rebuilt | **9.3 s → 4.8 s** (half of it showing after 1.7 s instead of 3.6 s) |
| Render Scale | Frame rate at 100% / 75% / 50% | 14.4 / 15.3 / 16.5 FPS; the HUD and menus stay sharp (checked on screenshots, smooth and sharp) |
| Dynamic FPS | Frame rate with the inventory open, Menu FPS set to 15 | 31 → **15.0** FPS; chat is not slowed down; after 3 minutes without input, **10.0** FPS |
| Auto Render Distance | Render distance with a 30 FPS target | 8 → 7 → 6 → 5 chunks over 72 s as the frame rate rose to 24; back to 8 when turned off |
| Entity Distance | Mobs drawn, set to 32 blocks | 2 → 0 (pigs placed 40-100 blocks away) |
| Food Preview, Hunger & Saturation | Tooltip and hunger bar, holding a steak | "Hunger +8  Saturation +12.8"; saturated shanks glow gold, the 4 shanks a steak would fill blink |
| Password Hider | Typing `/login MySecret123`, then pressing ↑ | Shows `/login ***********`; ↑ gives the command typed before it, not the password |
| FPS Benchmark | A full run | 20 s, camera turns once around, result screen with average and 1% low; the result is kept after restarting |
| Smart Leaves, Fast Biome Colors | Frame rate and rebuild time | Both work (fewer leaf faces; 1 biome lookup instead of 9), but the difference was within the noise on this computer |
| All new modules on together | Errors in the log | None |

In the browsers (GitHub's computers, the run that made the 1.1.0 release),
all four start with no errors, make a world, and are faster with the Low-end
Preset, which now includes Render Scale 75%:

| Browser | Default | Low-end |
| --- | --- | --- |
| Chrome | 37.3 | 41.6 |
| Edge | 37.7 | 42.4 |
| Firefox | 50.6 | 53.9 |
| WebKit (Safari's engine) | 22.8 | 25.3 |

GitHub's computers are not all equally fast (the same build has measured
anywhere from 27 to 49 FPS in Chrome), so only compare numbers from the same
run. The test player is now put in creative mode, because one test world
started in the sea and the player drowned during the measurement.

Two planned modules were dropped after testing because Eaglercraft already
does what they would have done: skipping chunks hidden behind hills, and
skipping chunks hidden in the fog (its OptiFine-based code limits the
visible-chunk search to a circle when fog is on).

## Version 1.2.0 (Step 22): HUD, part 1

Tested in the desktop runtime (1166x518, the smallest common size), seed
`aero21`, with all 11 new modules and most of the older HUD on at once:

| Module | What was done | Result |
| --- | --- | --- |
| Compass Bar | Turned around | Letters slide past, heading shows 0-359° |
| Day Counter | New world | "Day 1 (Daytime)" |
| Session Stats | Drowned once, hit a pig, placed and broke blocks | Deaths 1, Placed 1, Broken goes up by one per block |
| Item Counter | 32 arrows, 64 stone, 3 golden apples, 8 pearls | Each shows with its picture; potions (0) hidden |
| Light Level | Outdoors at noon | 15, green |
| Memory Usage | Desktop runtime | About 160-340 MB, going up and down as Java cleans up |
| Session Timer | Played a few minutes | Counts up; starts again on a new world |
| Reach Display | Hit a pig | "2.36" blocks |
| Scoreboard Editor | `/scoreboard` with 3 players | Moves with the HUD editor, no red numbers; with it off, Minecraft's own scoreboard shows |
| Boss Bar Editor | `/summon wither` | Bar and name under the compass |
| Tab List Editor | Held Tab | Ping "52" in green instead of bars, list on top of the HUD |
| Auto Arrange | Everything on, then Reset Layout | One tidy column on the left, nothing on top of anything; the Item Counter moves beside Minecraft's scoreboard; a dragged element stays put and the rest move around it |

On a small screen with nearly every HUD element on, the HUD editor's example
content (three potion effects, full armor) is bigger than the real thing, so a
few examples can overlap there; in the game itself they don't.

## Version 1.3.0 (Step 23): Chunk Batching and HUD, part 2

**Chunk Batching**, desktop runtime, same Roofed Forest view (render distance
8), turned off and on in the same session:

| | Off | On |
| --- | --- | --- |
| Drawings per frame | 500 | 130 (the world itself: about 440 → 70) |
| Picture | | the same (compared pixel by pixel; only the clock and ping text differ) |
| Frame rate on this computer | 14 | 14 |

This test computer has no graphics chip: every pixel is drawn by the main
processor, so drawing pixels is what limits it, not the number of drawings.
Browsers on real computers and Chromebooks pay for every drawing, which is
what batching saves; the browser test now measures the FPS Benchmark with
batching on and off (see below).

FPS Benchmark in the browser test (GitHub's machines, also without a
graphics chip), batching on (the default) then off, same run:

| Browser | Batching on | Batching off |
| --- | --- | --- |
| Chrome | 42 (1% low 16) | 44 (1% low 15) |
| Edge | 50 (1% low 17) | 50 (1% low 17) |
| Firefox | 41 (1% low 14) | 45 (1% low 21) |
| WebKit (Safari) | 25 (1% low 11) | 27 (1% low 15) |

So on software drawing it makes no real difference (the second run is
usually a little faster anyway, because the game has warmed up). It needs
testing on a real Chromebook, where each drawing is more expensive: run the
FPS Benchmark with Chunk Batching on, then off (Performance tab).

**On a real Chromebook** (the owner's, 2026-12-25, Aero Client 3.8.2, FPS
Benchmark in a singleplayer world, same spot):

| Batching on | Batching off |
| --- | --- |
| 40 FPS average | 39 FPS average |

About the same: batching doesn't slow anything down and draws the world with
far fewer drawings, so it stays on by default. It may help more in busy
places (big builds, villages, lots of chunks in view) than in this test.

**HUD, part 2**, with all 10 new modules on (and Auto Arrange):

| Module | What was done | Result |
| --- | --- | --- |
| FPS Graph | Played at 14-20 FPS | Red bars (slower than 25 FPS), "17 FPS slowest 244 ms" |
| Ping Graph | Singleplayer | "50 ms avg 39 ms", green bars |
| Biome Display | Roofed Forest | Name in green, "Temperate, rains" |
| World Time | `/time set 12000`, `/time set 14000`, daylight cycle off | "6:00 PM", "8:00 PM", "time is stopped" |
| Weather Display | `/weather rain`, `/weather thunder` | Cloud with rain, then "Thunderstorm" with a lightning bolt |
| Nether Coordinates | At 1500, 1500 | "Nether: 187 / 187" |
| Server TPS | Singleplayer | "TPS: 20.0" in green |
| Held Item Info | Sharpness V, Unbreaking III diamond sword | Name in aqua, "Durability: 1561 / 1561", both enchantments |
| Pack Display | No pack | "Pack: Default" |
| Death Coordinates | `/kill` | Chat: "You died at 1500, 94, 1501 in the Overworld."; HUD: the spot and "0 blocks away"; hidden in a new world |

## Version 1.4.0 (Step 24): Render, part 1

Desktop runtime, survival and creative, with most of the new modules on:

| Module | What was done | Result |
| --- | --- | --- |
| Motion Blur | Turned the camera fast | Trees leave a soft trail; the HUD stays sharp |
| Color Filter | Vivid | Stronger greens and blues; HUD and menus unchanged |
| Item Physics | Dropped a diamond chestplate | Lies flat on the ground instead of floating |
| Glint Color | Sharpness V sword | Blue shine instead of purple |
| Custom Sky | Defaults, then sunset colors | Sky and horizon recolored; night still darkens it |
| Custom Fog | Light | Fog starts further away |
| Clear Water | Swam in a deep ocean, on and off | Water is clearer and you see further when on |
| No Hurt Shake | Took damage with it on, then off | On: the view stays level; off: the usual tilt |
| Low Health Warning | Below the set number of hearts | Red glow at the edges, under the hotbar and HUD |
| Hand View | Size 70%, down 10 | Smaller sword, lower |
| Hotbar Style | Switched slots | Rounded dark bar; the blue highlight slides |
| Damage Numbers | `/effect @e[type=pig] instant_damage` | "-6" floats up over the pig and fades |
| Hitbox Colors (now AeroHitbox) | F3+B | White boxes for mobs, red eye line, blue look line |
| Break Progress | Mined a block in survival | "78%" and a bar under the crosshair |

The shader for Color Filter and Motion Blur compiled with no errors, and the
log had no graphics errors.

## Version 1.5.0 (Step 25): Render, part 2

Desktop runtime, creative and survival, turning each module on and off:

| Module | What was done | Result |
| --- | --- | --- |
| Better Grass | Hill with dirt "steps", Off / Fancy / Fast | The dirt stripes on the hill turn green; Fancy keeps dirt where the slope ends |
| Chunk Borders | Looked down from the glass platform | Blue corner posts and rings around the chunk, softer posts at the chunks around |
| Sun & Moon Size | Sun Size 2 | The sun is twice as wide |
| Custom Clouds | Purple tint, 20 blocks lower | Purple clouds just above the player, Fancy clouds still 3D |
| Custom Water Color | A glass pool of water, default color | Water turns teal-blue; turning it off brings back the normal blue |
| Rain & Snow Density | `/weather rain`, Amount 30% | Far fewer rain streaks, the same storm |
| View Bobbing | Walked, Hand 0% | The hand stays still while walking (it moved up to 40 pixels before) |
| Hide Hand | Empty hand | The arm is gone; holding items shows them again |
| Armor Hider | Full armor, Boots unticked, third person | Helmet, chestplate and leggings hidden, boots shown |
| Hide My Potion Particles | Speed potion, high in the sky | Particles 6-9 → 0 |
| No Pumpkin Overlay | Wore a carved pumpkin | The screen is clear |
| No Portal Overlay | Stood in a Nether portal (survival) | No purple swirls and no stretching |

No errors in the log. Note for testing portals: Minecraft closes the chat
while you stand in a portal, so commands typed then turn into key presses.

## Version 1.6.0 (Step 26): Chat

Desktop runtime, singleplayer. Chat messages from "other players" were made
with `/tellraw` (vanilla `chat.type.text` messages and plugin-style text):

| Module | What was done | Result |
| --- | --- | --- |
| Chat Heads | Messages from Steve and from yourself | A face before each message; wrapped lines line up after it |
| Chat Colors | Vanilla messages, one with coordinates | Steve's name aqua, your name gold, red server text unchanged |
| Chat Filter | Words "badword, rude" | "that was a ******* move" |
| Join/Leave Filter | Vanilla "Alex joined the game" and "[+] Notch" | Both hidden |
| Spam Filter | The same message again after a server message, and "!!!!@@@@####" | Both hidden; the server message shown |
| Private Message Alerts | "[Alex -> me] hey, are you online?" | Pop-up "Message from Alex" and a chime |
| Clickable Coordinates | Hovered and clicked "120 64 -340" | Tooltip, then a blue beam with "2300 m" in that direction |
| Chat Search | Ctrl+F, typed "buy" | Only the 2 matching messages, "2 messages"; Escape brought back the draft |
| Emote Picker | Clicked the smiley, picked the shrug, typed `:heart:`, sent | `¯\_(ツ)_/¯ ❤` in chat |
| Chat Logger | `/aerolog` | A text file with every message and its time |
| Quick Replies | Reply 1 on the J key, pressed twice | "gg" sent once (the 3-second wait stopped the second) |
| Chat Size | Width 220 | Long messages wrap at the new width |
| Chat tab | Opened the Aero menu | Chat tab with 21 modules; the moved modules kept their settings |

No errors in the log.

## Version 1.7.0 (Step 27): Utility

Desktop runtime, singleplayer, plus a pretend server for the server features:

| Module | What was done | Result |
| --- | --- | --- |
| Waypoints | B, typed "Base", Enter, walked 40 blocks away | A blue beam with "Base 40 m" over the trees |
| Notepad | N, typed two lines (Enter between them) | Both lines kept; the page saves by itself |
| Command Hotkeys | `/time set night` on J | Pressing J made it night |
| Durability Warning | A diamond sword with 11 uses left | "Almost broken: Diamond Sword" pop-up and a sound |
| AFK Timer | Show After 5 s, then no input | "AFK: 0:14" in the middle at the top |
| Parkour Stopwatch | Pressure plates 8 blocks apart on a stone path | "Ready", then stopped at 1.61 s with "Best: 1.61s" |
| Event Countdown | The default date | "Event in 14d 11h 3m" |
| Compact F3 | F3 | Only FPS, XYZ, Block, Chunk, Facing, Biome and Light; no right side |
| Server Favorites | Clicked the star after a server's name | The star turns gold; favorites move to the top |
| Auto Reconnect | A pretend "Timed out" from test.net, Delay 3, Attempts 2 | "Reconnecting in 3 seconds... (try 1 of 2)", tried twice, then "Not reconnecting: tried 2 times." |
| Quick Rejoin | Pause menu in singleplayer | No Rejoin button (only on servers) |

Found and fixed: pressure plates on glass break straight away (that's
vanilla), which started the stopwatch by mistake in the first test; and after
a finish the stopwatch restarted when you stepped off the end plate, so it now
keeps your time until you step onto a plate again.

No errors in the log (only the expected "can't reach test.net" messages).

## Version 1.8.0 (Step 28): Utility, part 2

Desktop runtime, singleplayer:

| Module | What was done | Result |
| --- | --- | --- |
| Friends List | Opened it from the new "Open Friends List" button in its settings, added Steve and Alex | Steve's chat message gets a green star; Bob's doesn't |
| Inventory Search | Survival inventory, Ctrl+F, typed "mend" | The Mending book and sword are outlined in blue, the rest dims |
| Better Tooltips | Pointed at a damaged iron sword, then at an enchanted pickaxe holding Shift | "Durability: 150 / 250", "Anvil cost: 3 more levels", then "Efficiency V: Mines faster" |
| Clock Alarm | Set to 2 minutes later, label "Dinner time" | The pop-up "Dinner time, It's 07:25." at 07:25 |
| Copy Coordinates | Pressed its key | "Coordinates copied: 1500 94 1500" |
| Server Notes | Selected a server, clicked Notes, typed two lines | Pointing at the server's name shows the notes |
| Recent Servers | Clicked Recent in the server list | "Join a server and it shows up here." (no real server in the test) |
| Screenshot to Clipboard | F2 on the desktop test version | "Couldn't copy" (only browsers can copy pictures); the screenshot is still saved |
| Music Player, Sound Filter, Break Reminder | Need a browser, real sound or an hour of play | They start with no errors; the browser test loads them in every browser |

Found and fixed: a friend's star at the start of a message hid their Chat Head.

No errors in the log.

## Version 1.9.0 (Step 29): PvP visuals and cosmetics

Desktop runtime, singleplayer:

| Module | What was done | Result |
| --- | --- | --- |
| Hats, Wings, Companion Pet, Name Color | Turned on, Nametags "Show Own" on, F5 to the front and back views | Crown, Angel wings, the Aero Bot by the shoulder, a rainbow name |
| Wardrobe | Opened it, clicked the Pets, Name and Wings tabs, picked Fox and Party Hat | The ticks move to the new picks, and the player in third person wears them |
| Custom Hit Particles, Attack Cooldown Style | Hit a zombie with a sword | Particles on the hit; the blue cooldown bar under the crosshair fills back up |
| Kill Effects, Kill Counter | Defeated a zombie, then a pig at night | A lightning flash where the pig was (no fire); "Mobs: 1" |
| Bow Charge Indicator | Drew a bow | "57%", then a green "Full!" |
| Arrow Trails | Shot an arrow upwards | Sparkles behind it |
| Totem Pop Effect | Totem in the off hand, Instant Damage X | "✦ You popped a totem" in chat, the pop-up, and the totem particles |
| Hit Sounds, 1.8 Sword Swing, Trails | Need real sound or are hard to see in a picture | They run with no errors; the browser test loads them in every browser |

Found and fixed: on the client a lightning bolt makes no sound, so the
lightning Kill Effect now plays a soft crack of its own (not the very loud
thunder).

No errors in the log.

## Version 2.0.0 (Step 30): new features and all 150 modules together

Desktop runtime:

| Feature | What was done | Result |
| --- | --- | --- |
| All 150 modules together | A world with every module turned on at once, then each one turned off and on 4 times | "150 on, 0 failed", "150 modules, 0 failed"; 30-40 FPS on the test machine; no errors. With about 50 HUD elements on, the screen is full, so a few boxes overlap (Auto Arrange runs out of free space) |
| Favorites | Clicked the star on 1.8 Sword Swing, then the Favorites page | Gold star, "added to Favorites", the Favorites page shows it; the star is still there after a restart |
| Module Packs | Builder Pack: Turn on, then Turn off | "12/12 on" with a blue edge and "Turn off"; Turn off goes back to how it was |
| Search everything | Searched "own", "show own" and "theme" | Dynamic FPS shows "Setting: Slow Down When AFK"; clicking Nametags opens its settings at "Show Own", which glows; "theme" shows an "Open Theme Maker" button that opens it |
| Theme Maker | Light, Dark, the Grape and Ember panel colors, the accent swatches | Every Aero screen changes right away (Aero menu, settings panel, Profiles, Crosshair Editor); text has no dark shadow in light mode; the night sky, the HUD and pop-ups keep their colors |
| Auto profiles | Linked PvP to `wss://Play.Test.net/`, then joined "play.test.net:25565" (test command) | Switched to PvP with the pop-up "Switched by itself for this server"; a server with no profile changes nothing |
| Crosshair Editor | Picked Circle, drew one more pixel (Mirror copied it), clicked Use It | The circle with the extra pixels, outlined, in the middle of the screen in game |

Found and fixed: in light mode, Eaglercraft's own text renderer still drew
dark shadows and white text (it doesn't use Minecraft's), so it gets the
light-mode colors too. Dark colored backgrounds (like a picked option) now
turn into light tints in light mode, so their text stays readable.

No errors in the log.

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
10. **Title screen:** the version text opened "What's New", but Eaglercraft's
    first-start notice tells players it opens the credits. It opens the
    credits again, with a What's New button there.
11. **Browsers:** opening a world showed a "pointer lock needs a click"
    error in Edge, Firefox and Safari's engine. It was harmless (the next
    click captures the mouse), but it's now caught quietly.

Retested after the fixes: every screen size again, the settings tests, and
the browser tests on every build.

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

## Version 2.1.0 (Step 31): setup screen and Aero accounts

Server: `node --test worker/test/*.test.mjs`, 12 tests, all pass: sign up,
log in, log out, `/api/me`, passwords stored scrambled (PBKDF2), username and
password rules, the same answer for a wrong password and an unknown user, 10
wrong logins wait 15 minutes, 5 sign-ups per address per hour, the recovery
code resets the password once and ends old logins, changing the password
ends the other logins, deleting the account frees the name, logins end after
60 days, and bad requests are refused.

Desktop runtime against the test server (`worker/test/devserver.mjs`):

| What | Result |
| --- | --- |
| First start after updating | The setup opens on the title screen: Welcome, Account, Play, Look, Done |
| Sign up with two different passwords | "The two passwords don't match." |
| Sign up | The recovery code page; Next does nothing until "I saved my recovery code" is ticked; the in-game name became the account name |
| What do you play: PvP + Building | "Modules turned on: For PvP, Building." |
| Pick a look: Light + Purple | The setup turned light and purple right away |
| Done page | Account, what you play and the look listed; then "What's new" (an updated player) |
| Aero Settings | "Aero Account: AliEljamiy6666" |
| Change password | "Password changed"; the old password no longer logs in |
| Log out, then log in | Wrong password: "Wrong username or password."; right one: "Welcome back, AliEljamiy6666!" (typed in small letters, shown as made) |
| Forgot password | The recovery code typed in small letters with spaces worked, and a new code was shown |
| Delete account | Needs the password and a click (Enter does nothing); the account was removed from the database |
| No server set up | "Aero accounts aren't set up on this copy of Aero Client yet" and the guest button |

The browser test now goes through the setup screen, and in each browser makes
a real account on a test server, so the web request code is checked in
Chrome, Edge, Firefox and Safari's engine.

## Version 2.2.0 (Step 32): the Aero Launcher

Chrome (1280x720 and a phone-sized 420x800), from a local copy of the site:

| What | Result |
| --- | --- |
| Opening the site | The launcher: 1.12.2 picked, "Plays now", Launch, Offline file, and three version cards; no errors |
| Clicking the 1.20 card | The background fades to the cherry picture; "Coming soon"; Launch is greyed out |
| Versions page | Three versions with what's in each; only 1.12.2 can launch |
| What's new page | The latest entries from the in-game changelog |
| Light look | The whole launcher turns light |
| Phone size | The menu moves under the logo; the cards scroll sideways |

The browser test (every build) opens the launcher in Chrome, counts the
version cards, clicks Launch and checks the game page opens.

## Version 2.3.0 (Step 33): Aero mods and Your background

Desktop test build, a creative world with a cow, a creeper, a villager named
Bob, an armor stand and a dropped diamond:

| What | Did | Result |
| --- | --- | --- |
| Settings carry over | Started with settings saved under the old names | Hitbox Colors' colors, Nametags, Time Changer and Toggle Sprint's settings and HUD spot all loaded under the new names; Hitbox Colors users stay on "Toggled" (F3+B), as before |
| AeroHitbox | Show Condition: Always | Boxes on everything without F3+B: creeper red, cow and villager white, diamond yellow, armor stand off until turned on |
| AeroHitbox | Sides, Hover Color, Armor Stands on | See-through sides; the creeper turned green while looked at; purple box on the armor stand; no stray diagonal lines |
| AeroNametag | Background Color dark blue | Bob's name on a blue box, the same brightness at night |
| AeroWeather | Snow, Thunder, Clear | Snow falls in a rainy forest; Thunder darkens the sky; Clear hides it. Weather Display still shows the real weather |
| AeroTime | Real Time, Fast Day (30 seconds a day) | Morning at 8 AM; day to night in a few seconds |
| AeroBlur | Pause menu, inventory, chat | The world behind the menu and the inventory is blurred; chat is not |
| Aero+ | Two Aero accounts on a test server, "SamPlays" next to you on the same server | SamPlays shows the blue Aero badge, a crown and angel wings; the server sees your look; Share My Look off removes you right away; Show Aero Badge off hides the badge |
| All 159 modules on | Pause menu, inventory, third person | "159 on, 0 failed", no errors |

Server tests: `node --test test/*.test.mjs` passes 17 of 17 (5 new for Aero+:
same server only, opt-out, gone after 3 minutes, needs a login, checks what
it's sent, rate limit, forgotten on logout and delete).

Launcher (Chrome): **Your background** in the gear menu. A picked picture
shows behind the launcher and in the small preview, stays after reloading,
a text file is refused ("That isn't a picture..."), and **Use the default**
brings the pixel scene back. The browser test now does this too, before
clicking Launch.

## Version 2.4.0 (Step 34): the new launcher

Chrome (1280x720), a copy of the website with a stand-in for the game (the
real game only builds on GitHub), and the local test Aero server:

| What | Result |
| --- | --- |
| Opening the site | The loading bar, then the setup's Welcome page |
| Account page | "Make an account" / "Log in", "Play as a guest"; a bad username says "Usernames are 3 to 16 letters, numbers or _ (no spaces)." |
| Making an account | The recovery code page; Next without ticking "I saved my recovery code" says to save it first; then All Done! and the launcher |
| The account | Saved where the game reads it (name, login, "use this name in the game") |
| Home | 1.12.2 picked, Launch, three version cards (two "Coming soon") and the "all versions" tile |
| Versions, version page | Cards and the side panel (Launch, View →); Overview with the stats, Mods, Settings |
| Browse | 12 mods a page, 9 categories with counts, search ("aero" finds the Aero mods), cards or a list; switching AeroBlur off changed the game's own settings |
| Stats | Five tiles and both charts (with test numbers); Day/Hour and 2W/1M/3M switch |
| Launch | "Loading Eaglercraft 1.12" → "Starting Up Eaglercraft 1.12" with Loading fonts... Ready → the game; the launcher fades away (about 5 seconds with the stand-in) |
| Downloads | The game files were downloaded in the background while on the launcher, and the game got them from there |
| Offline file (no internet) | Same loading bar and setup ("Aero accounts aren't set up on this copy", Play as a guest), the launcher (no "Download the offline file" link), Launch → Loading → Starting Up → the game |
| No errors | None in the page |

Desktop test build: the game's setup starts at "What do you play" (with a
Skip setup button) when the launcher already did the account, and play
stats counted 1 minute in a world, on Friday at 12.

The browser test now goes through the whole website in Chrome (setup with a
real account on the test server, the pages, Your background, Launch, the
game starting), and through the offline file's launcher.

On GitHub (real game, v2.4.0 test build): Chrome went loading bar → setup
(account made on the website) → launcher (3 versions, Browse 152 mods,
Stats) → Launch → "Loading Eaglercraft 1.12" → "Starting Up Eaglercraft
1.12" → the game in 11 seconds; the offline file did the same with no
internet. 0 errors in every browser. That run also found that the launcher
used the wrong storage name, so the game didn't see the website's account;
fixed before the release.

## Version 2.5.0 (Step 35): the game's setup and the new main menu

Desktop test build (1166x518, GUI scale 2, like the browser test):

| What | Result |
| --- | --- |
| A new player, no launcher | Welcome → Account ("Play as a guest" when there's no Aero server) → **Look & Feel** → **Mods** → **Motion Blur** → **All Done!** → the main menu |
| After the launcher's setup | Straight to Look & Feel (the account part is skipped) |
| Look & Feel | Dark/Light switch the look at once; Aero Glass / Minecraft pick the button style; GUI Scale slider with "Auto" |
| Mods | AeroSprint, Keystrokes and AeroBlur turn on and off |
| Motion Blur | Disabled / Performance / Quality cards; the strength slider and its preview |
| Light look | The setup's colors turn light, the sky and the pictures keep their colors |
| Main menu | Logo and the five buttons in the middle, Quickplay on the left (Youth Center SMP, "All servers..."), your player, account list (Edit profile, Aero Account, Classic menu), Host World, Social, Cosmetics on the right, five corner buttons |

The browser test's clicks moved with the new layout (Singleplayer, Aero
Settings, the setup's Next and Finish, and Quickplay for the optional Youth
Center SMP join).

## Version 2.6.0 (Step 36): the new mods menu and 7 more mods

Desktop test build (1166x518, GUI scale 2, like the browser test):

| What | Result |
| --- | --- |
| Right Shift | Sidebar (Edit HUD, Mods & Options, Personalization, Aero Client, your face and name), back/forward, title and count, search, close; chips and tiles |
| Sidebar links | Edit HUD, Packs, Profiles, Keybinds, Benchmark, Themes, Cosmetics, Preferences, Changelog and Credits all open; Escape comes back to the menu |
| Tiles | A click turns the mod on/off (the name bar turns blue / gray); the gear or right-click opens its settings; the star adds it to Favorites |
| Settings page | Fills the right side; a line under each setting; AeroHitbox shows 5 tabs and each tab shows only its settings; "Reset to defaults" on every tab |
| Back / forward | Back closes the settings page and goes to the list; forward opens it again |
| Search "chunk batching" | One tile; the browser test's click spot turns it off and on |
| TNT Timer | "1.9s" above lit TNT, going from green to red |
| Loot Beams | Aqua beam for a golden apple, purple for an enchanted one, yellow for a bottle o' enchanting, white for a diamond with "Common Items" on |
| Nick Hider | Chat said "...inventory of Ali" instead of the real name; the name box in Edit Profile still shows the real name |
| Screen Tweaks | The world shows through behind the inventory |
| Smooth Scrolling | The language list glides 3 rows over about half a second |
| All 159 modules on | "159 on, 0 failed", settings tests all OK, no errors |

The browser test's clicks for the menu moved with the new layout: search
clear (1046, 40), first tile (378, 200), close (1094, 40), Benchmark
(124, 259) and Preferences (124, 365) in the sidebar.

## Version 2.7.0 (Step 37): HUD Design Studio and the Themes page

Desktop test build (1166x518, GUI scale 2):

| What | Result |
| --- | --- |
| Click Keystrokes in the HUD editor | The studio opens on the right: close, search, "HUD Design Studio", "Keystrokes / Aero Client", Settings and Designer tabs |
| Settings tab | POSITION (Reset Position, Lock Position), SCALE, BACKGROUND, VISIBILITY (4 switches), GENERAL (Keystrokes' own settings, its toggle key) |
| Designer tab | SHAPE (Corner Rounding, Border); COLORS shows when the background is on |
| Search "show" | Only the settings with "show" in their name, from both tabs, under their headings |
| Toolbar | Settings, hide, lock, remove under the element; lock hides the resize corner and stops dragging |
| Escape | Leaves the search box, then closes the studio, then leaves the editor |
| Themes page | 4 looks with pictures in their real colors; Aero Glass Light turns the menu light; the accent swatches and Animations switch work |
| All 159 modules on | "159 on, 0 failed", settings tests all OK, no errors |

Found while testing: the Test Module already had a setting called "Border
Color", so the client refused to start with the new HUD settings. It's now
called "Frame Color" (the client checks for twin setting names at startup).

## Version 2.8.0 (Step 38): Aero Social, group chats, calls

Server (`cd worker && node --test test/*.test.mjs`): 33 tests pass, 16 of them
new: friend requests (and a request back accepts it), blocking (looks like the
player isn't there), direct messages and the 200-message limit, the message
rate limit, group chats (24 people at most, leaving, renaming), reports,
deleting an account, status and skin, previews, calls (only friends, only when
online), the relay settings, and pictures (who can see them, fake files and
files that are too big are refused).

Desktop test build (1166x518, GUI scale 2) with a local test server and bot
accounts:

| What | Result |
| --- | --- |
| Social button | The chat list (Search Chats, +, faces, last message, unread badges), and the Friends page on the right |
| Friends page | Online / All / Pending tabs, the green Add Friend, message / call / ... on each friend, 12 px from the edge |
| Open a chat | Header with face, name, status, call / screen / ... buttons; messages with faces, names, times; long ones wrap |
| A group chat | Header with add / members / rename / leave; "AliTest made the group" note |
| Emoji picker | 7 tabs, 9 across; a click puts the emoji in the message box; the message shows it inline in the chat and the list |
| Picture and GIF from a bot | The picture shows in the chat (click: big view, click again: closed); the GIF moves; the list says [GIF] |
| + (new group) | Create group chat window: search, tick boxes, "2 selected (3/24)", green Create; the new group opens and its name is the members' names |
| Accept a request, then chat | Accepting from Pending makes the bot a friend; its message, picture and GIF come in live; the reply with an emoji gets to the bot |
| P in a world | Opens Social; P again closes it |
| All 160 modules on | "160 on, 0 failed", settings tests all OK, no errors |

Browser (Chrome, with Chrome's pretend microphone and screen): the emoji come
out in the computer's own color emoji style. `tests/browser/calls.mjs` (two
pages, same live connection and relay settings as the game): ringing, both
sides connect, the shared screen shows, sound both ways, stopping the share,
hanging up, and a stranger can't call: passed 3 times in a row. The browser
test on GitHub now also accepts a friend request in the game, gets a message,
picture and GIF, sends an emoji back (every browser), and makes a voice call
from the game (Chrome).

Found while testing:
- Emoji and GIFs came out with red and blue swapped (the game's textures want
  the other order); fixed.
- Stopping a screen share sometimes took more than 10 seconds to disappear on
  the other side (2 of 3 runs); the sharer now tells the friend straight away.
- A new group didn't open by itself when the list was still loading; it now
  opens as soon as the list has it.
- The "Send Friend Request" button was narrower than its words; it fits now.

## Version 2.9.0 (Step 39): Friends Party

Server: 40 tests pass, 7 of them new: inviting (friends only), joining, the
8-person limit, leaving and the next leader, kick and promote (leader only),
the leader's Play (only real server addresses, sent to everyone else), voice
details only between people in the party's voice chat, going offline (out of
voice, shown offline), dropping out after 10 minutes offline, invites running
out, declining, and deleting an account.

Browser (`tests/browser/party.mjs`, three Chrome pages with Chrome's pretend
microphone): everyone connects to everyone, B hears A talking, muting A
makes A quiet, C leaving drops C for the others, C comes back, someone not in
the party can't reach it, no page errors. Passed 3 times in a row.

Desktop test build (1166x518, GUI scale 2) with a local test server and bots:

| What | Result |
| --- | --- |
| Main menu | Party bar bottom left with "Press P to open Social"; play panel bottom right with Singleplayer / Multiplayer, the server, its status, Play and Recent |
| SamBot invites you | The bar shows "SamBot invited you" with join and no; join puts you in the party (bar: SamBot with the leader line, you) |
| + on the bar | A list of online friends who aren't in the party; picking ZoeBot invites her; she joins and her face shows up |
| SamBot (leader) presses Play | "Joining Test Server with the party" and the game goes there by itself (from the menu) |
| Same, while you're in a world | A pop-up says where the party went; Play on the main menu is set to that server |
| SamBot makes you leader | "You lead the party now"; the Play tooltip says it takes your whole party |
| Recent | The list opens upward; All servers... opens the server list |
| P on the main menu | Opens Social; the party shows above your name; ... on a friend says "Invite to party" (or "In your party") |
| Invite in Social | "SamBot's party" with join and no above your name; join works |
| All 160 modules on | "160 on, 0 failed", settings tests all OK, no errors |

The browser test on GitHub now also has the helper invite each browser's
account to a party and joins it from the game.

## Version 2.9.1: the party like the photo

Desktop test build (1166x518, GUI scale 2), local test server and bots:

| What | Result |
| --- | --- |
| Main menu, no party | "Press P to open Social" box, your card (AliTest / You / speaker), invite; Quickplay, Host World, Social, Cosmetics on the left; the play panel under your account with Singleplayer / Multiplayer, the server's picture, name and status, Play, and Recent tiles + All |
| SamBot invites you | A "SamBot / invited you to their party" card with join and no; join puts you in the party |
| In the party | Your card, SamBot (leader line) and ZoeBot's faces, invite, leave |
| Social button (now on the left) | Opens Social; the party shows above your name with a leave button |

Server: 41 tests pass (one new: someone who never opened the game isn't
dropped from a party straight away).

## Version 3.2.2: the bug hunt

Desktop self-test (`-Daero.selftest=1`, or `=menus` for the menus only): it
builds 29 Aero screens at 8 sizes (320x240 to 960x540) and checks no button
is off the screen or on top of another, opens each one, then in a flat
creative world turns each of the 161 mods on, tries every on/off, choice and
slider setting, turns everything on at once and opens the in-game screens.
It writes `SELFTEST PROBLEM ...` lines; a test script takes a picture at each
`SELFTEST SHOW` line.

| What | Before | After |
| --- | --- | --- |
| Button layout, 29 screens x 8 sizes | Profiles: 9 buttons off the screen; main menu: buttons on top of each other | 0 problems |
| Every mod and setting in a world | no errors | no errors |
| Emoji (browser log) | "using the plain emoji font (TypeError ... NaN)" in all 4 browsers | the script's names can't clash any more |
| Browser test "World" column | no, no, no, no (but the step passed) | the step fails if a world doesn't load |

## Version 3.2.4: Host World in a background tab

Playwright always keeps its pages "visible", so the hidden-tab test
(`tests/browser/hiddentab.mjs`) drives plain Chrome through its DevTools port
and opens a second tab in front of the game. Checked by hand with the 3.2.3
website build plus the keep-awake script taken from the game code:

| What | Keep-awake off | Keep-awake on |
| --- | --- | --- |
| Main menu, hidden 7 minutes (a 50 ms page timer) | Chrome slows it (once a second, once a minute after 5 min) | 290 runs every minute, minutes 1 to 7 |
| In a world, hidden 20 s | 0 worker wake-ups | 97 (about 5 a second) |
| Coming back | pause menu opens (normal), clicks land | pause menu opens, "Save and Quit" lands |

## Version 3.3.0: Safety and Chromebook

Desktop self-test (`-Daero.selftest=1`), 0 problems:

| What | Result |
| --- | --- |
| Report a Bug and the backup reminder, at 8 screen sizes (320x240 and up) | buttons fit, nothing off screen |
| Auto-tune, first time in a world | measured 62 FPS (cap 60): "your settings fit", nothing changed |
| Leave the world like Save and Quit (after 9 minutes) | the backup reminder opened |
| Download Backup | a 262 KB `.epk` (EAGPKG v2.0, `epk/world1122`) in the downloads folder, "World backed up" message |
| Errors in the game log | none |

Privacy filter checked by hand: IPv4 and IPv6 addresses, `ws://` server
addresses, e-mails, link details after "?", `nsec1` keys, 64-character keys
and your names are hidden; `ubuntu0.24.04.1`, clock times like `10:42:11` and
`1.12.2` stay.

## Version 3.4.0: Your worlds

Desktop self-test, 0 problems:

| What | Result |
| --- | --- |
| Session recap, World list, World options, Send a world, Storage at 8 screen sizes | buttons fit |
| The world's picture | taken 10 s after the world loaded (64x64 icon.png), shown in the world list |
| Take Picture (Menu Background) | six sides saved; the main menu shows the world upright, slowly turning |
| Leave the world | Session Recap card, then the backup reminder, then a real backup |
| AeroHitbox, Show Condition Always (hitbox test mode) | boxes and eye lines on the villager and mobs |

The browser test now also makes a backup of the offline file's world (Edit,
Download Backup) and checks that the world is still in the list afterwards
("World list: N worlds" in the log).

Desktop-only note: once the desktop version starts its world worker, the
desktop's own world list reads a different folder and looks empty; the
browser version runs the worker separately and isn't affected.

## Version 3.5.0: Friends

| What | Result |
| --- | --- |
| Share a waypoint, Mini-games, Host World game modes screens at 8 sizes | buttons fit |
| Game modes alone (desktop "games" run) | Hide and Seek: teams made, seeker blinded, ends, teams removed; Build Battle: plot marker, voting, winner; Race: countdown, finish, places. No failed commands |
| Mini-game rules (a small Java test) | Tic-Tac-Toe diagonal win, taken spot, draw; Connect Four vertical, horizontal and diagonal wins, full column |
| Shared waypoint message | "[Waypoint] My Base at hill @ 120, 64, -340 (Nether)" made and read back; normal chat and broken lines ignored |

## Version 3.6.0: Building

| What | Result |
| --- | --- |
| Build Tools in a real world (desktop "build" run), checked block by block | Fill: 100 of 100 stone bricks; Hollow Box: 18 air inside, 82 glass; Undo: 100 back; Copy and Paste: 100; Undo the paste: 0; Replace: 100 planks; Walls: 64; Clear: 100 air; Mirror: a placed gold block copied to the other side, and breaking it breaks the copy |
| Mirror and a block the world says no to | not copied (it waits 5 ticks to see the block stay) |
| Item Guide | piston recipe, iron ingot (2 recipes and smelting), diamond (where to find, smelting), search "torch", G over an item in the creative inventory opens it |
| Skin Editor | painting with Mirror (a stripe across the face), the Face view, Save: a new custom skin, worn |
| Item Guide, Skin Editor and Build Tools screens at 8 sizes | 43 screens, buttons fit and don't overlap |
| Game modes (desktop "games" run) | the host is back in creative after the games (before the fix: survival) |
| Pictures | the bigger 1720 x 830 test screen; every picture checked for glitched blocks |


## Version 3.7.0: Fun and look

| What | Result |
| --- | --- |
| Photo Mode (desktop "fun" run) | camera circles you, HUD and hand hidden, the world sharp (no menu blur); a photo with Old Photo, Instant Photo and dark corners saved to the gallery; Photo Mode off afterwards |
| Daily Challenges | placing a real block counts; finishing a challenge marks it done and gives the First Step badge |
| Seasonal Events | Dec 25 is Winter Wonderland; its three challenges unlock the Santa Hat (worn in the picture) |
| Accessibility | Easy-Read Text and High-Contrast Menus on the Challenges screen |
| Controller (a pretend controller) | left stick walked 4 blocks, right stick turned 84 degrees, X opened the inventory, the menu cursor moved, B closed it |
| New screens at 8 sizes | 46 screens, buttons fit and don't overlap (the narrow photo preview was fixed) |
| Pictures | the 1720 x 830 test screen; every picture checked for glitched blocks |

## Version 3.8.0: Replays

| What | Result |
| --- | --- |
| Instant Replay (desktop "replay" run) | 14 s kept, with you, the mobs and the gold pillar's 3 block changes |
| Watching | at the start the pillar is gone, at the end it's back; ghosts of you and the mobs move as recorded; the real ones are hidden |
| Cameras | You, Around You and Free (own world) all draw the world and the ghosts |
| After watching | the pillar is still there, the camera is back on you, the HUD is back |
| Saving | Save Clip keeps it (3 KB); it opens again from Replays; an F8-style recording is saved |
| Found and fixed while testing | the first seconds after joining recorded you at the spawn; ghosts that walked into another chunk weren't drawn; the menu blur and the pet showed in replays |

