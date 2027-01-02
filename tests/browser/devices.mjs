// Aero Client "no glitched blocks" check on each kind of device (see .github/workflows/devices.yml).
//
// For each device (a computer's Chrome, Firefox and Safari, an Android phone, an iPhone, an iPad and a Meta Quest VR
// headset's browser, each as the browser itself tells the game what it is): starts the web build, makes a singleplayer
// world with cheats on, builds a wall of every building, colored, natural and functional block high in the sky, and
// looks at it, at the world below and at the creative inventory. Every picture is checked for the purple-and-black
// missing texture (bright magenta pixels). Prints a table, and each picture as text (small JPEG) for the log.
//
// Usage: node tests/browser/devices.mjs <url> [device names...]
import { chromium, firefox, webkit } from 'playwright';
import { PNG } from 'pngjs';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const URL = process.argv[2] || 'http://localhost:8080/index.html';
const ONLY = process.argv.slice(3);
const W = 1166, H = 518; // same game layout as the other browser test (GUI scale 2)
const BLOCKS = JSON.parse(fs.readFileSync(path.join(path.dirname(fileURLToPath(import.meta.url)), 'wall_blocks.json'), 'utf8'));

const UA = {
  android: 'Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36',
  quest: 'Mozilla/5.0 (X11; Linux x86_64; Quest 3) AppleWebKit/537.36 (KHTML, like Gecko) OculusBrowser/36.0.0.5.53 SamsungBrowser/4.0 Chrome/130.0.6723.172 VR Safari/537.36',
  iphone: 'Mozilla/5.0 (iPhone; CPU iPhone OS 17_5 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.5 Mobile/15E148 Safari/604.1',
  ipad: 'Mozilla/5.0 (iPad; CPU OS 17_5 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.5 Mobile/15E148 Safari/604.1',
  mac: 'Mozilla/5.0 (Macintosh; Intel Mac OS X 14_5) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.5 Safari/605.1.15',
};

const DEVICES = [
  { name: 'Computer: Chrome', type: chromium, launch: { channel: 'chrome' }, ctx: {} },
  { name: 'Computer: Firefox', type: firefox, launch: {}, ctx: {} },
  { name: 'Computer: Safari (Mac)', type: webkit, launch: {}, ctx: { userAgent: UA.mac } },
  { name: 'Android phone (Chrome)', type: chromium, launch: { channel: 'chrome' }, ctx: { userAgent: UA.android, isMobile: true, hasTouch: true } },
  { name: 'iPhone (Safari)', type: webkit, launch: {}, ctx: { userAgent: UA.iphone, isMobile: true, hasTouch: true } },
  { name: 'iPad (Safari)', type: webkit, launch: {}, ctx: { userAgent: UA.ipad, isMobile: true, hasTouch: true } },
  { name: 'VR: Meta Quest Browser', type: chromium, launch: { channel: 'chrome' }, ctx: { userAgent: UA.quest } },
];

const AT = {
  profileDone: [581, 441],
  keepUsername: [580, 388],
  understand: [580, 336],
  welcomeNext: [817, 447],
  singleplayer: [580, 244],
  createNew: [738, 433],
  worldName: [580, 226],
  moreOptions: [580, 392],
  allowCheats: [420, 320],
  createWorld: [420, 480],
};

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

async function click(page, touch, [x, y], wait = 700) {
  await page.mouse.move(x, y);
  await page.mouse.down();
  await sleep(60);
  await page.mouse.up();
  await sleep(wait);
}

async function waitForLog(logs, pattern, ms) {
  const until = Date.now() + ms;
  while (Date.now() < until) {
    if (logs.some((l) => pattern.test(l))) return true;
    await sleep(500);
  }
  return false;
}

/** A picture, checked for the missing texture's bright magenta; also printed (small) in the log. */
async function look(page, r, label) {
  try {
    const png = PNG.sync.read(await page.screenshot({ type: 'png' }));
    let magenta = 0;
    for (let i = 0; i < png.data.length; i += 4) {
      if (png.data[i] > 200 && png.data[i + 1] < 60 && png.data[i + 2] > 200) magenta++;
    }
    r.pictures.push(`${label}: ${magenta}`);
    if (magenta >= 4) r.glitched.push(`${label} (${magenta} magenta pixels)`);
    const jpg = (await page.screenshot({ type: 'jpeg', quality: 50 })).toString('base64');
    const tag = `${r.device} ${label}`.replace(/[^A-Za-z0-9]+/g, '_');
    const parts = Math.ceil(jpg.length / 3000);
    for (let i = 0; i < parts; i++) console.log(`SHOT ${tag} ${i + 1}/${parts} ${jpg.slice(i * 3000, (i + 1) * 3000)}`);
  } catch (e) {
    r.notes.push(`no picture for ${label}: ${e.message.split('\n')[0]}`);
  }
}

async function command(page, text) {
  await page.keyboard.press('t');
  await sleep(250);
  await page.keyboard.type(text);
  await page.keyboard.press('Enter');
  await sleep(150);
}

async function testDevice(d) {
  const r = { device: d.name, started: false, world: false, gl: '-', pictures: [], glitched: [], errors: [], notes: [] };
  let browser;
  try {
    browser = await d.type.launch({ ...d.launch, headless: false,
      args: d.type === chromium ? ['--ignore-gpu-blocklist', '--autoplay-policy=no-user-gesture-required'] : [] });
  } catch (e) {
    r.notes.push('could not start: ' + e.message.split('\n')[0]);
    return r;
  }
  const context = await browser.newContext({ viewport: { width: W, height: H }, deviceScaleFactor: 1, ...d.ctx });
  const page = await context.newPage();
  const logs = [];
  page.on('console', (m) => {
    const t = m.text();
    logs.push(t);
    if (m.type() === 'error' && !/favicon|ERR_NAME_NOT_RESOLVED|net::ERR|WebSocket connection|Pointer Lock|requestPointerLock/i.test(t)) r.errors.push(t.slice(0, 300));
  });
  page.on('pageerror', (e) => {
    const t = String(e.message || e);
    if (!/Pointer Lock|requestPointerLock/i.test(t)) r.errors.push('page error: ' + t.slice(0, 300));
  });
  const touch = !!d.ctx.hasTouch;

  try {
    await page.goto(URL, { waitUntil: 'load', timeout: 60000 });
    await sleep(4000);
    if (touch) await page.touchscreen.tap(W / 2, H / 2).catch(() => {});
    await page.mouse.click(W / 2, H / 2);
    await page.keyboard.press('Enter');
    r.started = await waitForLog(logs, /Aero Client .* loaded/, 180000);
    r.gl = await page.evaluate(() => {
      const c = document.createElement('canvas');
      return c.getContext('webgl2') ? 'WebGL 2' : (c.getContext('webgl') ? 'WebGL 1 only' : 'no WebGL');
    });
    await sleep(6000);
    if (!r.started) {
      await look(page, r, 'start');
      r.notes.push('page says: ' + (await page.evaluate(() => document.body.innerText.slice(0, 300))).replace(/\s+/g, ' '));
      return r;
    }
    await click(page, touch, AT.profileDone, 2000);
    await click(page, touch, AT.keepUsername, 2500);
    await click(page, touch, AT.understand, 2500);
    await click(page, touch, AT.welcomeNext, 900);
    await click(page, touch, AT.welcomeNext, 900);
    await click(page, touch, AT.welcomeNext, 2000);
    await sleep(3000);
    await look(page, r, '1 title screen');

    await click(page, touch, AT.singleplayer, 2500);
    await click(page, touch, AT.createNew, 1500);
    await click(page, touch, AT.worldName, 300);
    for (let i = 0; i < 12; i++) await page.keyboard.press('Backspace');
    await page.keyboard.type('Test', { delay: 50 });
    await click(page, touch, AT.moreOptions, 800);
    await click(page, touch, AT.allowCheats, 500);
    await click(page, touch, AT.createWorld, 1000);
    r.world = await waitForLog(logs, /NetHandlerSingleplayerLogin|Server is using protocol|joined the game/i, 240000);
    await sleep(25000);
    await look(page, r, '2 new world');
    if (!r.world) return r;

    // a wall of blocks up in the sky (24 across), standing on glass in front of it
    for (const c of ['/gamemode creative', '/gamerule sendCommandFeedback false', '/time set 6000', '/gamerule doDaylightCycle false',
      '/gamerule doMobSpawning false', '/weather clear']) {
      await command(page, c);
    }
    await command(page, '/tp @p ~ 160 ~ 0 0');
    await command(page, '/fill ~-2 ~-3 ~-2 ~2 ~-3 ~2 glass'); // lands on this while still falling slowly
    await sleep(3000);
    for (let i = 0; i < BLOCKS.length; i++) {
      const x = -12 + (i % 24);
      const y = 11 - Math.floor(i / 24);
      await command(page, `/setblock ~${x} ~${y} ~14 ${BLOCKS[i]}`);
    }
    await command(page, '/tp @p ~ ~ ~ 0 -4');
    await sleep(4000);
    await look(page, r, '3 wall of blocks');
    await command(page, '/tp @p ~ ~ ~ 0 -30');
    await sleep(2500);
    await look(page, r, '4 wall, top rows');
    await command(page, '/tp @p ~ ~ ~ 0 25');
    await sleep(2500);
    await look(page, r, '5 wall, bottom rows');
    await command(page, '/tp @p ~ ~ ~ 180 50');
    await sleep(6000);
    await look(page, r, '6 the world below');
    await page.keyboard.press('e');
    await sleep(2500);
    await look(page, r, '7 creative inventory');
    await page.keyboard.press('Escape');
    await sleep(1000);
    const crashed = await page.evaluate(() => /crash/i.test(document.body.innerText || ''));
    if (crashed) r.notes.push('CRASH SCREEN SHOWN');
  } catch (e) {
    r.notes.push('test stopped: ' + e.message.split('\n')[0]);
  } finally {
    const javaErrors = logs.filter((l) => /Exception|ERROR\]/.test(l) && !/WebSocket|UnknownHost|ERR_NAME|eagler\.host/i.test(l));
    if (javaErrors.length) console.log(`--- ${d.name}: errors in the game log ---\n${javaErrors.slice(0, 20).join('\n')}`);
    const missing = logs.filter((l) => /missing|Unable to load|Failed to load texture|couldn't load/i.test(l));
    if (missing.length) console.log(`--- ${d.name}: load problems in the game log ---\n${missing.slice(0, 20).join('\n')}`);
    await browser.close().catch(() => {});
  }
  return r;
}

const results = [];
for (const d of DEVICES) {
  if (ONLY.length && !ONLY.some((n) => d.name.toLowerCase().includes(n.toLowerCase()))) continue;
  console.log(`=== ${d.name} ===`);
  const r = await testDevice(d);
  results.push(r);
  console.log(JSON.stringify(r));
}
console.log('\nDEVICES');
console.log('Device | Started | World | WebGL | Pictures | Glitched pictures | Errors | Notes');
for (const r of results) {
  console.log(`${r.device} | ${r.started ? 'yes' : 'NO'} | ${r.world ? 'yes' : 'no'} | ${r.gl} | ${r.pictures.length} | ${r.glitched.length ? r.glitched.join(', ') : 'none'} | ${r.errors.length} | ${r.notes.join('; ')}`);
  for (const p of r.pictures) console.log(`   magenta pixels in ${p}`);
  for (const e of r.errors.slice(0, 6)) console.log(`   error: ${e}`);
}
