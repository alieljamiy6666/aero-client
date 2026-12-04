# Texture credits

## Modern textures: "Backport Everything"

Aero Client's built-in block, item, mob, armor and GUI textures come from
**Backport Everything** (1.12-1.12.2 version, v1.8) by **samfortyseven**:
https://modrinth.com/mod/backport-everything

- The pack's original content is licensed under the
  [Creative Commons Attribution-ShareAlike 4.0 International License (CC BY-SA 4.0)](https://creativecommons.org/licenses/by-sa/4.0/).
- The pack includes select assets by **Qwuiblington** from
  "actually correct 1.14 texture backport".
- Vanilla Minecraft assets are © Mojang Studios and are not covered by CC BY-SA 4.0.

Changes made for Aero Client (applied by `tools/backport_textures.py`):

- A few textures the pack ships under modern or misspelled names were copied
  to the 1.12.2 file name the game actually loads (for example
  `beetroots_stage0.png` -> `beetroots_stage_0.png`,
  `red_standstone_smooth.png` -> `red_sandstone_smooth.png`).
- OptiFine-only parts of the pack (random mobs, connected textures, custom
  item textures, colors) are not included; Aero Client doesn't support them.

## Netherite and Minecraft 26.3 stand-in textures

The textures for Netherite, the Poplar wood set, Straw Bed, Shelf Mushroom,
Red Shrub and the colored Poplar leaves were made by
`tools/generate_aero_assets.py` by recoloring the textures above (for
example, Netherite tools are the diamond tools recolored). As adaptations of
CC BY-SA 4.0 material, these recolored textures are also shared under
CC BY-SA 4.0. Replace them with real 26.3 textures any time by running
`tools/backport_textures.py` on a 26.3 resource pack or client jar.
