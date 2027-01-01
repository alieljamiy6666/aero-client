// Aero Client browser smoke test (runs on GitHub's computers, see .github/workflows/build.yml).
//
// For each browser: opens the web build, waits for the game to start, clicks
// through the name screen, the setup screen (making an Aero account on a test
// server when AERO_TEST_SERVER is set), the title screen and Aero
// Settings, creates a singleplayer world, and measures the frame rate with the
// Low-end preset off and on. It prints every error the page shows, a summary
// table, and small screenshots (as text) so they can be read from the log.
//
// If OFFLINE_FILE is set, Chrome also opens that offline .html file straight
// from the disk with all internet blocked, and plays it the same way.
//
// Usage: node tests/browser/smoke.mjs <url> [browser names...]
import { chromium, firefox, webkit } from 'playwright';
import fs from 'node:fs';
import http from 'node:http';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { vrTest, vrLauncherTest, vrAppTest } from './vrtest.mjs';

const HERE = path.dirname(fileURLToPath(import.meta.url));
const ROOT = path.join(HERE, '..', '..');

const URL = process.argv[2] || 'http://localhost:8080/play.html';
// the Aero Launcher sits next to the game page
const LAUNCHER_URL = URL.replace(/play\.html$/, 'index.html');
// Set JOIN_FEATURED=1 to also join Youth Center SMP once in Chrome (only when started by hand, never on every push).
const JOIN_FEATURED = process.env.JOIN_FEATURED === '1';
const OFFLINE_FILE = process.env.OFFLINE_FILE || '';
const ONLY = process.argv.slice(3);
// A local Aero server (worker/test/devserver.mjs) to make test accounts on; '' = skip that part.
const AERO_TEST_SERVER = process.env.AERO_TEST_SERVER || '';
const W = 1166, H = 518; // same size as the desktop tests, so the GUI scale is 2

const BROWSERS = [
  { name: 'Chrome', type: chromium, opts: { channel: 'chrome' } },
  { name: 'Edge', type: chromium, opts: { channel: 'msedge' } },
  { name: 'Firefox', type: firefox, opts: {} },
  { name: 'WebKit (Safari engine)', type: webkit, opts: {} },
];

// Where things are on screen at 1166x518 (game pixels = screen pixels).
const AT = {
  profileDone: [581, 441],
  keepUsername: [580, 388], // "Continue Anyway" on the browser's "Default Username Detected" screen
  understand: [580, 336], // "I Understand" on Eaglercraft's first-start notice
  quickplay: [128, 196], // the Quickplay list on the left of the main menu
  joinFeatured: [128, 238], // its first row: Youth Center SMP (only with JOIN_FEATURED=1)
  setupPrimary: [930, 466], // Get started / Next / Make account (bottom right of the setup's account pages)
  configureNext: [1062, 482], // Next / Finish on the Look & Feel, Mods, Motion Blur and All Done pages
  setupSkip: [266, 466], // "Skip setup" on the setup's Welcome page
  setupName: [840, 203], // the Username box on the log in / sign up screen (opens after Get started)
  setupSaved: [632, 308], // "I saved my recovery code" tick on that screen, after signing up
  setupContinue: [840, 419], // Continue on that screen, after signing up
  singleplayer: [582, 222],
  aeroSettings: [582, 318],
  lowEnd: [684, 328], // Aero Settings' Low-end Preset (its short-screen layout at this size)
  settingsDone: [581, 479],
  createNew: [738, 433],
  worldName: [580, 226],
  moreOptions: [580, 392],
  allowCheats: [420, 320],
  createWorld: [420, 480],
  saveAndQuit: [581, 356], // "Save and Quit to Title" in the pause menu
  firstWorld: [583, 100], // the first world in the world list
  worldEdit: [346, 482], // Edit under the world list
  downloadBackup: [583, 268], // Download Backup on the world's Edit screen
  menuGear: [124, 365], // Preferences in the Aero menu's sidebar
  menuGauge: [124, 259], // Benchmark in the Aero menu's sidebar
  benchStartFirst: [374, 340], // "Start" on the benchmark screen with no results yet
  benchStartAgain: [374, 390], // "Run Again" once there's a result
  menuSearchClear: [1046, 40], // the x in the Aero menu's search box (also just focuses it when empty)
  firstResultToggle: [378, 200], // the first module tile in the Aero menu (a click turns it on/off)
  menuClose: [1094, 40], // the x at the top right of the Aero menu
  socialButton: [128, 280], // Social on the main menu (left side, under Host World)
  socialPending: [679, 40], // the Pending tab on the Friends page
  socialAccept: [1061, 138], // the green tick on the first friend request
  socialFirstChat: [190, 95], // the first chat in the list on the left
  socialEmoji: [1067, 474], // the smiley in the message bar
  socialFirstEmoji: [775, 252], // the first emoji in the picker
  socialCall: [995, 43], // the phone at the top of a chat with a friend
  socialPartyJoin: [274, 421], // the green tick on a party invite, above your name in Social
};

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
/** The Aero account each browser made in the setup (for the Social test). */
const accountOf = {};

async function shot(page, label) {
  try {
    const buf = await page.screenshot({ type: 'jpeg', quality: 45 });
    const b64 = buf.toString('base64');
    const parts = Math.ceil(b64.length / 3000);
    for (let i = 0; i < parts; i++) {
      console.log(`SHOT ${label.replace(/\s+/g, '_')} ${i + 1}/${parts} ${b64.slice(i * 3000, (i + 1) * 3000)}`);
    }
  } catch (e) {
    console.log(`(no screenshot for ${label}: ${e.message})`);
  }
}

/** A picture that isn't a page screenshot (like the headset's view), printed like shot() does. */
function pictureLog(label, buf) {
  const b64 = buf.toString('base64');
  const parts = Math.ceil(b64.length / 3000);
  for (let i = 0; i < parts; i++) {
    console.log(`SHOT ${label.replace(/\s+/g, '_')} ${i + 1}/${parts} ${b64.slice(i * 3000, (i + 1) * 3000)}`);
  }
}

async function click(page, [x, y], wait = 700) {
  await page.mouse.move(x, y);
  await page.mouse.down();
  await sleep(60);
  await page.mouse.up();
  await sleep(wait);
}

/** Frames drawn per second, counted from the game's requestAnimationFrame calls. */
async function measureFps(page, seconds) {
  const start = await page.evaluate(() => window.__aeroFrames || 0);
  await sleep(seconds * 1000);
  const end = await page.evaluate(() => window.__aeroFrames || 0);
  return Math.round(((end - start) / seconds) * 10) / 10;
}

/**
 * Copy and paste: puts a word on the clipboard, then types "/say " in chat and
 * presses Ctrl+V. The game should get the word from the browser's paste event,
 * with no pop-up, and say it in chat.
 */
async function pasteTest(page, logs) {
  const word = 'aero-paste-' + Math.floor(Math.random() * 100000);
  try {
    // only "write": if the word arrives, it came from the paste event (reading needs a pop-up)
    await page.context().grantPermissions(['clipboard-write']);
    await page.evaluate((w) => navigator.clipboard.writeText(w), word);
    await page.evaluate(() => {
      window.__aeroPasteEvents = 0;
      window.addEventListener('paste', () => { window.__aeroPasteEvents++; }, true);
    });
  } catch (e) {
    return 'paste test: could not set the clipboard (' + e.message.split('\n')[0] + ')';
  }
  const before = logs.length;
  await page.keyboard.press('t');
  await sleep(700);
  await page.keyboard.type('/say ', { delay: 30 });
  // hold Ctrl like a person does (the game reads the key on its next tick)
  await page.keyboard.down('Control');
  await sleep(80);
  await page.keyboard.press('v');
  await sleep(250);
  await page.keyboard.up('Control');
  await sleep(600);
  await shot(page, 'Chrome paste test');
  await page.keyboard.press('Enter');
  await sleep(2500);
  const events = await page.evaluate(() => window.__aeroPasteEvents || 0).catch(() => 0);
  if (logs.slice(before).some((l) => l.includes(word))) return 'paste works (no pop-up)';
  return events > 0 ? 'PASTE FAILED (the paste event came, the game missed it)' : 'paste not tested (no paste event from a test key press)';
}

/**
 * Runs Aero Client's own FPS Benchmark (Aero menu -> gauge -> Start): 20
 * seconds with the camera turning once around, timed by the game itself. That
 * counts the game's frames exactly, where counting the browser's animation
 * frames can be off when a frame limit is on. Returns "average (low N)" or
 * null if it didn't run.
 */
/**
 * Where "Start" / "Run Again" is on the benchmark screen with this many results. The screen is only as tall as what it
 * shows, so the buttons move down once there are 3 results or more (the Low-end run, the 4th, used to click empty
 * space and never ran). Same sums as AeroBenchmarkScreen.initGui, at GUI scale 2 (the 1166x518 page).
 */
function benchStartAt(results) {
  const guiH = Math.floor(H / 2), rowH = 24;
  const wanted = results === 0 ? 78 : 98 + Math.max(1, results - 1) * rowH + 6;
  const panelH = Math.min(wanted, guiH - 40);
  const panelY = Math.max(4, (guiH - panelH - 28) / 2);
  const buttonY = Math.floor(panelY + panelH) + 6;
  return [AT.benchStartFirst[0], (buttonY + 10) * 2];
}

/** How many benchmark results this player's game has so far (the benchmark screen lists them all). */
function benchesDone(r) {
  return [r.benchOff, r.benchNoBatch, r.benchBatchAgain, r.benchOn].filter(Boolean).length;
}

/** 3.7.0 Photo Mode (F6) and 3.8.0 Instant Replay (F7): they open, show the world and close without errors. */
async function replayAndPhotoTest(page, logs, name) {
  const out = [];
  let before = logs.length;
  await page.keyboard.press('F7');
  const watching = await waitForLog(logs, /Replay: watching/, 6000, before);
  await sleep(2500);
  await shot(page, `${name} 9 instant replay`);
  // 3.9.0 Replay Editor: a camera keyframe (K), then play (Space)
  await page.keyboard.press('k');
  await sleep(800);
  await page.keyboard.press('Space');
  await sleep(2000);
  await shot(page, `${name} 9a replay editor`);
  await page.keyboard.press('Escape');
  await sleep(1500);
  out.push(watching ? 'instant replay watched' : 'INSTANT REPLAY NOT OPENED');
  before = logs.length;
  await page.keyboard.press('F6');
  await sleep(1500);
  await shot(page, `${name} 9b photo mode`);
  await page.keyboard.press('Space');
  await sleep(2000);
  await shot(page, `${name} 9c photo preview`);
  await page.keyboard.press('Escape'); // back to Photo Mode
  await sleep(800);
  await page.keyboard.press('Escape'); // out
  await sleep(1000);
  const errs = logs.slice(before).filter((l) => /Exception|ERROR\]/.test(l) && !/WebSocket|UnknownHost|ERR_NAME|eagler\.host/i.test(l));
  out.push(errs.length ? 'PHOTO MODE ERRORS: ' + errs[0].slice(0, 80) : 'photo mode worked');
  return out.join(', ');
}

async function runBenchmark(page, logs, name, results) {
  const before = logs.length;
  await page.keyboard.press('ShiftRight');
  await sleep(1200);
  await click(page, AT.menuGauge, 1200);
  await shot(page, `${name} benchmark screen`);
  // the button for this many results first; if that misses (a result the test didn't see), the neighbours
  let started = false;
  const tried = [];
  for (const n of [results, results + 1, results - 1]) {
    if (n < 0) continue;
    const at = benchStartAt(n);
    if (tried.includes(at[1])) continue;
    tried.push(at[1]);
    await click(page, at, 500);
    started = await waitForLog(logs, /FPS Benchmark started/, tried.length === 1 ? 5000 : 2500, before);
    if (started) break;
  }
  if (!started) {
    await page.keyboard.press('Escape');
    await sleep(500);
    await page.keyboard.press('Escape');
    return null;
  }
  await sleep(10000);
  await shot(page, `${name} benchmark running`);
  const done = await waitForLog(logs, /FPS Benchmark: average/, 30000, before); // this run's result, not an earlier one
  await sleep(800);
  await shot(page, `${name} benchmark result`);
  await page.keyboard.press('Escape'); // closes the result screen
  await sleep(1000);
  if (!done) return null;
  const line = logs.slice(before).find((l) => /FPS Benchmark: average/.test(l)) || '';
  const m = line.match(/average (\d+) FPS, 1% low (\d+)/);
  return m ? `${m[1]} (low ${m[2]})` : null;
}

/** Turns a module on or off from the Aero menu: Right Shift, search, click its switch, close. */
async function toggleModule(page, search, label) {
  await page.keyboard.press('ShiftRight');
  await sleep(1200);
  await click(page, AT.menuSearchClear, 400);
  await page.keyboard.type(search, { delay: 40 });
  await sleep(700);
  await click(page, AT.firstResultToggle, 800);
  await shot(page, label);
  // the x closes the menu for sure (Escape would first just clear the search box)
  await click(page, AT.menuClose, 1200);
}

/**
 * Points the camera the same way before each measurement (the world has cheats
 * on), so "default" and "Low-end" are measured looking at the same thing.
 * Clicks can turn the camera, and looking at the empty sky draws nothing.
 */
async function faceForward(page, logs) {
  return chatCommand(page, logs, '/tp @p ~ ~ ~ 0 10', /Teleported/);
}

/**
 * Types a command in chat (the test worlds have cheats on) and waits for the
 * game's answer. Safari's engine sometimes misses the first key press after a
 * world opens, until the game is clicked, so it tries up to 3 times.
 */
async function chatCommand(page, logs, command, answer) {
  for (let attempt = 0; attempt < 3; attempt++) {
    const before = logs ? logs.length : 0;
    await page.keyboard.press('t');
    await sleep(700);
    await page.keyboard.type(command, { delay: 30 });
    await page.keyboard.press('Enter');
    await sleep(3000);
    if (!logs || logs.slice(before).some((l) => answer.test(l))) return true;
    await page.mouse.click(W / 2, H / 2); // Enter already closed the chat, so this clicks the game itself
    await sleep(800);
  }
  return false;
}

async function waitForLog(logs, pattern, ms, from = 0) {
  const until = Date.now() + ms;
  while (Date.now() < until) {
    if (logs.slice(from).some((l) => pattern.test(l))) return true;
    await sleep(500);
  }
  return false;
}

/** A fresh tab with its own storage, like a brand-new player. */
async function openTab(browser, result, testServer = '') {
  const context = await browser.newContext({ viewport: { width: W, height: H } });
  const page = await context.newPage();
  if (testServer) {
    // point the game at the test Aero server (only possible from the page's own storage)
    await page.addInitScript((url) => { try { localStorage.setItem('aeroServerOverride', url); } catch (e) {} }, testServer);
  }
  // Eaglercraft asks "leave this page?" when a tab closes; always say yes. Any
  // other pop-up (like the old "Please enter the text to paste") is a problem.
  page.on('dialog', (d) => {
    if (d.type() !== 'beforeunload') result.notes.push(`pop-up shown: ${d.type()} "${d.message().slice(0, 60)}"`);
    d.accept().catch(() => {});
  });
  // count frames: the game asks for one animation frame per frame it draws
  await page.addInitScript(() => {
    window.__aeroFrames = 0;
    const raf = window.requestAnimationFrame.bind(window);
    window.requestAnimationFrame = (cb) => raf((t) => { window.__aeroFrames++; cb(t); });
  });
  const logs = [];
  page.on('console', (m) => {
    const text = m.text();
    logs.push(text);
    // "Null returned as 'hitResult'" is a harmless Minecraft message when a click lands before the world is ready
    if (m.type() === 'error' && !/favicon|ERR_NAME_NOT_RESOLVED|net::ERR|WebSocket connection|Null returned as 'hitResult'/i.test(text)) {
      result.errors.push(text.slice(0, 300));
    }
  });
  page.on('pageerror', (e) => result.errors.push('page error: ' + String(e.message || e).slice(0, 300)));
  return { context, page, logs };
}

/** Opens the game and clicks through everything a new player sees, up to the title screen. */
async function firstStart(page, logs, name, result, url = URL, signUp = false, viaLauncher = false) {
  await page.goto(url, { waitUntil: 'load', timeout: 120000 });
  if (viaLauncher) {
    // the offline file opens the launcher: setup (as a guest, no internet here), then Launch
    await throughLauncherSetup(page, false);
    await shot(page, `${name} 0 launcher`);
    const run = await launchFromLauncher(page);
    result.notes.push('launcher: ' + (run.titles.join(' -> ') || 'no screens') + (run.gone ? '' : ' (STILL SHOWING)'));
  } else {
    // browsers only allow sound after a key press or click, and the game waits for one
    await sleep(4000);
  }
  await page.mouse.click(W / 2, H / 2);
  await page.keyboard.press('Enter');
  const started = await waitForLog(logs, /Aero Client .* loaded/, 150000);
  await sleep(6000);
  await shot(page, `${name} 1 start`);
  if (!started) return false;
  await click(page, AT.profileDone, 2000);
  await shot(page, `${name} 2 username check`);
  await click(page, AT.keepUsername, 2500);
  await shot(page, `${name} 2b first-start notice`);
  await click(page, AT.understand, 2500);
  await shot(page, `${name} 2c setup`);
  if (viaLauncher) {
    // the launcher's setup asked everything (account, skin, preset, keys, accent, mods): no game setup after it
    if (!logs.some((l) => /applied the launcher's setup \(.*finished/.test(l))) await configure(page, name);
    await sleep(4000);
    await shot(page, `${name} 4 title screen`);
    return true;
  }
  await click(page, AT.setupPrimary, 1200); // Get started
  await shot(page, `${name} 3 setup account page`);
  if (signUp && AERO_TEST_SERVER) {
    result.notes.push(await setupSignUp(page, logs, name));
  } else {
    await page.keyboard.press('Escape'); // back to the Welcome page
    await sleep(800);
    await click(page, AT.setupSkip, 2000);
  }
  await sleep(4000); // time for the server status (players online) to come in
  await shot(page, `${name} 4 title screen`);
  return true;
}

/**
 * On the setup's account page: makes an Aero account on the test server (a
 * real web request from the game, so it checks the browser can reach the Aero
 * server), then goes through the rest of the setup.
 */
async function setupSignUp(page, logs, name) {
  const user = ('T' + name.replace(/[^A-Za-z]/g, '').slice(0, 7) + Math.floor(Math.random() * 100000)).slice(0, 16);
  accountOf[name] = user;
  const before = logs.length;
  await click(page, AT.setupName, 400);
  // anything already there goes (the box starts with your in-game name). Not
  // Ctrl+A: the game checks Ctrl when it handles the key, and a test's Ctrl+A
  // is already let go by then, so it would type an "A".
  await page.keyboard.press('End');
  for (let i = 0; i < 20; i++) await page.keyboard.press('Backspace', { delay: 15 });
  await page.keyboard.type(user, { delay: 40 });
  await page.keyboard.press('Tab');
  await page.keyboard.type('test-password-1', { delay: 30 });
  await page.keyboard.press('Tab');
  await page.keyboard.type('test-password-1', { delay: 30 });
  await sleep(300);
  await shot(page, `${name} 3b account filled in`);
  await page.keyboard.press('Enter');
  const ok = await waitForLog(logs, /Aero account: signed up as/, 20000, before);
  await sleep(800);
  await shot(page, `${name} 3c recovery code`);
  if (!ok) {
    await page.keyboard.press('Escape');
    await sleep(800);
    await page.keyboard.press('Escape');
    await sleep(800);
    await click(page, AT.setupSkip, 2000);
    return 'ACCOUNT SIGN-UP FAILED';
  }
  await click(page, AT.setupSaved, 400);
  await click(page, AT.setupContinue, 1000); // Continue (after the recovery code)
  await configure(page, name);
  return 'account made';
}

/** The game's setup after the account: Look & Feel, Mods, Motion Blur, All Done (Next x3, then Finish). */
async function configure(page, name) {
  await sleep(600);
  await shot(page, `${name} 3d look and feel`);
  await click(page, AT.configureNext, 700); // to Mods
  await click(page, AT.configureNext, 700); // to Motion Blur
  await shot(page, `${name} 3e motion blur`);
  await click(page, AT.configureNext, 700); // to All Done
  await click(page, AT.configureNext, 2000); // Finish
}

/**
 * In the launcher's first-time setup: makes an Aero account on the test server
 * (or picks "Play as a guest"), then opens the launcher. Returns the account name, or "guest".
 */
async function throughLauncherSetup(page, signUp) {
  await page.waitForSelector('#setup.on, #launcher.on', { timeout: 60000 });
  if (!(await page.$('#setup.on'))) return 'already set up';
  await page.click('#setup-next'); // Get started
  await sleep(500);
  if (signUp && await page.isVisible('#acc-name')) {
    const user = ('W' + Math.floor(Math.random() * 1e9)).slice(0, 12);
    await page.fill('#acc-name', user);
    await page.fill('#acc-pass', 'test-password-1');
    await page.fill('#acc-confirm', 'test-password-1');
    await page.click('#setup-next');
    await page.waitForSelector('#s-code.on', { timeout: 15000 });
    await page.check('#code-saved');
    await nextUntilLauncher(page); // Profile & Skin, Performance, Controls & HUD, Finish
    return user;
  }
  if (await page.$('#setup-guest')) await page.click('#setup-guest'); else await page.click('#setup-next');
  await sleep(400);
  await nextUntilLauncher(page);
  return 'guest';
}

/** The rest of the launcher's setup (Profile & Skin, Performance, Controls & HUD, Finish) with what it picked. */
async function nextUntilLauncher(page) {
  for (let i = 0; i < 8 && !(await page.$('#launcher.on')); i++) {
    await page.click('#setup-next');
    await sleep(500);
  }
  await page.waitForSelector('#launcher.on', { timeout: 10000 });
}

/** Presses Launch and waits until the launcher's screens are gone and the game shows. */
async function launchFromLauncher(page) {
  const titles = [];
  await page.click('#h-launch');
  const t0 = Date.now();
  while (Date.now() - t0 < 180000 && await page.$('#aero')) {
    const t = await page.textContent('#st-title').catch(() => '');
    if (t && titles[titles.length - 1] !== t) titles.push(t);
    await sleep(200);
  }
  return { titles, gone: !(await page.$('#aero')), ms: Date.now() - t0 };
}

/**
 * The whole website in a fresh browser profile: loading bar, setup (an Aero
 * account made on the website), the launcher's pages, Your background, then
 * Launch -> "Loading Eaglercraft 1.12" -> "Starting Up Eaglercraft 1.12" -> the game.
 */
async function launcherTest(browser, name) {
  const context = await browser.newContext({ viewport: { width: W, height: H } });
  if (AERO_TEST_SERVER) {
    await context.addInitScript((url) => { try { localStorage.setItem('aeroServerOverride', url); } catch (e) {} }, AERO_TEST_SERVER);
  }
  const page = await context.newPage();
  const logs = [], errors = [];
  page.on('console', (m) => { logs.push(m.text()); if (m.type() === 'error' && !/favicon|net::ERR|WebSocket/i.test(m.text())) errors.push(m.text().slice(0, 200)); });
  page.on('pageerror', (e) => errors.push('page error: ' + String(e.message || e).slice(0, 200)));
  page.on('dialog', (d) => d.accept().catch(() => {}));
  // (the console only says "404" without the address: this says which file)
  page.on('response', (r) => { if (r.status() >= 400 && !/favicon/.test(r.url())) errors.push('HTTP ' + r.status() + ' ' + r.url().slice(0, 120)); });
  try {
    await page.goto(LAUNCHER_URL, { waitUntil: 'load', timeout: 60000 });
    await sleep(400);
    await shot(page, `${name} L0 loading bar`);
    const who = await throughLauncherSetup(page, !!AERO_TEST_SERVER);
    await sleep(800);
    await shot(page, `${name} L1 launcher`);
    const cards = await page.locator('#cards .card:not(.more)').count();
    const soon = await page.locator('#cards .card .chip.soon').count();
    await page.click('.top nav button[data-page="browse"]');
    await sleep(500);
    const mods = await page.evaluate(() => (window.AERO_DATA && window.AERO_DATA.modules || []).length);
    const shown = await page.locator('#mgrid .mcard').count();
    await shot(page, `${name} L2 browse`);
    await page.click('.top nav button[data-page="stats"]');
    await sleep(400);
    const tiles = await page.locator('#s-stats .tile').count();
    await page.click('.top nav button[data-page="home"]');
    // "Your background": pick a small picture, check it shows, then go back to the default
    const png = Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAQAAAAECAIAAAAmkwkpAAAAFUlEQVR4XmMMWPCBAQaY4CwGBjwcAF4kAejQsFFLAAAAAElFTkSuQmCC', 'base64');
    await page.setInputFiles('#bg-file', { name: 'mine.png', mimeType: 'image/png', buffer: png });
    await page.waitForFunction(() => document.getElementById('custom-bg').classList.contains('on'), null, { timeout: 5000 });
    await page.click('#gear');
    await page.click('#bg-reset');
    await page.waitForFunction(() => !document.getElementById('custom-bg').classList.contains('on'), null, { timeout: 5000 });
    await page.keyboard.press('Escape');
    const run = await launchFromLauncher(page);
    const started = await waitForLog(logs, /Aero Client .* loaded/, 60000);
    await sleep(3000);
    await shot(page, `${name} L3 game after Launch`);
    const named = who !== 'guest' && who !== 'already set up' ? logs.some((l) => l.includes('playing as ' + who)) || 'name not in log' : '-';
    const bits = [`launcher: setup ${who === 'guest' ? 'as a guest' : 'made an account on the website'}`, `${cards} versions (${soon} coming soon)`,
      `Browse ${shown} of ${mods} mods`, `Stats ${tiles} tiles`, 'your background works',
      `Launch: ${run.titles.join(' -> ') || 'no screens'}`, run.gone && started ? `game started in ${Math.round(run.ms / 1000)} s` : 'GAME DID NOT START'];
    if (errors.length) bits.push('LAUNCHER ERRORS: ' + errors.slice(0, 3).join(' | '));
    if (named !== '-' && named !== true) bits.push('(account name not seen in the game log)');
    return bits.join('; ');
  } catch (e) {
    return 'LAUNCHER PROBLEM: ' + e.message.split('\n')[0];
  } finally {
    await context.close().catch(() => {});
  }
}

// ---------------- Aero Social (Step 38) ----------------

const SMOKE_PNG = 'iVBORw0KGgoAAAANSUhEUgAAAGAAAAA8CAIAAAAWtijjAAABLUlEQVR42u3aKxLCMBCAYbrTw1RXo1FoDoEAyxGwGA5RhUCh0eieAMUhEJgOw2O3002a9F8HZMjsN8lm02mxae4z4nsIBAABBBBAAAGUa5R5p3eo192P29vR+g9Fro3iG01vJpmazt9f8wfS5K83cgGa75dj1jGNFCediEajPua7LuGNTMVFOb503VavL6+789RX0O/FkvR2kzAlOV0jCXZgJWrUv5PunbBrSTLVaU1LLeE7nbSWkkTJ0M9If89SjpRYucU10jsaapBTSk4laajbvBbItXD4le1Az4MClNXRdtvmY766rIaau100PJPmNg8QQARAAAEEEEAAAQQQAZA5yvZhu51Xw81tnTqNF6hONVuMAAgggAACCCCAACIAAggggAACCCCAACI+xxPAxlh+IcvmIwAAAABJRU5ErkJggg==';
const SMOKE_GIF = 'R0lGODlhIAAgAIEAAB4jMlrI/wAAAAAAACH/C05FVFNDQVBFMi4wAwEAAAAh+QQADAAAACwAAAAAIAAgAAAITgABCBxIsKDBgwgTKlzIsKHDhxAjSpxIsaLFixgzBti4MSMAjiAxghxpcaTJiiZJUkwZciXLji5flmQp8qTGlh5z6tzJs6fPn0CDCu0ZEAAh+QQBDAACACwCAAoAEQALAIEeIzJayP8AAAAAAAAIPQAFCARAkKCAAAgRClxYsODBhAoHNgSwEKLCiRQXPoSIUePGhB01WgwQsqLFkgJHCiipUmLDjxEZvrS4MCAAIfkEAQwAAgAsCAAKABEACwCBHiMyWsj/AAAAAAAACD0ABQgEQJCggAAIEQpcWLDgwYQKBzYEsBCiwokUFz6EiFHjxoQdNVoMELKixZICRwooqVJiw48RGb60uDAgACH5BAEMAAIALA4ACgARAAsAgR4jMlrI/wAAAAAAAAg9AAUIBECQoIAACBEKXFiw4MGECgc2BLAQosKJFBc+hIhR48aEHTVaDBCyosWSAkcKKKlSYsOPERm+tLgwIAA7';
let buddy = null;

/** A web request to the test server as the helper account (from its own pretend IP, so it has its own sign-up limit). */
async function api(method, path, body, token) {
  const r = await fetch(AERO_TEST_SERVER + path, { method, headers: { 'Content-Type': 'application/json',
    'CF-Connecting-IP': '10.38.0.1', ...(token ? { Authorization: 'Bearer ' + token } : {}) },
    body: body ? JSON.stringify(body) : undefined });
  let data = {};
  try { data = await r.json(); } catch (e) {}
  return { status: r.status, data };
}

/**
 * Friends, live messages, pictures and emoji, in a real browser: a helper
 * account sends this browser's account a friend request, the game accepts it
 * from the Friends page, the helper sends a message, a picture and a GIF, and
 * the game opens the chat and sends back an emoji from the picker plus some text.
 */
async function socialTest(page, logs, name) {
  const user = accountOf[name];
  if (!AERO_TEST_SERVER || !user) return 'social: skipped (no account)';
  try {
    if (!buddy) {
      const nameB = 'Buddy' + Math.floor(Math.random() * 100000);
      const r = await api('POST', '/api/signup', { username: nameB, password: 'buddy-password-1' });
      if (r.status !== 200) return 'SOCIAL: helper sign-up failed ' + r.status;
      buddy = { name: nameB, token: r.data.token };
    }
    const req = await api('POST', '/api/friends/request', { name: user }, buddy.token);
    if (req.status !== 200) return 'SOCIAL: friend request failed ' + req.status + ' ' + (req.data.error || '');
    await click(page, AT.socialButton, 3000);
    await shot(page, `${name} S1 social`);
    await click(page, AT.socialPending, 800);
    await shot(page, `${name} S2 pending`);
    await click(page, AT.socialAccept, 1500);
    let friends = false;
    for (let i = 0; i < 16 && !friends; i++) {
      const o = await api('GET', '/api/social', null, buddy.token);
      friends = (o.data.friends || []).some((f) => f.name.toLowerCase() === user.toLowerCase());
      if (!friends) await sleep(500);
    }
    if (!friends) return 'SOCIAL: accepting the friend request from the game did not work';
    const online = await api('GET', '/api/social', null, buddy.token);
    const seenOnline = (online.data.friends || []).some((f) => f.name.toLowerCase() === user.toLowerCase() && f.online);
    await api('POST', '/api/messages/send', { with: user, text: 'hi from the test 👋' }, buddy.token);
    const up1 = await api('POST', '/api/media/upload', { kind: 'image', mime: 'image/png', data: SMOKE_PNG, w: 96, h: 60 }, buddy.token);
    await api('POST', '/api/messages/send', { with: user, text: 'my house', media: up1.data.id }, buddy.token);
    const up2 = await api('POST', '/api/media/upload', { kind: 'gif', mime: 'image/gif', data: SMOKE_GIF, w: 32, h: 32 }, buddy.token);
    await api('POST', '/api/messages/send', { with: user, text: '', media: up2.data.id }, buddy.token);
    // a shared waypoint (3.5.0): the game must recognize it
    const wpAt = logs.length;
    await api('POST', '/api/messages/send', { with: user, text: '[Waypoint] Test Base @ 10, 64, -20 (Overworld)' }, buddy.token);
    await sleep(2500);
    const wpNote = logs.slice(wpAt).some((l) => /Shared waypoint from .*Test Base/.test(l)) ? '; shared waypoint seen' : '; SHARED WAYPOINT NOT SEEN';
    await click(page, AT.socialFirstChat, 3500); // the newest chat is at the top: the helper's
    await shot(page, `${name} S3 chat with picture and GIF`);
    await click(page, AT.socialEmoji, 1500);
    await shot(page, `${name} S4 emoji picker`);
    await click(page, AT.socialFirstEmoji, 500);
    await page.keyboard.type(' hello from ' + name.split(' ')[0], { delay: 40 });
    await page.keyboard.press('Enter');
    await sleep(2500);
    await shot(page, `${name} S5 sent`);
    const back = await api('GET', '/api/messages?with=' + encodeURIComponent(user), null, buddy.token);
    const list = back.data.messages || [];
    const last = list.length ? list[list.length - 1] : null;
    const gotIt = last && last.from && last.from.toLowerCase() === user.toLowerCase() && /hello from/.test(last.text || '');
    const emoji = gotIt && /\p{Extended_Pictographic}/u.test(last.text);
    // did the browser make emoji pictures? (the canvas exists once it tried; a console line says why not)
    const triedEmoji = await page.evaluate(() => !!window.__aeroEmojiCanvas).catch(() => false);
    const emojiLog = logs.find((l) => l.includes('[emoji]'));
    const emojiNote = !triedEmoji ? '; EMOJI CODE NEVER RAN' : emojiLog ? '; ' + emojiLog.slice(0, 140) : '';
    const callNote = name === 'Chrome' ? '; ' + await gameCallTest(page, user) : '';
    // Friends Party (Step 39): the helper invites this browser's account, the game joins from Social,
    // which takes it to the party (the party lobby main menu)
    let partyNote = '';
    const inv = await api('POST', '/api/party/invite', { name: user }, buddy.token);
    if (inv.status !== 200) {
      partyNote = '; PARTY INVITE FAILED ' + inv.status;
    } else {
      await sleep(2000);
      await shot(page, `${name} S6 party invite`);
      await click(page, AT.socialPartyJoin, 2000);
      const pv = await api('GET', '/api/party', null, buddy.token);
      const n = pv.data.party ? pv.data.party.members.length : 0;
      await shot(page, `${name} S7 in a party`);
      partyNote = n === 2 ? '; joined the party from the game' : '; PARTY JOIN DID NOT WORK (' + n + ' in it)';
      if (n === 2) { // a mini-game invite (3.5.0) through the party chat
        const mgAt = logs.length;
        await api('POST', '/api/party/chat', { text: '[Game] ttt invite ' + user + ' t3st' }, buddy.token);
        await sleep(2500);
        await shot(page, `${name} S7c mini-game invite`);
        partyNote += logs.slice(mgAt).some((l) => /Mini-game: .* invited you to Tic-Tac-Toe/.test(l)) ? ', mini-game invite seen'
          : ', MINI-GAME INVITE NOT SEEN';
      }
      await api('POST', '/api/party/leave', {}, buddy.token); // the next browser gets a fresh party
      await sleep(2500);
      await shot(page, `${name} S7b party left: the normal menu again`);
    }
    for (let i = 0; i < 3; i++) { // picker, then the Social screen, back to the title screen
      await page.keyboard.press('Escape');
      await sleep(600);
    }
    await sleep(800);
    return `social: request accepted in the game, ${seenOnline ? 'shown online' : 'NOT SHOWN ONLINE'}, `
      + (gotIt ? `reply came through${emoji ? ' with an emoji' : ' (NO EMOJI)'}` : 'REPLY DID NOT COME THROUGH') + emojiNote + wpNote + partyNote + callNote;
  } catch (e) {
    return 'SOCIAL PROBLEM: ' + e.message.split('\n')[0];
  }
}

/**
 * A voice call from the game to the helper account. The helper is
 * tests/browser/calltest.html (it does what the game's call code does) in its
 * own window, with Chrome's pretend microphone. Goes through the test server's
 * live connection and relay settings, like a real call.
 */
async function gameCallTest(page, user) {
  const origin = URL.match(/^https?:\/\/[^/]+/)[0];
  let friendCtx = null;
  let friend = null;
  try {
    await page.context().grantPermissions(['microphone'], { origin });
    friendCtx = await page.context().browser().newContext({ permissions: ['microphone'] });
    friend = await friendCtx.newPage();
    const errors = [];
    friend.on('pageerror', (e) => errors.push(e.message));
    // served by a real local web server: Chrome won't let a page that came from page.route()
    // talk to localhost (its "local network access" check), so the live connection would fail
    await friend.goto((await callPageUrl()) + '?server=' + encodeURIComponent(AERO_TEST_SERVER) + '&token='
      + buddy.token + '&peer=' + encodeURIComponent(user));
    const live = await friend.waitForFunction(() => events.includes('live'), null, { timeout: 10000 }).then(() => true, () => false);
    if (!live) return 'CALL: the friend page could not connect to the test server' + (errors.length ? ' (' + errors.join(' | ') + ')' : '');
    await page.bringToFront();
    await sleep(2500); // the game hears that the friend came online
    await click(page, AT.socialCall, 1000);
    await page.keyboard.press('Enter'); // "Call ...?": yes (calls ask first)
    await sleep(800);
    const rang = await friend.waitForFunction(() => events.includes('got call'), null, { timeout: 10000 }).then(() => true, () => false);
    await shot(page, 'Chrome S8 calling');
    if (!rang) return 'CALL: the friend never rang';
    await friend.evaluate(() => document.getElementById('answer').click());
    const connected = await page.waitForFunction(() => window.AeroCalls && window.AeroCalls.state() === 'connected', null,
      { timeout: 20000 }).then(() => true, () => false);
    if (!connected) {
      await shot(page, 'Chrome S8b call failed');
      return 'CALL DID NOT CONNECT (game: ' + await page.evaluate(() => window.AeroCalls ? window.AeroCalls.state() : 'no call engine') + ')';
    }
    await friend.waitForFunction(() => !!document.querySelector('audio'), null, { timeout: 10000 }).catch(() => {});
    const sound = await friend.evaluate(() => !!document.querySelector('audio'));
    await sleep(1500);
    await shot(page, 'Chrome S9 in a call');
    await friend.evaluate(() => hangUp());
    const ended = await page.waitForFunction(() => window.AeroCalls.state() !== 'connected', null, { timeout: 10000 })
      .then(() => true, () => false);
    await sleep(1200);
    await shot(page, 'Chrome S10 call ended');
    return 'voice call connected' + (sound ? ' with sound' : ' (NO SOUND ON THE OTHER SIDE)')
      + (ended ? ', hanging up ended it' : ', HANGING UP DID NOT END IT') + (errors.length ? ', FRIEND PAGE ERRORS: ' + errors.join(' | ') : '');
  } catch (e) {
    const log = friend ? await friend.evaluate(() => events.join(', ')).catch(() => '') : '';
    return 'CALL PROBLEM: ' + e.message.split('\n')[0] + (log ? ' (friend saw: ' + log + ')' : '');
  } finally {
    if (friendCtx) await friendCtx.close().catch(() => {});
  }
}

let callPageServer = null;

/** tests/browser/calltest.html with calls.js put inside it, from a little local web server. */
async function callPageUrl() {
  if (!callPageServer) {
    const callsJs = fs.readFileSync(path.join(ROOT, 'desktopRuntime/resources/assets/minecraft/aeroclient/calls.js'), 'utf8');
    const html = fs.readFileSync(path.join(HERE, 'calltest.html'), 'utf8')
      .replace('<script src="calls.js"></script>', () => '<script>' + callsJs + '</script>');
    callPageServer = http.createServer((req, res) => {
      res.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8' });
      res.end(html);
    });
    await new Promise((resolve) => callPageServer.listen(8094, resolve));
    callPageServer.unref(); // doesn't keep the test running at the end
  }
  return 'http://localhost:8094/calltest.html';
}

/** From the title screen: makes a new singleplayer world (cheats on). True once the player is in it. */
async function makeWorld(page, logs) {
  await click(page, AT.singleplayer, 4000); // the world list takes a moment to load
  await click(page, AT.createNew, 2000);
  await click(page, AT.worldName, 300);
  for (let i = 0; i < 12; i++) await page.keyboard.press('Backspace');
  await page.keyboard.type('Test', { delay: 50 });
  await click(page, AT.moreOptions, 800);
  await click(page, AT.allowCheats, 500);
  await click(page, AT.createWorld, 1000);
  const joined = await waitForLog(logs, /NetHandlerSingleplayerLogin|Server is using protocol|joined the game/i, 180000);
  if (joined) {
    // creative, so a world that starts in the sea can't drown the test player
    await sleep(6000);
    await chatCommand(page, logs, '/gamemode creative', /game mode/i);
  }
  return joined;
}

/** The offline file, opened from the disk in Chrome with every website blocked (no internet). */
async function testOfflineFile(file) {
  const result = { browser: 'Offline file (Chrome, no internet)', started: false, world: false, errors: [], fpsOff: '-', fpsOn: '-', notes: [] };
  let browser;
  try {
    browser = await chromium.launch({ channel: 'chrome', headless: false,
      args: ['--ignore-gpu-blocklist', '--autoplay-policy=no-user-gesture-required',
        '--host-resolver-rules=MAP * ~NOTFOUND'] }); // no website can be reached
  } catch (e) {
    result.notes.push('could not start: ' + e.message.split('\n')[0]);
    return result;
  }
  const { context, page, logs } = await openTab(browser, result);
  try {
    const url = 'file://' + file;
    result.started = await firstStart(page, logs, 'Offline', result, url, false, true);
    if (result.started) {
      result.world = await makeWorld(page, logs);
      await sleep(25000);
      await faceForward(page, logs);
      await shot(page, 'Offline 6 in world');
      result.fpsOff = await measureFps(page, 10);
      await page.keyboard.press('Escape');
      await sleep(800);
      // leave the world (Save and Quit) so it's saved, then check it's listed
      await click(page, AT.saveAndQuit, 6000);
      await click(page, AT.singleplayer, 2500);
      await shot(page, 'Offline 7 world list after leaving');
      result.notes.push(logs.some((l) => /Saving|saved/i.test(l)) ? 'world saved' : 'no save message seen');
      // a backup of it (Edit, Download Backup), then the world must still be in the list
      const beforeBackup = logs.length;
      await click(page, AT.firstWorld, 600);
      await click(page, AT.worldEdit, 1500);
      await click(page, AT.downloadBackup, 500);
      const backedUp = await waitForLog(logs, /World backup: saved/, 60000, beforeBackup);
      await sleep(2500);
      await shot(page, 'Offline 8 world list after a backup');
      const counts = logs.slice(beforeBackup).map((l) => /World list: (\d+) worlds/.exec(l)).filter(Boolean);
      const listed = counts.length ? Number(counts[counts.length - 1][1]) : -1;
      result.notes.push(backedUp ? 'backup made' : 'NO BACKUP MADE');
      result.notes.push('world list after the backup: ' + (listed < 0 ? 'not seen' : listed + ' world(s)'));
      if (!backedUp || listed < 1) {
        result.errors.push(!backedUp ? 'Download Backup made no backup' : 'the world list was empty after a backup');
      }
    } else {
      result.notes.push('page says: ' + (await page.evaluate(() => document.body.innerText.slice(0, 300))).replace(/\s+/g, ' '));
    }
  } catch (e) {
    result.notes.push('test stopped: ' + e.message.split('\n')[0]);
  } finally {
    const javaErrors = logs.filter((l) => /Exception|Error:|ERROR\]/.test(l) && !/WebSocket|UnknownHost|ERR_NAME|eagler\.host|Null returned as 'hitResult'/i.test(l));
    if (javaErrors.length) console.log(`--- offline file: errors in the game log ---\n${javaErrors.slice(0, 30).join('\n')}`);
    await context.close().catch(() => {});
    await browser.close().catch(() => {});
  }
  return result;
}

/**
 * 4.0.0 phones and tablets: the game in a phone-sized touch screen (Chrome as an Android phone, WebKit as an
 * iPhone). It starts from the phone start screen, turns touch controls on, and keeps up with taps and swipes
 * (the game reads every touch), with no errors.
 */
// Install as an app: the helper saves the launcher and the game, then with no internet the launcher opens and the game starts.
async function appTest(browser) {
  let context;
  try {
    context = await browser.newContext({ viewport: { width: 1280, height: 720 } });
  } catch (e) {
    return 'app: could not start (' + e.message.split('\n')[0].slice(0, 60) + ')';
  }
  try {
    await context.addInitScript(() => {
      try { localStorage.setItem('aeroLauncher.setupDone', '1'); localStorage.setItem('aeroLauncher.account', JSON.stringify({ guest: true })); } catch (e) {}
    });
    const page = await context.newPage();
    await page.goto(LAUNCHER_URL.replace(/index\.html$/, ''), { waitUntil: 'load' });
    let saved = [];
    let ready = false;
    for (let i = 0; i < 90 && !ready; i++) {
      await page.waitForTimeout(1000);
      saved = await page.evaluate(async () => {
        const out = [];
        for (const n of await caches.keys()) { const c = await caches.open(n); for (const r of await c.keys()) out.push(new URL(r.url).pathname); }
        return out;
      }).catch(() => []);
      const charge = await page.evaluate(() => !!(navigator.serviceWorker && navigator.serviceWorker.controller)).catch(() => false);
      ready = charge && saved.includes('/classes.js') && saved.includes('/assets.epk');
    }
    if (!ready) return 'app: NOT SAVED FOR NO INTERNET (' + saved.length + ' files saved)';
    await context.setOffline(true);
    await page.reload({ waitUntil: 'load' }).catch(() => {});
    await page.waitForTimeout(2500);
    const opened = await page.evaluate(() => !!document.getElementById('h-launch')).catch(() => false);
    if (!opened) return 'app: saved ' + saved.length + ' files, but the launcher DID NOT OPEN with no internet';
    await page.click('#h-launch').catch(() => {});
    let started = false;
    for (let i = 0; i < 90 && !started; i++) {
      await page.waitForTimeout(1000);
      started = await page.evaluate(() => typeof window.main === 'function' && !!document.querySelector('#game_frame canvas')).catch(() => false);
    }
    return 'app: saved ' + saved.length + ' files; with no internet the launcher opened and the game ' + (started ? 'started' : 'DID NOT START');
  } catch (e) {
    return 'app: test stopped (' + e.message.split('\n')[0].slice(0, 80) + ')';
  } finally {
    await context.close().catch(() => {});
  }
}

async function phoneTest(browser, name) {
  const iphone = name.startsWith('WebKit');
  let context;
  try {
    context = await browser.newContext({
      viewport: { width: 844, height: 390 }, deviceScaleFactor: 2, isMobile: true, hasTouch: true,
      userAgent: iphone
        ? 'Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Mobile/15E148 Safari/604.1'
        : 'Mozilla/5.0 (Linux; Android 14; SM-S921B) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36', // a Samsung Galaxy
    });
  } catch (e) {
    return 'phone: could not start (' + e.message.split('\n')[0].slice(0, 60) + ')';
  }
  const page = await context.newPage();
  const logs = [];
  const errors = [];
  page.on('dialog', (d) => d.accept().catch(() => {}));
  page.on('console', (m) => {
    logs.push(m.text());
    if (m.type() === 'error' && !/favicon|ERR_NAME_NOT_RESOLVED|net::ERR|WebSocket connection|Null returned as 'hitResult'/i.test(m.text())) {
      errors.push(m.text().slice(0, 200));
    }
  });
  page.on('pageerror', (e) => errors.push('page error: ' + String(e.message || e).slice(0, 200)));
  const out = [];
  try {
    await page.goto(URL, { waitUntil: 'load', timeout: 120000 });
    // the start screen: it must fit the screen, and tapping its button must start the game (it once did nothing)
    const start = await page.waitForSelector('._eaglercraftX_mobile_launch_client', { timeout: 90000 }).catch(() => null);
    if (start) {
      const box = await start.boundingBox();
      if (!box || box.x < 0 || box.y < 0 || box.x + box.width > 844 || box.y + box.height > 390) {
        out.push('PHONE PROBLEM: the start button is off the screen');
      }
      await start.tap();
      const gone = await page.waitForSelector('._eaglercraftX_mobile_press_any_key', { state: 'detached', timeout: 20000 }).then(() => true).catch(() => false);
      out.push(gone ? 'phone start screen tapped and gone' : 'PHONE PROBLEM: the start screen stayed after tapping Start');
    } else {
      out.push('PHONE PROBLEM: no start screen');
      await page.touchscreen.tap(422, 195);
    }
    const want = iphone ? 'phone|Apple|iPhone' : 'phone|Samsung|Samsung Galaxy phone';
    out.push(logs.some((l) => l.includes('Aero Client device: ' + want)) ? 'found ' + want.split('|')[2]
      : 'PHONE PROBLEM: device not found as ' + want + ' (' + (logs.find((l) => l.includes('Aero Client device:')) || 'no device line') + ')');
    const loaded = await waitForLog(logs, /Aero Client .* loaded/, 150000);
    out.push(loaded ? 'loaded' : 'PHONE PROBLEM: did not load');
    await sleep(6000);
    out.push(logs.some((l) => /Touch screen found: touch controls on/.test(l)) ? 'touch controls on' : 'PHONE PROBLEM: touch mode not on');
    await shot(page, `${name} phone 1 start`);
    // taps and swipes around the screen; the game should read them all
    const spots = [[422, 195], [600, 300], [200, 120], [700, 60], [422, 340]];
    for (const [x, y] of spots) {
      await page.touchscreen.tap(x, y);
      await sleep(700);
    }
    await sleep(1500);
    const state = await page.evaluate(() => {
      const t = window.__aeroTouch;
      return { ready: !!t, typingBox: !!(t && t.input), waiting: t ? t.queue.length : -1 };
    });
    out.push(state.ready && state.typingBox && state.waiting === 0 ? 'every touch read' : 'PHONE PROBLEM: touches not read (' + JSON.stringify(state) + ')');
    await shot(page, `${name} phone 2 after taps`);
    out.push(errors.length ? 'PHONE PROBLEM: errors: ' + errors[0] : 'no errors');
  } catch (e) {
    out.push('PHONE PROBLEM: ' + e.message.split('\n')[0].slice(0, 80));
  } finally {
    await context.close().catch(() => {});
  }
  return 'phone: ' + out.join(', ');
}

async function testBrowser(b) {
  const result = { browser: b.name, started: false, world: false, errors: [], fpsOff: '-', fpsOn: '-', notes: [] };
  let browser;
  try {
    browser = await b.type.launch({ ...b.opts, headless: false,
      args: b.type === chromium ? ['--ignore-gpu-blocklist', '--autoplay-policy=no-user-gesture-required',
        // a pretend microphone, and no "allow microphone?" question, for the voice call test
        '--use-fake-device-for-media-stream', '--use-fake-ui-for-media-stream'] : [] });
  } catch (e) {
    result.notes.push('could not start: ' + e.message.split('\n')[0]);
    return result;
  }
  const { context, page, logs } = await openTab(browser, result, AERO_TEST_SERVER);

  try {
    if (b.name === 'Chrome' && LAUNCHER_URL !== URL) {
      result.notes.push(await launcherTest(browser, b.name));
      result.notes.push(await appTest(browser));
    }
    if (b.name === 'Chrome' || b.name.startsWith('WebKit')) {
      result.notes.push(await phoneTest(browser, b.name));
    }
    if (b.name === 'Chrome') {
      result.notes.push(await vrTest(browser, { url: URL, picture: async (label, buf) => pictureLog(label, buf) }));
      if (LAUNCHER_URL !== URL) {
        result.notes.push(await vrLauncherTest(browser, { url: LAUNCHER_URL, picture: async (label, buf) => pictureLog(label, buf) }));
        result.notes.push(await vrAppTest(browser, { url: LAUNCHER_URL, picture: async (label, buf) => pictureLog(label, buf) }));
      }
    }
    result.started = await firstStart(page, logs, b.name, result, URL, true);
    const gl = await page.evaluate(() => {
      const c = document.createElement('canvas');
      return c.getContext('webgl2') ? 'WebGL 2' : (c.getContext('webgl') ? 'WebGL 1 only' : 'no WebGL');
    });
    result.notes.push(gl);
    if (!result.started) {
      const text = await page.evaluate(() => document.body.innerText.slice(0, 400));
      result.notes.push('page says: ' + text.replace(/\s+/g, ' '));
      return result;
    }
    result.notes.push(await socialTest(page, logs, b.name));
    await click(page, AT.aeroSettings, 1200);
    await shot(page, `${b.name} 5 aero settings`);
    await click(page, AT.settingsDone, 1200);

    result.world = await makeWorld(page, logs);
    if (b.name === 'Chrome' && result.world) {
      result.notes.push(await pasteTest(page, logs));
    }
    await sleep(25000); // let the chunks around the player load
    await faceForward(page, logs);
    await shot(page, `${b.name} 6 in world`);
    result.fpsOff = await measureFps(page, 15);
    result.benchOff = await runBenchmark(page, logs, `${b.name} 6`, 0);

    // the same again with Chunk Batching (on by default) turned off, to see what batching gives
    await toggleModule(page, 'chunk batching', `${b.name} 6b batching off`);
    await faceForward(page, logs);
    result.benchNoBatch = await runBenchmark(page, logs, `${b.name} 6b`, benchesDone(result));
    await toggleModule(page, 'chunk batching', `${b.name} 6c batching on`);
    // and on again, so both sides of the comparison come after a warm-up
    await faceForward(page, logs);
    result.benchBatchAgain = await runBenchmark(page, logs, `${b.name} 6d`, benchesDone(result));

    // Low-end preset: Right Shift -> gear -> Low-end Preset (two clicks) -> Done -> close
    await page.keyboard.press('ShiftRight');
    await sleep(1200);
    await click(page, AT.menuGear, 1200);
    await click(page, AT.lowEnd, 400);
    await click(page, AT.lowEnd, 1200);
    await shot(page, `${b.name} 7 low-end applied`);
    await click(page, AT.settingsDone, 1000);
    await page.keyboard.press('Escape');
    // the preset changes render distance and other options, so the chunks are
    // rebuilt; wait for that to finish before counting frames
    await sleep(25000);
    await faceForward(page, logs);
    await shot(page, `${b.name} 8 in world low-end`);
    result.fpsOn = await measureFps(page, 15);
    result.benchOn = await runBenchmark(page, logs, `${b.name} 8`, benchesDone(result));
    if (result.world) {
      result.notes.push(await replayAndPhotoTest(page, logs, b.name));
    }

    const crashed = await page.evaluate(() => /crash/i.test(document.body.innerText || ''));
    if (crashed) result.notes.push('CRASH SCREEN SHOWN');
  } catch (e) {
    result.notes.push('test stopped: ' + e.message.split('\n')[0]);
  } finally {
    const aeroLines = logs.filter((l) => /Aero Client|AeroClient|\[aeroclient/i.test(l)).slice(0, 8);
    console.log(`--- ${b.name}: ${logs.length} console lines; Aero lines: ---\n${aeroLines.join('\n')}`);
    if (!result.started) console.log(`--- ${b.name}: first console lines ---\n${logs.slice(0, 25).join('\n')}`);
    const javaErrors = logs.filter((l) => /Exception|Error:|ERROR\]/.test(l) && !/WebSocket|UnknownHost|ERR_NAME|eagler\.host|Null returned as 'hitResult'/i.test(l));
    if (javaErrors.length) console.log(`--- ${b.name}: errors in the game log ---\n${javaErrors.slice(0, 30).join('\n')}`);
    await context.close().catch(() => {});
  }

  if (JOIN_FEATURED && b.name === 'Chrome' && result.started) {
    // one click on Join, from a brand-new tab, should put us on Youth Center SMP
    const tab = await openTab(browser, result);
    try {
      if (await firstStart(tab.page, tab.logs, `${b.name} join`, result)) {
        await click(tab.page, AT.quickplay, 800);
        await click(tab.page, AT.joinFeatured, 1000);
        result.joined = await waitForLog(tab.logs, /logged in with entity id|Connecting to/i, 30000);
        await sleep(20000);
        await shot(tab.page, `${b.name} 9 on Youth Center SMP`);
        result.fpsServer = await measureFps(tab.page, 10);
        const reason = tab.logs.filter((l) => /disconnect|kicked|lost connection/i.test(l)).slice(-3);
        if (reason.length) result.notes.push('server: ' + reason.join(' | ').slice(0, 300));
        await tab.page.keyboard.press('Escape');
        await sleep(1000);
        await shot(tab.page, `${b.name} 9b pause menu on server`);
      }
    } catch (e) {
      result.notes.push('join test stopped: ' + e.message.split('\n')[0]);
    } finally {
      await tab.context.close().catch(() => {});
    }
  }
  await browser.close().catch(() => {});
  return result;
}

const results = [];
for (const b of BROWSERS) {
  if (ONLY.length && !ONLY.some((n) => b.name.toLowerCase().startsWith(n.toLowerCase()))) continue;
  console.log(`=== ${b.name} ===`);
  const r = await testBrowser(b);
  results.push(r);
  console.log(JSON.stringify(r));
}
if (OFFLINE_FILE && (!ONLY.length || ONLY.some((n) => 'offline'.startsWith(n.toLowerCase())))) {
  console.log('=== Offline file ===');
  const r = await testOfflineFile(OFFLINE_FILE);
  results.push(r);
  console.log(JSON.stringify(r));
}
console.log('\nRESULTS');
console.log('Browser | Started | World | FPS (default) | FPS (Low-end) | Benchmark (default) | Benchmark (no Chunk Batching) | Benchmark (Chunk Batching again) | Benchmark (Low-end) | Errors | Notes');
for (const r of results) {
  console.log(`${r.browser} | ${r.started ? 'yes' : 'NO'} | ${r.world ? 'yes' : 'no'} | ${r.fpsOff} | ${r.fpsOn} | ${r.benchOff || '-'} | ${r.benchNoBatch || '-'} | ${r.benchBatchAgain || '-'} | ${r.benchOn || '-'} | ${r.errors.length} | ${r.notes.join('; ')}`);
  if (r.joined !== undefined) console.log(`   Youth Center SMP: joined=${r.joined} fps=${r.fpsServer}`);
  for (const e of r.errors.slice(0, 10)) console.log(`   error: ${e}`);
}
// The step fails when a browser didn't start, didn't get into its world, or hit errors (it used to pass anyway:
// a moved button once stopped every browser's world test without anyone noticing)
const bad = results.filter((r) => !r.started || !r.world || r.errors.length || r.fpsOn === 0 || r.notes.some((n) => /GAME DID NOT START|LAUNCHER PROBLEM|HTTP 4\d\d|SHARED WAYPOINT NOT SEEN|MINI-GAME INVITE NOT SEEN|INSTANT REPLAY NOT OPENED|PHOTO MODE ERRORS|PHONE PROBLEM|VR PROBLEM/.test(n)));
if (bad.length) {
  console.log('\nFAILED: ' + bad.map((r) => r.browser + (!r.started ? ' (did not start)' : !r.world ? ' (no world)' : r.errors.length ? ' (errors)' : r.fpsOn === 0 ? ' (no frames after the Low-end preset)' : ' (launcher or social: see the notes)')).join(', '));
  process.exitCode = 1;
}
// (exit now: a browser that didn't close kept this step waiting for 30 minutes once, after it had already failed)
process.exit(process.exitCode || 0);
