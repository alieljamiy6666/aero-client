// Aero Client texture check for each browser engine (see .github/workflows/devices.yml).
//
// The web build loads every texture the same way: the PNG bytes become a blob, an <img> loads it, it's drawn on a 2D
// canvas and read back. If a browser can't load a PNG, the game shows the purple-and-black "missing texture" instead.
// This loads every PNG the game has that way in Chromium (Chrome, Edge, Android, Meta Quest Browser), Firefox and
// WebKit (Safari, iPhone, iPad), and compares the pixels with a reference decoder.
//
// Usage: node tests/browser/decode.mjs <resources folder>
import { chromium, firefox, webkit } from 'playwright';
import { PNG } from 'pngjs';
import { spawn } from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';

const ROOT = path.resolve(process.argv[2] || 'desktopRuntime/resources');
const PORT = 8091;
const ENGINES = [
  { name: 'Chromium (Chrome, Edge, Android, Meta Quest Browser)', type: chromium },
  { name: 'Firefox', type: firefox },
  { name: 'WebKit (Safari on Mac, iPhone and iPad)', type: webkit },
];

function walk(dir, out = []) {
  for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
    const p = path.join(dir, e.name);
    if (e.isDirectory()) walk(p, out);
    else if (e.name.endsWith('.png')) out.push(path.relative(ROOT, p).split(path.sep).join('/'));
  }
  return out;
}

const DECODE = async (paths) => {
  const out = [];
  const canvas = document.createElement('canvas');
  const ctx = canvas.getContext('2d', { willReadFrequently: true });
  ctx.imageSmoothingEnabled = false;
  for (const p of paths) {
    try {
      const buf = await (await fetch(p)).arrayBuffer();
      const url = URL.createObjectURL(new Blob([buf], { type: 'image/png' }));
      const img = document.createElement('img');
      const ok = await new Promise((res) => { img.onload = () => res(true); img.onerror = () => res(false); img.src = url; });
      if (!ok) { out.push({ p, ok: false }); URL.revokeObjectURL(url); continue; }
      if (canvas.width < img.width) canvas.width = img.width;
      if (canvas.height < img.height) canvas.height = img.height;
      ctx.clearRect(0, 0, img.width, img.height);
      ctx.drawImage(img, 0, 0, img.width, img.height);
      const d = ctx.getImageData(0, 0, img.width, img.height).data;
      let s = '';
      for (let i = 0; i < d.length; i += 0x8000) s += String.fromCharCode.apply(null, d.subarray(i, i + 0x8000));
      out.push({ p, ok: true, w: img.width, h: img.height, d: btoa(s) });
      URL.revokeObjectURL(url);
    } catch (e) {
      out.push({ p, ok: false, e: String(e) });
    }
  }
  return out;
};

const files = walk(ROOT).sort();
const server = spawn('python3', ['-m', 'http.server', String(PORT), '--bind', '127.0.0.1'], { cwd: ROOT, stdio: 'ignore' });
await new Promise((r) => setTimeout(r, 1500));
const summary = [];

try {
  for (const eng of ENGINES) {
    const failed = [], opaqueWrong = [], faint = [];
    let browser;
    try {
      browser = await eng.type.launch({ headless: true });
    } catch (e) {
      summary.push(`${eng.name}: could not start (${e.message.split('\n')[0]})`);
      continue;
    }
    const page = await browser.newPage();
    await page.goto(`http://127.0.0.1:${PORT}/pack.png`);
    for (let i = 0; i < files.length; i += 100) {
      const res = await page.evaluate(DECODE, files.slice(i, i + 100).map((f) => '/' + f));
      for (const r of res) {
        const f = r.p.slice(1);
        if (!r.ok) { failed.push(f); continue; }
        const ref = PNG.sync.read(fs.readFileSync(path.join(ROOT, f)));
        if (ref.width !== r.w || ref.height !== r.h) { failed.push(f + ' (wrong size)'); continue; }
        const got = Buffer.from(r.d, 'base64');
        const want = ref.data;
        const deep = ref.depth === 16;
        let wrong = 0, low = 0, most = 0;
        for (let k = 0; k < want.length; k += 4) {
          const a = want[k + 3];
          if (a > 16) most = Math.max(most, Math.abs(got[k] - want[k]), Math.abs(got[k + 1] - want[k + 1]), Math.abs(got[k + 2] - want[k + 2]), Math.abs(got[k + 3] - a));
          if (a === 0) {
            if (got[k + 3] !== 0) wrong++;
          } else if (a === 255) {
            const tol = deep ? 1 : 0;
            if (got[k + 3] !== 255 || Math.abs(got[k] - want[k]) > tol || Math.abs(got[k + 1] - want[k + 1]) > tol || Math.abs(got[k + 2] - want[k + 2]) > tol) wrong++;
          } else if (Math.abs(got[k + 3] - a) > 1) {
            wrong++;
          } else if (a > 16 && Math.max(Math.abs(got[k] - want[k]), Math.abs(got[k + 1] - want[k + 1]), Math.abs(got[k + 2] - want[k + 2])) > 8) {
            wrong++;
          } else if (Math.max(Math.abs(got[k] - want[k]), Math.abs(got[k + 1] - want[k + 1]), Math.abs(got[k + 2] - want[k + 2])) > 8) {
            low++; // nearly see-through pixels lose color precision on any canvas: invisible
          }
        }
        if (wrong) opaqueWrong.push(`${f} (${wrong} pixels, at most ${most} out of 255 off)`);
        else if (low) faint.push(f);
      }
    }
    await browser.close();
    summary.push(`${eng.name}: ${files.length} PNGs | failed to load: ${failed.length} | visible pixels different: ${opaqueWrong.length} | only nearly see-through pixels different: ${faint.length}`);
    for (const f of failed) summary.push(`   FAILED TO LOAD: ${f}`);
    for (const f of opaqueWrong) summary.push(`   different: ${f}`);
  }
} finally {
  server.kill();
}

console.log('\nTEXTURES IN EACH BROWSER ENGINE');
for (const s of summary) console.log(s);
