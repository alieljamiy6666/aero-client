# Changelog

Every Aero Client release, newest first.

Version numbers go **MAJOR.MINOR.PATCH**: a fix raises the last number
(1.0.0 → 1.0.1), something new raises the middle one (1.0.1 → 1.1.0), and a
big change, like a new Minecraft version, raises the first one (→ 2.0.0).
How to make a release is in [docs/RELEASING.md](docs/RELEASING.md).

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

[1.0.0]: https://github.com/alieljamiy6666/aero-client/releases/tag/v1.0.0
