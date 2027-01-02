// VR in the browser, with a pretend Meta Quest (fakexr.js): the Enter VR button shows on a headset, a tap starts
// VR, the game draws both eyes into the headset (3D: the eyes differ), the controllers point and buzz, and ending
// VR goes back to the normal screen. Run alone: node tests/browser/vrtest.mjs http://localhost:8080/play.html
// (pictures go to VR_SHOTS, default /tmp/vrshots). smoke.mjs runs it in Chrome too.
import { chromium } from 'playwright';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const HERE = path.dirname(fileURLToPath(import.meta.url));
const FAKE_XR = path.join(HERE, 'fakexr.js');
const W = 1166, H = 518;
const QUEST_UA = 'Mozilla/5.0 (X11; Linux x86_64; Quest 3) AppleWebKit/537.36 (KHTML, like Gecko) OculusBrowser/37.0.0.0 '
  + 'SamsungBrowser/4.0 Chrome/131.0.0.0 VR Safari/537.36';
const AT = { profileDone: [581, 441], keepUsername: [580, 388], understand: [580, 336], setupPrimary: [930, 466], setupSkip: [266, 466] };
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

/** A quaternion turning -Z (forward) toward (dx, dy, dz). */
function lookQuat(dx, dy, dz) {
  const yaw = Math.atan2(-dx, -dz), pitch = Math.atan2(dy, Math.hypot(dx, dz));
  const cy = Math.cos(yaw / 2), sy = Math.sin(yaw / 2), cp = Math.cos(pitch / 2), sp = Math.sin(pitch / 2);
  return [cy * sp, sy * cp, -sy * sp, cy * cp];
}

export async function vrTest(browser, { url, picture }) {
  let context;
  try {
    context = await browser.newContext({ viewport: { width: W, height: H }, userAgent: QUEST_UA });
  } catch (e) {
    return 'vr: could not start (' + e.message.split('\n')[0].slice(0, 60) + ')';
  }
  await context.addInitScript({ path: FAKE_XR });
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
  const info = () => page.evaluate(() => (window.aeroVR ? JSON.parse(window.aeroVR.info()) : {})).catch(() => ({}));
  const waitFor = async (test, ms) => {
    const end = Date.now() + ms;
    while (Date.now() < end) {
      if (await test()) return true;
      await sleep(500);
    }
    return false;
  };
  try {
    await page.goto(url, { waitUntil: 'load', timeout: 120000 });
    await sleep(4000);
    await page.mouse.click(W / 2, H / 2);
    await page.keyboard.press('Enter');
    const loaded = await waitFor(() => logs.some((l) => /Aero Client .* loaded/.test(l)), 150000);
    if (!loaded) {
      out.push('VR PROBLEM: the game did not load');
      return 'vr: ' + out.join(', ');
    }
    await sleep(6000);
    for (const spot of [AT.profileDone, AT.keepUsername, AT.understand, AT.setupPrimary]) {
      await page.mouse.click(spot[0], spot[1]);
      await sleep(2000);
    }
    await page.keyboard.press('Escape');
    await sleep(800);
    await page.mouse.click(AT.setupSkip[0], AT.setupSkip[1]);
    await sleep(4000);

    const button = await page.waitForSelector('button[aria-label="Enter VR"]', { state: 'visible', timeout: 20000 }).catch(() => null);
    out.push(button ? 'Enter VR button shown on a headset' : 'VR PROBLEM: no Enter VR button on a headset');
    if (!button) return 'vr: ' + out.join(', ');
    await picture('VR 0 Enter VR button', await page.screenshot({ type: 'png' }));
    await button.click();
    const started = await waitFor(async () => { const i = await info(); return i.active && i.frames > 60; }, 30000);
    out.push(started ? 'VR started' : 'VR PROBLEM: VR did not start (' + JSON.stringify(await info()) + ')');
    if (!started) return 'vr: ' + out.join(', ');
    out.push(logs.some((l) => /VR started/.test(l)) ? 'the game knows' : 'VR PROBLEM: the game did not notice VR');
    await sleep(6000);

    const view = await page.evaluate(() => window.__fakeXR.capture());
    await picture('VR 1 in the headset', Buffer.from(view.png.split(',')[1], 'base64'));
    out.push(view.colors > 20 ? 'the headset shows the game' : 'VR PROBLEM: the headset picture is empty (' + view.colors + ' colors)');
    out.push(view.difference > 0.3 ? 'both eyes drawn (3D)' : 'VR PROBLEM: the two eyes look the same (' + view.difference.toFixed(2) + ')');

    // point the right controller at the middle of the floating menu, and pull the trigger
    const menu = [0, 1.6 - 0.12, -1.5], hand = [0.22, 1.2, -0.35];
    await page.evaluate(([q]) => { window.__fakeXR.hands[1].q = q; }, [lookQuat(menu[0] - hand[0], menu[1] - hand[1], menu[2] - hand[2])]);
    await sleep(1500);
    const pointed = await page.evaluate(() => window.__fakeXR.capture());
    await picture('VR 2 pointing at the menu', Buffer.from(pointed.png.split(',')[1], 'base64'));
    const pulsesBefore = await page.evaluate(() => window.__fakeXR.pulses);
    await page.evaluate(() => { window.__fakeXR.hands[1].buttons[0] = 1; });
    await sleep(400);
    await page.evaluate(() => { window.__fakeXR.hands[1].buttons[0] = 0; });
    await sleep(1500);
    const pulses = (await page.evaluate(() => window.__fakeXR.pulses)) - pulsesBefore;
    out.push(pulses > 0 ? 'the controller buzzed on the click' : 'VR PROBLEM: no buzz when clicking the menu');
    const i = await info();
    out.push(`${i.frames} headset frames (${i.onTime} eye pictures on time, ${i.late} late)`);

    // take the headset off: back to the normal screen
    await page.evaluate(() => window.__fakeXR.session && window.__fakeXR.session.end());
    const ended = await waitFor(async () => !(await info()).active && logs.some((l) => /VR ended/.test(l)), 15000);
    out.push(ended ? 'leaving VR goes back to the screen' : 'VR PROBLEM: VR did not end');
    await sleep(3000);
    await picture('VR 3 back on the screen', await page.screenshot({ type: 'png' }));
    out.push(errors.length ? 'VR PROBLEM: errors: ' + errors[0] : 'no errors');
  } catch (e) {
    out.push('VR PROBLEM: ' + e.message.split('\n')[0].slice(0, 100));
  } finally {
    await context.close().catch(() => {});
  }
  return 'vr: ' + out.join(', ');
}

/**
 * The launcher in VR: its Enter VR button on a headset, the chosen version's place around you (1.12.2's forest),
 * clicking another version's card with the laser (26.4: snow), then Play: the game starts and takes the headset over
 * without leaving VR.
 */
export async function vrLauncherTest(browser, { url, picture, skipPlay }) {
  let context;
  try {
    context = await browser.newContext({ viewport: { width: W, height: H }, userAgent: QUEST_UA });
  } catch (e) {
    return 'vr launcher: could not start (' + e.message.split('\n')[0].slice(0, 60) + ')';
  }
  await context.addInitScript({ path: FAKE_XR });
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
  const waitFor = async (test, ms) => {
    const end = Date.now() + ms;
    while (Date.now() < end) {
      if (await test()) return true;
      await sleep(500);
    }
    return false;
  };
  const launcherInfo = () => page.evaluate(() => (window.aeroLauncherVR ? window.aeroLauncherVR.info() : {})).catch(() => ({}));
  // points the right controller at a spot on the launcher screen (x, y in its 1600x900 picture) and pulls the trigger
  const clickPanel = async (x, y) => {
    await page.evaluate(([px, py]) => {
      const P = { w: 2.6, h: 2.6 * 9 / 16, d: 2.1 };
      const across = px / 1600 - 0.5, down = 0.5 - py / 900;
      const spot = [across * P.w, 1.6 - 0.15 + down * P.h, -P.d]; // (the screen is in front of where you looked first)
      const hand = window.__fakeXR.hands[1].p;
      const dx = spot[0] - hand[0], dy = spot[1] - hand[1], dz = spot[2] - hand[2];
      const yaw = Math.atan2(-dx, -dz), pitch = Math.atan2(dy, Math.hypot(dx, dz));
      const cy = Math.cos(yaw / 2), sy = Math.sin(yaw / 2), cp = Math.cos(pitch / 2), sp = Math.sin(pitch / 2);
      window.__fakeXR.hands[1].q = [cy * sp, sy * cp, -sy * sp, cy * cp];
    }, [x, y]);
    await sleep(600);
    await page.evaluate(() => { window.__fakeXR.hands[1].buttons[0] = 1; });
    await sleep(300);
    await page.evaluate(() => { window.__fakeXR.hands[1].buttons[0] = 0; });
    await sleep(800);
  };
  try {
    await page.goto(url, { waitUntil: 'load', timeout: 120000 });
    await sleep(3000);
    const device = await page.evaluate(() => window.AERO_DEVICE && window.AERO_DEVICE.name);
    out.push(device && /Meta Quest/.test(device) ? 'found ' + device : 'VR PROBLEM: the headset was not found (' + device + ')');
    const button = await page.waitForSelector('button[aria-label="Enter VR in the launcher"]', { state: 'visible', timeout: 20000 }).catch(() => null);
    out.push(button ? 'the launcher has Enter VR' : 'VR PROBLEM: no Enter VR button in the launcher');
    if (!button) return 'vr launcher: ' + out.join(', ');
    await button.click();
    const on = await waitFor(async () => (await launcherInfo()).active, 15000);
    out.push(on ? 'launcher in VR' : 'VR PROBLEM: the launcher did not go into VR');
    if (!on) return 'vr launcher: ' + out.join(', ');
    await sleep(3000);
    const forest = await page.evaluate(() => window.__fakeXR.capture());
    await picture('VR L1 launcher in VR (1.12.2)', Buffer.from(forest.png.split(',')[1], 'base64'));
    out.push((await launcherInfo()).kind === 'forest' ? "1.12.2's forest around you" : 'VR PROBLEM: not the 1.12.2 place');
    // the 26.4 card (the second): snow around you
    await clickPanel(74 + 210 + 96, 590 + 54);
    await sleep(1500);
    const kind = (await launcherInfo()).kind;
    const snow = await page.evaluate(() => window.__fakeXR.capture());
    await picture('VR L2 launcher 26.4 snow', Buffer.from(snow.png.split(',')[1], 'base64'));
    out.push(kind === 'snow' ? 'clicking 26.4 puts its snowy place around you' : 'VR PROBLEM: clicking 26.4 did nothing (' + kind + ')');
    // back to 1.12.2, and Play: the game takes the headset over
    await clickPanel(74 + 96, 590 + 54);
    if (skipPlay) {
      out.push(errors.length ? 'VR PROBLEM: errors: ' + errors[0] : 'no errors');
      return 'vr launcher: ' + out.join(', ');
    }
    await clickPanel(60 + 210, 440 + 52);
    const taken = await waitFor(async () => (await launcherInfo()).handedOff, 180000);
    out.push(taken ? 'Play: the game took over the headset (still in VR)' : 'VR PROBLEM: the game did not take the headset over');
    if (taken) {
      const gameOn = await waitFor(() => logs.some((l) => /VR started/.test(l)), 30000);
      out.push(gameOn ? 'the game is in VR' : 'VR PROBLEM: the game did not start VR');
      await sleep(12000);
      const game = await page.evaluate(() => window.__fakeXR.capture());
      await picture('VR L3 the game in VR after Play', Buffer.from(game.png.split(',')[1], 'base64'));
      out.push(game.colors > 20 ? 'the game shows in the headset' : 'VR PROBLEM: the headset is empty after Play');
    }
    out.push(errors.length ? 'VR PROBLEM: errors: ' + errors[0] : 'no errors');
  } catch (e) {
    out.push('VR PROBLEM: ' + e.message.split('\n')[0].slice(0, 100));
  } finally {
    await context.close().catch(() => {});
  }
  return 'vr launcher: ' + out.join(', ');
}

/**
 * The Quest app (the page opened with ?app=quest): it goes into VR by itself, with the 3D launcher around you (no
 * Enter VR button); Play shows Aero Client's logo while the game loads, then the game takes the headset over.
 */
export async function vrAppTest(browser, { url, picture, skipPlay }) {
  let context;
  try {
    context = await browser.newContext({ viewport: { width: W, height: H }, userAgent: QUEST_UA });
  } catch (e) {
    return 'vr app: could not start (' + e.message.split('\n')[0].slice(0, 60) + ')';
  }
  await context.addInitScript({ path: FAKE_XR });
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
  const waitFor = async (test, ms) => {
    const end = Date.now() + ms;
    while (Date.now() < end) {
      if (await test()) return true;
      await sleep(500);
    }
    return false;
  };
  const info = () => page.evaluate(() => (window.aeroLauncherVR ? window.aeroLauncherVR.info() : {})).catch(() => ({}));
  try {
    await page.goto(url + (url.indexOf('?') >= 0 ? '&' : '?') + 'app=quest', { waitUntil: 'load', timeout: 120000 });
    const on = await waitFor(async () => { const i = await info(); return i.active && i.app; }, 15000);
    out.push(on ? 'the app goes into VR by itself' : 'VR PROBLEM: the app did not go into VR by itself');
    if (!on) return 'vr app: ' + out.join(', ');
    await sleep(3000);
    const first = await page.evaluate(() => window.__fakeXR.capture());
    await picture("VR A1 the Quest app's launcher", Buffer.from(first.png.split(',')[1], 'base64'));
    const i1 = await info();
    out.push(i1.kind === 'forest' && first.colors > 20 ? 'the 3D launcher first (1.12.2\'s forest around you)' : 'VR PROBLEM: not the launcher first (' + i1.kind + ')');
    const launcher2d = await page.evaluate(() => { const b = document.querySelector('button[aria-label="Enter VR in the launcher"]'); return !!(b && !b.hidden); });
    out.push(!launcher2d ? 'no Enter VR button needed' : 'VR PROBLEM: the app shows an Enter VR button');
    if (skipPlay) {
      out.push(errors.length ? 'VR PROBLEM: errors: ' + errors[0] : 'no errors');
      return 'vr app: ' + out.join(', ');
    }
    // Play (the same spot as in the launcher): Aero's logo while it loads, then the game
    await page.evaluate(([px, py]) => {
      const P = { w: 2.6, h: 2.6 * 9 / 16, d: 2.1 };
      const across = px / 1600 - 0.5, down = 0.5 - py / 900;
      const spot = [across * P.w, 1.6 - 0.15 + down * P.h, -P.d];
      const hand = window.__fakeXR.hands[1].p;
      const dx = spot[0] - hand[0], dy = spot[1] - hand[1], dz = spot[2] - hand[2];
      const yaw = Math.atan2(-dx, -dz), pitch = Math.atan2(dy, Math.hypot(dx, dz));
      const cy = Math.cos(yaw / 2), sy = Math.sin(yaw / 2), cp = Math.cos(pitch / 2), sp = Math.sin(pitch / 2);
      window.__fakeXR.hands[1].q = [cy * sp, sy * cp, -sy * sp, cy * cp];
    }, [60 + 210, 440 + 52]);
    await sleep(600);
    await page.evaluate(() => { window.__fakeXR.hands[1].buttons[0] = 1; });
    await sleep(300);
    await page.evaluate(() => { window.__fakeXR.hands[1].buttons[0] = 0; });
    await sleep(1500);
    const splash = await page.evaluate(() => window.__fakeXR.capture());
    await picture("VR A2 the Quest app's logo while it loads", Buffer.from(splash.png.split(',')[1], 'base64'));
    out.push((await info()).kind === 'night' ? "Play: Aero Client's logo while it loads" : 'VR PROBLEM: no logo while loading');
    const taken = await waitFor(async () => (await info()).handedOff, 180000);
    out.push(taken ? 'the game took over the headset' : 'VR PROBLEM: the game did not start in the app');
    if (taken) {
      const gameOn = await waitFor(() => logs.some((l) => /VR started/.test(l)), 30000);
      out.push(gameOn ? 'the game is in VR' : 'VR PROBLEM: the game did not start VR');
      await sleep(12000);
      const game = await page.evaluate(() => window.__fakeXR.capture());
      await picture('VR A3 the Quest app in the game', Buffer.from(game.png.split(',')[1], 'base64'));
      out.push(game.colors > 20 ? 'the game shows in the headset' : 'VR PROBLEM: the headset is empty in the app');
    }
    out.push(errors.length ? 'VR PROBLEM: errors: ' + errors[0] : 'no errors');
  } catch (e) {
    out.push('VR PROBLEM: ' + e.message.split('\n')[0].slice(0, 100));
  } finally {
    await context.close().catch(() => {});
  }
  return 'vr app: ' + out.join(', ');
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  const url = process.argv[2] || 'http://localhost:8080/play.html';
  const dir = process.env.VR_SHOTS || '/tmp/vrshots';
  fs.mkdirSync(dir, { recursive: true });
  const browser = await chromium.launch({ headless: false, executablePath: process.env.CHROME || undefined,
    args: ['--ignore-gpu-blocklist', '--autoplay-policy=no-user-gesture-required'] });
  const save = async (label, buf) => fs.writeFileSync(path.join(dir, label.replace(/\s+/g, '_') + '.png'), buf);
  const result = process.env.VR_APP === '1' ? await vrAppTest(browser, { url, picture: save, skipPlay: process.env.SKIP_PLAY === '1' })
    : /index\.html$/.test(url) ? await vrLauncherTest(browser, { url, picture: save, skipPlay: process.env.SKIP_PLAY === '1' })
    : await vrTest(browser, { url, picture: save });
  console.log(result);
  await browser.close();
  process.exit(/VR PROBLEM/.test(result) ? 1 : 0);
}
