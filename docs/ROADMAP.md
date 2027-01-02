# Aero Client roadmap: 150 modules

Aero Client 1.0.0 has 38 modules. This plan adds 112 more, for **150**, plus
new features, in 10 steps. Each step is built, tested in every browser and
released as a new version (1.1.0, 1.2.0, ...), so players get it right away.

**All 10 steps are done.** Aero Client 2.0.0 has all 150 modules and the new
features from Step 30.

Every module is **fair play**: nothing that gives an advantage other players
can't have. Left out on purpose: X-ray, reach or hitbox changes,
auto-clickers, freecam, and minimaps that show other players.

Sodium and AppleSkin are mods for other versions of Minecraft, so they can't be
added as they are. Aero Client gets its own versions of what they do, with
credit to them for the idea.

## Step 21: FPS boost, AppleSkin-style hunger, Password Hider (13) → 51 modules, v1.1.0 ✅ done

A new **Performance** category, with **Render Scale**, **Faster Chunk
Loading**, **Dynamic FPS**, **Auto Render Distance**, **Entity Distance**,
**Block Entity Distance**, **Smart Leaves**, **Fast Biome Colors**,
**Animated Textures** and **Sky & Clouds**; **Hunger & Saturation** and
**Food Preview** (AppleSkin's ideas); **Password Hider**; and the **FPS
Benchmark** (20 seconds, in the Aero menu).

Changed from the first plan, after testing: "Smart Culling" and "Fog Culling"
were dropped because Eaglercraft already does both (its OptiFine-based code
skips chunks hidden behind hills and in the fog). "Memory Saver" was dropped
because there was nothing real for it to save in a browser. In their place:
Smart Leaves, Fast Biome Colors and Auto Render Distance. Password Hider was
added (asked for), and Language Quick Switch moved out of Step 28 so the total
stays 150.

## Step 22: HUD, part 1 (11) → 62, v1.2.0 ✅ done

Compass Bar, Day Counter, Session Stats, Item Counter (arrows, blocks,
potions), Light Level, Memory Usage, Session Timer, Reach Display, Scoreboard
Editor, Boss Bar Editor, Tab List Editor.

Added after testing: **Auto Arrange**, because with many HUD elements on, the
new ones landed on top of the old ones. Light Level uses the light Minecraft
1.12 checks before a monster spawns (torches or daylight, whichever is
brighter), not only torch light.

## Step 23: HUD, part 2 (10) and Chunk Batching → 73, v1.3.0 ✅ done

FPS Graph, Ping Graph, Biome Display, World Time, Weather Display, Nether
Coordinates, Server TPS, Held Item Info, Pack Display, Death Coordinates.

Changed from the first plan: "Server Address" and "Player Counter" became
**Nether Coordinates** and **Server TPS**, because Server Info already shows
the address and the player count. **Chunk Batching** was added (asked for:
"make the FPS like Sodium"), the main idea of Sodium written for browsers. To
keep the total at 150, Step 25 drops Star Brightness.

## Step 24: Render, part 1 (14) → 87, v1.4.0 ✅ done

Motion Blur, Item Physics, Glint Color, Custom Sky, Custom Fog, Clear Water,
No Hurt Shake, Low Health Warning, Hand View, Hotbar Style, Damage Numbers,
Hitbox Colors, Color Filter, Break Progress.

Changed from the first plan: "Shiny Potions" became **Color Filter**,
because potions already shine in Minecraft 1.12 (they only stopped in later
versions). Damage Numbers show for mobs only, never for players, so it stays
fair.

## Step 25: Render, part 2 (12) → 99, v1.5.0 ✅ done

Chunk Borders, Armor Hider, Hide My Potion Particles, Custom Clouds, Sun &
Moon Size, Hide Hand, Rain & Snow Density, No Pumpkin
Overlay, No Portal Overlay, Better Grass, View Bobbing, Custom Water Color.

Notes: Armor Hider and the potion particle option only change what you see
(the armor still protects, and other players still see your swirls). No
Portal Overlay leaves the Nausea wobble alone, since that comes from a potion
effect, not from standing in a portal.

## Step 26: Chat (14) → 113, v1.6.0 ✅ done

Chat Filter, Chat Search, Chat Style, Private Message Alerts, Emote Picker,
Chat Logger, Chat Heads, Clickable Coordinates, Join/Leave Filter, Spam
Filter, Chat Colors, Chat Size, Chat Scroll Speed, Quick Replies.

Notes: the chat modules got their own Chat tab. Clickable Coordinates only
marks places someone wrote in chat (like a waypoint you were given), and
Quick Replies waits 3 seconds between messages so it can't be used to spam.

## Step 27: Utility, part 1 (12) → 125, v1.7.0 ✅ done

Command Hotkeys, Auto Reconnect, Waypoints, Durability Warning, AFK Timer,
Compact F3, Fullscreen Key, Server Favorites, Quick Rejoin, Notepad, Parkour
Stopwatch, Event Countdown.

Notes: the modules got their own Utility tab. Waypoints only show places you
saved (no player or ore finding), and Auto Reconnect never rejoins after a
kick or ban, so it can't be used to get around a server's moderators.

## Step 28: Utility, part 2 (11) → 136, v1.8.0 ✅ done

Friends List, Server Notes, Inventory Search, Recent Servers, Break Reminder,
Music Player, Sound Filter, Screenshot to Clipboard, Copy Coordinates, Clock
Alarm, Better Tooltips.

Notes: the Music Player plays songs you add from your own computer (Aero
Client doesn't come with any music), and the Friends List only stars names
you added yourself.

## Step 29: PvP visuals and cosmetics (14) → 150, v1.9.0 ✅ done

Hit Sounds, Kill Effects, Custom Hit Particles, 1.8 Sword Swing, Attack
Cooldown Style, Bow Charge Indicator, Arrow Trails, Kill Counter, Totem Pop
Effect. Cosmetics only you see: Hats, Wings, Companion Pet, Name Color,
Trails. New feature: a **Wardrobe** screen to try them on.

## Step 30: New features → v2.0.0 ✅ done

- **A bigger Aero menu** for 150 modules: more categories (Performance, Chat,
  Utility, Cosmetics), favorites, and **module packs** that turn on a set in
  one click (PvP, Builder, Low-end, Recording).
- **Search everything:** find any module or setting from one box.
- **Auto profiles:** a profile switches by itself when you join a server.
- **Theme maker:** your own colors, and a light mode.
- **Crosshair editor:** draw your own pixel crosshair.
- A full test of all 150 modules together, then release 2.0.0.

---

# Part 2: Aero Client 3.0 (Steps 31-39)

A new look inspired by OneClient's layout (not its logo, name or pictures),
Aero accounts, a launcher, and playing together with friends. Same rules as
before: one step at a time, tested, then released.

**Server:** accounts, friends, chat, calls and world invites run on a small
Aero server on Cloudflare's free plan (Workers + Durable Objects). The owner
makes a free Cloudflare account and adds 2 codes to GitHub once; GitHub puts
the server online. Until then, those features say "not set up yet" and
everything else works as normal.

## Step 31 (your Step 1): Setup screen and Aero accounts → v2.1.0 ✅ done

- A first-time setup: Welcome → your **Aero account** (make one, log in, or
  play as a guest) → **pick what you play** (instead of "bring over your
  Minecraft files": PvP, Building, Low-end PC, Recording...) → pick a look →
  done.
- Aero accounts: username + password, no email. At sign-up you get a
  **recovery code** for when you forget your password. Passwords are stored
  scrambled (hashed), never as text. You can delete your account.
- Not a Microsoft account: Eaglercraft doesn't use one.

## Step 32 (your Step 2): Aero Launcher → v2.2.0 ✅ done

- The website opens a launcher first: big version cards, a Launch button,
  news. **1.12.2** plays now; **1.20** and **26.3** show "Coming soon" until
  those branches are finished (they belong to other sessions; not touched).
- Our own pictures for the cards (not Minecraft's official art).

## Step 33 (your Step 3): Aero mods (Poly → Aero) → v2.3.0 ✅ done

Mods named Poly-something in OneClient get an Aero version: AeroHitbox,
AeroNametag, AeroTime, AeroWeather, AeroBlur, AeroSprint, Aero+. Existing
modules that already do the same job are upgraded and renamed (your settings
carry over).

- **AeroHitbox** (was Hitbox Colors): show always, with a key, on hover or
  never; a toggle and color for each kind of thing; hover and "just hit"
  colors; see-through sides. Real-size boxes only, hidden behind walls.
- **AeroNametag** (was Nametags): any background color, fade far away.
- **AeroTime** (was Time Changer): adds Real Time and Fast Day.
- **AeroWeather** (was Weather Toggle): Clear, Rain, Snow or Thunder.
- **AeroSprint** (was Toggle Sprint).
- **AeroBlur** (new): blurs the world behind menus (not chat).
- **Aero+** (new): Aero players on the same server see each other's capes,
  hats, wings and a blue Aero badge, through the Aero server.
- Also asked for: a **Your background** button in the launcher's gear menu
  (your own picture, kept in your browser only).

## Step 34 (your new message): The launcher, like OneClient's → v2.4.0 ✅ done

You sent photos of OneClient's launcher and asked for the same order:
**loading bar → setup → launcher → Launch → "Loading Eaglercraft 1.12" →
"Starting Up Eaglercraft 1.12" → the game**, never straight into the game.

- The website and the **offline file** both open with a loading bar, then the
  first-time **setup** (your Aero account, made on the website, or play as a
  guest), then the launcher.
- Launcher pages: **Home** (big picture, the version name, Launch, version
  cards), **Versions** (cards and a side panel with Launch and View →),
  a page for each version (**Overview** with your stats, **Mods**,
  **Settings**), **Browse** (all 152 Aero mods with categories, search, cards
  or a list, and on/off switches that change the game's settings), and
  **Stats** (total playtime, sessions, average session, active days, server
  joins, "When you play" and "Daily playtime" charts). A bell for What's new,
  the gear (look, Your background, links), and your account.
- **Launch** starts the game in the same page: "Loading Eaglercraft 1.12"
  (downloading), then "Starting Up Eaglercraft 1.12" with the game's own
  progress, then the game.
- The game keeps play stats in this browser only (nothing is sent).
- Our own pictures only (not Minecraft's or OneClient's art).

## Step 35 (your Step 4 + the video): In-game setup and main menu → v2.5.0 ✅ done

- The first time the game starts, a setup like your video: **Look & Feel**
  (dark or light, Aero Glass or Minecraft style, GUI scale) → **Mods**
  (AeroSprint and a few more) → **Motion Blur** (off, performance, quality,
  with strength) → **All Done!**
- The new main menu: Quickplay servers on the left, your player and account
  on the right with Host World, Social and Cosmetics,
  Singleplayer/Multiplayer/Settings/Mods in the middle, and small buttons in
  the corner (theme, notifications, fullscreen, quit).

## Step 36 (your Step 5): New mods menu and more mods → v2.6.0 ✅ done

- The Aero menu (Right Shift) is now a mods page like the photos:
  - a sidebar with **Edit HUD**, then *Mods & Options* (Mods, Packs, Profiles,
    Keybinds, Benchmark), *Personalization* (Themes, Cosmetics, Preferences)
    and *Aero Client* (Changelog, Credits), and your face and name;
  - back/forward arrows, the page name, search and close along the top;
  - category chips (All, Favorites, PvP, HUD, Render, Performance, Chat,
    Utility, Cosmetics, Misc);
  - mod tiles (a picture, and the name on a bar that turns blue when on);
  - settings pages that fill the right side, with tabs (AeroHitbox: General,
    Players, Mobs, Projectiles, Items & Other) and a line explaining each
    setting.
- 7 new fair-play mods (159 in all): **FOV Changer**, **Overlay Tweaks**,
  **Screen Tweaks**, **Nick Hider**, **TNT Timer**, **Loot Beams**,
  **Smooth Scrolling**.
- Already in Aero, so not added again: chat tweaks (Better Chat and 13 more
  chat mods), block overlay (Block Outline), particles (Particle Limit,
  Particle Multiplier, Custom Hit Particles), better grass, zoom, the music
  widget (Music Player), armor details (Armor Status).
- Skipped: Freelook (many servers ban it), Hypixel-only mods (Eaglercraft
  can't join Hypixel), 3D skin layers, wavy capes and dynamic lights (too
  slow in a browser on school Chromebooks; maybe later as "Quality" options),
  and fixes for problems 1.12 doesn't have.

## Step 37 (your Step 6): HUD Design Studio and themes → v2.7.0 ✅ done

- The HUD editor gets the **HUD Design Studio** from your photo: click (or
  right-click) an element and a side panel opens with close, search, the
  title and the element's name, and **Settings** / **Designer** tabs.
  Settings: Position (Reset, Lock), Scale, Background, Appearance, Visibility
  (F3 screen, player list, menus, chat), then the element's own settings.
  Designer: colors (background, labels, text) and shape (corner rounding,
  border).
- A small toolbar under the picked element (settings, hide, lock, remove),
  and a label with its name, size and scale.
- A **Themes** page in the mods menu with 4 looks (**Aero Glass Dark**,
  **Aero Glass Light**, **Minecraft Dark**, **Minecraft Light**), the accent
  color (or Custom... for the Theme Maker) and an Animations switch.
- Not done: the photo's movable vanilla parts (chat, title, action bar, boss
  bar, player list as boxes you drag). That's a bigger change to the game's
  own screen drawing; it can be a later step if you want it.

## Step 38 (your Step 7): Friends, chat, calls → v2.8.0 ✅ done

- **Aero Social** (the Social button, or **P** while playing): the chat list
  from your photo on the left (Search Chats, a + for a new group, faces and
  the last message, unread counts), the open chat on the right with the call,
  screen share and ... buttons, and "It's lonely in here..." in a new chat.
- **Friends** page: Online, All, Pending, Blocked and a green **Add Friend**
  (send a request, set your status). Requests can be accepted from a pop-up.
- **Group chats** up to 24 people, with the **Create group chat** window from
  your photo (search, tick boxes, "N selected (N/24)", green Create). Add
  people, see members, rename, leave.
- The message bar: **voice messages** (up to a minute), **pictures, GIFs and
  memes** (PNG, JPG, GIF, WebP, up to 1.5 MB; GIFs move), an **emoji** picker
  in your computer's own emoji style (Windows, Mac, ChromeOS), and Send.
- **Voice calls** and **screen share** with friends, from the menu or in
  game (a call bar at the top shows mute, share and hang up).
- Safety: only friends can message or call you, block and report on every
  friend, and calls go through a relay so nobody sees your IP address.
- Messages and pictures are kept on the Aero server for 30 days (the newest
  200 per chat); deleting your account deletes them.
- Calls need the relay set up once on your Aero server (docs/SERVER.md,
  "Voice calls and screen share"). Chat and pictures work without it.

## Step 39: Friends Party → v2.9.0 ✅ done

- A party of up to 8 friends with a leader; anyone in it can invite their
  own friends. Invites, leaving, making someone leader, taking someone out.
- The **party bar** at the bottom left of the main menu from your photo
  (faces with who's talking, invite, microphone, leave, "Press P to open
  Social"), and the **play panel** at the bottom right (Singleplayer |
  Multiplayer, the server, players online, ping, Play, Recent servers).
- The leader's **Play** takes the whole party to the server.
- **Party voice chat** for everyone in the party, through the relay; a "who's
  talking" list while playing.
- The Singleplayer tab plays your worlds alone until Step 40.
- 2.9.1: the party bar and the play panel redone to look like your OneClient
  party photo (your card, a tall play panel with a big Play button and a
  Recent row); Host World, Social and Cosmetics moved to the left.

## Built-in network: no server needed → v2.10.0 ✅

Your request: no Cloudflare for accounts, chat, voice calls and screen
sharing, so it never says "not set up on this copy of Aero Client".

- Accounts, friends, chats, groups, pictures, voice messages, calls, screen
  sharing and the party all work through free public relays, locked on your
  computer first ([NETWORK.md](NETWORK.md)).
- Calls, screen sharing and party voice always go through a free voice relay
  (Open Relay), so friends never see your IP. Asks before your mic or screen
  is used; a Voice Calls switch to turn calls off.
- The new animated log in / sign up screen (and account page), in the
  first-start setup too.
- 2.10.1: Aero Social redesigned with animations and your add-friend icon;
  the main menu opens normally (the party lobby only after you join a
  party), no Multiplayer card, the party bar only in a call; Play together
  in the party lobby.
- 2.10.2: calls, screen sharing and party voice through the built-in
  network (the free voice relay's shared login had stopped working, so
  calls were stuck on "Connecting"); friend codes like Ali_93028.

## Step 40 (your Step 8): Play your world with friends → v3.0.0 (done)

**Host World** from a singleplayer world: pick who can join (all friends or
only invited), the game mode friends play in (also for friends already in),
difficulty and cheats, then invite friends; they get an invite card and join
with one click. Built on Eaglercraft's integrated server, which already
handles more than one player: each friend gets a channel of their own, and
the packets go through the built-in network with receipts and resending
(world.js "net"), so nobody sees anyone's IP. The world keeps running while
the host is in a menu. (Resource packs: friends use their own.)

## Step 41 (your message): A much cooler launcher → v3.1.0 (done)

You asked for the launcher and its account screens to be "1000000000000x
better and cooler", and said sign-up wouldn't work (on a school Chromebook).

- The launcher got a whole new look: a living pixel sunset background
  (stars, fireflies, clouds; petals for 1.20, embers for 26.3) that follows
  the mouse, our own pixel font **Aero Pixel**, a sliding menu, 3D version
  cards, and Home shows your week and what's new. The background pauses while
  the game loads and isn't drawn at all once the game is running.
- New account screens: steps, ticks as you type, show password, strength bar,
  Caps Lock warning, save the recovery code as a file, confetti.
- Sign-up: the recording showed the button spinning for 7 seconds, which is
  the time limit for reaching the relays, so none of them answered on that
  network. Now the screens connect early, wait 15 seconds, show a green or
  red light for the Aero network, and say plainly when a network may be
  blocking the relays. (If a school blocks them on purpose, Aero Client
  doesn't try to get around it.)

## Step 42 (your messages): Setup, skins, video sharing → v3.2.0 (done)

- The launcher's setup in 5 steps, the way you described it: Welcome,
  Profile & Skin (account or guest, name, upload a skin or pick a default),
  Performance (Chromebook / Max FPS, Balanced, Fancy), Controls & HUD (Mod
  Menu key, accent color, ToggleSprint / FPS / Keystrokes), Finish. The game
  puts it all in place the first time it starts (LauncherSetup).
- Your Minecraft skin's head is your profile picture in the launcher.
- Aero Social: a friend request bar.
- Voice chat: you said you couldn't hear each other. Quieter voices now count
  as talking, sound unlocks on click, busy relays are skipped, and the call
  shows meters and says plainly if the microphone is blocked.
- Screen sharing: you picked "IP hidden" (option A), so it's VP8 video through
  the relays, about 8 pictures a second, instead of 60 fps through a direct
  connection that would show your IP.
- The purple and black glitch texture is gone: anything that can't load shows
  plain grey, and unloaded skins load again.

## Bug hunt (your message: "test everything, find bugs, fix it") → v3.2.2 (done)

- Every Aero screen at 8 window sizes, every mod and setting in a world, the
  launcher at 5 sizes, the test logs from GitHub. Fixed: emoji always plain,
  Done off short screens (Aero Settings, Profiles), main menu buttons on top
  of each other on small windows, Social tabs and "Loading..." forever,
  wardrobe tabs, a cut-off benchmark button, launcher on phones, and the
  browser test that passed even when worlds didn't load.

## Host World in a background tab → v3.2.4 (done)

- Host World froze for friends when the host switched tabs (browsers slow a
  hidden tab down). While hosting or joined, a hidden game tab now keeps
  running on a background worker. Tested in a really hidden Chrome tab.

## The 20 new ideas (your message: "make all 20 ideas into Aero Client")

Six batches, each tested in every browser, glitch-checked and released:

| Batch | Version | Ideas | Status |
| --- | --- | --- | --- |
| 1. Safety and Chromebook | 3.3.0 | #1 Report a Bug, #2 World Backup, #15 Battery Saver, #16 Auto-tune | done |
| 2. Your worlds | 3.4.0 | #12 Better world list, #14 Session recap, #13 World as menu background, #17 World transfer and storage | done |
| 3. Friends | 3.5.0 | #4 Shared waypoints, #5 Host World game modes, #6 Party mini-games | done |
| 4. Building | 3.6.0 | #10 Creative build tools (your own worlds only), #11 Item guide, #20 Skin editor | done |
| 5. Fun and look | 3.7.0 | #8 Photo mode (no freecam), #9 Daily challenges, #18 Seasonal events, #19 Accessibility pack, #3 Controller support | done |
| 6. Replay | 3.8.0 | #7 Replay recorder and editor (the free camera only while watching a replay, and only in your own worlds) | done |

Then a full bug hunt (3.8.1, 3.8.2: 7 bugs fixed).

## Replay Editor and phones (your message: "Make the Flashback like this", "Make phones and tablets 4.00")

| Version | What | Status |
| --- | --- | --- |
| 3.9.0 | Replay Editor in the style of the Flashback mod (our own code and look; Flashback is All Rights Reserved): the game in a box, menu bar, Players / Visuals / Keyframe panel, a timeline with Camera, FOV, Time of Day, Speed and Camera Shake keyframes, In and Out, zoom, the camera path drawn in 3D, undo, video and screenshot export, keyframes saved with replays. Fair play stays: the free camera only in your own worlds; on servers the camera stays within 8 blocks of you and can't see through walls | done |
| 4.0.0 | Phones and tablets: touch controls (move stick, drag to look, tap and hold to use and break, buttons), the phone keyboard for text, touch menus, and a touch Replay Editor | done |
| 4.0.1 | Every touch button says what it does, clearer icons, a how-to card | done |
| 4.1.0 | ("Make More Camera In Flashback", "When you turn into your POV, you can see your inv items and the ui... and also add emotes") 6 new replay cameras with settings, a Camera Cuts track, the You camera with the hand, item, hotbar, hearts, hunger, armor and XP as they were (others: hand and item only), armor and off-hand recorded, and emotes (Y wheel, 8 emotes, recorded in replays, shared with your Aero party on the same server) | done |
| 4.2.0 | ("Move the touch buttons", "Proximity voice", "detect if you are using Samsung phone or Apple Phone or something or Tablet", "it wont let me press the button") The phone Start button works (it never waited for the tap), a dark start screen that fits any phone, device detection in the launcher and the game, Android full screen, a launcher setup that fits phones, Edit Button Layout, proximity party voice | done |
| 4.4.0 | ("Make Aero Client VR Support Actually Meta Quest 3S, Meta Quest 3 And Meta quest 2", "Like Vivecraft and other mods that is good for Vr and actually feel real", Sound Physics, JEI, Dynamic Surroundings, "ADD IT TO APK", "both APK and sidequest", "The hotbar suppoud to be on your arm", "detect if you are in a meta quest 3S, Meta quest 3 and Meta quest 2", "Make it bigger screen for the launcher and for the aero client", "when you click 1.12 the 1.12 background around you like 3D", "the background for aero client is the vr background") VR on Meta Quest, headset detection (2, 3, 3S), a bigger VR screen (Screen Size), the launcher in VR with each version's place around you in 3D and Play staying in VR, Aero Client's title-screen place around you in VR menus, (WebXR): real-size stereo view, roomscale walking that can't go through walls, controllers, items in hands, swing to hit, floating menus with a laser, the hotbar on your wrist, comfort settings; a Quest APK with one kept signing key; SideQuest listing text; Sound Physics (echo, muffling); Item List (JEI-style); Ambience (Dynamic Surroundings-style). All our own code | done |
| 4.4.1 | ("No like a app that actually work not a window", "you click on aero client and you will see the Aero Client logo and then put you into Aero Client VR", "Straight into the game") The Quest app is an immersive VR app: Aero Client's logo in VR, then the game (no browser window; the Meta button quits); a VR keyboard under the menu that comes up for typing; assetlinks.json on alieljamiy6666.github.io so the Quest trusts the site | done |
| 4.4.2 | ("in vr multiplayer it like xray or ESP", "everytime i close the pause menu it kept opening back", "When I click back to the launcher, it crashes instantly") VR depth now matches the game's reversed depth (far things were drawn over near ones); no auto-pause in VR (no mouse grab, page not focused); Back to the launcher leaves VR first; the Quest app's leave button quits; a VR self-test in a real world with caves (a near wall must hide a far one) | done |
| 4.5.0 | ("i want launcher First", "You cant even scroll in the hotbar", "The Hotbar does not fit in the arm Perfectly", "cant you even type in chat", "HUD Like for the TPS FPS and CPS" "On the other wrist", "no shadow in the hotbar", "Look at the image Put it on like that" (QuestCraft), "fix the bug for better grass when i mine it it shows door", "just like Vivecraft ImmersiveVR Vr Swing Sprint", "hitting a wood would break") The Quest app opens the 3D launcher first; the hotbar flat and straight on top of the other forearm at the arm's angle (no box behind it), arms always drawn; the right stick scrolls it (hold to repeat) and a resting hand doesn't undo it; HUD mods and the game's FPS/TPS lines on a watch on the pointing hand's wrist; a Chat button in the VR pause menu; swing to mine; arm-swing walking and sprinting; breaststroke swimming, boat rowing, ladder grabbing; a two-hand bow; throwing and fishing-rod flicks; Better Grass no longer re-textures the mining cracks. All our own code | done |
| 4.6.0 | ("Everything in the video", ImmersiveMC) Doors, trapdoors, gates, levers and buttons by touch; chests open in the world (lift the lid; items float over it; take and put with the trigger); crafting tables (3x3 grid on top), furnaces (slots on the front) and enchanting tables (choices above the book) in the world, server chest menus still screens; eat and drink at your mouth; armor where it goes; buckets dipped into water; feeding and petting animals; the backpack over your shoulder (inventory and 2x2 crafting above the other hand). A vrhands self-test. All our own code | done |
| 4.7.0 | ("voxy", "Add Shaders and counterbed terrian slabs") Far View (land you've seen stays visible past your render distance, no caves); Aero Shaders (our own: shadows, waving plants, water, sun rays, glow; off on weak computers, lighter in VR); Terrain Slabs in new worlds you make | planned |
| 4.3.2 | ("when the look of 1.20 and 26.3 can you make the eagler" 26.4, 26.3, 26.2, 26.1.2, 1.12.2, 1.8.8, 1.9.4, 1.7.10, 1.6.4, 1.5.2, Alpha, Bedrock/touch; chose "Cards like 1.20 & 26.3", "All of them") Ten more Coming soon version cards in the launcher, each with its own pixel-art scene | done |
| 4.3.1 | ("Make it on Mobile that When you hold use and attack you holding attack and use") Holding Attack on a mob keeps hitting (at full charge, at most twice a second); holding Attack on blocks and holding Use tested on phones | done |
| 4.3.0 | ("Add Install as an app: Auto Smooth: Title cards in the Replay Editor Slow-motion and speed ramps: Music track Music player Send a replay to a friend Server pop-ups Party build plans: Add it and fix it and find bugs") Install as an app (plays with no internet), Auto Smooth, Replay Editor titles, slow motion and video music, a Music Player screen, sending replays to friends, server pop-ups, Build Plans with the party (own worlds only) | done |
| 4.2.1 | ("Jump button wont work", "how can i close my inv", "Fix Everything that you can see in the phone Test Everything Multiplayer Singleplayer Everything") Quick-tap Jump, a Close X for inventories and chests, no stray tooltip, inventory search keyboard, book keyboard, draggable Aero menu tabs, info panels and the TPS text clear of the buttons, notch-safe buttons, phone wording, and a phone test of every screen | done |
| 4.1.1 | ("do all the bug") Bug hunt over 3.9.0 to 4.1.0: 15 bugs fixed (keyframe dragging, hidden panel buttons, Look At moving and cuts, Follow Behind jumps, emote camera, first-person arm, phone predictive typing, touch buttons on narrow screens) | done |
