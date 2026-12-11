# Credits and licenses

Aero Client exists because of a lot of other people's work. Thank you!

## The people

| Who | What they did |
| --- | --- |
| **AliEljamiy6666** | Made Aero Client: the idea, the design and every step of building it. Owner of Youth Center SMP. |
| **PeytonPlayz595** | Made [Eaglercraft 1.12](https://github.com/Eaglercraft-1-12/1.12), the port of Minecraft 1.12 to the browser that Aero Client is built on. |
| **CatFoolYou** and **Leah Anderson** | Fixes and improvements to Eaglercraft 1.12. |
| **lax1dude** and **ayunami2000** | Made [EaglercraftX](https://git.eaglercraft.rip/eaglercraft/), the engine that runs Minecraft in a browser. |
| **Alexey Andreev** | Made [TeaVM](https://teavm.org/), which turns the Java code into the web version. |
| **Mojang Studios** | Made Minecraft. |
| **The Youth Center SMP players and staff** | Aero Client's featured server. |

### Ideas from other mods

Some Aero Client modules do the same job as well-known mods for other versions
of Minecraft. No code or pictures were copied; Aero Client has its own versions
written for Eaglercraft, and these mods get the credit for the ideas:

| Mod | By | Idea used in |
| --- | --- | --- |
| [Sodium](https://github.com/CaffeineMC/sodium) | JellySquid and the CaffeineMC team | Chunk Batching (drawing the world region by region), Faster Chunk Loading, Fast Biome Colors |
| [AppleSkin](https://github.com/squeek502/AppleSkin) | squeek502 | Hunger & Saturation, Food Preview |
| [OptiFine](https://optifine.net/) | sp614x | Smart Leaves, Fast Biome Colors ("Smooth Biomes"), Animated Textures, Sky & Clouds, Clear Water, Custom Fog, Better Grass (Fast and Fancy), Custom Clouds, Rain & Snow Density, Custom Water Color ("Custom Colors") |
| [ItemPhysic](https://www.curseforge.com/minecraft/mc-mods/itemphysic) | CreativeMD | Item Physics |
| [ToroHealth Damage Indicators](https://www.curseforge.com/minecraft/mc-mods/torohealth-damage-indicators) | ToroCraft | Damage Numbers |
| [Dynamic FPS](https://github.com/juliand665/Dynamic-FPS) | juliand665 | Dynamic FPS |
| [Chat Heads](https://github.com/dzwdz/chat_heads) | dzwdz | Chat Heads |
| Minecraft 1.16 and newer | Mojang Studios | Entity Distance (newer versions have an "Entity Distance" video setting) |

## Licenses

**Aero Client and Eaglercraft 1.12** are licensed under the
[Apache License 2.0](LICENSE) (Copyright 2025 PeytonPlayz585). Aero Client's
own code is released under the same license; see [NOTICE](NOTICE). Every
change Aero Client makes to an existing file is marked with an
`// Aero Client` comment, so it's easy to see what's new.

**EaglercraftX** files (the `net.lax1dude.eaglercraft` packages) keep their
own copyright headers by lax1dude and ayunami2000, unchanged.

**Minecraft**'s code and game files belong to Mojang AB. Aero Client is a
fan-made project. It is not an official Minecraft product and is not made by,
approved by or connected to Mojang or Microsoft.

## Libraries

These come with Eaglercraft 1.12. Each keeps its own license and copyright
notice. The full license texts are in
[desktopRuntime/resources/assets/eagler/credits.txt](desktopRuntime/resources/assets/eagler/credits.txt),
which the game also shows under **Credits → Full Credits**.

| Library | By | License | Used for |
| --- | --- | --- | --- |
| [TeaVM](https://teavm.org/) | Alexey Andreev | Apache 2.0 | Java to JavaScript, the Java runtime in the browser |
| [Google Guava](https://github.com/google/guava) | Google | Apache 2.0 | Needed by Minecraft 1.12 |
| [Apache Commons](https://commons.apache.org/) Lang, IO, CSV, Codec | Apache Software Foundation | Apache 2.0 | Minecraft 1.12, Base64, build tools |
| Apache Harmony | Apache Software Foundation | Apache 2.0 | Text formatting in the browser |
| [Netty](https://netty.io/) (ByteBuf) | The Netty Project | Apache 2.0 | Minecraft's networking |
| [fastutil](https://fastutil.di.unimi.it/) | Sebastiano Vigna | Apache 2.0 | Fast collections |
| [HPPC](https://github.com/carrotsearch/hppc) | Carrot Search | Apache 2.0 | Fast collections |
| [JOML](https://github.com/JOML-CI/JOML) | httpdigest | MIT | Math for the renderer |
| [Bouncy Castle](https://www.bouncycastle.org/) | The Legion of the Bouncy Castle | MIT-style | MD5 and SHA hashes |
| [JSON-java](https://github.com/stleary/JSON-java) | Sean Leary | Public domain | Reading and writing JSON (Aero Client's settings use it too) |
| [JZlib](http://www.jcraft.com/jzlib/) | ymnk, JCraft | BSD-style | Compression |
| [JOrbis](http://www.jcraft.com/jorbis/) | ymnk, JCraft | LGPL 2.0 or later | Ogg Vorbis sound decoding |
| javax.annotation | Oracle | CDDL 1.1 / GPL 2 with Classpath Exception | Needed by Guava |
| JCIP annotations | Brian Goetz | CC BY 2.5 | Needed by Guava |
| [Alfheim](https://github.com/Red-Studio-Ragnarok/Alfheim) (parts) | Red Studio | MIT | Faster lighting |
| OptiFine (parts) | sp614x | as included in Eaglercraft 1.12 | Rendering helpers |

Only in the desktop test runtime (not in the web or offline builds):
[LWJGL 3](https://www.lwjgl.org/) (BSD 3-Clause), ANGLE (BSD 3-Clause),
[Java-WebSocket](https://github.com/TooTallNate/Java-WebSocket) (MIT),
webrtc-java (Apache 2.0), 3D Sound System by Paul Lamb (SoundSystem license)
and NanoHTTPD (BSD 3-Clause).

Only for building and testing (never shipped to players): Gradle (Apache 2.0)
and [Playwright](https://playwright.dev/) (Apache 2.0).

**JOrbis is LGPL.** The LGPL lets Aero Client include it as long as its source
code stays available and can be changed. It is: it's in
`src/teavm/java/com/jcraft` in this repository.

## Following the licenses

What the Apache 2.0 license asks for, and how Aero Client does it:

- Include a copy of the license: [LICENSE](LICENSE).
- Keep the copyright notices: every file keeps its original header, and
  [NOTICE](NOTICE) and this page list everyone.
- Say what was changed: changed lines are marked `// Aero Client`, and new code
  is in its own `net.aeroclient` package.
- Don't use other people's names to promote the project as if they made or
  approved it: Aero Client always says it's *based on* Eaglercraft 1.12, and
  that it isn't made by or connected to Mojang or Microsoft.
