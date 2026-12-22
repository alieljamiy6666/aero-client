// The built-in network (no Aero server) in real Chrome pages: make accounts,
// add a friend, message them, then a direct voice call with screen sharing and
// the Friends Party's voice chat, all signalled through a local test relay.
//
//   node tests/browser/netcalls.mjs
//
// Uses tests/browser/nettest.html (a stand-in for the game's Java code) and
// tests/net/minirelay.mjs (a tiny relay, so no internet is needed). Calls go
// straight between the two pages here; with REAL_RELAY=1 they go through the
// real free voice relay (Open Relay) like in the game, which needs internet.

import http from "node:http";
import fs from "node:fs";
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
const assets = path.join(root, "desktopRuntime/resources/assets/minecraft/aeroclient");
const files = {
	"/nettest.html": [path.join(here, "nettest.html"), "text/html"],
	"/aeronet.js": [path.join(assets, "aeronet.js"), "text/javascript"],
	"/calls.js": [path.join(assets, "calls.js"), "text/javascript"],
	"/party.js": [path.join(assets, "party.js"), "text/javascript"],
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
const relay = await startRelay(7452);
const REAL = process.env.REAL_RELAY === "1";
console.log(REAL ? "Calls through the real free voice relay (your IP hidden):" : "Calls straight between the pages (test only):");

const browser = await pw.chromium.launch({
	channel: process.env.CI ? "chrome" : undefined,
	executablePath: process.env.CI ? undefined : "/usr/bin/google-chrome",
	args: ["--use-fake-device-for-media-stream", "--use-fake-ui-for-media-stream",
		"--auto-select-desktop-capture-source=Entire screen", "--autoplay-policy=no-user-gesture-required"],
});
const ctx = await browser.newContext({ permissions: ["microphone", "camera"] });
const errors = [];
const open = async () => {
	const p = await ctx.newPage();
	p.on("pageerror", e => errors.push(e.message));
	await p.goto("http://localhost:8095/nettest.html?relay=" + encodeURIComponent(relay.url) + (REAL ? "" : "&direct=1"));
	return p;
};
let ok = true;
const check = (what, cond) => {
	console.log((cond ? "  ok   " : "  FAIL ") + what);
	ok = ok && cond;
};
const tag = Date.now().toString(36).slice(-5);
const nameA = "NetA" + tag, nameB = "NetB" + tag;
const PW = "a good test password";

try {
	const A = await open(), B = await open();
	const sa = await A.evaluate(([n, p]) => signUp(n, p).then(r => r.status), [nameA, PW]);
	const sb = await B.evaluate(([n, p]) => signUp(n, p).then(r => r.status), [nameB, PW]);
	check("two accounts made in the browser (no server)", sa === 200 && sb === 200);
	await A.waitForFunction(() => events.includes("live"), null, { timeout: 10000 });
	await B.waitForFunction(() => events.includes("live"), null, { timeout: 10000 });

	await A.evaluate(n => api("/api/friends/request", { name: n }), nameB);
	await B.waitForFunction(() => events.includes("got friend-request"), null, { timeout: 10000 });
	await B.evaluate(n => api("/api/friends/accept", { name: n }), nameA);
	await A.waitForFunction(() => events.includes("got friend-accepted"), null, { timeout: 10000 });
	check("friend request sent and accepted", true);

	const t0 = Date.now();
	await A.evaluate(n => api("/api/messages/send", { with: n, text: "hello from A 🎉" }), nameB);
	await B.waitForFunction(() => msgs.length > 0, null, { timeout: 10000 });
	const took = Date.now() - t0;
	const got = await B.evaluate(() => msgs[0]);
	check("a message arrives (" + took + " ms) and reads the same", got.text === "hello from A 🎉" && got.from === nameA);
	check("the relay only saw scrambled text", !JSON.stringify(relay.events).includes("hello from A"));

	// calls need the friend online
	const onlineBy = Date.now() + 15000;
	let online = false;
	while (!online && Date.now() < onlineBy) {
		online = await A.evaluate(n => api("/api/social").then(r => r.data.friends.some(f => f.name === n && f.online)), nameB);
		if (!online) await new Promise(r => setTimeout(r, 300));
	}
	check("A sees B online", online);
	await A.evaluate(n => { peer = n; }, nameB);
	await A.click("#call");
	await B.waitForFunction(() => events.includes("got call"), null, { timeout: 10000 });
	check("the friend's page rings", true);
	await B.click("#answer");
	await A.waitForFunction(() => AeroCalls.state() === "connected", null, { timeout: 20000 });
	await B.waitForFunction(() => AeroCalls.state() === "connected", null, { timeout: 20000 });
	const how = await A.evaluate(() => api("/api/turn").then(r => r.data.policy));
	check(REAL ? "the call connects through the voice relay (policy: " + how + ")" : "the call connects", !REAL || how === "relay");
	await B.waitForFunction(() => AeroCalls.watching(), null, { timeout: 15000 });
	check("the shared screen shows up", await B.evaluate(() => !!document.querySelector("video")));
	await A.waitForFunction(() => !!document.querySelector("audio"), null, { timeout: 10000 }).catch(() => {});
	await B.waitForFunction(() => !!document.querySelector("audio"), null, { timeout: 10000 }).catch(() => {});
	check("sound plays on both sides", await A.evaluate(() => !!document.querySelector("audio"))
		&& await B.evaluate(() => !!document.querySelector("audio")));
	await A.evaluate(() => hangUp());
	await B.waitForFunction(() => events.includes("got call-end"), null, { timeout: 10000 });
	check("hanging up ends it on both sides", await B.evaluate(() => AeroCalls.state()) === "ended");

	// the Friends Party and its voice chat
	await A.evaluate(n => api("/api/party/invite", { name: n }), nameB);
	await B.waitForFunction(() => events.includes("got party-invite"), null, { timeout: 10000 });
	const joined = await B.evaluate(() => api("/api/party").then(r => api("/api/party/accept", { party: r.data.invites[0].party })));
	check("joined the party", joined.status === 200 && joined.data.party.members.length === 2);
	await A.evaluate(() => joinVoice());
	await B.evaluate(() => joinVoice());
	await A.waitForFunction(() => JSON.parse(AeroParty.connected()).length === 1, null, { timeout: 25000 });
	await B.waitForFunction(() => JSON.parse(AeroParty.connected()).length === 1, null, { timeout: 25000 });
	check("party voice chat connects", true);
	await B.waitForFunction(n => JSON.parse(AeroParty.talking()).includes(n.toLowerCase()) || JSON.parse(AeroParty.talking()).includes(n),
		nameA, { timeout: 10000 }).then(() => check("B hears A talking", true), () => check("B hears A talking", false));

	// a stranger can't call
	const C = await open();
	await C.evaluate(([n, p]) => signUp(n, p), ["NetC" + tag, PW]);
	await C.waitForFunction(() => events.includes("live"), null, { timeout: 10000 });
	await C.evaluate(n => { peer = n; }, nameA);
	await C.click("#call");
	await C.waitForFunction(() => events.includes("got call-failed"), null, { timeout: 10000 });
	check("someone who isn't a friend can't call", !(await A.evaluate(() => events.filter(e => e === "got call").length)));
} catch (e) {
	check("the built-in network works (" + e.message.split("\n")[0] + ")", false);
	for (const p of ctx.pages()) console.log("    page events: " + (await p.evaluate(() => events.join(" | ")).catch(() => "?")));
}
check("no page errors" + (errors.length ? ": " + errors.join("; ") : ""), errors.length === 0);
await browser.close();
web.close();
relay.close();
console.log(ok ? "BUILT-IN NETWORK: all good" : "BUILT-IN NETWORK: something failed");
process.exit(ok ? 0 : 1);
