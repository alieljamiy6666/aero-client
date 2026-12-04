# Version numbers and releases

## Version numbers

Aero Client's version has three numbers: **MAJOR.MINOR.PATCH**.

| Change | Example | Which number goes up |
| --- | --- | --- |
| Only fixes, nothing new | 1.0.0 → **1.0.1** | the last one (patch) |
| Something new (a module, a screen, a setting) | 1.0.1 → **1.1.0** | the middle one (minor), and the last goes back to 0 |
| A big change, like a new Minecraft version | 1.1.0 → **2.0.0** | the first one (major), and the others go back to 0 |

The version lives in **one place**: `VERSION` in
[`src/aeroclient/java/net/aeroclient/AeroClient.java`](../src/aeroclient/java/net/aeroclient/AeroClient.java).
The title screen, the credits, the release name and the brand Aero Client
sends to servers all read it from there.

## Making a release (all on github.com, works from a Chromebook)

1. **Raise the version.** Open `src/aeroclient/java/net/aeroclient/AeroClient.java`
   on GitHub, click the pencil, and change
   `public static final String VERSION = "1.0.0";` to the new number. Click
   **Commit changes** and keep **Commit directly to the main branch**.
2. **Write the changelog.** Edit [`CHANGELOG.md`](../CHANGELOG.md) and add the
   new version at the top, above the last one:

   ```markdown
   ## [1.0.1] - 2027-01-15

   ### Fixed
   - Zoom no longer sticks when you open your inventory.
   ```

   Use **Added** for new things, **Changed** for things that work differently
   and **Fixed** for fixes.
3. **Write the in-game What's New.** Edit
   [`desktopRuntime/resources/assets/minecraft/aeroclient/changelog.txt`](../desktopRuntime/resources/assets/minecraft/aeroclient/changelog.txt)
   and add the version at the top, the same way as the 1.0.0 entry:

   ```
   # 1.0.1 | Zoom fix
   x Zoom no longer sticks when you open your inventory
   ```

   `+` is something new, `*` something better, `x` a fix. Players see this once
   after they update.
4. **Wait for the build.** Each commit starts a build on the **Actions** tab.
   When it's green (about 35 minutes), the website already has the new
   version.
5. **Make the release.** **Actions** tab → **Build Aero Client** (on the left)
   → **Run workflow** → tick **Make a release** → **Run workflow**. About 35
   minutes later, the
   [Releases page](https://github.com/alieljamiy6666/aero-client/releases)
   has **Aero Client 1.0.1** with:
   - `Aero_Client_Offline.html`, the offline file
   - `Aero_Client_1.0.1_Web.zip`, the web build, for hosting somewhere else

   The "Download the offline file" link in the README always gives the newest
   one.

If something is missing, the release stops with a message telling you what
to fix: for example, if this version was already released (you forgot step 1)
or `CHANGELOG.md` has no entry for it (you forgot step 2).

## The shortcut (on a computer with Python)

```
python3 tools/version.py show          # prints the version
python3 tools/version.py bump patch    # 1.0.0 -> 1.0.1 (or: minor, major, 1.2.3)
```

`bump` changes `VERSION` and adds empty entries to both changelogs for you to
fill in. Then commit, push, and do steps 4 and 5.

## What players get

- **Website players** get the new version the next time they open or refresh
  the page.
- **Offline file players** keep their version until they download the new
  file. Worlds and settings are saved in the browser, not in the file, so in
  Chrome (and on Chromebooks) and Edge they carry over to the new file.
- After updating, everyone sees **What's New** once.
