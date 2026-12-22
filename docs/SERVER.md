# The Aero server (optional)

> **You don't need this anymore.** Since 2.10.0, accounts, friends, chat,
> calls, the Friends Party and Host World use the **built-in network**, with
> no server and no Cloudflare: see [NETWORK.md](NETWORK.md). The official
> builds always use the built-in network, even if Cloudflare secrets are set.
> This page is only for someone who wants to run their own Aero server for
> their own copy (build it with the server's address in
> `desktopRuntime/resources/assets/minecraft/aeroclient/server.txt`).

The optional Aero server runs on **Cloudflare's free plan** (Workers + Durable
Objects). The code is in [`worker/`](../worker). GitHub tests it; it's only put
online when you run the **Aero Server** workflow by hand on the Actions tab.

## One-time setup (about 10 minutes)

1. **Make a free Cloudflare account** at https://dash.cloudflare.com/sign-up
   and confirm your email. No card is needed for the free plan.
2. In the Cloudflare dashboard, open **Workers & Pages** once. It asks you to
   **pick a workers.dev subdomain** (any free name, like `aeroclient`). Pick
   one. The server's address will be
   `https://aero-client-server.<your-subdomain>.workers.dev`.
3. **Copy your Account ID.** It's on the right side of the Workers & Pages page
   (or in the address bar: `dash.cloudflare.com/<account id>/...`).
4. **Make an API token:** click your profile picture (top right) → **My
   Profile** → **API Tokens** → **Create Token** → use the **Edit Cloudflare
   Workers** template → under *Account Resources* pick your account → under
   *Zone Resources* pick **All zones** → **Continue to summary** → **Create
   Token**. Copy the token now: Cloudflare shows it only once.
5. **Give both to GitHub** (never paste them into a file, a chat or an issue):
   in this repository go to **Settings** → **Secrets and variables** →
   **Actions** → **New repository secret**, and add:
   - `CLOUDFLARE_API_TOKEN` = the token from step 4
   - `CLOUDFLARE_ACCOUNT_ID` = the Account ID from step 3
6. **Put it online:** on the **Actions** tab, open **Aero Server** → **Run
   workflow**. When it's green, its summary shows the server's address.
7. **Tell the game:** on the Actions tab, run **Build Aero Client** (tick
   *Make a release* if you want a new release). Builds now include the
   server's address, and accounts work.

After that, GitHub updates the server by itself whenever `worker/` changes.

## What the server keeps

- **Accounts:** username, the password and recovery code **scrambled**
  (PBKDF2-SHA256 with a random salt; never stored as text), and when the
  account was made. No email, no real names.
- **Logins:** a scrambled copy of each login token, and when it was last used.
  Logins end after 60 days without use.
- **Try counters:** to slow down password guessing (10 wrong tries per
  username every 15 minutes, 30 per internet address) and to limit new
  accounts (5 per internet address per hour).

- **Aero+ (who's on which server):** while a logged-in player is on a
  multiplayer server, the game sends one request a minute with a scrambled
  code for the server's address (the address itself is never sent), the
  player's in-game name and the built-in cosmetics they're wearing. It's kept
  for 3 minutes, and only other Aero players on the same server get it back.
  Turning off **Share My Look** removes it straight away; logging out or
  deleting the account removes it too.

- **Aero Social (friends and chat):** friends, friend requests, who you
  blocked, group chats (up to 24 people) and their members, your status line
  and which built-in skin you use (for your face in friends' lists).
  **Messages** are kept for 30 days, and only the newest 200 in each chat.
  **Pictures, GIFs and voice messages** (up to 1.5 MB each) are kept with
  their message and deleted with it; uploads that were never sent are deleted
  after an hour. Only the people in a chat can see its pictures.
- **Friends Party:** who's in which party, who leads it, who's in its voice
  chat and muted, and party invites (they run out after 10 minutes). A party
  is gone when the last person leaves; someone offline for 10 minutes leaves
  by themselves. The party voice chat isn't kept: like calls, the server only
  passes the connection details between people in the same party.
- **Reports:** when someone reports a player, the report keeps that player's
  last 20 messages to the reporter, so it can be checked.
- **Calls** aren't kept: the server only passes the "ringing" and connection
  details between two friends. The sound and the screen go through
  Cloudflare's relay, encrypted, so neither friend sees the other's IP address.
- **Live connection:** while the game is open and you're logged in, it keeps
  one connection to the server (for new messages, who's online and calls),
  with a tiny "still here" message every 25 seconds.

Players can change their password, log out, or **delete their account for
good** in Aero Settings → Aero Account.
Deleting an account also deletes its friends, its direct messages and its
pictures and voice messages, and takes it out of its group chats.

## Voice calls and screen share (one more setup, about 5 minutes)

Chat, pictures, voice messages and parties work as soon as the server is
online. Calls, screen share and the party voice chat also need a **relay** (a TURN server), so friends never
connect straight to each other and never see each other's IP address.
Cloudflare's relay is free for the first 1,000 GB a month (a voice call uses
very little; screen share uses more).

Until this is done, the call buttons say "Voice calls and screen sharing aren't
turned on for this Aero server yet."

1. In the Cloudflare dashboard, open **Realtime** (it may be called **Calls**)
   → **TURN Server** → **Create**. Give it any name, like `aero-calls`.
2. Cloudflare shows a **Turn Token ID** and an **API Token**. Keep that page
   open; the API Token is shown only once.
3. Open **Workers & Pages** → **aero-client-server** → **Settings** →
   **Variables and Secrets** → **Add**. Pick **Secret** as the type and add two:
   - `TURN_KEY_ID` = the Turn Token ID
   - `TURN_KEY_API_TOKEN` = the API Token
   Then click **Deploy**. Never paste them into a file, a chat or an issue.
4. That's it: calls work straight away (no new build needed). GitHub's updates
   to the server keep these secrets.


## Free plan limits

Cloudflare's free plan allows 100,000 requests a day, which is plenty for a
community: a login is one request. Aero+ adds one request a minute for each
player on a multiplayer server (about 60 an hour), so 100,000 a day covers
around 70 players online all day. If a limit is ever reached, requests fail
until midnight (UTC) and then work again. Nothing is charged on the free plan.

Aero Social adds a few requests: opening the friends list, sending a message
or a picture is one request each, and the live connection counts a little for
each player with the game open. The limits on messages (40 a minute), friend
requests (30 a day) and uploads (30 pictures or voice messages an hour) keep
any one player from using it all up.

## Testing on your own computer

`cd worker && node --test test/*.test.mjs` runs the server's tests with plain
Node.js (22 or newer), including friends, chat, pictures, groups and calls. `node test/devserver.mjs` runs a test server on
http://localhost:8787 (the desktop test runtime uses it with
`-Daero.server=http://localhost:8787`). The test server also does the live
connection, and lets calls connect without a relay (only on your own computer).
`node tests/browser/calls.mjs http://localhost:8788` (with a test server on
port 8788) calls between two Chrome pages, and `node tests/browser/party.mjs
http://localhost:8788` puts three Chrome pages in a party voice chat.
