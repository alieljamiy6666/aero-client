// The real game (the browser build) with NO Aero server: it should use the
// built-in network. Makes an account in the game's own setup screen, then a
// pretend friend (Sam, run here in Node) adds you and sends a message, and the
// game's Aero Social shows it. Chrome only.
//
//   node tests/browser/netgame.mjs http://localhost:8080/play.html
//
// The web build must be served at that address. Uses a local test relay
// (tests/net/minirelay.mjs), so no internet is needed.

import fs from "node:fs";
import vm from "node:vm";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { createRequire } from "node:module";
import { startRelay } from "../net/minirelay.mjs";

const here = path.dirname(fileURLToPath(import.meta.url));
const root = path.resolve(here, "../..");
const require = createRequire(import.meta.url);
let pw;
try {
	pw = require("playwright");
} catch (e) {
	pw = (await import("/opt/node-tools/node_modules/playwright/index.mjs")).default;
}
const URL_ = process.argv[2] || "http://localhost:8080/play.html";
const W = 1166, H = 518;
const AT = { // same places as tests/browser/smoke.mjs
	profileDone: [581, 441], keepUsername: [580, 388], understand: [580, 336], setupPrimary: [930, 466],
	configureNext: [1062, 482], setupName: [840, 203], setupSaved: [632, 308], setupContinue: [840, 419],
};
const sleep = ms => new Promise(r => setTimeout(r, ms));

const relay = await startRelay(7453);

// Sam: a pretend friend, using the same aeronet.js in Node
const code = fs.readFileSync(path.join(root, "desktopRuntime/resources/assets/minecraft/aeroclient/aeronet.js"), "utf8");
const samCtx = { crypto: globalThis.crypto, TextEncoder, TextDecoder, btoa, atob, URL, console: { log() {} }, setTimeout,
	clearTimeout, setInterval, clearInterval, WebSocket: globalThis.WebSocket, AERO_RELAYS: [relay.url] };
samCtx.globalThis = samCtx;
vm.createContext(samCtx);
vm.runInContext(code, samCtx);
const Sam = samCtx.AeroNet;
let samToken = "";
const sam = async (p, body) => {
	const r = await Sam.call(body ? "POST" : "GET", p, body ? JSON.stringify(body) : "", samToken);
	return { status: r.status, data: JSON.parse(JSON.stringify(r.data)) };
};

let ok = true;
const check = (what, cond) => {
	console.log((cond ? "  ok   " : "  FAIL ") + what);
	ok = ok && cond;
};
async function shot(page, label) {
	try {
		const buf = await page.screenshot({ type: "jpeg", quality: 45 });
		const b64 = buf.toString("base64");
		const parts = Math.ceil(b64.length / 3000);
		for (let i = 0; i < parts; i++) console.log(`SHOT ${label.replace(/\s+/g, "_")} ${i + 1}/${parts} ${b64.slice(i * 3000, (i + 1) * 3000)}`);
	} catch (e) {}
}
async function click(page, [x, y], wait = 700) {
	await page.mouse.move(x, y);
	await page.mouse.down();
	await sleep(60);
	await page.mouse.up();
	await sleep(wait);
}
async function waitForLog(logs, re, ms, from = 0) {
	const end = Date.now() + ms;
	while (Date.now() < end) {
		if (logs.slice(from).some(l => re.test(l))) return true;
		await sleep(300);
	}
	return false;
}
const debug = page => page.evaluate(() => window.AeroNet ? window.AeroNet.debug() : null);

const browser = await pw.chromium.launch({ channel: process.env.CI ? "chrome" : undefined,
	executablePath: process.env.CI ? undefined : "/usr/bin/google-chrome" });
const ctx = await browser.newContext({ viewport: { width: W, height: H } });
await ctx.addInitScript(url => { try { localStorage.setItem("aeroRelays", url); localStorage.removeItem("aeroServerOverride"); } catch (e) {} },
	relay.url);
const page = await ctx.newPage();
const logs = [], errors = [];
page.on("console", m => logs.push(m.text()));
page.on("pageerror", e => errors.push(String(e.message || e).slice(0, 200)));
page.on("dialog", d => d.accept().catch(() => {}));

try {
	await page.goto(URL_, { waitUntil: "load", timeout: 120000 });
	await sleep(4000);
	await page.mouse.click(W / 2, H / 2);
	await page.keyboard.press("Enter");
	check("the game starts", await waitForLog(logs, /Aero Client .* loaded/, 150000));
	await sleep(6000);
	await click(page, AT.profileDone, 2000);
	await click(page, AT.keepUsername, 2500);
	await click(page, AT.understand, 2500);
	check("no server here, so the game uses the built-in network",
		await waitForLog(logs, /using the built-in network/, 5000) || logs.some(l => /using the built-in network/.test(l)));
	await click(page, AT.setupPrimary, 1200); // Get started
	await shot(page, "net 1 account page");
	const user = "NetGame" + Math.floor(Math.random() * 100000);
	const before = logs.length;
	await click(page, AT.setupName, 400);
	// clear the box (it starts with your in-game name); not Ctrl+A, see smoke.mjs
	await page.keyboard.press("End");
	for (let i = 0; i < 20; i++) await page.keyboard.press("Backspace", { delay: 15 });
	await page.keyboard.type(user, { delay: 40 });
	await page.keyboard.press("Tab");
	await page.keyboard.type("net-test-password-1", { delay: 30 });
	await page.keyboard.press("Tab");
	await page.keyboard.type("net-test-password-1", { delay: 30 });
	await page.keyboard.press("Enter");
	const made = await waitForLog(logs, /Aero account: signed up as/, 30000, before);
	await sleep(800);
	await shot(page, "net 2 recovery code");
	check("an account made in the game's own setup (built-in network)", made);
	await click(page, AT.setupSaved, 400);
	await click(page, AT.setupContinue, 1000);
	for (let i = 0; i < 4; i++) await click(page, AT.configureNext, i === 3 ? 2500 : 700);
	await sleep(3000);
	await shot(page, "net 3 main menu");

	// Sam adds you
	const s = await sam("/api/signup", { username: "SamNet" + Math.floor(Math.random() * 1000), password: "sam's password 1" });
	samToken = s.data.token;
	Sam.liveOpen(samToken);
	const d0 = await debug(page);
	check("the game opened its live connection", d0 && d0.lives >= 1);
	const r = await sam("/api/friends/request", { name: user });
	check("Sam sends you a friend request", r.status === 200);
	let d1 = d0;
	for (let i = 0; i < 40 && d1.delivered <= d0.delivered; i++) {
		await sleep(250);
		d1 = await debug(page);
	}
	check("the game got it straight away", d1.delivered > d0.delivered);
	// accept it as the game would (with the game's own saved account)
	const accepted = await page.evaluate(name => {
		for (let i = 0; i < localStorage.length; i++) {
			const k = localStorage.key(i);
			if (/\.aeroaccount$/.test(k)) {
				const a = JSON.parse(atob(localStorage.getItem(k)));
				return window.AeroNet.call("POST", "/api/friends/accept", JSON.stringify({ name }), a.token).then(x => x.status);
			}
		}
		return 0;
	}, s.data.username);
	check("you accept", accepted === 200);
	await sleep(1500);
	const m = await sam("/api/messages/send", { with: user, text: "hey! want to play? 🎮" });
	check("Sam messages you", m.status === 200);
	await sleep(1500);
	await page.keyboard.press("p"); // opens Aero Social from the main menu
	await sleep(2500);
	await shot(page, "net 4 social");
	const d2 = await debug(page);
	check("the game asked the built-in network for your friends", (d2.requests["/api/social"] || 0) >= 1);
} catch (e) {
	check("the game with the built-in network (" + e.message.split("\n")[0] + ")", false);
}
check("no page errors" + (errors.length ? ": " + errors.join("; ") : ""), errors.length === 0);
console.log("  " + JSON.stringify(await debug(page).catch(() => null)));
await browser.close();
Sam.reset();
relay.close();
console.log(ok ? "GAME WITH BUILT-IN NETWORK: all good" : "GAME WITH BUILT-IN NETWORK: something failed");
process.exit(ok ? 0 : 1);
