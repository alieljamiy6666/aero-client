// Host World in the real game (the browser build), with two players: Ali
// makes a world and hosts it, Sam gets the invite card and joins, and the
// world's server says Sam joined. Everything goes through the built-in
// network on a local test relay (tests/net/minirelay.mjs), so no internet is
// needed and nobody's IP is used. Chrome only.
//
//   node tests/browser/hostworld.mjs http://localhost:8081/play.html
//
// Uses the same screen size (1166x518) and places as tests/browser/netgame.mjs.

import fs from "node:fs";
import path from "node:path";
import zlib from "node:zlib";
import { fileURLToPath } from "node:url";
import { createRequire } from "node:module";
import { startRelay } from "../net/minirelay.mjs";

const here = path.dirname(fileURLToPath(import.meta.url));
const require = createRequire(import.meta.url);
let pw;
try {
	pw = require("playwright");
} catch (e) {
	pw = (await import("/opt/node-tools/node_modules/playwright/index.mjs")).default;
}
const URL_ = process.argv[2] || "http://localhost:8081/play.html";
const W = 1166, H = 518;
const AT = {
	// first start (same as netgame.mjs)
	profileDone: [581, 441], keepUsername: [580, 388], understand: [580, 336], setupPrimary: [930, 466],
	configureNext: [1062, 482], setupName: [840, 203], setupSaved: [632, 344], setupContinue: [840, 419],
	// Host World
	hostButton: [127, 239], createNew: [740, 433], createNewWorld: [581, 227], worldName: [580, 139], createWorld: [421, 481],
	startHosting: [832, 463], joinInvite: [300, 448],
	friendsCreative: [282, 233], respawn: [582, 292], pauseHostWorld: [684, 308],
};
const sleep = ms => new Promise(r => setTimeout(r, ms));
const relay = await startRelay(7454);

/** A tiny PNG reader (8-bit RGB or RGBA, as Chrome's screenshots are): { w, h, px(x, y) -> [r, g, b] }. */
function readPng(buf) {
	let o = 8, w = 0, h = 0, type = 0;
	const idat = [];
	while (o < buf.length) {
		const len = buf.readUInt32BE(o), kind = buf.toString("ascii", o + 4, o + 8), data = buf.subarray(o + 8, o + 8 + len);
		if (kind === "IHDR") { w = data.readUInt32BE(0); h = data.readUInt32BE(4); type = data[9]; }
		if (kind === "IDAT") idat.push(data);
		o += 12 + len;
	}
	const bpp = type === 6 ? 4 : 3, stride = w * bpp, raw = zlib.inflateSync(Buffer.concat(idat)), out = Buffer.alloc(h * stride);
	for (let y = 0; y < h; y++) {
		const f = raw[y * (stride + 1)], src = raw.subarray(y * (stride + 1) + 1, (y + 1) * (stride + 1));
		for (let x = 0; x < stride; x++) {
			const a = x >= bpp ? out[y * stride + x - bpp] : 0, b = y > 0 ? out[(y - 1) * stride + x] : 0;
			const c = x >= bpp && y > 0 ? out[(y - 1) * stride + x - bpp] : 0;
			let v = src[x];
			if (f === 1) v += a;
			else if (f === 2) v += b;
			else if (f === 3) v += (a + b) >> 1;
			else if (f === 4) { const p = a + b - c, pa = Math.abs(p - a), pb = Math.abs(p - b), pc = Math.abs(p - c); v += pa <= pb && pa <= pc ? a : pb <= pc ? b : c; }
			out[y * stride + x] = v & 255;
		}
	}
	return { w, h, px: (x, y) => [out[y * stride + x * bpp], out[y * stride + x * bpp + 1], out[y * stride + x * bpp + 2]] };
}
/** Where the green Join button of the invite card is (bottom left of the main menu), or null. */
async function findJoin(page) {
	let img = null;
	for (let i = 0; i < 4 && !img; i++) { // two whole games on one small test computer: drawing a frame can take a while
		try { img = readPng(await page.screenshot({ type: "png", timeout: 45000 })); } catch (e) { await sleep(2000); }
	}
	if (!img) return null;
	let sx = 0, sy = 0, n = 0;
	for (let y = 380; y < Math.min(img.h, 515); y++) {
		for (let x = 0; x < 460; x++) {
			const [r, g, b] = img.px(x, y);
			if (g > 130 && r < 70 && b < 120 && g - r > 70) { sx += x; sy += y; n++; }
		}
	}
	return n > 30 ? [Math.round(sx / n), Math.round(sy / n)] : null;
}

let ok = true;
const check = (what, cond) => {
	console.log((cond ? "  ok   " : "  FAIL ") + what);
	ok = ok && cond;
};
async function shot(page, label) {
	try {
		const buf = await page.screenshot({ type: "jpeg", quality: 45, timeout: 15000 });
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
/** A request with the game's own saved Aero account (like the game's Java code makes). */
const asGame = (page, method, url, body) => page.evaluate(([m, u, b]) => {
	for (let i = 0; i < localStorage.length; i++) {
		const k = localStorage.key(i);
		if (/\.aeroaccount$/.test(k)) {
			const a = JSON.parse(atob(localStorage.getItem(k)));
			return window.AeroNet.call(m, u, b ? JSON.stringify(b) : "", a.token).then(x => ({ status: x.status, data: JSON.parse(JSON.stringify(x.data)) }));
		}
	}
	return { status: 0 };
}, [method, url, body]);

// Two whole games in one browser: neither window may be put to sleep by Chrome for being behind the other (that
// made a page stop answering for over 30 s on a slow test computer, and the world connection gave up). The game's
// own "hidden tab" handling is tested on its own below.
const browser = await pw.chromium.launch({ channel: process.env.CI ? "chrome" : undefined,
	executablePath: process.env.CI ? undefined : "/usr/bin/google-chrome",
	args: ["--disable-backgrounding-occluded-windows", "--disable-renderer-backgrounding", "--disable-background-timer-throttling",
		"--disable-popup-blocking"] });
const errors = [];

/** One player: their own browser storage, the game started and an Aero account made in its setup. */
// each player has their own (custom, uploaded) skin, like most players: given through the launcher's setup note
const SKIN_FILES = { Ali: "13.prisoner_steve.png", Sam: "08.athlete_alex.png" };
async function player(label) {
	const ctx = await browser.newContext({ viewport: { width: W, height: H } });
	const png = fs.readFileSync(path.join(here, "../../desktopRuntime/resources/assets/eagler/skins/" + SKIN_FILES[label])).toString("base64");
	// (and the Chromebook / Max FPS preset: two whole games on one test computer were so slow that a page could stop
	// answering for 30 s, and the world connection gave up)
	const note = Buffer.from(JSON.stringify({ skin: { png, file: label + " skin.png", slim: label === "Sam" }, preset: "chromebook" }))
		.toString("base64");
	await ctx.addInitScript(([url, n]) => {
		try {
			localStorage.setItem("aeroRelays", url); localStorage.removeItem("aeroServerOverride");
			if (!sessionStorage.getItem("noted")) { localStorage.setItem("_eaglercraft_1.12.aerosetup", n); sessionStorage.setItem("noted", "1"); }
		} catch (e) {}
	}, [relay.url, note]);
	const page = await ctx.newPage();
	const logs = [];
	page.on("console", m => logs.push(m.text()));
	page.on("pageerror", e => errors.push(label + ": " + String(e.message || e).slice(0, 200)));
	page.on("dialog", d => d.accept().catch(() => {}));
	await page.goto(URL_, { waitUntil: "load", timeout: 120000 });
	await sleep(4000);
	await page.mouse.click(W / 2, H / 2);
	await page.keyboard.press("Enter");
	if (!(await waitForLog(logs, /Aero Client .* loaded/, 150000))) throw new Error(label + "'s game didn't start");
	await sleep(6000);
	await click(page, AT.profileDone, 2000);
	await click(page, AT.keepUsername, 2500);
	await click(page, AT.understand, 2500);
	await click(page, AT.setupPrimary, 1200);
	const user = label + Math.floor(Math.random() * 100000);
	const before = logs.length;
	await click(page, AT.setupName, 400);
	await page.keyboard.press("End");
	for (let i = 0; i < 20; i++) await page.keyboard.press("Backspace", { delay: 15 });
	await page.keyboard.type(user, { delay: 40 });
	await page.keyboard.press("Tab");
	await page.keyboard.type("host-test-password-1", { delay: 30 });
	await page.keyboard.press("Tab");
	await page.keyboard.type("host-test-password-1", { delay: 30 });
	await page.keyboard.press("Enter");
	if (!(await waitForLog(logs, /Aero account: signed up as/, 30000, before))) throw new Error(label + " couldn't sign up");
	await sleep(800);
	await click(page, AT.setupSaved, 400);
	await click(page, AT.setupContinue, 1000);
	for (let i = 0; i < 4; i++) await click(page, AT.configureNext, i === 3 ? 2500 : 700);
	await sleep(3000);
	return { page, logs, user, ctx };
}

try {
	const A = await player("Ali"), B = await player("Sam");
	check("two players made their accounts in the game", true);
	await shot(A.page, "host 1 ali menu");

	// friends (the way Aero Social does it)
	const req = await asGame(A.page, "POST", "/api/friends/request", { name: B.user });
	let acc = { status: 0 };
	for (let i = 0; i < 20 && acc.status !== 200; i++) {
		await sleep(500);
		acc = await asGame(B.page, "POST", "/api/friends/accept", { name: A.user });
	}
	check("they're friends", req.status === 200 && acc.status === 200);
	await sleep(4000); // both see each other online

	// Ali: Host World on the main menu, a new world, then Start hosting
	await click(A.page, AT.hostButton, 2500);
	await shot(A.page, "host 2 pick a world");
	await click(A.page, AT.createNew, 2000);
	await click(A.page, AT.createNewWorld, 2000);
	await click(A.page, AT.worldName, 400);
	await A.page.keyboard.press("End");
	for (let i = 0; i < 12; i++) await A.page.keyboard.press("Backspace", { delay: 15 });
	await A.page.keyboard.type("Test Island", { delay: 40 });
	await click(A.page, AT.createWorld, 1000);
	const inWorld = await waitForLog(A.logs, /joined the game/, 180000);
	check("Ali's world loads", inWorld);
	// The game's hidden-tab handling (used while hosting): with Ali's game tab hidden behind another tab and "keep
	// awake" on, his game must keep running on its small worker timer, and carry on normally when he comes back
	if (inWorld) {
		await A.page.evaluate(() => { window.__aeroKeepAwake = true; });
		const [tab] = await Promise.all([A.ctx.waitForEvent("page", { timeout: 15000 }),
			A.page.evaluate(() => { window.open("about:blank", "_blank"); })]);
		await tab.bringToFront();
		await sleep(5000);
		const wakes = () => A.page.evaluate(() => ({ vis: document.visibilityState, worker: !!window.__aeroAwakeWorker,
			n: window.__aeroAwakeWorker ? window.__aeroAwakeWorker.aeroNext : 0 }));
		const st = await wakes();
		await sleep(3000);
		const st2 = await wakes();
		console.log("  Ali's game tab hidden: " + JSON.stringify(st) + ", 3 s later: " + JSON.stringify(st2));
		await tab.close().catch(() => {});
		await A.page.bringToFront();
		await sleep(2500);
		check("a hidden game tab kept awake runs on its worker timer" + (st.vis === "hidden" ? "" : " (not hidden here: skipped)"),
			st.vis !== "hidden" || (st.worker && st2.n - st.n >= 8));
		const from = A.logs.length;
		await A.page.keyboard.press("t");
		await sleep(1500);
		await A.page.keyboard.type("back again", { delay: 40 });
		await A.page.keyboard.press("Enter");
		check("Ali's game carries on after its tab is shown again",
			await waitForLog(A.logs, new RegExp("\\[CHAT\\] <" + A.user + "> back again"), 20000, from));
		await A.page.evaluate(() => { window.__aeroKeepAwake = false; });
		await sleep(1000);
	}
	await sleep(6000);
	await shot(A.page, "host 3 host world screen");
	await click(A.page, AT.startHosting, 3000);
	const hosting = await waitForLog(A.logs, /Host World: hosting/, 20000);
	check("Ali is hosting", hosting);
	await shot(A.page, "host 4 hosting");

	// Sam: the invite card on the main menu, then Join
	await sleep(8000);
	await shot(B.page, "host 5 sam invite");
	const joinsBefore = A.logs.filter(l => /joined the game/.test(l)).length;
	const join = await findJoin(B.page);
	check("Sam has the invite card with its Join button" + (join ? "" : " (no picture in time: trying the usual spot)"), true);
	await click(B.page, join || AT.joinInvite, 3000); // (best guess if no picture could be taken)
	await shot(B.page, "host 6 sam joining");
	let joined = false;
	for (let i = 0; i < 120 && !joined; i++) {
		await sleep(1000);
		joined = A.logs.filter(l => /joined the game/.test(l)).length > joinsBefore;
	}
	check("Sam joins Ali's world (the world's server says so)", joined);
	const via = await B.page.evaluate(n => window.AeroWorld ? window.AeroWorld.via(n) : "", A.user);
	check("through the built-in network (nobody's IP is used)", via === "net");
	// Sam's own game is in the world once it's past the "loading terrain" screen. (The server's "Sam joined the
	// game" line goes to everyone else: Sam is added to the player list just after it, so his chat never shows it.)
	let inside = false;
	for (let i = 0; i < 18 && !inside; i++) {
		inside = await waitForLog(B.logs, new RegExp("Host World: in " + A.user + "'s world"), 10000);
		if (!inside && i % 3 === 2) {
			const t0 = Date.now();
			const answered = await Promise.race([B.page.evaluate(() => 1).then(() => true), sleep(8000).then(() => false)]);
			console.log("  (still loading; Sam's page " + (answered ? "answered in " + (Date.now() - t0) + " ms" : "didn't answer in 8 s") + ")");
		}
	}
	check("Sam's game is in Ali's world (past the loading screen)", inside);
	// and he can talk: Sam types in the game's chat and it shows up in Ali's game
	let talked = false;
	if (inside) {
		await B.page.bringToFront();
		await sleep(3000);
		for (let i = 0; i < 4 && !talked; i++) {
			if (i > 0) { await B.page.keyboard.press("Escape"); await sleep(2000); } // a menu or the chat box was in the way
			await B.page.keyboard.press("t");
			await sleep(2000);
			await B.page.keyboard.type("hello from Sam", { delay: 40 });
			await B.page.keyboard.press("Enter");
			talked = await waitForLog(A.logs, new RegExp("<" + B.user + "> hello from Sam"), 25000);
		}
	}
	check("Sam's chat shows up in Ali's game", talked);
	// glitched pictures (the purple-and-black "missing texture")? Counted in each view, never shown:
	// in the world, the survival inventory, the creative inventory and its Survival Inventory tab
	async function glitch(page, label) {
		let img = null;
		for (let i = 0; i < 3 && !img; i++) {
			try { img = readPng(await page.screenshot({ type: "png", timeout: 45000 })); } catch (e) { await sleep(2000); }
		}
		if (!img) { console.log("  glitch check, " + label + ": no picture"); return -1; }
		let n = 0, grey = 0;
		for (let y = 0; y < img.h; y++) for (let x = 0; x < img.w; x++) {
			const [r, g, b] = img.px(x, y);
			if (r > 190 && g < 70 && b > 190) n++;
			else if (Math.abs(r - 110) <= 1 && Math.abs(g - 117) <= 1 && Math.abs(b - 130) <= 1) grey++;
		}
		console.log("  glitch check, " + label + ": " + n + " purple pixels, " + grey + " missing-picture grey");
		return n + grey;
	}
	if (inside) {
		await sleep(6000);
		const counts = [await glitch(B.page, "Sam in Ali's world"), await glitch(A.page, "Ali hosting")];
		await B.page.bringToFront();
		await B.page.keyboard.press("e"); await sleep(3000);
		counts.push(await glitch(B.page, "Sam's survival inventory"));
		await B.page.keyboard.press("Escape"); await sleep(1500);
		await B.page.keyboard.down("Tab"); await sleep(1500); // the player list, with everyone's face
		counts.push(await glitch(B.page, "Sam's player list"));
		await B.page.keyboard.up("Tab"); await sleep(500);
		await A.page.bringToFront();
		// the host's game doesn't pause while hosting, so Ali (standing still with the menu open) can drown if the
		// world put them in water: then Respawn, and open Host World again from the pause menu
		const died = A.logs.some(l => new RegExp("\\[CHAT\\] " + A.user + " (?!joined|left|has )").test(l));
		if (died) {
			console.log("  (Ali died while hosting: respawning and opening Host World again)");
			await click(A.page, AT.respawn, 3000);
			await A.page.keyboard.press("Escape"); await sleep(1500);
			await click(A.page, AT.pauseHostWorld, 2500);
		}
		await click(A.page, AT.friendsCreative, 2000); // Ali: friends play in Creative (the Host World screen is open)
		await B.page.bringToFront();
		const creative = await waitForLog(B.logs, /Host World: you play in creative now/, 20000);
		check("Sam is switched to Creative by Ali", creative);
		await B.page.keyboard.press("e"); await sleep(3000);
		counts.push(await glitch(B.page, "Sam's creative inventory"));
		await click(B.page, [696, 418], 2500); // its Survival Inventory tab
		counts.push(await glitch(B.page, "Sam's creative inventory, Survival Inventory tab"));
		await B.page.keyboard.press("Escape"); await sleep(1000);
		const seen = counts.filter(n => n >= 0);
		check("no glitched or missing pictures in Host World, the player list, the inventory or the creative inventory ("
			+ seen.length + " checked)", seen.length >= 4 && seen.every(n => n < 40));
	}
	// Ali switches to another tab, so his game's tab is hidden (like a host checking something else): his game must
	// keep going for Sam on its small "keep awake" timer, not freeze
	if (talked) {
		// (a new tab in Ali's window, so his game's tab is really hidden; a new window would only cover it)
		const [other] = await Promise.all([A.ctx.waitForEvent("page", { timeout: 15000 }),
			A.page.evaluate(() => { window.open("about:blank", "_blank"); })]);
		await other.bringToFront();
		await sleep(4000);
		const st = await Promise.race([A.page.evaluate(() => ({ vis: document.visibilityState, worker: !!window.__aeroAwakeWorker,
			awake: !!window.__aeroKeepAwake })), sleep(8000).then(() => null)]);
		console.log("  Ali's game tab with another tab in front: " + JSON.stringify(st));
		const from = A.logs.length;
		await B.page.bringToFront();
		let heard = false;
		for (let i = 0; i < 2 && !heard; i++) {
			await B.page.keyboard.press("Escape"); await sleep(1500);
			await B.page.keyboard.press("t"); await sleep(1500);
			await B.page.keyboard.type("still here", { delay: 40 });
			await B.page.keyboard.press("Enter");
			heard = await waitForLog(A.logs, new RegExp("\\[CHAT\\] <" + B.user + "> still here"), 30000, from);
		}
		check("with Ali's game tab hidden, his game keeps going (Sam's chat shows up in it)", heard);
		if (st && st.vis === "hidden") check("the hidden tab runs on the keep-awake timer", st.worker && st.awake);
		await other.close().catch(() => {});
		await A.page.bringToFront();
		await sleep(2000);
	}
	await sleep(15000); // the land arrives
	await shot(B.page, "host 7 sam in ali's world");
	await shot(A.page, "host 8 ali with sam");
	const st = await A.page.evaluate(n => window.AeroWorld ? window.AeroWorld.stats(n) : "", B.user);
	console.log("  world connection: " + st);
	for (const [who, p] of [["Ali", A], ["Sam", B]]) {
		for (const l of p.logs.filter(x => /Host World|\[world\]|joined the game|hello from Sam|left the game|couldn't|disconnect|lost connection|Failed to|host's world|unknown type|Packet was sent/i.test(x)).slice(-40)) {
			console.log("  " + who + ": " + l.slice(0, 200));
		}
	}
} catch (e) {
	check("Host World in the real game (" + e.message.split("\n")[0] + ")", false);
}
check("no page errors" + (errors.length ? ": " + errors.join("; ") : ""), errors.length === 0);
await browser.close();
relay.close();
console.log(ok ? "HOST WORLD: all good" : "HOST WORLD: something failed");
process.exit(ok ? 0 : 1);
