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
