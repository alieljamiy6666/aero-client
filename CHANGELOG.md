# Changelog

Every Aero Client release, newest first.

Version numbers go **MAJOR.MINOR.PATCH**: a fix raises the last number
(1.0.0 → 1.0.1), something new raises the middle one (1.0.1 → 1.1.0), and a
big change, like a new Minecraft version, raises the first one (→ 2.0.0).
How to make a release is in [docs/RELEASING.md](docs/RELEASING.md).

### Changed
- 

### Fixed
- 

## [4.6.0] - 2027-01-02

VR: use things with your hands, like ImmersiveMC (all our own code).

### Added
- VR: push doors, trapdoors and gates open, flip levers and press buttons by
  touching them.
- VR: chests open in the world: lift the lid with your hand, and the items float
  over the chest. Touch (or point at) an item and pull the trigger to take it;
  an empty slot takes what's in your hand.
- VR: crafting tables show their 3x3 grid on top (one item at a time from your
  hand), furnaces their slots on the front, and enchanting tables their three
  choices above the book. Touch the table and pull the trigger to open it; the X
  or walking away closes it. Menus from servers that look like chests still open
  as screens.
- VR: eat and drink by holding food, a potion or milk to your mouth.
- VR: put armor on by holding it where it goes (a helmet to your head).
- VR: dip an empty bucket into water or lava to scoop it.
- VR: hold an animal's food to it to feed it, and stroke animals to pet them
  (hearts, only for you).
- VR: reach over your shoulder and squeeze the grip for your backpack: your
  inventory and 2x2 crafting float above your other hand; touch an item to take
  it into your hand.
- VR settings: Use Things With Your Hands, Chests and Tables in the World.

### Changed
- VR: walking by swinging your arms needs a real back-and-forth swing (a quick
  reach with one hand doesn't walk you), and sprinting starts at a running swing.
- VR: swinging into a door, chest or table doesn't break it (the trigger still
  does).

## [4.5.0] - 2027-01-01

VR: your body does things, like Vivecraft, VR Swing Sprint and VR throwing (all
our own code), and the fixes from the Quest 3S test.

### Added
- VR: swing your tool (or fist) into a block to mine it: wood, stone, grass. The
  same speed and reach as holding attack, never through walls.
- VR: swing both arms like running to walk, and faster to sprint (VR Swing
  Sprint style).
- VR: swim with breaststrokes, row boats with your arms, and hold the grip on a
  ladder to hang on (pull down to climb).
- VR: a two-hand bow: the trigger at the bow grabs the string, pull back, let go
  to shoot where the arrow points.
- VR: throwing: hold the grip and throw snowballs, eggs, ender pearls and
  potions (swords and axes fly out of your hand). Flick a fishing rod to cast
  it, yank it to reel in.
- VR: the HUD mods (FPS, CPS, TPS, ping, coordinates...) are on a watch on the
  wrist of the hand you point with. It turns to face you and shows when you look
  at it.
- VR: a Chat button in the pause menu (the keyboard comes up).
- VR settings: Swing to Mine, Move With Your Arms, Two-Hand Bow, Throwing, HUD
  Mods (On Your Watch or In Front).

### Changed
- VR: the hotbar, hearts and food lie flat and straight on the top of your other
  arm, at your arm's angle, with no box behind them. Your arms are always there
  now, holding things or not.
- The Quest app opens the 3D launcher first; Play shows Aero Client's logo while
  the game loads.

### Fixed
- VR: the right stick scrolls the hotbar again (hold it to keep going), and a
  hand resting on the hotbar doesn't undo it.
- Better Grass: mining a grass block showed door or other random textures.

## [4.4.2] - 2027-01-01

VR fixes from the first test on a real Meta Quest 3S.

### Fixed
- VR looked like x-ray: far things were drawn over near ones, so caves showed
  through the ground and mobs and players through walls, and near blocks and
  NPCs seemed to be missing. The game draws depth the other way round, and VR's
  camera now does too.
- VR: closing the pause menu opened it again by itself (there's no mouse in VR,
  and the page isn't focused while the headset shows the game).
- Back to the launcher leaves VR first (a headset's browser could crash).
- The Quest app: the main menu's leave button quits the app.

## [4.4.1] - 2027-01-01

The Quest app is now a real VR app: tap it and you're in VR.

### Added
- Quest app: opens straight into VR (Aero Client's logo, then the game), with no
  browser window. Press the Meta button to quit it.
- VR keyboard: floats under the menu and comes up by itself when there's typing
  (chat, signing in, a server's address). A small Keyboard tab opens it any time.
- The Quest app's website link (assetlinks.json), so the Quest trusts the site
  as the app's own.

## [4.4.0] - 2027-01-01

VR: play Aero Client in a Meta Quest 2, 3 or 3S. Also a Quest app, sound
physics, an item list and ambience.

### Added
- **VR** (WebXR, in the headset's browser or the Quest app): the world in real
  3D at real size. Look around, lean, crouch and walk around your room for
  real (you can't walk through walls, and your view goes dark inside a block,
  so no seeing through walls).
- VR controls: left stick walks, right stick turns (snap or smooth) and
  scrolls the hotbar, A jumps, B sneaks, X opens the inventory, Y the pause
  menu. Right trigger attacks or mines; the grip (or left trigger) uses and
  places. Reach is normal, measured from your eyes, so it's fair on servers.
- Your items (or your arm) in your hands, and swinging at a mob hits it
  (normal reach and cooldown).
- Your hotbar, hearts, food and XP on your wrist, like a watch: touch a slot
  with your other hand to pick it (or put them in front: VR > Hotbar).
- Menus float in front of you; point at them with a laser and pull the
  trigger to click. The controllers buzz a little for clicks and hits.
- VR settings: Sharpness (Auto picks for your headset), Screen Size (Big, like
  a movie screen, by default), Snap or Smooth turning, Snap Angle, Height (Real
  Size, Steve's Height, Seated), Reset Height, Walk Direction, Left-Handed,
  Swing to Hit, Comfort Vignette and Vibration. An Enter VR button shows on
  headsets, and VR / Exit VR is in the pause menu.
- Finds your headset: Meta Quest 2, 3 or 3S (a 3S tells the browser it's a
  Quest 3, so the first time in VR it checks how sharp the screens are, and
  remembers). The launcher and the game say "Meta Quest 3S found".
- **The launcher in VR**: press Enter VR in the launcher for a big floating
  launcher screen, with the chosen version's place all around you in 3D
  (1.12.2's forest, 26.4's snow, the beach, the End...). Point and click the
  version cards, and Play starts the game without leaving VR.
- In VR menus, Aero Client's title-screen place is around you in 3D: the
  night sky, stars, the square moon, the aurora, blocky hills and glowing
  motes.
- **Quest app**: AeroClient-Quest.apk, made with Meta's Bubblewrap and
  signed with the same key every time, so new versions install over the old
  one (see quest/README.md and docs/SIDEQUEST.md).
- **Sound Physics**: caves and rooms echo, sounds behind blocks are muffled
  (wool more, glass less), and sounds are muffled underwater.
- **Item List**: every item beside your inventory, chests and crafting table.
  Click one to see its recipe and uses. It follows the Inventory Search box.
- **Ambience**: birds in the trees by day, crickets on warm nights, wind up
  high, in snowy places and in storms, and waves by the sea.

## [4.3.2] - 2026-12-26

More versions in the launcher.

### Added
- Ten more Eaglercraft versions in the launcher, each with its own pixel-art
  card, marked Coming soon like 1.20 and 26.3: 26.4 (a snowy spruce forest),
  26.2 (a beach), 26.1.2 (a pale garden), 1.9.4 (the End), 1.8.8 (a PvP
  sunset), 1.7.10 (a jungle), 1.6.4 (a desert), 1.5.2 (mountains), Alpha (the
  classic bright look) and Touch (for phones first, at night). Playable 1.12.2
  comes first, then newest to oldest.

## [4.3.1] - 2026-12-26

Holding Use and Attack on phones. (This release also brings everything in
4.3.0: its own release didn't finish, because the website build left out the
new app files.)

### Changed
- **Holding Attack on a mob or player keeps hitting it** on touch screens:
  again each time your attack is fully charged, at most twice a second (a
  mob can't be hurt again for half a second after a hit, so faster would be
  wasted). It's slower than tapping, so it's fair and not an auto-clicker.
  Turn it off in Touch Controls ("Hold Attack to Keep Hitting").
- Holding Attack on a block keeps breaking it, and holding Use keeps using
  (drawing a bow, eating, placing), like holding a mouse button. Now tested.

### Tests
- The phone test holds the buttons with a finger: Use draws a bow and
  letting go shoots, Attack breaks a dirt block, and Attack on a tough
  zombie keeps hitting (and never more than twice a second).

## [4.3.0] - 2026-12-26

Install as an app, Auto Smooth, titles and music for replay videos, a real
Music Player, sending replays to friends, server pop-ups and build plans.

### Added
- **Install as an app**: an Install button in the launcher (on iPhone and
  iPad it shows the Add to Home Screen steps). Installed, Aero Client opens
  full screen like an app, and it **plays with no internet**: the launcher
  and the game are kept in the browser, and each release replaces the last.
- **Auto Smooth**: when the game gets laggy it turns quality down a little,
  one step at a time (sharpness first, then fewer particles, then render
  distance), and puts it back when it's smooth. Your own render distance
  always comes back. On by default on phones, tablets and Chromebooks.
- **Title cards** in the Replay Editor: a Titles track with big words or
  captions (size, place, color, how long), fading in and out, in the
  exported video too.
- **Slow motion**: "Add Slow Motion Here" eases the replay down to 25%,
  holds it, and eases back up.
- **Music under replay videos**: pick a song from your Music Player in the
  Export Video window, with its volume and where in the song to start.
- **Music Player screen**: your songs, back / play / next, shuffle, repeat
  (all, one, off), volume and a bar to jump around in the song. Minecraft's
  own music waits while yours plays.
- **Send a replay to a friend**: a Send button in Replays. It arrives in
  your chat as a card; they tap Save and watch it where it was recorded.
- **Server pop-ups**: a server message that starts with `[Popup]` shows as
  a pop-up for Aero players (`[Popup!]` a warning, `[Popup+]` good news).
  Everyone else sees it in chat. How-to with Skript examples in
  docs/server-integration.md.
- **Build Plans**: mark two corners and save a build, then show it anywhere
  as a see-through ghost and build along with it. It counts what's done,
  shows wrong blocks in red, turns and moves, and you can send it to your
  party so they see it in the same spot. Only in your own worlds and
  friends' hosted worlds, and it never places blocks for you.

### Fixed
- Smooth Speed (and FOV, time, shake) keyframes could swing past their
  values between keyframes, so slow motion dipped to almost stopped. They
  stay between their keyframes now.
- The launcher's top bar fits narrow phones with the new Install button.

### Tests
- A new 4.3.0 self-test checks all of it: Auto Smooth's steps and that
  your render distance comes back, pop-ups (and that players can't fake
  one), saving and showing a build plan and counting placed blocks, the
  Music Player's buttons, titles, slow motion and export music, and
  sending, saving and listing a replay.
- The browser test installs Aero, cuts the internet, and checks that the
  launcher opens and the game starts.
- The network test sends a replay between two friends.

## [4.2.1] - 2026-12-26

Phone fixes: Jump, closing the inventory, and everything found by testing
every screen on a phone.

### Fixed
- **Jump didn't work with a quick tap**: a fast tap pressed and let go
  before the game looked, so nothing happened. Jump, Use, Attack and Sneak
  (while flying) now hold for at least a moment, so every tap counts.
- **No way to close the inventory on a phone**: the inventory, chests,
  crafting tables, furnaces and the creative inventory now have a big
  Close button (X) in the top right corner.
- Opening the inventory on a phone showed a stray item tooltip in the
  middle (the pretend mouse was left there). It's gone.
- Typing in the inventory's search box on a phone never brought up the
  keyboard. It does now, and the box says "Tap to search" instead of
  "Search (Ctrl+F)".
- Writing in a book and quill brings up the phone keyboard.
- The Aero menu's category tabs ran off the right side of a phone, and
  the ones past the edge couldn't be reached. Drag the row sideways to
  see them all (a tap still picks one).
- Info panels (like Held Item Info's "Bread x8" and the Item Counter) no
  longer hide under the touch buttons: Auto Arrange moves them out of
  the way, button labels included. On phones and tablets, panels with
  nothing to show (no potion effects, not on a server) don't hold space.
- Eaglercraft's "TPS: 20/20" text was under the Pause button on phones.
  There it now sits under the FPS and coordinates on the left (just the
  TPS line; the tiny detail lines couldn't be read on a phone).
- Touch buttons stay clear of the notch and rounded corners.
- Phone wording: "Tap here to open Social" (phones have no P key),
  "Hold a world" in the world list (there's no right-click), "tap one" on
  the emote wheel.

### Tests
- A new phone test plays the whole game as an iPhone and as a Samsung
  phone, with quick taps like a real finger: Jump, the hotbar, Sneak,
  View, the inventory and its X, chests, crafting tables, furnaces, the
  creative inventory, inventory search, chat, emotes, the Aero menu,
  pause, Options, Video Settings, Host World, leaving the world, and the
  Singleplayer, Create World and Multiplayer menus.

## [4.2.0] - 2026-12-26

Phones work, move your touch buttons, and proximity voice.

### Fixed
- **Phones and tablets couldn't start the game**: the "Start Aero Client"
  button did nothing and its box never went away (the game never waited
  for the tap). Now it starts, and the box is gone.
- That start box was white with nearly invisible text and could run off
  the screen. It's now dark like Aero, fits any screen (notches too), and
  its button is big.
- The phone file picker (importing worlds and skins) had the same
  invisible text; it's dark and readable now.
- The launcher's first-time setup ran off phone screens, hiding its Next
  button. It fits now and Next always shows.

### Added
- **Finds your device**: the launcher and the game know if you're on an
  iPhone, iPad, Samsung Galaxy phone or tablet, Pixel, other Android phone
  or tablet, or a Fire tablet, and adjust:
  - The start screen says "Ready on your iPhone" (and so on).
  - Android phones and tablets go full screen and sideways when you tap
    Start.
  - iPhones get a tip for full screen (Share, then Add to Home Screen).
  - Touch button size "Auto" (new default): tablets get smaller buttons,
    they have more room.
  - The launcher shows "Playing on your ..." with tips, and hides the
    keyboard hints on touch screens.
- **Edit Button Layout** (Touch Controls): drag any touch button where
  you want it and make it bigger or smaller (50% to 200%). The stick can
  move too, even to the right side. Reset one or all.
- **Proximity voice** for your party's voice chat: in the same world,
  friends sound quieter the farther away they are, and come from their
  side (left or right). Friends elsewhere are heard normally (a setting).
  Settings in Aero Social: Proximity Voice, Hearing Distance (32 blocks),
  Hear Friends Elsewhere, Left and Right Sound. Only your player name and a
  scrambled world code go to your party, never where you are.

## [4.1.1] - 2026-12-26

Bug hunt over everything new since 3.9.0 (Replay Editor, touch, cameras,
emotes): 15 bugs fixed.

### Fixed
- Dragging a keyframe past another one on the timeline deleted that one.
  Now only letting go right on top of another replaces it.
- After scrolling the editor's side panel, buttons scrolled out of sight
  could still be clicked, so a click on the tabs or the X could do
  something else.
- "+ Cut to This Camera Here" disappeared on small screens instead of
  scrolling into view.
- The Look At camera couldn't be moved. Now W A S D, E and Q (or the touch
  buttons) move it, and it keeps looking at who it follows.
- A Camera Cut to Look At stood somewhere different every time the video
  played. It now stands where the cut says (distance, height and angle).
- Follow Behind glided slowly across the world after jumping the playhead.
- Pinching to zoom a moving camera didn't let go of Camera Cuts like the
  mouse wheel does.
- Camera Cuts did nothing while camera keyframes were on, with no reason
  given. The cut's panel now says so.
- Opening a replay or Photo Mode during an emote left the camera stuck
  facing you afterwards.
- An emote could twist the arm you see in first person.
- Typing on phones with predictive text (like Gboard) could double
  letters; words now come through as typed, autocorrect included.
- The touch buttons along the top could go off the side of narrow screens
  with Large buttons, and the Emote button did nothing when Emotes was off
  (it now says so).
- A replay file that won't open said "Nothing was recorded yet"; it now
  says it can't be opened.
- After changing worlds, an emote could briefly play on someone else.

## [4.1.0] - 2026-12-26

More replay cameras, the real "You" view in replays, and emotes.

### Added
- **6 new replay cameras**: Orbit (circles around by itself), Follow Behind,
  From Above, Side View, Facing You, and Look At (stays put and keeps
  looking; your own worlds only). Each has Distance, Height, Angle and
  Speed sliders in the new **Camera** tab of the Replay Editor.
- **Camera Cuts**: a new timeline track that switches cameras by itself
  while the replay plays (like cuts in a video).
- **The You camera shows what you saw**: your hand with the item you held,
  your hotbar, hearts, hunger, armor and XP from that moment, in the editor
  and in videos. Following someone else (your own worlds), you see their
  hand and item, never their health. Turn it off in Visuals ("Hand and
  Hotbar").
- Replays now record armor and the item in the other hand, so ghosts wear
  what they wore.
- **Emotes**: press **Y** for the emote wheel (Wave, Clap, Dance, Cheer, Bow,
  Point, Facepalm, Shrug). The camera turns to face you while it plays.
  Emotes are recorded in replays. Your Aero party sees your emotes when
  they're on the same server; nobody else does. Touch screens have an
  Emote button.

### Changed
- The Replay Editor's side panel scrolls when it's taller than the screen,
  and the timeline makes room for every track on small screens.

### Fair play
- On servers the new cameras stay within 8 blocks of you and stop at walls,
  like Photo Mode. Free and Look At only work in your own worlds.

## [4.0.1] - 2026-12-25

### Changed
- **Every touch button says what it does**: Jump, Sneak, Use, Attack, and
  Mods, View, Chat, Items, Pause along the top, plus "Move" on the stick.
  Clearer pictures too: a gear for the Aero menu, an eye for the camera
  view and a chest for the inventory. (Touch Controls, Button Names turns
  the words off.)
- A "how to play with touch" card shows for a few seconds the first 3
  times.

## [4.0.0] - 2026-12-25

Phones and tablets: Aero Client can now be played with a touch screen.

### Added
- **Touch Controls** (on by default; Utility in the mods menu). While
  playing on a phone or tablet:
  - a **stick** on the left that appears where your thumb goes down (push it
    all the way forward to sprint);
  - **drag** anywhere else to look; a **quick tap** uses or places (or hits
    the mob or player you're looking at); **hold still** to break;
  - **Jump**, **Sneak** (tap to turn it on and off; held while flying to go
    down), **Use** (eat, bows, shields) and **Attack** buttons;
  - **Pause**, **Inventory**, **Chat**, **Camera view** and the **Aero menu**
    along the top;
  - tap a **hotbar** slot to pick it, hold it to drop the item.
  Settings: when the buttons show, their size, look speed, opacity and Tap to
  Use.
- **Touch in every menu**: tap to click, drag up and down to scroll, drag
  sideways for sliders, hold for half a second to right-click, and drag
  items in the inventory.
- **The phone keyboard** opens by itself for chat, signs and text boxes, and
  types into the game (Enter sends).
- **The Replay Editor on touch screens**: drag the playhead and keyframes,
  pinch the timeline to zoom, drag the game to look, and buttons to fly the
  free camera.
- The phone's **back button** works like Esc (pause, close a menu) instead
  of leaving the game.
- A friendlier phone start screen ("Start Aero Client").
- Touch mode turns on by itself on phones and tablets (or with the first
  touch on a laptop's touch screen) and off again when you click a real
  mouse, so nothing changes for keyboard and mouse players.

### Tests
- A new self-test plays with pretend touches: walking, looking, jumping,
  sneaking, the hotbar, breaking and placing, chat with the phone keyboard,
  menus and the Replay Editor.
- The browser test now also opens the game as an Android phone (Chrome) and
  an iPhone (WebKit), taps around and checks every touch is read.

## [3.9.0] - 2026-12-25

The Replay Editor, in the style of the Flashback mod (all our own code and
look).

### Added
- **The Replay Editor** opens with every replay (F7, or Replays in the pause
  menu). The game shows in a box at the top left, with:
  - a **menu bar**: File (Save Clip, Save Screenshot, Export Video, Exit),
    Edit (Undo, Redo, Delete Keyframe, In and Out), Camera (You, Around You,
    Free, Add Camera Keyframe, Follow the Keyframes, Camera Path), Help;
  - a **side panel**: the **Player List** (hide or show anyone, follow
    someone with the camera), **Visuals** (name tags, the camera path, night
    vision, time of day, weather, FOV) and the picked **Keyframe** (go there,
    delete, smooth / linear / hold, its value, camera roll);
  - the **timeline**: play controls, a time ruler, the playhead to drag,
    **In and Out** marks for what to export, zoom (scroll, = and -) and a
    scrollbar, and five **keyframe tracks**: Camera, FOV, Time of Day,
    Speed (timelapse and slow motion) and Camera Shake. Click a keyframe to
    pick it, drag it to move it, double-click it to go there, right-click a
    track (or its +) to add one. Each track can be turned off.
- **Camera keyframes**: press K where the camera is, move the playhead and
  the camera, press K again, then play: the camera flies along a smooth path.
  The path is drawn in the world (not in videos).
- **Export Video**: In to Out (or the keyframes, or the whole replay), 30 or
  60 FPS, low, medium or high quality. The editor hides while it records.
  WebM, or MP4 in Safari.
- **Save Screenshot** from the editor, with only the world in it.
- **Undo and redo** (Ctrl+Z, Ctrl+Y) for keyframe changes.
- Keyframes are saved with your replays and come back when you open them.
- H hides the editor; the eye button in the corner brings it back.

### Fair play
- The free camera still only flies in your own worlds. On servers the
  camera (keyframes too) stays within 8 blocks of you and stops at walls,
  and following other players works in your own worlds only.

## [3.8.2] - 2026-12-25

More fixes from the bug hunt.

### Fixed
- **Bigger Text** (Accessibility) set the GUI scale to Auto and never put it
  back. Turning it off (or the whole module) now brings back the GUI scale
  you had before.
- **Save as Video** in replays didn't work in Safari (and on iPads), which
  can't make WebM videos. It now saves an MP4 there.

## [3.8.1] - 2026-12-25

Bug fixes from the bug hunt after all 20 ideas.

### Added
- A **Photo** button in the pause menu, next to Challenges and Replays, for
  keyboards where F6 is hard to press (like Chromebooks).

### Fixed
- Watching a replay in your own world could undo blocks that changed while
  you watched (a friend building, water flowing, a creeper). Those changes
  are now kept when the replay closes.
- If the world closed while you watched a replay (the server kicked you or
  the connection dropped), the camera could stay in third person with the
  HUD hidden. It now goes back to normal.
- Arm swings and getting hurt in a replay now come from the recording, so
  scrubbing back and ahead shows them at the right moments.
- The Winter Wonderland banner on the main menu was cut off on small
  screens; it now shows a shorter text there.
- The browser test now opens Instant Replay and Photo Mode in every browser.

## [3.8.0] - 2026-12-25

Batch 6 of the 20 new ideas: Replays. That's all 20 ideas.

### Added
- **Instant Replay** (F7): Aero Client always keeps the last 30 seconds of
  what happened around you (you, other players and mobs within 32 blocks,
  and the blocks that changed), ready to watch. Save the clip from the
  viewer to keep it.
- **Recordings** (F8, or Replays in the pause menu): record up to 5 minutes
  and watch it again later. A small red "REC" shows while recording.
- **The replay viewer**: play and pause, 5 seconds back or ahead, a timeline
  to jump anywhere, speeds from 1/4x to 4x, and three cameras: You (what
  you saw), Around You (circling you, like Photo Mode) and Free (fly with
  W A S D, R and F). The free camera works only in your own worlds; on
  servers and friends' worlds the camera stays with you, so replays can't
  be used to look around them. The real players and mobs are hidden while
  you watch, the blocks change back and forth with the replay, and
  everything is put back when you stop. Your own singleplayer world waits
  while you watch.
- **Save as Video** (browser): plays the replay from the start and saves it
  as a WebM video in your downloads (made by the browser on your computer).
- Replays are saved in this browser and play in the world they were
  recorded in (the world itself isn't copied, so they stay small: 16
  seconds took 3 KB).

### Fixed
- Replays don't start recording in the first two seconds after joining
  (before the world says where you are, you'd be at the spawn).
- Daily Challenges worked out today's date many times a tick, which is slow
  in the browser; now once a second.

### Tests
- Desktop self-test "replay" run: walked with a pretend controller, built a
  gold pillar; the last 30 seconds had you, the mobs and the pillar's
  blocks; watching from the start the pillar was gone and at the end it was
  back; all three cameras; Save Clip; after watching the pillar was still
  there and the camera back on you; the saved clip opened again; a
  recording was saved.

## [3.7.0] - 2026-12-25

Batch 5 of the 20 new ideas: Fun and look.

### Added
- **Photo Mode** (F6): the camera circles around you (drag to turn, scroll to
  zoom, 1.5 to 8 blocks away; walls stop it like the third-person view, so
  it's not a freecam). The HUD and your hand are hidden. Space takes the
  photo, then pick a look (Warm, Cool, Black & White, Old Photo, Vivid,
  Dreamy), a frame (White Border, Instant Photo, Movie) and dark corners,
  and save it to your Screenshots.
- **Daily Challenges** (main menu or pause menu, Challenges): three new
  challenges every day (easy, medium and hard; the same for everyone on the
  same date), like "Walk 1 km", "Chop 16 logs" or "Defeat 5 zombies". They
  count in your worlds, friends' worlds and servers. Finish all three every
  day for a streak. **Badges** for milestones (First Step, Hat Trick, On a
  Roll, Week Warrior, Miner, Builder, Explorer, Monster Hunter and more).
  Optional **Challenge Tracker** on the HUD. Only counted on this computer;
  nothing in the game changes.
- **Seasonal Events**: a few weeks each year with three event challenges
  and a free hat for finishing them: Winter Wonderland (Dec 15 to Jan 6,
  Santa Hat), Spring Bloom (Flower Crown), Summer Splash (Sun Hat) and Spooky
  Season (Pumpkin Head). During an event the main menu gets snow, falling
  leaves, petals or sunshine, and a banner at the top left. Winter
  Wonderland is on now.
- **Accessibility** module: Easy-Read Text (more space between letters, no
  shadows, no slanted letters), Bigger Text (menus as big as fit, chat 1.5
  times as big), High-Contrast Menus (black and white with bright colors)
  and Read Chat Aloud (all chat, or only mentions and whispers, and Aero
  friends and party). It uses only a voice that's on your computer, so chat
  is never sent anywhere to be read.
- **Controller** support: left stick moves (as far as you push it), right
  stick looks, A jump, B sneak, X inventory, Y swap hands, LT use or place,
  RT attack or mine, LB/RB and the D-pad the hotbar, stick clicks sprint and
  camera view, D-pad up chat, D-pad down drop, Back the player list, Start
  the pause menu. In menus the left stick moves a cursor, A clicks, X
  right-clicks, Y moves a stack across and B goes back. In Photo Mode the
  right stick turns the camera. Look speed, dead zone and invert in the
  Controller module.

### Tests
- Desktop self-test "fun" run: Photo Mode on, a photo with a look and a
  frame saved to the gallery and Photo Mode off again; placing a block
  counts; a daily challenge and the first badge; Winter Wonderland's three
  challenges unlock the Santa Hat; easy-read and high-contrast menus; a
  pretend controller walks, looks, opens the inventory, moves the menu
  cursor and closes the menu with B.

## [3.6.0] - 2026-12-25

Batch 4 of the 20 new ideas: Building.

### Added
- **Build Tools** (V while playing, in your own worlds only: singleplayer, or
  a world you're hosting). Look at a block and press [ and ] to set two
  corners (a blue outline shows the box), then **Fill** it with the block in
  your hand, make a **Hollow Box** or **Walls**, **Clear** it, or
  **Replace** the block you were looking at with the one in your hand.
  **Copy** a build and **Paste** it where you look. **Mirror** copies every
  block you place or break to the other side of a line (east-west or
  north-south of where you stood). **Undo** puts the blocks back (the last 10
  changes). Up to 65,536 blocks at a time, cut into pieces the game allows.
  They use your world's own commands, run quietly as you, in your dimension;
  they never work on servers.
- **Item Guide** (G over an item in your inventory or a chest, or search for
  any item): how to craft it (every recipe, with arrows to flip through),
  what to smelt for it, what it smelts into, what it's used to make, and
  where to find it if it can't be crafted (like diamonds: deep underground,
  with an iron pickaxe). Click any item to look at that one; Back goes to the
  one before. It reads the game's own recipes, so it works offline.
- **Skin Editor** (Wardrobe, Edit My Skin): paint your skin pixel by pixel,
  with a 3D preview you can turn. Pencil, Eraser (for the hat and jacket
  layers), Fill (stays on one side of a body part) and Picker (or
  right-click); 24 colors, a rainbow and shades; **Mirror** paints both sides
  of the body at once; zoom in on one part (Face, Head, Hat Layer, Body,
  arms, legs); Wide or Slim arms; Undo and Redo. Saving makes a new custom
  skin and wears it (the one you had stays in your list). Other players see
  it the next time you join.

### Fixed
- After a Host World game mode ended, everyone got the Host World game mode
  setting (survival at first), so a host in a creative world was switched to
  survival. Now everyone gets back the game mode they had before the game;
  only friends who joined during the game get the Host World setting.

### Tests
- Desktop self-test "build" run: every Build Tools action checked block by
  block in a real world (fill 100, hollow box 18 air + 82 glass, undo, copy
  and paste, replace, walls, clear, mirror place and break), the Item Guide
  (recipes, smelting, where to find, search, G in the inventory) and the
  Skin Editor (painting with mirror, the face view, saving and wearing it).
- The new screens at 8 screen sizes: buttons fit and don't overlap.
- The game-modes run checks the host is back in creative after the games.

## [3.5.0] - 2026-12-25

Batch 3 of the 20 new ideas: Friends.

### Added
- **Shared waypoints.** Each waypoint in Waypoints (B) has Share: send it to
  your party or to a friend. It goes as a chat message Aero Client
  recognizes ("[Waypoint] Base @ 120, 64, -340 (Overworld)"), so it reads
  fine anywhere. A waypoint someone sends you waits at the top of your
  Waypoints with Add and Ignore. Only places people choose to share, never
  where anyone is.
- **Host World game modes** (the "Game Modes" button in Host World while
  hosting): **Hide and Seek** (the seeker can't see or move while everyone
  hides; hiders a seeker hits are found and join the seekers; hiders' name
  tags are hidden from seekers), **Build Battle** (a theme, everyone builds,
  then visits each build and votes 1-5 in chat) and **Race** (set a finish,
  everyone starts at you, 3-2-1-GO, places at the end). Run with the host
  game's own server commands, so friends never get cheats; teams, effects,
  game modes and the difficulty are put back afterwards (also if the world
  closed mid-game, the next time it's open).
- **Party mini-games**: Tic-Tac-Toe and Connect Four against someone in your
  party (click their name in the party bar, or ..., Mini-games). Moves go
  through the party chat and stay out of it.

### Tests
- The browser test's helper account sends a shared waypoint and a
  mini-game invite; the game must recognize both.
- Desktop self-test: a game-modes run (Hide and Seek, Build Battle and Race,
  alone) and rule checks for both mini-games.

## [3.4.0] - 2026-12-25

Batch 2 of the 20 new ideas: Your worlds.

### Added
- **A better world list.** Each world has a picture now (taken by itself about
  15 seconds into playing, once the world around you has loaded; this browser
  version never made them). A search box, Sort (Recent or A-Z), and folders:
  right-click a world to make it a favorite (always at the top), put it in a
  folder, download a backup, send it to a friend or see Storage; the button
  at the top shows one folder at a time. Each world shows when it was last
  backed up.
- **Session Recap** module (on by default): when you leave a world or server
  after 3 minutes or more, a card shows what you did: time played, distance
  walked, blocks mined and placed, mobs defeated, deaths and levels gained.
  For servers it uses the name in your server list, never the address.
- **Menu Background** module: stand somewhere you like and press "Take
  Picture": a 360° picture of your world (six sides, like Minecraft's own
  title screen) slowly turns behind the menus. Aero Settings, Menu Background
  switches between Animated, Still and Your World.
- **Send a world to a friend** (right-click a world, Send to a Friend): over
  the built-in network like Host World, so nobody sees anyone's IP. Your
  friend is asked first; worlds up to 48 MB. The world is added to their
  world list the next time it's open.
- **Storage** (right-click a world, Storage): how much of the browser's space
  the game uses, and each world's size, biggest first. A warning about 30
  seconds after starting if the space is almost full.

### Fixed
- **AeroHitbox showed nothing** for anyone who used it back when it was
  called "Hitbox Colors": it was switched to "Toggled" with no toggle key, so
  boxes only came with F3+B. It's set to "Always" now (once; a Toggled you
  pick yourself stays). When a server hides hitboxes on purpose (reduced
  debug info, which hides F3+B boxes too), AeroHitbox now says so once, with
  how a server owner can change it, instead of just showing nothing.
- The world list showed a strange box in the time on some computers (a
  special space the pixel font doesn't have).

## [3.3.0] - 2026-12-25

Batch 1 of the 20 new ideas: Safety and Chromebook.

### Added
- **Report a Bug** (Aero Settings, "Report Bug" in the corner): pick what
  went wrong, say what happened, then Copy Report or Save as File. The report
  has the Aero version, browser, graphics, screen, where you were, a few
  settings, the modules that are on and the last 60 game messages, with no
  private info: IPs, server and relay addresses, e-mails, keys and tokens,
  link details and your names are taken out (`net.aeroclient.util.Privacy`).
- **Friendlier crash screens.** The browser crash screen has a bar with
  "Copy report" and "Reload game", and its report has no private info. The
  world-crash screen has Copy Report and Report a Bug.
- **World Backup** module (on by default): after you leave a world you played
  in for 5 minutes or more, it reminds you to back it up (every 7 days per
  world), or backs it up by itself (at most once a day). A backup is an .epk
  file in your downloads, loaded again with Create New World, Load EPK File.
  Edit in the world list now has **Download Backup** (instead of "Open World
  Folder", which can't work in a browser), and the world list shows when each
  world was last backed up.
- **Battery Saver** module (on by default): when the computer isn't plugged
  in, at most 30 FPS (20 under 20% battery) and at most 300 particles; back to
  normal when plugged in. Never raises your own Max Framerate. Chrome and Edge
  (Firefox and Safari don't tell websites about the battery).
- **Auto-tune** module (on by default): the first time you play in a world it
  watches your FPS for 15 seconds, and if the game is slower than "Smooth
  Enough" (40 FPS) it turns down smooth lighting, clouds, render distance and
  fancy graphics, a little or a lot. "Check Now" runs it again (and can turn
  render distance up on a fast computer); "Undo" puts the settings back.

### Fixed
- World export didn't work at all in this 1.12 port (the game's world worker
  ignored the request); it now makes .epk (and vanilla .zip) files, and marks
  them as 1.12 worlds (they were marked 1.8).

### Tests
- The desktop self-test opens Report a Bug and the backup reminder at 8
  screen sizes, and at the end leaves its world like Save and Quit, gets the
  reminder and makes a real backup.

## [3.2.4] - 2026-12-24

### Fixed
- Host World stopped for everyone when the host (or a friend) switched to
  another tab: browsers run a hidden tab's timers only once a second, and once
  a minute after 5 minutes. While you host or play in a hosted world, a small
  helper now runs a hidden game tab's timers on a background worker (about 5
  game frames a second, so a hidden tab stays light), and the world's network
  loop no longer uses a timer the browser slows down. Tested in a really
  hidden Chrome tab: the game kept 290 timer runs a minute for 7 minutes
  (without it, Chrome slows a hidden tab down), and buttons work right after
  coming back. It's off when you're not hosting or joined.

### Tests
- New browser test `tests/browser/hiddentab.mjs`: plain Chrome (Playwright
  never really hides a tab) with the game behind another tab, keep-awake off
  and on.
- The first 3.2.4 test build didn't start in any browser and the tests
  stopped it before release: TeaVM writes `(function () { ... })()` in a
  browser script without its outer brackets, which no browser runs. The
  helper is now written without it, and a new build check
  (`tools/check_jsbody.py`) looks at all 366 browser scripts for it.
- The browser test now exits as soon as it's done (after failing, a browser
  that didn't close once kept it waiting until the 50-minute limit).

## [3.2.3] - 2026-12-24

### Fixed
- The website never had the launcher's own pixel font (Aero Pixel, since
  3.1.0): the two font files weren't in the list of files the build uploads,
  so the launcher's titles fell back to another font. Found by the browser
  test, which now names any file the launcher can't load.

## [3.2.2] - 2026-12-23

A bug hunt: every Aero screen opened at 8 window sizes from 320x240 up, every
mod and every setting tried in a world, the launcher at 5 window sizes.

### Fixed
- Emoji: the game's emoji picture script used a short name ("c") that the
  build also gave to one of its inputs, so the size became NaN and every emoji
  fell back to the plain font in every browser. Scripts that read the game's
  inputs now use long names of their own.
- Aero Settings: on short screens the Done button was below the bottom of the
  screen (and the browser test's click landed on Profiles instead, so its
  world test quietly didn't run).
- Profiles: Export, Delete and Done fell off screens 240 tall.
- Main menu: on small windows the left buttons (Quickplay, Host World, Social,
  Cosmetics) covered Singleplayer and the others; the middle buttons now
  narrow to fit, the account name stays clear of its arrow, and the language
  button no longer covers the credit line.
- Aero Social: the tabs ran into the close button on narrow windows and Add
  Friend disappeared (now an icon); the friends list said "Loading..." forever
  when the network couldn't be reached (now it says why).
- Wardrobe: the tab names ran into each other on small screens.
- FPS Benchmark: "Open a world first" was cut off ("Needs a world").
- Launcher on phones: the setup's buttons ran off the card, and the top bar
  pushed your picture off the screen.

- Host World gave up on a friend after 30 s without a word from their game;
  a slow computer can stop that long while it builds the world just after
  joining. It now waits a minute.

### Changed
- Starting singleplayer: "Kill Task" (which switches to the slower Single
  Thread Mode) shows after 15 seconds instead of 5, so a slow Chromebook gets
  time to start the world worker.

### Tests
- The browser test now fails when a browser doesn't get into its world (it
  used to pass anyway), and names any file the launcher can't load.
- A desktop self-test (`-Daero.selftest=1`) checks every screen's buttons fit
  from 320x240 up and tries every mod and setting in a world.
- The browser test's Low-end Preset click follows the button's new place, and
  the step fails if no frames are counted after it. The Host World test's two
  players use the Chromebook preset capped at 20 frames a second, Chrome
  doesn't put either window to sleep, and the test runs once more if it fails
  (two whole games with software graphics on one test computer sometimes
  stall for minutes, even with 3.2.1).
- The launcher's setup note can cap the frame rate (`fps`).

## [3.2.1] - 2026-12-23

### Fixed
- Pictures that fail to load (for example when a Chromebook runs low on
  memory with two games open) are tried again every few seconds, up to 6
  times, instead of staying broken: mobs, items and the creative menu fix
  themselves once there's memory again.
- The setup's last page said "All set" twice.

## [3.2.0] - 2026-12-23

**Your setup, your skin:** a new 5-step setup in the launcher, your skin's head
as your profile picture, real video screen sharing, and no more glitch texture.

### Added
- The launcher's setup has 5 steps:
  1. **Welcome**.
  2. **Profile & Skin**: sign up, log in or play as a guest; your name in the
     game; upload your own `.png` skin (64x64 or 64x32) or pick one of the 24
     default skins, with a preview you can turn around and classic or slim arms.
  3. **Performance**: Chromebook / Max FPS, Balanced or Fancy (render distance,
     particles, graphics, smooth lighting, clouds). The launcher looks at your
     graphics chip and marks the one it recommends.
  4. **Controls & HUD**: press the key you want for the Mod Menu (Right Shift
     unless you change it; keys the game needs, like W or E, are refused), pick
     an accent color (the launcher changes color right away), and turn
     ToggleSprint, FPS and Keystrokes on or off.
  5. **Finish**: what you picked, then the launcher.
  The first time the game starts after that, it puts all of it in place and
  skips its own setup questions. "Run the setup again" is in the gear menu.
- **Your skin's head is your profile picture** in the launcher (top right,
  the account menu, the card on Home). "Change skin" is in the account menu.
- The **Aero menu key can be changed** (it was always Right Shift), in the
  launcher's setup or in Aero's Keybinds.
- Aero Social: a **friend request bar** above your friends (who sent it,
  Accept, Decline, and how many more), and "N friend requests" at the top of
  your chats.
- Host World: friends get a message when you change the game mode they play in.

### Changed
- **Screen sharing is real video**: about 8 pictures a second at up to
  854x480, only sending what changed between pictures (VP8 through the
  browser's WebCodecs), still through the built-in network with your IP
  hidden. (60 fps would need a direct connection that shows your IP.)
- **Voice chat**: quieter microphones now count as talking, sound turns on
  with your next click if the browser held it back, relays that say "slow
  down" are skipped for a while, and calls show a meter for your mic and your
  friend, plus a clear message when the microphone is blocked.
- Two backup relays (offchain.pub, nostr.bitcoiner.social): 7 in all.

### Fixed
- A picture that can't be loaded now shows plain grey instead of the purple
  and black glitch checkerboard, everywhere in the game.
- Player skins that were unloaded (seen as a glitched face in chat heads and
  the inventory, for example in Host World) are loaded again.

## [3.1.0] - 2026-12-23

**The new launcher**, and sign-up that tells you what's wrong.

### Added
- A new look for the **Aero Launcher** (the website and the offline file):
  - a living pixel background: a sunset forest with stars, fireflies and
    drifting clouds that moves a little with your mouse (cherry petals for
    1.20, embers for 26.3). It stops while the game loads, so it never slows
    the game down;
  - **Aero Pixel**, the launcher's own pixel font (made for Aero Client) for
    titles and buttons;
  - a sliding menu, 3D version cards that lean toward the mouse, a big
    Launch button, and on Home your week of playtime and what's new.
- New **account screens** in the launcher: steps on the left, ticks as you
  type, show password, a password strength bar, a Caps Lock warning,
  **Save as a file** for your recovery code, and confetti when you're done.

### Changed
- Sign-up and log-in (launcher and game) show whether this computer can reach
  the Aero network: green when it can, red when it can't (school networks
  sometimes block the relays). They start connecting as soon as the screen
  opens and wait up to 15 seconds on slow Wi-Fi.
- "Can't reach the relays" now says how many answered and why that might be.
  In the game, long messages wrap onto more lines instead of being cut off.

## [3.0.0] - 2026-12-23

**Host World:** play your singleplayer world with your friends.

### Added
- **Host World** in the pause menu (where "Open to LAN" was), or on the main
  menu (pick a world and Host World opens when it loads). Choose:
  - who can join: **all friends**, or **only friends you invite**;
  - the game mode friends play in (it also switches friends already in),
    the difficulty, and whether friends can use cheats;
  - invite or kick friends, with "In your world", "Invited" and "Online"
    next to each one.
- Friends get a pop-up and an **invite card** (main menu and Aero Social) and
  join with one click; "Not now" hides it. Friends who come online later get
  the invite too. Up to 7 friends at once.
- It goes through the **built-in network** (the same free relays as chat,
  locked with a key only you and that friend have), so **nobody sees
  anyone's IP address**, with nothing to set up. The game's packets are
  numbered, receipted and resent if lost, so the world arrives whole even
  when the relays drop some (tested with 15% lost: 3 MB in about 16 s).
- Your world keeps running while you're in a menu (it pauses only when
  you're alone), and the pause menu shows "Hosting (2)".
- Server Info says "Hosting your world" or "Ali's world".
- A two-player test in real browsers: one hosts, one joins.

### Fixed
- Friends in a hosted world don't use your own world's waypoints.

## [2.10.2] - 2026-12-23

Calls actually connect now, built in, with nothing to set up.

### Fixed
- **Calls stuck on "Connecting...":** calls, screen sharing and party voice
  went through a free voice relay (Open Relay) whose shared login stopped
  working, so no call could connect, on any network. Now they don't need a
  voice relay at all.

### Added
- **Calls through the built-in network:** your voice is squeezed small (Opus,
  or plain sound in browsers without it) and goes through the same free
  relays as your messages, in pieces of about 0.2 seconds, only while you
  talk. Locked so only your friend can hear it; your IP stays hidden; still
  asks first. About half a second of delay, like a walkie-talkie. No account,
  secret or server needed: if messages work, calls work.
- **Screen sharing** the same way: a picture of your screen every 2 seconds.
- **Party voice** the same way: one locked piece of sound reaches the whole
  party.
- The GitHub check of the public relays now also checks they pass on voice.

### Changed
- **Friend codes** look like `Ali_93028`: your name and 5 numbers from your
  account's random key (so they can't be copied onto another account). Old
  codes like `Ali#K7Q2M9` still work, and a name that looks like a code (like
  `Kid_12345`) is still found as a name.
- Locking and signing are about 4 times faster (a table for the key math),
  which helps on Chromebooks.

## [2.10.1] - 2026-12-23

Aero Social looks new, the main menu is cleaner, and the party lobby has
Play together. 2.10.0 never came out on its own (its last check found the
problems fixed below), so this release also brings everything in 2.10.0:
the built-in network with no server and no Cloudflare.

### Changed
- **Aero Social, redone with animations** (same layout, so everything is
  where it was): the window pops in, an accent glow and a shine, chat rows
  that light up smoothly, an accent bar on the open chat, online dots that
  pulse, red badges that pop, the Friends tabs' highlight that slides, new
  messages that slide in, pages that fade in, and a message box that glows
  while you type (send lights up when there's text).
- **Your add-friend icon** (a person with a circled plus) on the Friends
  button (it glows when friend requests are waiting) and the Add Friend
  button. A "No friends yet" screen with a big Add Friend button. Your
  friend code on the Add Friend page, click to copy.
- **Main menu:** no more Singleplayer | Multiplayer card on the right. The
  party bar at the bottom left only shows while you're in a call (or when
  a friend invites you to a party, so you can accept); otherwise just
  "Press P to open Social".
- **Party lobby:** "Play together" (the leader takes the whole party) and
  "Play" (just you), like your photo.
- **No Cloudflare at all:** the game always uses the built-in network now.
  Before, the build still put in the old Cloudflare server's address when
  its settings were there, so the game skipped the built-in network.
  Accounts made on the old server don't carry over: make a new one (it
  takes a few seconds).

### Fixed
- The party lobby crashed the game in the browser right after joining a
  party (a number on it was written in a way the browser version can't do).
  The TNT Timer had the same problem. A check now stops this from coming
  back.
- Emoji pictures in Safari: a sturdier way to draw them (and if they can't
  be drawn, the plain emoji font is used without an error).

## [2.10.0] - 2026-12-22

Accounts, friends, chats, calls and the party now work **with no server to
set up** (no Cloudflare). The "not set up on this copy of Aero Client"
message is gone.

### Added
- **The built-in network** ([docs/NETWORK.md](docs/NETWORK.md)): Aero
  accounts, friends, chats, group chats, pictures, GIFs, voice messages,
  calls, screen sharing and the Friends Party all go through free public
  message relays, **locked (encrypted) on your computer** first. The relays
  carry them but can't read them or tell who's talking to who. Messages
  usually arrive in under a second.
- Your password never leaves your computer. Change password and "Forgot
  password" (recovery code) work, and your friends and chats come back on
  another computer.
- **Friend codes** like `Ali#K7Q2M9`, for adding someone whose name is taken
  twice.
- **Your IP stays hidden on calls:** voice calls, screen sharing and party
  voice always go through a free voice relay (Open Relay, no sign-up), so
  friends never see your internet address. The sound and picture are locked
  end to end.
- **Asks first** before your microphone or screen is used: before you call,
  answer a call, share your screen or join the party's voice chat.
- **Voice Calls** switch in Aero Social's settings: off means your mic and
  screen are never used for calls.
- **New log in / sign up screen**: you stand in the 3D lobby (looking at your
  mouse, with your name tag changing as you type) and a glass card slides
  in with Log in | Sign up tabs, boxes with icons, show/hide password, a
  password strength bar, a shake when something's wrong, and confetti, a hop
  and a spin when it works. Then your friend code and recovery code (with
  Copy). Your account page (password, log out, delete) has the same look.
  The first-start setup uses it too.
- The 3D **Party Lobby** (your party standing in a Minecraft world, like
  Fortnite): Aero Client always opens on the normal main menu. When you
  accept a friend's party invite (or a friend joins your party), you go
  to the party lobby with them; when the party's just you again, it's back
  to the normal menu. Aero Settings > Party Lobby turns it off.

### Changed
- The Aero server (Cloudflare) is now optional. If one is set up, it's used
  instead.
- Report now blocks the player (there's no server to send reports to).

## [2.9.1] - 2026-12-19

The Friends Party now looks like your OneClient party photo.

### Changed
- **Bottom left:** a "Press P to open Social" box (click it to open Social),
  and under it the party bar: **your card** (your face, your name, "You" and
  your speaker button for the voice chat), your party's faces, **invite** and
  **leave**. An invite shows as a card ("invited you to their party") with
  join and no.
- **Bottom right:** the play panel is now a tall card under your account,
  like the photo: **Singleplayer | Multiplayer** across the top, the server's
  big picture with its name, players online and ping, a full-width **Play**
  button ("Play with party" when you lead one), and a **Recent** row with
  your recent servers as little tiles and **All**.
- **Host World, Social and Cosmetics** moved to the left, under Quickplay, to
  make room for the play panel.

### Fixed
- A party member who had never opened the game (only used the website) was
  dropped from the party straight away. They now get the same 10 minutes as
  everyone else.
- Emoji: the browser now writes the emoji picture straight into the game's
  own pixels (the usual Eaglercraft way), and says in the console if a
  picture can't be made.

## [2.9.0] - 2026-12-19

Step 39 (Part 2): the Friends Party, from your photo.

### Added
- **Friends Party:** play together with up to **8 friends**. Anyone in the
  party can invite their own friends; one person leads.
- **The party bar** at the bottom left of the main menu, like your photo:
  everyone's faces (a yellow line on the leader, a green ring around whoever
  is talking, a red dot when someone is muted), then **invite** (pick an
  online friend), the **microphone** and **leave**, with "Press P to open
  Social" above it. Click a face to message them, or (if you lead) make them
  leader or take them out. A party invite shows right there with join and
  no buttons.
- **The play panel** at the bottom right, like your photo:
  **Singleplayer | Multiplayer** tabs, the server with its picture, players
  online and ping, a big green **Play** button, and **Recent** servers.
  When you lead a party, Play takes **the whole party** to the server: their
  games follow by themselves (if they're on a menu; if they're in a world,
  they get told and Play takes them there).
- **Party voice chat:** everyone in the party hears everyone (through the
  relay, so nobody sees anyone's IP address). Mute with the microphone
  button. While playing, a small list on the left shows who's talking.
- Social: your party above your name (faces, voice, leave), invites to answer
  there too, and **Invite to party** in every friend's ... menu.
- **P on the main menu** opens Social too.
- Aero Social mod settings: Party Voice Chat, Start Muted, Follow The Party,
  Party Invite Pop-ups, Who's Talking.

### Notes
- Playing your singleplayer world with the party comes with Host World
  (Step 40). For now the Singleplayer tab opens your worlds just for you.
- Someone who closes the game leaves the voice chat; after 10 minutes offline
  they leave the party too.

## [2.8.1] - 2026-12-19

### Fixed
- Emoji: on a computer without a color emoji font, emoji were drawn black on
  the dark menus (so you couldn't see them). They now show in white there.
  Windows, Mac and ChromeOS have color emoji, so they look the same as before.

### Tests
- The browser test computer gets a color emoji font, like real computers.
- The in-game voice call test now opens its friend page from a real local web
  server (Chrome blocked the old way from reaching the test server).

## [2.8.0] - 2026-12-19

Step 38 (Part 2): Aero Social, with friends, chats, group chats, voice
messages, pictures, emoji, voice calls and screen share, looking like your
OneClient photos.

### Added
- **Aero Social** (the Social button on the main menu, or **P** while
  playing; you can change the key in the Aero Social mod):
  - **Chat list** on the left like your photo: Search Chats, a **+** for a
    new group chat, each chat with faces, the last message and an unread
    count, and your own face, name and status at the bottom.
  - **Chats** on the right: the friend's face, name and online status at the
    top with **call**, **screen share** and **...** (remove, block, report)
    buttons. A new chat says "It's lonely in here... Be the first to send a
    message!".
  - **Friends** page: Online, All, Pending (accept or decline requests),
    Blocked, and a green **Add Friend** where you send requests and set your
    status line.
  - **Group chats** of up to **24 people**, made with the **Create group
    chat** window from your photo (search, tick boxes, "N selected (N/24)",
    green Create). Add people, see members, rename, leave.
- **The message bar:** your face, the text box, then **voice message** (click
  the microphone and talk for up to a minute, then Send; the X throws it away), **picture** (PNG, JPG, GIF
  or WebP up to 1.5 MB: pictures, GIFs and memes; GIFs move), **emoji** (a
  picker with 7 tabs, drawn in your computer's own emoji style: Windows, Mac
  or ChromeOS) and **Send**. Emoji show inside messages too.
- **Voice calls and screen share** with friends, from Social or while
  playing. A call bar at the top of the screen in game: mute, share your
  screen, see theirs, hang up. Their screen shows in a small window you can
  move.
- Pop-ups in game for new messages, friend requests (accept from the pop-up)
  and calls. Each can be turned off in the Aero Social mod.
- **Aero Social** mod (160 mods now): open key, message / online / request
  pop-ups, call bar.
- Server: friends, chats, pictures and the live connection (new messages, who's
  online and calls arrive straight away). See docs/SERVER.md.

### Safety
- Only friends can message or call you. Block and report on every friend.
  Blocked players can't find or message you.
- Calls go through a relay (Cloudflare's), so nobody sees your IP address.
- Messages are kept for 30 days (the newest 200 per chat). Deleting your
  account deletes your friends, messages and pictures.

### For the server owner
- Calls and screen share need the free relay set up once:
  docs/SERVER.md → "Voice calls and screen share". Chat works without it.

### Tests
- 16 new server tests (33 in all), a two-browser call test, and the browser
  test now accepts a friend request, gets a picture and a GIF, sends an emoji
  back and (in Chrome) makes a voice call from the game.

## [2.7.0] - 2026-12-18

Step 37 (Part 2): the HUD Design Studio and the Themes page, from your
OneClient photos.

### Added
- **HUD Design Studio:** click a HUD element in the HUD editor (or
  right-click it) and a panel opens on the side, like your photo: close and
  search at the top, "HUD Design Studio" and the element's name, then two
  tabs.
  - **Settings:** *Position* (Reset Position, Lock Position), *Scale*,
    *Background*, *Appearance* (text shadow), *Visibility* (show on the F3
    screen, with the player list, in menus, while chatting), then the
    element's own settings under *General*.
  - **Designer:** *Colors* (background, label and text colors) and *Shape*
    (corner rounding, a border and its color).
  - The panel moves to the other side when the element is on the right.
- **A toolbar under the picked element:** settings, hide/show, lock and
  remove. Its label shows its name, size and scale. Locked elements can't be
  dragged or resized by accident.
- **Themes page** in the mods menu: four looks to pick from (**Aero Glass
  Dark**, **Aero Glass Light**, **Minecraft Dark**, **Minecraft Light**) with
  little pictures of each, **Accent Color** (six colors, or Custom... for the
  Theme Maker) and an **Animations** switch.
- Settings pages can have headings (like "POSITION") and a search box.

### Changed
- The Right Shift menu's settings pages show the same headings and tabs.
- Every HUD element's settings now come in the same order.

## [2.6.0] - 2026-12-18

Step 36 (Part 2): the mods menu from your OneClient photos, and 7 more mods
(159 in all).

### Added
- **The new mods menu** (Right Shift), laid out like your photos:
  - **Sidebar:** the logo, a big **Edit HUD** button, then *Mods & Options*
    (Mods, Packs, Profiles, Keybinds, Benchmark), *Personalization* (Themes,
    Cosmetics, Preferences) and *Aero Client* (Changelog, Credits), with your
    face and name at the bottom.
  - **Top bar:** back and forward arrows (like a browser), the page name,
    search and close.
  - **Chips** for each kind of mod: All, Favorites, PvP, HUD, Render,
    Performance, Chat, Utility, Cosmetics, Misc (scroll them sideways when
    they don't fit).
  - **Tiles:** a picture and the mod's name on a bar that turns blue when
    it's on. Click to turn on/off, the gear or right-click for settings, the
    star for Favorites.
  - **Settings pages** fill the whole right side, with a line under each
    setting saying what it does, and **tabs** when a mod has a lot (AeroHitbox:
    General, Players, Mobs, Projectiles, Items & Other).
- **7 new mods:**
  - **FOV Changer:** stop (or soften) the view zooming when you sprint, have
    Speed, fly or pull a bow.
  - **Overlay Tweaks:** hide the dark screen edges, soften the underwater
    picture, hide the item name popup.
  - **Screen Tweaks:** less dark shade behind your inventory and menus, and
    the inventory stays centered with potion effects.
  - **Nick Hider:** shows another name instead of yours on your own screen,
    for videos (text boxes still show what you type).
  - **TNT Timer:** the seconds left above lit TNT, green to red.
  - **Loot Beams:** light beams over dropped items, colored by rarity (not
    through walls).
  - **Smooth Scrolling:** the game's lists (servers, languages, packs) glide
    when you scroll.

### Changed
- Escape in Themes, Cosmetics, Capes, Profiles, Aero Settings, the crosshair
  editor and Recent Servers goes back to where you came from
  (the menu), like Done, instead of out to the game.

### Fixed
- A description with more than one line showed a strange box in the
  settings list; now the first line shows and the rest is in the tooltip.

## [2.5.0] - 2026-12-18

Step 35 (Part 2): the game's first-time setup from your video, and the new
main menu from your photo.

### Added
- **First-time setup in the game**, one choice per page:
  **Look & Feel** (Dark or Light, the **Aero Glass** or **Minecraft** button
  style, GUI scale) → **Mods** (AeroSprint, Keystrokes, AeroBlur on or off)
  → **Motion Blur** (Disabled, Performance or Quality, with its strength and
  a little preview) → **All Done!** Back, Next and the dots at the bottom.
  The account part comes first only if the launcher didn't do it.
- **The new main menu:** the logo with Singleplayer, Multiplayer, Aero
  Settings, Options and Mods in the middle; **Quickplay** on the left (Youth
  Center SMP with how many are playing, your recent servers, all servers);
  your player, your account menu (edit profile, Aero Account, Classic menu),
  **Host World**, **Social** and **Cosmetics** on the right; and corner
  buttons for light/dark, What's new, Credits, Fullscreen and **back to the
  launcher**. Language is at the bottom.

### Changed
- Host World says it's coming soon (it needs shared worlds, which this
  version of Eaglercraft 1.12 doesn't have yet; that's Step 39).
- The splash text is gone from the main menu, like in the photo.

## [2.4.0] - 2026-12-18

Step 34 (Part 2): the launcher, like OneClient's.

### Added
- **The new Aero Launcher**, in the website *and* the offline file:
  a loading bar, then the first-time **setup** (make your Aero account or log
  in on the website, save your recovery code, or play as a guest), then the
  launcher. It never jumps straight into the game.
- Launcher pages: **Home** (a big picture, the version, Launch and version
  cards), **Versions** (cards and a side panel with Launch and View →), a
  page for each version (**Overview**, **Mods**, **Settings**), **Browse**
  (all 152 Aero mods: categories, search, cards or a list, and on/off
  switches that change the game's own settings) and **Stats**.
- **Stats:** total playtime, sessions, average session, active days, server
  joins, and "When you play" (by day or hour) and "Daily playtime" (2 weeks,
  a month or 3 months) charts. The game keeps them in this browser only.
- **Launch** starts the game in the same page: "**Loading Eaglercraft
  1.12**" (downloading, with the size), then "**Starting Up Eaglercraft
  1.12**" with the game's own progress (fonts, textures...), then the game.
  The launcher starts downloading the game in the background, so Launch is
  quick.
- A bell for What's new, and your account at the top right (log in, log out).

### Changed
- The game's own setup skips the account part when the launcher already did
  it, and uses your account name in the game if you ticked that.
- `play.html` is still there: the game on its own, without the launcher.

## [2.3.0] - 2026-12-18

Step 33 (Part 2, step 3): Aero mods.

### Added
- **AeroBlur:** blurs the world behind menus and inventories so they're easier
  to read (chat and the HUD editor are never blurred). Strength, fade-in, and
  whether to blur behind inventories. Cheap: the blur is worked out on a
  quarter-size picture, only while a menu is open.
- **Aero+:** Aero players on the same multiplayer server see each other's
  capes, hats, wings and a small blue Aero badge by their name. Needs an Aero
  account; one small request a minute while you're on a server. The server's
  address is scrambled before it's sent. **Share My Look** off hides you (you
  still see others). Only built-in cosmetics are shared, never your own cape
  picture.
- **Your background** in the launcher's gear menu: pick any picture from your
  computer and it goes behind the launcher. It's kept in your browser only
  and never uploaded. **Use the default** brings the pixel scene back.

### Changed
- **AeroHitbox** (was Hitbox Colors): show hitboxes always, with a toggle key,
  only on what you're looking at, or never; turn each kind of thing on or off
  with its own color (players, you, mobs, monsters, projectiles, items, XP,
  armor stands and frames); a color for what you're looking at and for mobs
  that were just hit; see-through sides; eye and look lines can be hidden.
  Boxes are the real size and hidden behind walls, and servers that turn off
  debug info turn them off too.
- **AeroNametag** (was Nametags): any background color, and tags can fade a
  little when far away. Name tags keep the same brightness at night.
- **AeroTime** (was Time Changer): new **Real Time** (your computer's clock)
  and **Fast Day** (a whole day in a few minutes).
- **AeroWeather** (was Weather Toggle): pick Clear, Rain, Snow or Thunder,
  just for your screen, with a strength. Weather Display still shows the real
  weather.
- **AeroSprint** (was Toggle Sprint).
- Renamed modules keep your settings, keybinds, favorites and HUD positions.
  Hitbox Colors users stay on F3+B (Show Condition: Toggled).
- 152 modules.

### Fixed
- Hitboxes no longer show faint diagonal lines across their sides.

## [2.2.0] - 2026-12-18

Step 32 (Part 2, step 2): the Aero Launcher.

### Added
- **Aero Launcher:** the website now opens a launcher first. Pick a version
  from the cards at the bottom and press **Launch** (or Enter). It remembers
  the version you picked.
- Versions: **1.12.2** plays now. **1.20** and **26.3** show as **Coming
  soon** until they're finished.
- **Versions** and **What's new** pages, a light look, your Aero account name
  at the top (from the game), and a link to the offline file.
- Our own pixel-art pictures for each version (drawn by the launcher, not
  Minecraft's official art).

### Changed
- The game page moved to `play.html` (the launcher is `index.html`). Worlds
  and settings are kept, because they belong to the website, not the page.

## [2.1.0] - 2026-12-18

Step 31 (Part 2, step 1): a setup screen and Aero accounts.

### Added
- **Setup screen** the first time Aero Client starts (and once for everyone
  who updates): Welcome → **your Aero account** → **What do you play?** →
  **Pick a look** → done. "Skip setup" is always there.
- **Aero accounts:** make one with just a username and password (no email,
  and not a Microsoft account), log in, or play as a guest. At sign-up you get
  a **recovery code** to save; it gets you back in if you forget your
  password, and you get a new one each time you use it.
- **What do you play?** PvP, Building, A slow computer, Videos and streams.
  Each one turns on its module pack (you can change them any time in Packs).
- **Pick a look:** dark or light menus and an accent color, right in the
  setup.
- **Aero Settings → Aero Account:** see who you're logged in as, change your
  password, log out, or delete your account for good.
- The **Aero server** (in `worker/`): runs on Cloudflare's free plan, and
  GitHub puts it online by itself once it's set up (docs/SERVER.md). Passwords
  are stored scrambled, never as text, and password guessing is slowed down.

### Changed
- Password boxes show stars and can't be copied.
- Aero Settings fits on smaller windows with the new Aero Account button.

## [2.0.0] - 2026-12-11

Aero Client 2.0: the last step of the 150-module plan. A bigger Aero menu,
search that finds everything, auto profiles, a Theme Maker with a light mode,
and a Crosshair Editor. All 150 modules were tested on together.

### Added
- **Favorites:** a star on every module card. Starred modules have their own
  Favorites page at the top of the Aero menu.
- **Module Packs:** a new Packs page that turns on a set of modules in one
  click: **PvP**, **Builder**, **Low-end** (also lowers render distance,
  graphics and clouds) and **Recording** (hides passwords and shows your keys,
  clicks and FPS). "Turn off" puts back what "Turn on" changed.
- **Search everything:** the search box also finds settings (the card says
  "Setting: ..." and clicking it opens the settings at that line, which
  glows), and screens like the Wardrobe, Theme Maker, Keybinds or Video
  Settings, as buttons above the results.
- **Auto profiles:** give a profile a server in Profiles ("This Server" fills
  it in), and it switches on by itself when you join that server.
- **Theme Maker** (Aero Settings, or search "theme"): a **light mode** for
  Aero Client's menus, 6 panel colors (Slate, Midnight, Grape, Forest, Ember,
  Mono), and any accent color from a rainbow bar. The game, the HUD and the
  title screen's sky keep their own colors.
- **Crosshair Editor** (Custom Crosshair's settings, or search "crosshair"):
  draw your own crosshair on a 15 by 15 grid, with Mirror, 5 starting shapes
  and a preview on sky, grass and stone. It's the new "Pixel Art" shape.

### Changed
- The Aero menu's sidebar has Favorites and Packs, and fits all 11 items on
  smaller windows.
- Aero Settings' "Theme Preview" button is now "Theme Maker".

## [1.9.0] - 2026-12-11

PvP visuals and cosmetics: 14 new modules. **150 modules now** (was 136).
Everything here is visual only, and only you see it.

### Added
- **Wardrobe:** a new screen to try on hats, wings, pets, trails, name
  colors and capes, with a preview of your player. Open it with the cape
  button on the title screen or at the top of the Aero menu.
- **Hats:** Top Hat, Crown, Party Hat, Cap or Halo.
- **Wings:** Angel, Dragon or Fairy wings that flap (faster while you fly
  or jump).
- **Companion Pet:** a little Slime, Aero Bot, Ghost, Fox or Bee that floats
  by your shoulder.
- **Name Color:** your own name in a color, or rainbow, on your nametag and
  in the Tab list.
- **Trails:** particles behind you as you walk.
- **Hit Sounds:** a ding, click, pop, bell or hat sound when your hit lands.
- **Custom Hit Particles:** extra particles where your hits land.
- **Kill Effects:** a lightning flash (it can't hurt anything or start
  fires), hearts, flames, fireworks or smoke where something you defeated
  was.
- **Kill Counter:** players and mobs you've defeated this session, on the
  HUD.
- **Attack Cooldown Style:** the attack cooldown as a bar, ring or percent.
- **Bow Charge Indicator:** how far your bow is drawn, and "Full!" when it's
  ready.
- **Arrow Trails:** sparkles, hearts, flames, notes, magic or rainbow behind
  your arrows.
- **Totem Pop Effect:** a chat line (and a pop-up if you like) with who
  popped a totem and how many times, plus a bigger burst of particles.
- **1.8 Sword Swing:** a steady swing animation that Haste and Mining
  Fatigue don't speed up or slow down.

### Changed
- A new **Cosmetics** tab in the Aero menu. The capes moved there from
  Misc.
- The cape buttons on the title screen and in the Aero menu now open the
  Wardrobe. The cape gallery is one click away inside it.

## [1.8.0] - 2026-12-11

Utility, part 2: 11 new modules. 136 modules now (was 125).

### Added
- **Friends List:** add friends by name; a green star by their messages and
  in the Tab list, and a pop-up when one joins your server. On by default.
- **Inventory Search:** a search box above your inventory and chests (click
  it or press Ctrl+F). Matching items get a blue outline and everything else
  dims; it also finds enchantments, like "mending". On by default.
- **Better Tooltips:** durability as numbers, what each enchantment does
  (hold Shift), the anvil cost, and the item ID. On by default.
- **Server Notes:** notes for each server, from the new Notes button in the
  server list (or a key in game); point at the server's name to read them.
- **Recent Servers:** a Recent button in the server list with the last
  servers you played on, even Direct Connect ones, with Join buttons.
- **Music Player:** add your own songs (mp3, ogg, wav, m4a) and play, pause
  and skip them while you play. They're kept in the browser.
- **Sound Filter:** turn down explosions, thunder, rain, cave noises,
  portals, villagers, endermen, ghasts, minecarts, pistons, fireworks or
  bosses on their own.
- **Screenshot to Clipboard:** every F2 screenshot is also copied, ready to
  paste (in browsers that allow it, like Chrome and Edge).
- **Copy Coordinates:** a key that copies where you're standing.
- **Clock Alarm:** a pop-up and bells at a time you set, like dinner time.
- **Break Reminder:** a friendly reminder to stretch and rest your eyes
  after a while of playing.
- Buttons in module settings, like "Open Waypoints", "Open Notepad", "Open
  Friends List" and "Add a Song".

### Fixed
- Chat Heads now finds the sender when a message starts with a friend star.

## [1.7.0] - 2026-12-11

Utility, part 1: 12 new modules and a new **Utility** tab in the Aero menu.
125 modules now (was 113).

### Added
- **Waypoints:** press B, add a waypoint where you're standing, and a beam
  of light with its name and distance shows the way back. Kept per world or
  server and per dimension; hide, recolor or delete them. On by default.
- **Notepad:** press N for three pages of notes that save by themselves.
  On by default.
- **Auto Reconnect:** if the connection to a server drops, it joins again
  after a few seconds (with a Cancel button). It never reconnects after a
  kick or a ban, and stops after a few tries.
- **Quick Rejoin:** a Rejoin button next to Disconnect in the pause menu
  (and an optional key). On by default.
- **Server Favorites:** star servers in the server list; favorites move up
  to the top. On by default.
- **Command Hotkeys:** run commands like /spawn or /home with one key. A
  command ending in a space opens chat with it typed in.
- **Durability Warning:** a pop-up and a sound when a tool or armor piece is
  about to break. On by default.
- **AFK Timer:** shows how long you've been away, with an optional chime.
- **Parkour Stopwatch:** step off a pressure plate to start, onto another to
  stop; remembers your best time.
- **Event Countdown:** counts down to a date you set, like a server event.
- **Compact F3:** a shorter F3 screen with just the useful lines.
- **Fullscreen Key:** pick your own fullscreen key (Right Alt by default),
  handy on Chromebooks without F11.

## [1.6.0] - 2026-12-11

Chat: 14 new modules and a new **Chat** tab in the Aero menu. 113 modules now
(was 99).

### Added
- **Chat Search:** press Ctrl+F while chat is open and type; chat shows only
  the messages with that text. Escape brings back what you were typing.
- **Chat Heads:** the sender's face next to their messages (vanilla chat and
  most server formats, like "[Rank] Name: hi").
- **Clickable Coordinates:** coordinates in chat ("120 64 -340",
  "x: 120 y: 64 z: -340") are underlined. Click them and a blue beam marks
  the spot in the world, with the distance, until you get there.
- **Private Message Alerts:** a pop-up and a chime when someone messages you
  (vanilla /msg and common plugin formats). On by default.
- **Emote Picker:** a smiley button on the chat box with symbols and text
  faces, and codes like `:shrug:` and `:heart:` that are swapped in when you
  send. On by default.
- **Chat Filter:** hides messages with words you choose, or stars the words out.
- **Spam Filter:** hides repeated messages, floods and symbol spam from players
  (never server messages, and never yours).
- **Join/Leave Filter:** hides "joined the game" and "left the game" messages.
- **Chat Colors:** colors for player names (yours in its own color) and for
  chat text that has no color of its own. Server colors are never changed.
- **Chat Style:** the background box (or none), how dark it is, text shadow
  and a thin accent bar.
- **Chat Size:** text size, width and height with more range than
  Minecraft's own sliders.
- **Chat Scroll Speed:** how many lines the mouse wheel scrolls.
- **Chat Logger:** keeps a log of chat in the browser, one file per day.
  Type `/aerolog` (or press its key) to download today's log.
- **Quick Replies:** send a saved message like "gg" with one key, with a
  short wait so it can't spam.

### Changed
- The Aero menu has a new **Chat** tab. Timestamps, Name Mention, Chat
  Stacking, Chat Copy, Better Chat, Auto GG and Password Hider moved there
  from Misc (their settings are kept).

## [1.5.0] - 2026-12-10

Render, part 2: 12 new modules for how the game looks. 99 modules now (was 87).

### Added
- **Better Grass:** grass and mycelium are green on the sides too, so hills
  look smooth instead of striped with dirt (like OptiFine's Better Grass).
  Fancy only turns a side green where the grass carries on down the slope;
  Fast turns every side green. It changes the block models while chunks are
  built, so it costs nothing per frame.
- **Chunk Borders:** the edges of the chunk you're in, with a grid on the
  walls near your height and the corners of the chunks around you.
- **Custom Clouds:** cloud height, see-through amount, speed and color.
- **Sun & Moon Size:** a bigger or smaller sun and moon.
- **Custom Water Color:** tints all water with a color you pick.
- **Rain & Snow Density:** lighter rain and snow, with fewer splashes; easier
  to see through and faster on slow computers.
- **View Bobbing:** separate amounts for the camera and your hand; the
  default holds the camera steady but keeps the hand bobbing.
- **Hide Hand:** hides your hand when it's empty, or always (items too).
- **Armor Hider:** hides helmets, chestplates, leggings or boots on you (or
  every player) so skins show. Only you see it; the armor still protects.
- **Hide My Potion Particles:** no potion swirls around you blocking your
  view (other players still see them).
- **No Pumpkin Overlay:** wear a carved pumpkin without it covering your
  screen.
- **No Portal Overlay:** no purple swirls or screen stretching while you
  stand in a Nether portal (Nausea from potions still wobbles the screen).

### Changed
- The browser test runs the FPS Benchmark a third time with Chunk Batching
  back on, so it's clear whether running second made "off" look faster.

## [1.4.0] - 2026-12-05

Render, part 1: 14 new modules for how the game looks. 87 modules now (was 73).

### Added
- **Motion Blur:** a smooth blur when you move or turn, mixing each frame with
  the ones before; the HUD stays sharp.
- **Color Filter:** Vivid, Warm, Cool, Black & White, Sepia, or your own
  saturation, brightness and contrast, for the world only (not the HUD).
- **Item Physics:** dropped items lie flat on the ground and blocks sit on
  it, instead of floating and spinning; they tumble while falling.
- **Glint Color:** any color for the enchantment shine on items and armor, or
  a rainbow.
- **Custom Sky:** your own colors for the sky and the horizon; night, sunsets
  and rain still change them.
- **Custom Fog:** less fog (Light), more fog (Heavy), or your own fog start.
- **Clear Water:** thinner fog underwater, to see further when swimming.
- **No Hurt Shake:** no (or less) camera shake when you get hurt.
- **Low Health Warning:** a red glow at the screen's edges when your health is
  low, pulsing faster the lower it gets.
- **Hand View:** move and resize the item in your hand.
- **Hotbar Style:** a rounded, see-through hotbar with a blue highlight that
  slides when you switch slots.
- **Damage Numbers:** numbers pop up over animals and monsters when they take
  damage (not players, on purpose).
- **Hitbox Colors:** colors for F3+B hitboxes (players, mobs, items), and
  options to hide the eye line, the look line and item boxes.
- **Break Progress:** how far along breaking a block is, as a percentage and a
  bar under the crosshair.

## [1.3.0] - 2026-12-05

Sodium-style Chunk Batching, and HUD, part 2: 10 new HUD modules. 73 modules
now (was 62).

### Added
- **Chunk Batching** (Performance, on by default): draws the world in big
  batches instead of one 16x16x16 piece at a time, the main idea behind
  Sodium, written from scratch for browsers (Sodium itself can't run in a
  browser or in Minecraft 1.12). Each 64x64x64 region's pieces are copied into
  one buffer on the graphics chip, so the pieces you can see are drawn in one
  or two calls per region instead of one call each. On the test scene that's
  about **500 → 130 drawings per frame**, with an identical picture.
  The test machines have no graphics chip (pixels are drawn by the main
  processor), and there the frame rate stays the same; the saving is for real
  computers and Chromebooks, where every drawing costs the browser time.
  Compare it yourself with the FPS Benchmark, on and off.
- **FPS Graph:** how long each recent frame took, so stutters show up as
  red spikes, with lines at 60 and 30 FPS.
- **Ping Graph:** your ping over the last 3 minutes, with lines at 80 and
  150 ms.
- **Biome Display:** the biome in the color of its grass, and its climate
  (warm or cold, and whether it rains, snows or stays dry).
- **World Time:** the time of day in the world as a clock, and how long until
  night or morning in real minutes.
- **Weather Display:** clear (sun or moon), rain, snow or thunderstorm, with a
  small picture, for where you are.
- **Nether Coordinates:** where you'd be in the Nether (or in the Overworld,
  from the Nether), for building portals in the right place.
- **Server TPS:** how fast the server is running (20 is full speed), worked
  out on any server; it says so when the server stops answering.
- **Held Item Info:** the name, durability and enchantments of what you're
  holding.
- **Pack Display:** which resource pack you're using, and whether the server
  sent one.
- **Death Coordinates:** says in chat where you died and shows the spot and
  how far away it is, remembered for each world and server.

### Changed
- **Auto Arrange:** when there's no free spot at all (a small screen with lots
  of HUD on), an element goes where it covers the least of the others.
- Day Counter and World Time show the world's real time even while Time
  Changer shows a different one.

## [1.2.0] - 2026-12-05

HUD, part 1: 11 new HUD modules, and HUD elements now arrange themselves so
they don't land on top of each other. 62 modules now (was 51).

### Added
- **Compass Bar:** a strip at the top with N, E, S, W, the in-between
  directions and your exact heading in degrees.
- **Day Counter:** which Minecraft day it is, and whether it's daytime,
  sunset, night or sunrise.
- **Session Stats:** kills, deaths, blocks broken and blocks placed since you
  joined.
- **Item Counter:** how many arrows, blocks, potions, golden apples and ender
  pearls you have, with each item's picture (totems and food can be turned
  on). "Hide Zero" hides what you have none of.
- **Light Level:** the light where you're standing. Red at 7 or less (where
  monsters can spawn), yellow when it's close.
- **Memory Usage:** how much memory the game is using (in browsers that tell
  it, like Chrome and Edge).
- **Session Timer:** how long you've been in this world or server, or since
  the game started.
- **Reach Display:** how far away your last hit landed, in blocks. It only
  shows the distance; it doesn't change your reach.
- **Scoreboard Editor:** move and resize the side scoreboard, with the red
  numbers hidden (you can turn them back on), and choose the text shadow and
  title background.
- **Boss Bar Editor:** move and resize boss bars, show only the bar or only
  the name, and choose how many show at once.
- **Tab List Editor:** ping as a number in color (green, yellow, red) instead
  of bars, make the list bigger or smaller, and hide the server's header and
  footer.
- **Auto Arrange:** HUD elements you haven't moved find a free spot by
  themselves, so turning on lots of them gives a tidy stack instead of a pile.
  They also keep clear of Minecraft's own scoreboard. Drag one in the HUD
  editor and it stays exactly where you put it; Reset Layout makes them all
  arrange themselves again.

### Changed
- Chat and the Tab player list now draw on top of HUD elements, so they're
  always readable.

### Fixed
- Pressing Ctrl+V can no longer type a "v" when the paste is missed.

## [1.1.1] - 2026-12-04

### Changed
- **Hunger & Saturation:** saturation is now shown as a gold outline around
  the hunger shanks, filling from the right in quarters (like AppleSkin).

### Fixed
- **Copy and paste** no longer show white browser pop-ups ("Please enter the
  text to paste" / "Here is the text you're trying to copy"). Ctrl+V takes the
  text straight from the browser's paste, without asking for clipboard
  permission, and copying works on pages that aren't https too.

## [1.1.0] - 2026-12-04

FPS boost, AppleSkin-style hunger info, an FPS Benchmark and a Password Hider.
51 modules now (was 38).

### Added

**A new Performance category in the Aero menu**, with the speed modules in one place.

- **Render Scale:** draws the world with fewer pixels (25-100%) and stretches
  it to fill the screen, while the hotbar, chat and menus stay sharp. "Auto"
  picks the scale by itself to stay near a target FPS.
- **Faster Chunk Loading:** gives chunk building extra time while lots of
  chunks are waiting, nearest and in front of you first. On the test computer
  the world came back about **twice as fast** (9.3 s → 4.8 s).
- **Dynamic FPS:** fewer frames while a menu is open in a world, and while
  you're AFK. The game itself keeps running at full speed.
- **Auto Render Distance:** lowers the render distance when the frame rate
  stays under your target and raises it again when there's room.
- **Entity Distance:** doesn't draw mobs and items that are far away.
- **Block Entity Distance:** doesn't draw far-away chests, signs, banners and
  heads (Minecraft draws them up to 64 blocks away).
- **Smart Leaves:** Fancy trees without drawing the hidden leaves inside them.
- **Fast Biome Colors:** less work per chunk; biome colors change in a step
  instead of a fade.
- **Animated Textures:** freeze lava, fire, portals and other animated blocks.
  The compass and clock always keep working.
- **Sky & Clouds:** turn off clouds, stars, the sun and moon, or sunset colors.

**Hunger (ideas from the AppleSkin mod):**
- **Hunger & Saturation:** saturated hunger shanks glow gold, and while you
  hold food, the shanks it would fill blink.
- **Food Preview:** food tooltips show how much hunger and saturation they give.

**Password Hider** (on by default): `/login`, `/register`, `/changepassword`
and similar commands show your password as stars while you type, and they're
kept out of your chat history.

**FPS Benchmark:** the new gauge button in the Aero menu runs a 20-second test
(your camera turns once around) and shows the average FPS and the 1% low, with
your last results to compare settings.

### Changed
- The Low-end Preset also turns on Render Scale (75%), Entity Distance,
  Block Entity Distance, Fast Biome Colors, Faster Chunk Loading, Animated
  Textures and Dynamic FPS.
- Entity Culling, Particle Limit, Smart Chunk Updates, Fast Text and Background
  FPS Limit moved from Render to the new Performance category.

## [1.0.0] - 2026-12-04

The first version of Aero Client: a fast, fair-play Eaglercraft 1.12.2 client
for the browser, made by AliEljamiy6666.

### Added

**Look and menus**
- A new rounded look for every menu, with an animated night-sky background,
  6 accent colors and the Aero Client pixel logo.
- An Aero title screen with your profile card, a one-click Join card for the
  featured server, Aero Settings and a Classic Menu switch.
- Aero Settings: accent color, rounded buttons, animated background, profiles,
  theme preview, screenshots, keybinds, the Low-end Preset and the welcome guide.

**The Aero menu (Right Shift)**
- 38 modules in Render, HUD, Misc and PvP, with search
  and settings for each module (sliders, colors, dropdowns, keys).
- HUD editor: drag, snap, resize and line up everything on your screen.

**Modules**
- HUD: FPS, Ping, Coordinates, Armor Status, Potion Effects, Clock, Server
  Info, Speed, Keystrokes, CPS Counter and Playing Status.
- PvP (visual only, fair play): Toggle Sprint, Custom Crosshair, Hit Color,
  Combo Counter, Old Animations and Low Fire & Shield.
- Render: Zoom (hold C), Fullbright (without showing hidden blocks), Block
  Outline, Time Changer, Weather Toggle, Particle Multiplier and Nametags.
- Performance: Entity Culling, Particle Limit, Smart Chunk Updates, Fast Text,
  Background FPS Limit and a one-click Low-end Preset.
- Chat: Chat Timestamps, Name Mention, Chat Stacking, Chat Copy, Better Chat
  and Auto GG.
- Screenshot Manager: F2 screenshots are kept in an in-game gallery (press G).
- Cosmetics: 18 animated capes, or your own cape picture. Only you see them.

**Settings and profiles**
- Everything saves by itself in the browser. Several profiles, switching,
  import and export (share a setup with friends), and a safe fallback with a
  backup if a settings file is broken.

**Servers**
- Youth Center SMP is featured: a pinned server-list entry, the live server
  icon, player count and message, a server info screen with its game modes,
  and one-click Join from the title screen.
- Aero Client tells servers its name and version (the "brand"), so server
  owners can see who uses it. See [docs/server-integration.md](docs/server-integration.md).

**Help for new players**
- Pop-up notifications, a three-page welcome guide, a What's New screen, a
  keybinds list that shows key clashes, and a credits screen.

**Releases**
- A web build to host online, and one offline .html file that works without
  internet (internet is only needed to join servers).
- Automatic builds, browser tests (Chrome, Edge, Firefox, Safari's engine and
  the offline file), hosting on GitHub Pages and one-click releases.

### Fixed
- The bugs found while testing for this release are listed in
  [docs/TESTING.md](docs/TESTING.md).

[1.1.1]: https://github.com/alieljamiy6666/aero-client/releases/tag/v1.1.1
[1.1.0]: https://github.com/alieljamiy6666/aero-client/releases/tag/v1.1.0
[1.0.0]: https://github.com/alieljamiy6666/aero-client/releases/tag/v1.0.0
