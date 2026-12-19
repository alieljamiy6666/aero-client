// Tests the Friends Party voice chat with three browsers, through the Aero
// test server (worker/test/devserver.mjs, which must be running):
//   node tests/browser/party.mjs http://localhost:8788
// It makes three friends, puts them in a party, opens
// tests/browser/partytest.html three times (a stand-in for the game's Java
// side) with Chrome's fake microphone, joins the voice chat, and checks that
// everyone connects to everyone, hears who's talking, that muting works, and
// that someone leaving drops out for the others. Like calls.mjs, the test
// server hands out no relay, so the browsers connect directly (localhost only).

import http from "node:http";
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { createRequire } from "node:module";

const here = path.dirname(fileURLToPath(import.meta.url));
const root = path.resolve(here, "../..");
const require = createRequire(import.meta.url);
let pw;
try {
	pw = require("playwright");
} catch (e) {
	pw = (await import("/opt/npm-tools/node_modules/playwright/index.js")).default;
}
const server = process.argv[2] || "http://localhost:8787";
const files = {
	"/partytest.html": [path.join(here, "partytest.html"), "text/html"],
	"/party.js": [path.join(root, "desktopRuntime/resources/assets/minecraft/aeroclient/party.js"), "text/javascript"],
};
const web = http.createServer((req, res) => {
	const f = files[req.url.split("?")[0]];
	if (!f) {
		res.writeHead(404);
		res.end();
		return;
	}
	res.writeHead(200, { "Content-Type": f[1] });
	res.end(fs.readFileSync(f[0]));
});
await new Promise(r => web.listen(8095, r));

async function call(method, p, body, token) {
	const r = await fetch(server + p, {
		method, headers: { "Content-Type": "application/json", "CF-Connecting-IP": "10.39.0.1",
			...(token ? { Authorization: "Bearer " + token } : {}) },
		body: body ? JSON.stringify(body) : undefined
	});
	return { status: r.status, data: await r.json() };
}

let ok = true;
function check(what, good) {
	console.log((good ? "  ok   " : "  FAIL ") + what);
	if (!good) {
		ok = false;
	}
}

const tag = Date.now().toString(36).slice(-5);
const acc = [];
for (const n of ["PartyA", "PartyB", "PartyC"]) {
	const r = await call("POST", "/api/signup", { username: n + tag, password: "password " + n });
	if (r.status !== 200) {
		console.log("PARTY: couldn't make test accounts", r.data);
		process.exit(1);
	}
	acc.push(r.data);
}
const [a, b, c] = acc;
for (const x of [b, c]) {
	await call("POST", "/api/friends/request", { name: x.username }, a.token);
	await call("POST", "/api/friends/accept", { name: a.username }, x.token);
}
const inv = await call("POST", "/api/party/invite", { name: b.username }, a.token);
const pid = inv.data.party.id;
await call("POST", "/api/party/invite", { name: c.username }, a.token);
await call("POST", "/api/party/accept", { party: pid }, b.token);
const joined = await call("POST", "/api/party/accept", { party: pid }, c.token);
check("three friends in one party", joined.data.party && joined.data.party.members.length === 3);

const browser = await pw.chromium.launch({
	channel: process.env.CI ? "chrome" : undefined,
	executablePath: process.env.CI ? undefined : "/usr/bin/google-chrome",
	args: ["--use-fake-device-for-media-stream", "--use-fake-ui-for-media-stream", "--autoplay-policy=no-user-gesture-required"],
});
const ctx = await browser.newContext({ permissions: ["microphone"] });
const errors = [];
const page = async (who) => {
	const p = await ctx.newPage();
	p.on("pageerror", e => errors.push(who.username + ": " + e.message));
	await p.goto("http://localhost:8095/partytest.html?server=" + encodeURIComponent(server) + "&token=" + who.token
		+ "&me=" + who.username);
	await p.waitForFunction(() => events.includes("live"), null, { timeout: 10000 });
	return p;
};
const connected = p => p.evaluate(() => JSON.parse(AeroParty.connected()).length);
try {
	const A = await page(a), B = await page(b), C = await page(c);
	for (const p of [A, B, C]) {
		await p.evaluate(() => joinVoice());
	}
	for (const p of [A, B, C]) {
		await p.waitForFunction(() => JSON.parse(AeroParty.connected()).length === 2, null, { timeout: 25000 });
	}
	check("everyone connects to everyone (2 each)", (await connected(A)) === 2 && (await connected(B)) === 2
		&& (await connected(C)) === 2);
	// Chrome's pretend microphone plays a beep, so everyone "talks"
	await B.waitForFunction(n => JSON.parse(AeroParty.talking()).includes(n), a.username, { timeout: 10000 });
	check("B hears A talking", true);
	await A.evaluate(() => AeroParty.mute(true));
	await B.waitForFunction(n => {
		window.__quiet = JSON.parse(AeroParty.talking()).includes(n) ? 0 : (window.__quiet || 0) + 1;
		return window.__quiet > 10;
	}, a.username, { timeout: 10000, polling: 100 });
	check("muting A makes A quiet for B", true);
	await A.evaluate(() => AeroParty.mute(false));
	await C.evaluate(() => leaveVoice());
	await A.waitForFunction(() => JSON.parse(AeroParty.connected()).length === 1, null, { timeout: 10000 });
	await B.waitForFunction(() => JSON.parse(AeroParty.connected()).length === 1, null, { timeout: 10000 });
	check("C leaving the voice chat drops C for the others", true);
	await C.evaluate(() => joinVoice());
	await C.waitForFunction(() => JSON.parse(AeroParty.connected()).length === 2, null, { timeout: 25000 });
	check("C comes back and connects again", true);
	// someone outside the party can't send voice details into it
	const d = await call("POST", "/api/signup", { username: "PartyD" + tag, password: "password party d" });
	const D = await page(d.data);
	await D.evaluate(n => ws.send(JSON.stringify({ type: "party-rtc", to: n, data: { candidate: { candidate: "" } } })),
		a.username);
	await new Promise(r => setTimeout(r, 1000));
	check("someone not in the party can't reach it", (await connected(A)) === 2);
} catch (e) {
	check("party voice works (" + e.message.split("\n")[0] + ")", false);
}
check("no page errors" + (errors.length ? ": " + errors.join("; ") : ""), errors.length === 0);
await browser.close();
web.close();
console.log(ok ? "PARTY: all good" : "PARTY: something failed");
process.exit(ok ? 0 : 1);
