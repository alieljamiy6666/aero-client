# Hosting Aero Client

Aero Client is just files: the Aero Launcher (`index.html`, which also starts
the game in the same page), the game on its own (`play.html`), the game
(`classes.js`), its textures and sounds
(`assets.epk`), an icon and a language file. Any website
host that can serve files works, and you don't need a server program. This
guide covers the free way that's already set up (GitHub Pages) and other ways
to get Aero Client to players.

## GitHub Pages (set up, free, updates itself)

Link to share: **https://alieljamiy6666.github.io/aero-client/**

Every time code is pushed to `main`, GitHub builds Aero Client and tests it in
four browsers. Only if every test passes does the `deploy-site` job put the new
build online. Then it checks the site answers. You never upload anything by
hand, and a broken build never goes online.

### Turning it on (one time only)

1. Open **https://github.com/alieljamiy6666/aero-client** and click
   **Settings** (in the row of tabs at the top).
2. In the menu on the left, click **Pages**.
3. Under **Build and deployment** → **Source**, choose **GitHub Actions**.
4. Open the **Actions** tab, click the newest **Build Aero Client** run, and
   press **Re-run all jobs** (or push any change). After about 35 minutes the
   site is online.

### Checking it

- **Actions** tab → the newest run → the `deploy-site` job shows
  "Aero Client is online" with the link.
- On the repository's main page, **Deployments** (on the right) shows when the
  site was last updated.
- If `deploy-site` failed at **Check that GitHub Pages is turned on**, do the
  steps above, then press **Re-run jobs**.

### Your own web address (optional)

If you buy a domain (like `aeroclient.net`), put it in **Settings → Pages →
Custom domain** and follow GitHub's instructions for your domain's DNS. The
site keeps updating the same way.

## The offline file (works anywhere, no website needed)

`Aero_Client_Offline.html` is the whole game in one file. Players download it
and open it in their browser. It works without internet; they only need
internet to join servers.

- **Newest version, always the same link:**
  https://github.com/alieljamiy6666/aero-client/releases/latest/download/Aero_Client_Offline.html
- **All versions:** https://github.com/alieljamiy6666/aero-client/releases

### Sharing it with Google Drive

1. Download `Aero_Client_Offline.html` from the Releases page.
2. In Google Drive, click **New → File upload** and pick the file.
3. Right-click it → **Share** → under **General access** pick **Anyone with
   the link** → **Copy link**.
4. Players open the link, click **Download** (Drive can't run the game in its
   preview), then open the downloaded file. On a Chromebook: **Files app →
   Downloads** → double-click it.

Upload the new file again after every release, so players get the newest
version.

## Other free hosts

These work the same way as GitHub Pages but you upload the files yourself.
Each needs a free account.

1. Download `Aero_Client_<version>_Web.zip` from the
   [Releases page](https://github.com/alieljamiy6666/aero-client/releases) and unzip it.
2. Upload the unzipped folder:
   - **Netlify Drop:** go to https://app.netlify.com/drop and drag the folder
     onto the page.
   - **Cloudflare Pages:** in the Cloudflare dashboard, create a Pages project
     with **Upload assets** and drag the folder in. (Each file must be under
     25 MB; Aero Client's biggest file is about 15 MB.)
3. Share the link they give you. Upload again after every release.

> Schools and workplaces often block game sites and file hosts, including
> GitHub Pages. Whether players can use Aero Client on a school or work
> computer is up to whoever runs it, so follow their rules.

## Hosting it anywhere else

Upload these files from the web build (the `aero-client-web` download on any
**Actions** run, or the `_Web.zip` on the Releases page) to the same folder:

```
index.html      (the Aero Launcher: loading bar, setup, launcher, then the game)
play.html       (the game on its own, without the launcher)
versions.json   (a copy of the version list; the launcher has its own inside)
build.json      (the version number, "What's new" and file sizes)
logo.png
emblem.png
classes.js
assets.epk
favicon.png
lang/en_us.lang
```

To add a version to the launcher (for example when 1.20 is ready), change its
entry in `site/versions.json` to `"status": "ready"`, and teach the launcher's
Launch button where that version's game files are (the next build puts the
list inside the launcher).

The pages must be opened over `http://` or `https://`. Opening `index.html` or
`play.html` straight from a computer's disk doesn't work (it says so); that's
what the offline file is for. The offline file has the same loading bar,
setup and launcher inside it.
