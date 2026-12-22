# The built-in network (accounts, chat, calls and the party with no server)

Since 2.10.0, Aero accounts, friends, chats, group chats, pictures, voice
messages, calls, screen sharing and the Friends Party work **without any
server to set up**. Nothing to pay for, no Cloudflare account, nothing to keep
online. It's all in [`aeronet.js`](../desktopRuntime/resources/assets/minecraft/aeroclient/aeronet.js),
which runs in the player's browser.

(If someone does set up the Aero server from [SERVER.md](SERVER.md), Aero
Client uses that instead. You don't need to.)

## How it works, in simple words

Think of a sealed letter in the mail:

1. You write a message to Sam. Aero Client **locks it** (encrypts it) on your
   computer, so only Sam's Aero Client can open it.
2. It's carried by **free public message relays** (Nostr relays). They're like
   mail trucks: they carry the sealed envelope but can't open it. They also
   can't tell who it's from or who it's for. Each message goes out under a new
   throwaway identity, with an "address" only you and Sam understand.
3. Sam's Aero Client opens it, and Sam reads it in Aero Social like normal.

It's as fast as Discord: a message usually arrives in **under a second**. It
goes through 5 relays at once, so if one is slow or down, the others still
deliver it.

## Your account

- You make it with a **name and a password**, like before, and you get a
  **recovery code** to keep safe.
- Your password **never leaves your computer**. It only unlocks your account
  key, which is kept on the relays locked with your password (and once more
  with your recovery code). The relays can't open it.
- Use a **good password** (8+ characters, not "password123"). Like any
  password, a weak one could be guessed.
- You get a **friend code** like `Ali#K7Q2M9`. If two players have the same
  name, add a friend with their code.
- Changing your password and "Forgot password" (with the recovery code) both
  work. Your friends and chats come back when you log in on another computer.

## What's private and what's public

| Public (anyone could see it on the relays) | Locked (only you and your friends) |
|---|---|
| Your name and friend code, so friends can find you | Your messages, pictures, GIFs and voice messages |
| | Who your friends are, your groups, who you block |
| | When you're online and your status, only for friends |
| | Calls ringing, the party, party chat |
| | Your internet address (IP): calls go through a relay, so friends never see it |

There's no "report" button anymore (there's no one to report to): reporting
someone **blocks** them.

## Calls, screen sharing and party voice

- They **always ask first**: before you call, answer, share your screen or
  join the party's voice chat, Aero Client asks, and your browser asks to use
  your microphone or which screen to share.
- **Your internet address (IP) stays hidden.** Voice and screens never go
  straight to your friend: they always go through a free voice relay
  ([Open Relay](https://www.metered.ca/tools/openrelay/) by Metered), so your
  friend only ever sees the relay's address, never yours. The sound and
  picture are locked end to end, so the relay can't listen or watch.
- Open Relay needs no sign-up: Aero Client makes a short-lived login for it in
  your browser. It's free (shared, about 20 GB a month), so if it's ever busy
  or down, calls say they couldn't connect, and nothing else breaks.
  Messages, groups and the party don't use it.
- Don't want calls at all? Turn off **Voice Calls** in Aero Social's settings:
  your mic and screen are never used for calls, and calls to you aren't
  answered.

## At school

Some school networks block these relays (or calls). If messages don't send at
school, that's probably why. Tell us and we'll figure it out together. Aero
Client won't try to get around a school's filter.

## Tests

- `node --test tests/net/aeronet.test.mjs`: three pretend players on a local
  test relay (accounts, friends, chats, groups, pictures, calls ringing, the
  party, remove and block, password change and recovery).
- `node tests/browser/netcalls.mjs`: real Chrome pages make accounts, chat,
  have a voice call with screen sharing, and join party voice. With
  `REAL_RELAY=1` the calls go through the real free voice relay (GitHub runs
  this on every build).
- `node tests/browser/netgame.mjs URL`: the real game with no server.
- `node tests/net/publiccheck.mjs`: checks the real public relays (GitHub runs
  it on every build and shows a table in the job summary).
