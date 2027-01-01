# Texture credits

## Vanilla blocks and items: Minecraft 1.20.1 (official)

All vanilla 1.12 block and item textures, worn armor, beds, shulker boxes,
the oak sign, colormaps, the beacon beam, end portal and enchanting table
book use Mojang's own **Minecraft 1.20.1** textures, so the game looks like
1.20. They were taken from the public asset archive
https://github.com/misode/mcmeta (tag `1.20.1-assets`) and applied with
`tools/backport_textures.py`, which renames them to their 1.12 file names and
checks each one the way 1.12 loads it (modern water is gray and tinted in
code, so the water textures are colored with 1.20's default water color).

Minecraft assets are © Mojang Studios / Microsoft.

## New blocks and items

- **Minecraft 1.20 content** (cherry and bamboo sets, bamboo plant, pink
  petals, archaeology, decorated pots, torchflower, pitcher plant, chiseled
  bookshelf, hanging signs, armor trim templates, smithing table and its
  screen, chain, stripped logs, copper, amethyst, calcite, smooth basalt,
  tinted glass, deepslate and tuff, deepslate ores, waxed copper, lightning
  rod, bee nest, beehive, honey and honeycomb blocks, cornflower, lily of the
  valley, honeycomb, honey bottle, spyglass and its scope, the bee model and
  textures, campfire and soul campfire, campfire smoke, deepslate walls, blue,
  white, black and brown dye, candles and candle cakes, scaffolding, the
  blackstone family, basalt, lanterns, the glow squid, glow ink sac, glow item
  frame, camel, sniffer and sniffer egg, piglins, piglin brutes, hoglins,
  bamboo rafts, the glow and ink particles, crimson and warped wood, nylium,
  fungi, roots, sprouts and vines, wart blocks, shroomlight, soul soil, soul
  fire, soul torch and lantern, crying obsidian, lodestone, nether gold ore,
  moss, azaleas, cave vines and glow berries, spore blossom, rooted dirt and
  hanging roots, 1.20's cobblestone walls, the crossbow, the strider, warped
  fungus on a stick, the Pigstep disc, the snout banner pattern, the soul,
  soul fire flame, obsidian tear, spore and ash particles, the signs of every
  wood, glow lichen, big and small dripleaves, the respawn anchor, the potted
  plants, the zoglin, the axolotl and tropical fish (with their patterns),
  the axolotl and tropical fish buckets, the Relic disc, infested and
  reinforced deepslate, red and brown mooshrooms, the iron golem's cracks):
  Mojang's 1.20.1 textures and models. Hanging signs and
  the standing and wall signs of the other woods use the block models and sign
  textures of Minecraft 26.3 (1.20.1 drew them with a block entity renderer;
  the look is the same, pixel for pixel). The poplar sign's picture on the sign
  editing screen is made from 26.3's poplar sign texture (1.20 has no poplar). Armor trim
  textures are Mojang's 1.20.1 gray trim patterns colored with each
  material's 1.20.1 palette (what 1.20 does when it starts).
- **Mob shapes** of the camel, sniffer, hoglin, strider, axolotl and
  tropical fish: the geometry in Mojang's public Bedrock samples
  (https://github.com/Mojang/bedrock-samples), which match Java 1.20's
  models, drawn with the 1.20.1 textures.
- **Bastion remnants**: Mojang's 1.20.1 structure pieces, jigsaw pools and
  chest loot tables (https://github.com/misode/mcmeta, tag `1.20.1-data`),
  converted to 1.12 blocks and items by `tools/convert_bastions.py`.
- **Nether fossils**: the bone block shapes of Mojang's 1.20.1
  `structures/nether_fossils` (same source).
- **Netherite and Minecraft 26.3 content** (poplar set, red shrub, shelf
  mushroom, straw bed, cushions): Mojang's 26.3 textures and models
  (https://github.com/misode/mcmeta, tag `26.3-assets`).

All of this is done by `tools/generate_aero_assets.py --real <26.3 assets>
--real120 <1.20.1 assets>`.

## Sounds

The block and item sounds of the 1.20 content (amethyst, copper, chain,
calcite, basalt, bamboo, cherry wood, hanging signs, chiseled bookshelf,
decorated pot, suspicious sand and gravel, brushing, the smithing table, axe
stripping and scraping, deepslate, tuff, honey and honeycomb blocks, waxing,
the spyglass, honey bottles, bees and beehives, the campfire crackle, candles,
scaffolding, gilded blackstone, lanterns, glow squids, glow item frames, the
camel, sniffer and sniffer egg, piglins, piglin brutes and hoglins, the
Nether woods and plants, nylium, soul sand and soul soil, netherrack, nether
bricks, bone blocks, wart blocks, Nether ores, shroomlight, lodestone, moss,
azaleas, cave vines, spore blossoms, rooted dirt, hanging roots, the
crossbow, the strider, Soul Speed and Pigstep, glow lichen, dripleaves, the
respawn anchor, zoglins, axolotls, tropical fish and their buckets,
mooshrooms and iron golems, and the Relic disc) are Mojang's **Minecraft 1.20.1** sound files and
sounds.json entries (at most 6 variations per sound, to keep the download
small), copied by the same script. The Nether biomes' ambience (loops, moods
and extra sounds) and music (Lena Raine's Rubedo, Chrysopoeia and So Below and
C418's four Nether tracks) and the Relic disc (Aaron Cherof) are 1.20.1's
files made smaller (Ogg Vorbis quality
0) by the same script. The rest of 1.20.1's music (the overworld songs and the
biome songs of 1.18-1.20, the title screen, creative, End and underwater
music, by C418, Lena Raine, Kumi Tanioka and Aaron Cherof) and the old music
discs (C418) are 1.20.1's files made smaller still (mono, 22 kHz, Ogg Vorbis
quality 0). © Mojang Studios / Microsoft.

## Kept from "Backport Everything"

Textures that 1.20 has no 1.12-compatible version of keep the look of
**Backport Everything** (1.12-1.12.2 version, v1.8) by **samfortyseven**:
https://modrinth.com/mod/backport-everything — mostly mobs, chests (1.15
changed the chest texture layout), GUI screens and particles.

- The pack's original content is licensed under the
  [Creative Commons Attribution-ShareAlike 4.0 International License (CC BY-SA 4.0)](https://creativecommons.org/licenses/by-sa/4.0/).
- The pack includes select assets by **Qwuiblington** from
  "actually correct 1.14 texture backport".
- OptiFine-only parts of the pack (random mobs, connected textures, custom
  item textures, colors) are not included; Aero Client doesn't support them.
