// The built-in network (no Aero server) in real Chrome pages: make accounts,
// add a friend, message them, then a direct voice call with screen sharing and
// the Friends Party's voice chat, all signalled through a local test relay.
//
//   node tests/browser/netcalls.mjs
//
// Uses tests/browser/nettest.html (a stand-in for the game's Java code) and
// tests/net/minirelay.mjs (a tiny relay, so no internet is needed). Calls,
// screen sharing and party voice go through the built-in network, like in the
// game. REAL_RELAY=1: through the real public relays (needs internet).
// CALL_MODE=direct: WebRTC straight between the pages instead (test only), and
// Host World's connection (which needs WebRTC) is tested too.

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
	"/world.js": [path.join(assets, "world.js"), "text/javascript"],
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
const DIRECT = process.env.CALL_MODE === "direct";
console.log(DIRECT ? "Calls straight between the pages (test only), and Host World's connection:"
	: REAL ? "Calls through the built-in network, on the real public relays (your IP hidden):"
		: "Calls through the built-in network (a local test relay):");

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
	await p.goto("http://localhost:8095/nettest.html?x=1" + (REAL ? "" : "&relay=" + encodeURIComponent(relay.url)) + (DIRECT ? "&direct=1" : ""));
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
	const via = await A.evaluate(() => AeroCalls.via());
	check("the call connects (" + (via === "net" ? "through the built-in network" : "straight, test only") + ")",
		via === (DIRECT ? "rtc" : "net"));
	await B.waitForFunction(() => AeroCalls.watching(), null, { timeout: 20000 });
	if (DIRECT) {
		check("the shared screen shows up", await B.evaluate(() => !!document.querySelector("video")));
	} else {
		// as video where the browser can (VP8, several pictures a second), else a picture every couple of seconds
		const hasVideo = await B.evaluate(() => typeof VideoEncoder === "function");
		if (hasVideo) {
			const t0 = Date.now();
			await B.waitForFunction(() => AeroCalls.framesShown() >= 16, null, { timeout: 20000, polling: 200 }).catch(() => {});
			const n = await B.evaluate(() => AeroCalls.framesShown()), secs = (Date.now() - t0) / 1000;
			check("the shared screen shows up as video (" + n + " pictures in " + secs.toFixed(1) + " s)", n >= 16);
		} else {
			check("the shared screen shows up (as pictures)", await B.evaluate(() => !!(document.querySelector("img") && document.querySelector("img").src)));
		}
	}
	if (DIRECT) {
		await A.waitForFunction(() => !!document.querySelector("audio"), null, { timeout: 10000 }).catch(() => {});
		await B.waitForFunction(() => !!document.querySelector("audio"), null, { timeout: 10000 }).catch(() => {});
		check("sound plays on both sides", await A.evaluate(() => !!document.querySelector("audio"))
			&& await B.evaluate(() => !!document.querySelector("audio")));
	} else {
		// Chrome's test microphone beeps: each side should hear the other. (Each page to the front first, and a
		// plain timer: Chrome pauses screen refreshes in a page that's in the background.)
		await A.bringToFront();
		const hearA = await A.waitForFunction(() => AeroCalls.hearing(), null, { timeout: 15000, polling: 100 }).then(() => true, () => false);
		await B.bringToFront();
		const hearB = await B.waitForFunction(() => AeroCalls.hearing(), null, { timeout: 15000, polling: 100 }).then(() => true, () => false);
		const dA = await A.evaluate(() => AeroNet.debug()), dB = await B.evaluate(() => AeroNet.debug());
		check("each side hears the other (A hears B: " + hearA + ", " + dA.voiceIn + " packets in; B hears A: " + hearB + ", "
			+ dB.voiceIn + " in)", hearA && hearB);
		const cid = await A.evaluate(() => callId);
		check("the relay only saw locked sound (not even the call's id)", !!cid && !JSON.stringify(relay.events).includes(cid));
	}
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
	await B.bringToFront();
	await B.waitForFunction(n => AeroParty.hears(n), nameA, { timeout: 30000, polling: 100 }).then(() => check("B hears A talking", true), () => check("B hears A talking", false));

	// Host World: A hosts, B joins, and game packets (up to the 65280-byte pieces the game sends) go both ways
	{
	await A.evaluate(n => { send({ type: "world-invite", to: n, id: "world-test1", world: "Castle" }); }, nameB);
	await B.waitForFunction(() => worldInvites.length > 0, null, { timeout: 10000 });
	const winv = await B.evaluate(() => worldInvites[0]);
	check("the friend gets the world invite", winv.from === nameA && winv.world === "Castle");
	await A.evaluate(() => worldIce());
	await B.evaluate(([h, id]) => worldIce().then(() => AeroWorld.join(h, id)), [nameA, "world-test1"]);
	await A.waitForFunction(n => worldEvents.includes("open:" + n), nameB, { timeout: 25000 });
	await B.waitForFunction(n => worldEvents.includes("open:" + n), nameA, { timeout: 25000 });
	const wvia = await A.evaluate(n => AeroWorld.via(n), nameB);
	check("the world connection opens (" + (wvia === "net" ? "through the built-in network" : "straight, test only") + ")",
		wvia === (DIRECT ? "rtc" : "net"));
	await A.evaluate(n => { [10, 60000, 65280].forEach((len, i) => AeroWorld.send(n, packet(len, i, 100 + i))); }, nameB);
	await B.evaluate(n => { AeroWorld.send(n, packet(1234, 7, 77)); }, nameA);
	await B.waitForFunction(() => worldGot.length >= 3, null, { timeout: 15000 });
	await A.waitForFunction(() => worldGot.length >= 1, null, { timeout: 15000 });
	const gotB = await B.evaluate(() => worldGot), gotA = await A.evaluate(() => worldGot);
	check("game packets arrive whole and in order (10, 60000, 65280 bytes)",
		JSON.stringify(gotB.map(g => [g.len, g.first, g.last])) === JSON.stringify([[10, 0, 100], [60000, 1, 101], [65280, 2, 102]]));
	check("and back from the friend", gotA.length === 1 && gotA[0].len === 1234 && gotA[0].last === 77);
	if (!DIRECT) {
		// a world loading: 300 packets (about 2.5 MB), with 15% of the pieces lost on the way on purpose
		await A.evaluate(() => { window.AERO_WORLD_DROP = 0.15; });
		await B.evaluate(() => { window.AERO_WORLD_DROP = 0.15; worldGot.length = 0; });
		const tw = Date.now();
		const total = await A.evaluate(n => {
			let bytes = 0;
			for (let i = 0; i < 300; i++) {
				const len = i % 10 === 0 ? 65280 : 200 + ((i * 977) % 9000);
				bytes += len;
				AeroWorld.send(n, packet(len, i & 127, (i * 7) & 127));
			}
			return bytes;
		}, nameB);
		await B.waitForFunction(() => worldGot.length >= 300, null, { timeout: 120000, polling: 200 }).catch(() => {});
		const secs = (Date.now() - tw) / 1000;
		const bulk = await B.evaluate(() => worldGot.map(g => [g.first, g.last]));
		let inOrder = bulk.length === 300;
		for (let i = 0; inOrder && i < 300; i++) inOrder = bulk[i][0] === (i & 127) && bulk[i][1] === ((i * 7) & 127);
		const st = await A.evaluate(n => AeroWorld.stats(n), nameB);
		check("a world's worth of packets (" + (total / 1048576).toFixed(1) + " MB) arrives whole and in order with 15% lost on the way ("
			+ secs.toFixed(1) + " s, " + st + ")", inOrder);
		await A.evaluate(() => { window.AERO_WORLD_DROP = 0; });
		await B.evaluate(() => { window.AERO_WORLD_DROP = 0; });
		// a friend whose computer is so busy it reads everything 3 seconds late: it should wait, not resend a storm
		const before = JSON.parse(await A.evaluate(n => AeroWorld.stats(n), nameB));
		await B.evaluate(() => { window.AERO_WORLD_LAG = 3000; worldGot.length = 0; });
		const tl = Date.now();
		await A.evaluate(n => { for (let i = 0; i < 120; i++) AeroWorld.send(n, packet(i % 6 === 0 ? 60000 : 3000, i & 127, (i * 3) & 127)); }, nameB);
		await B.waitForFunction(() => worldGot.length >= 120, null, { timeout: 120000, polling: 200 }).catch(() => {});
		const lagged = await B.evaluate(() => worldGot.map(g => [g.first, g.last]));
		let lagOrder = lagged.length === 120;
		for (let i = 0; lagOrder && i < 120; i++) lagOrder = lagged[i][0] === (i & 127) && lagged[i][1] === ((i * 3) & 127);
		const after = JSON.parse(await A.evaluate(n => AeroWorld.stats(n), nameB));
		const sentL = after.sent - before.sent, resentL = after.resent - before.resent;
		check("a friend 3 s behind still gets it all, in order, without a storm of resends (" + ((Date.now() - tl) / 1000).toFixed(1)
			+ " s, " + sentL + " pieces, " + resentL + " again, round trip " + after.rtt + " ms)", lagOrder && resentL <= sentL);
		await B.evaluate(() => { window.AERO_WORLD_LAG = 0; });
	}
	await A.evaluate(n => AeroWorld.close(n), nameB);
	await B.waitForFunction(n => worldEvents.includes("closed:" + n), nameA, { timeout: 15000 });
	check("stopping hosting closes the friend's connection", true);
	}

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
