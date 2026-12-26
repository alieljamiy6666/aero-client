# Aero Client and servers

Aero Client works on every Eaglercraft 1.12 server. Nothing here is needed to
play; it's for server owners who want to know which players use Aero Client.

## How a server can tell a player is on Aero Client

Right after a player joins (the moment the world starts loading), Aero Client
sends two normal Minecraft plugin messages. Nothing else about the player or
their computer is sent.

### 1. `MC|Brand`

Every Minecraft client sends its "brand" on this channel: normal Minecraft
sends `vanilla`, and stock Eaglercraft sends `eagler`. Aero Client sends:

```
Aero Client
```

The data is one Minecraft string (a VarInt byte length, then UTF-8 text), the
same as every other client.

### 2. `aeroclient:brand`

For servers that want the exact version. First the client sends a `REGISTER`
plugin message containing `aeroclient:brand`, then one message on that channel:

| Field   | Type           | Value |
| ------- | -------------- | ----- |
| format  | byte           | `1` (goes up if this message ever changes) |
| name    | string         | `Aero Client` |
| version | string         | for example `1.0.0` |

Strings are Minecraft strings, like above.

The Eaglercraft handshake itself is unchanged, so EaglerXServer and other
Eaglercraft server software see Aero Client as a normal Eaglercraft 1.12
client.

### Reading it on a Spigot/Paper 1.12 server

A small plugin can listen on either channel:

```java
getServer().getMessenger().registerIncomingPluginChannel(this, "MC|Brand", (channel, player, data) -> {
    // data[0] is the string's length, the rest is the text
    String brand = new String(data, 1, data.length - 1, java.nio.charset.StandardCharsets.UTF_8);
    if (brand.equals("Aero Client")) {
        player.sendMessage("Thanks for playing with Aero Client!");
    }
});
```

The brand arrives a moment after `PlayerJoinEvent`, so wait a few ticks after
a player joins before checking it. On a BungeeCord network, the proxy's
`PluginMessageEvent` sees the same messages.

## The featured server: Youth Center SMP

Aero Client pins one server, Youth Center SMP, to the top of the server list:

- Address: `wss://YouthCenterSmp.eagler.host`
- It shows with the server's own icon and a **FEATURED** tag. The icon is
  the real one the server sends (its `server-icon.png`), and each player's
  game remembers the last one it saw, so it shows even when the server is
  offline. A simple placeholder is used only before the server has ever been
  reached.
- It can't be edited, deleted or moved, and it's never written into the
  player's saved server list, so a player can't lose it by accident. Servers
  the player added themselves are never touched.
- The title screen has a one-click **Join Youth Center SMP** button that shows
  how many players are on and the server's message of the day, plus an
  info button that opens a Server Info screen with the server's games.
- The **Playing Status** HUD module (on by default, can be turned off) shows a
  small "Playing on Youth Center SMP" card while you're on it.

The player count, message of the day and icon come from the same status
check the server list uses (an Eaglercraft MOTD query). The title screen asks
at most once every 30 seconds while it's open.

## Pop-ups for Aero players

A server can show Aero players a pop-up (a small card in the corner) instead
of a chat line. Send a normal chat message that **starts** with one of these
tags. The part before `|` is the title, and the part after it is the text:

| Message | What Aero players see |
| ------- | --------------------- |
| `[Popup] Bedwars starting! \| Get to your island` | A blue pop-up |
| `[Popup!] Lava is rising \| Climb up!` | A warning pop-up |
| `[Popup+] You won! \| +50 coins` | A green "good news" pop-up |

Players without Aero Client just see the message in chat, so it's safe to
send to everyone. Only a message that starts with the tag counts, so a
player who types `[Popup]` in chat can't make one, because their message
starts with their name. Colors are removed, the title is cut at 60 letters
and the text at 140. A player gets at most one new pop-up a second. Aero
players can turn pop-ups off (Mods, Server Pop-ups) or keep the message in
chat too.

Skript examples (Minecraft 1.12, Skript 2.6):

```
on join:
    send "[Popup] Welcome to the server! | Type /help to get started" to player

command /bedwarsstart:
    trigger:
        send "[Popup] Bedwars starting! | Get to your island" to all players

on death of player:
    send "[Popup!] You died | You'll be back in 5 seconds" to victim
```
