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

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  const url = process.argv[2] || 'http://localhost:8080/play.html';
  const dir = process.env.VR_SHOTS || '/tmp/vrshots';
  fs.mkdirSync(dir, { recursive: true });
  const browser = await chromium.launch({ headless: false, executablePath: process.env.CHROME || undefined,
    args: ['--ignore-gpu-blocklist', '--autoplay-policy=no-user-gesture-required'] });
  const result = await vrTest(browser, {
    url,
    picture: async (label, buf) => fs.writeFileSync(path.join(dir, label.replace(/\s+/g, '_') + '.png'), buf),
  });
  console.log(result);
  await browser.close();
  process.exit(/VR PROBLEM/.test(result) ? 1 : 0);
}
