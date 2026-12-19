// Tests voice calls and screen sharing between two browsers, through the
// Aero test server (worker/test/devserver.mjs, which must be running):
//   node tests/browser/calls.mjs http://localhost:8787
// It makes two friends, opens tests/browser/calltest.html twice (a stand-in
// for the game's Java side) with Chrome's fake microphone and screen, calls,
// answers, and checks that both sides connect, hear each other, and that the
// shared screen shows up on the other side. The test server hands out no
// TURN relay, so here the browsers connect directly (only allowed on
// localhost; real calls always go through the relay).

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
	"/calltest.html": [path.join(here, "calltest.html"), "text/html"],
	"/calls.js": [path.join(root, "desktopRuntime/resources/assets/minecraft/aeroclient/calls.js"), "text/javascript"],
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
await new Promise(r => web.listen(8093, r));

async function call(method, p, body, token) {
	const r = await fetch(server + p, {
		method, headers: { "Content-Type": "application/json", ...(token ? { Authorization: "Bearer " + token } : {}) },
		body: body ? JSON.stringify(body) : undefined
	});
	return { status: r.status, data: await r.json() };
}

const tag = Date.now().toString(36).slice(-5);
const a = await call("POST", "/api/signup", { username: "CallA" + tag, password: "password call a" });
const b = await call("POST", "/api/signup", { username: "CallB" + tag, password: "password call b" });
if (a.status !== 200 || b.status !== 200) {
	console.log("CALLS: couldn't make test accounts", a.data, b.data);
	process.exit(1);
}
await call("POST", "/api/friends/request", { name: b.data.username }, a.data.token);
await call("POST", "/api/friends/accept", { name: a.data.username }, b.data.token);

const browser = await pw.chromium.launch({
	channel: process.env.CI ? "chrome" : undefined,
	executablePath: process.env.CI ? undefined : "/usr/bin/google-chrome",
	args: ["--use-fake-device-for-media-stream", "--use-fake-ui-for-media-stream",
		"--auto-select-desktop-capture-source=Entire screen", "--autoplay-policy=no-user-gesture-required"],
});
const ctx = await browser.newContext({ permissions: ["microphone", "camera"] });
const errors = [];
const page = async (me, peer) => {
	const p = await ctx.newPage();
	p.on("pageerror", e => errors.push(e.message));
	await p.goto("http://localhost:8093/calltest.html?server=" + encodeURIComponent(server) + "&token=" + me.token
		+ "&peer=" + peer);
	await p.waitForFunction(() => events.includes("live"), null, { timeout: 10000 });
	return p;
};
const A = await page(a.data, b.data.username);
const B = await page(b.data, a.data.username);
let ok = true;
const check = (what, cond) => {
	console.log((cond ? "  ok   " : "  FAIL ") + what);
	ok = ok && cond;
};
try {
	await A.click("#call");
	await B.waitForFunction(() => events.includes("got call"), null, { timeout: 10000 });
	check("the friend's game rings", true);
	await B.click("#answer");
	await A.waitForFunction(() => AeroCalls.state() === "connected", null, { timeout: 20000 });
	await B.waitForFunction(() => AeroCalls.state() === "connected", null, { timeout: 20000 });
	check("both sides connect", true);
	await B.waitForFunction(() => AeroCalls.watching(), null, { timeout: 15000 });
	check("the shared screen shows up on the other side", await B.evaluate(() => !!document.querySelector("video")));
	// the microphones join a moment later (each side's own renegotiation)
	await A.waitForFunction(() => !!document.querySelector("audio"), null, { timeout: 10000 }).catch(() => {});
	await B.waitForFunction(() => !!document.querySelector("audio"), null, { timeout: 10000 }).catch(() => {});
	check("sound plays on both sides", await A.evaluate(() => !!document.querySelector("audio"))
		&& await B.evaluate(() => !!document.querySelector("audio")));
	await A.evaluate(() => AeroCalls.share(false));
	await B.waitForFunction(() => !AeroCalls.watching(), null, { timeout: 10000 });
	check("stopping the share hides it", true);
	await A.evaluate(() => hangUp());
	await B.waitForFunction(() => events.includes("got call-end"), null, { timeout: 10000 });
	check("hanging up ends it on both sides", await B.evaluate(() => AeroCalls.state()) === "ended");
	// a stranger can't call
	const c = await call("POST", "/api/signup", { username: "CallC" + tag, password: "password call c" });
	const C = await page(c.data, a.data.username);
	await C.click("#call");
	await C.waitForFunction(() => events.includes("got call-failed"), null, { timeout: 10000 });
	check("someone who isn't a friend can't call", true);
} catch (e) {
	check("calls work (" + e.message.split("\n")[0] + ")", false);
}
check("no page errors" + (errors.length ? ": " + errors.join("; ") : ""), errors.length === 0);
await browser.close();
web.close();
console.log(ok ? "CALLS: all good" : "CALLS: something failed");
process.exit(ok ? 0 : 1);
