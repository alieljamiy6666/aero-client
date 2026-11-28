# Aero Client cape sharing (`aeroclient:cosmetics`)

Aero Client capes are drawn on each player's own computer, so normally only
you see your cape. A server can let Aero players see each other's capes by
supporting this small plugin message channel. Nothing here is required: on a
server that ignores the channel, Aero Client works exactly the same.

Players must turn on **Cosmetics, Share With Server** (it's off by default).
Only the built-in capes are shared. A player's own uploaded picture never
leaves their computer.

## The channel

- Name: `aeroclient:cosmetics` (exactly 20 characters, the longest name
  Minecraft 1.12 allows).
- After joining, the client sends a normal `REGISTER` plugin message with
  that name, so Bukkit/Spigot/BungeeCord know the player listens on it.

Every message on the channel starts with two bytes:

| Byte | Meaning |
| ---- | ------- |
| 0    | Version, always `1` for now. Messages with another version are ignored. |
| 1    | Type (see below). |

Strings are normal Minecraft strings (VarInt byte length, then UTF-8), at most
32 characters. UUIDs are two longs (most significant first), like
`PacketBuffer.writeUuid`.

## Client to server

| Type | Name  | Data           | When |
| ---- | ----- | -------------- | ---- |
| 1    | HELLO | `string capeId` | Right after joining, if sharing is on. |
| 2    | SET   | `string capeId` | When the player picks another cape, or turns sharing off (sends `none`). |

## Server to client

| Type | Name   | Data                          | Meaning |
| ---- | ------ | ----------------------------- | ------- |
| 16   | PLAYER | `uuid player`, `string capeId` | This player wears this cape. `none` (or an id the client doesn't know) removes it. |
| 17   | CLEAR  | nothing                        | Forget every other player's cape (for example after switching servers). |

A simple server plugin keeps a map of UUID to cape id, fills it from HELLO
and SET, and sends PLAYER messages: everyone's cape to a player who just sent
HELLO, and a player's new cape to everyone else who sent HELLO. Clients keep
at most 1000 other players' capes.

## Cape ids

`none`, `aero_classic`, `aero_sky`, `aero_midnight`, `aero_sunset`,
`aero_storm`, `aero_galaxy`, `aero_frost`, `aero_ember`, `aero_ocean`,
`aero_neon`, `yc_classic`, `yc_lava`, `yc_bedwars`, `yc_oneblock`,
`yc_parkour`, `yc_kitpvp`, `yc_pillars`, `yc_champion`.

Newer clients may know more ids. Older clients simply ignore ids they don't
have.

## Safety

The client never crashes or disconnects because of this channel. Broken,
short or unknown messages are ignored. When sharing is off, the client ignores
everything on the channel and sends nothing.
