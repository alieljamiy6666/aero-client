# The Aero server (accounts, friends, chat)

Aero accounts, and later friends, chat, calls and world invites, need a small
server that's always online. Aero Client's server runs on **Cloudflare's free
plan** (Workers + Durable Objects). The code is in [`worker/`](../worker).
GitHub tests it and puts it online by itself; you only set it up once.

Until it's set up, everything in Aero Client works as normal, and the account
screens say "Aero accounts aren't set up on this copy of Aero Client yet".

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

Players can change their password, log out, or **delete their account for
good** in Aero Settings → Aero Account.

## Free plan limits

Cloudflare's free plan allows 100,000 requests a day, which is plenty for a
community: a login is one request. Aero+ adds one request a minute for each
player on a multiplayer server (about 60 an hour), so 100,000 a day covers
around 70 players online all day. If a limit is ever reached, requests fail
until midnight (UTC) and then work again. Nothing is charged on the free plan.

## Testing on your own computer

`cd worker && node --test test/*.test.mjs` runs the server's tests with plain
Node.js (22 or newer). `node test/devserver.mjs` runs a test server on
http://localhost:8787 (the desktop test runtime uses it with
`-Daero.server=http://localhost:8787`).
