// Checks the free public relays the built-in network uses: can we connect,
// do they take our kind of (locked) message, and give it back?
//
//   node tests/net/publiccheck.mjs
//
// Sends one tiny scrambled test message to each. Prints a table (and adds it
// to the GitHub job summary). Exits 1 only if NONE of them work.

import fs from "node:fs";
import vm from "node:vm";
import path from "node:path";
import { fileURLToPath } from "node:url";

const here = path.dirname(fileURLToPath(import.meta.url));
const code = fs.readFileSync(path.join(here, "../../desktopRuntime/resources/assets/minecraft/aeroclient/aeronet.js"), "utf8");
const ctx = { crypto: globalThis.crypto, TextEncoder, TextDecoder, btoa, atob, URL, console, setTimeout, clearTimeout,
	setInterval, clearInterval, WebSocket: globalThis.WebSocket };
ctx.globalThis = ctx;
vm.createContext(ctx);
vm.runInContext(code, ctx);
const N = ctx.AeroNetParts;
const relays = process.env.RELAYS ? process.env.RELAYS.split(",") : Array.from(N.DEFAULT_RELAYS);

function check(url) {
	return new Promise(async resolve => {
		const out = { url, connect: "no", store: "-", live: "-", ms: 0 };
		const tag = N.hex(N.rand(32));
		const stored = await N.makeEvent(N.newSecret(), 4444, [["z", tag]], N.b64(N.rand(48)));
		const live = await N.makeEvent(N.newSecret(), 24444, [["z", tag]], N.b64(N.rand(48)));
		const t0 = Date.now();
		let ws;
		const done = () => { try { ws.close(); } catch (e) {} resolve(out); };
		const timer = setTimeout(done, 15000);
		try { ws = new WebSocket(url); } catch (e) { clearTimeout(timer); resolve(out); return; }
		let step = 0;
		ws.onopen = () => {
			out.connect = "yes";
			out.ms = Date.now() - t0;
			ws.send(JSON.stringify(["REQ", "live", { kinds: [24444], "#z": [tag] }]));
			setTimeout(() => {
				ws.send(JSON.stringify(["EVENT", stored]));
				ws.send(JSON.stringify(["EVENT", live]));
			}, 300);
		};
		ws.onmessage = m => {
			let msg;
			try { msg = JSON.parse(m.data); } catch (e) { return; }
			if (msg[0] === "OK" && msg[1] === stored.id) {
				out.store = msg[2] ? "yes" : "no (" + String(msg[3]).slice(0, 40) + ")";
				if (msg[2]) ws.send(JSON.stringify(["REQ", "back", { kinds: [4444], "#z": [tag] }]));
				else if (++step >= 2) { clearTimeout(timer); done(); }
			} else if (msg[0] === "EVENT" && msg[1] === "back" && msg[2] && msg[2].id === stored.id) {
				out.store = "yes, and gives it back";
				if (++step >= 2) { clearTimeout(timer); done(); }
			} else if (msg[0] === "EVENT" && msg[1] === "live" && msg[2] && msg[2].id === live.id) {
				out.live = "yes";
				if (++step >= 2) { clearTimeout(timer); done(); }
			} else if (msg[0] === "OK" && msg[1] === live.id && !msg[2]) {
				out.live = "no (" + String(msg[3]).slice(0, 40) + ")";
			}
		};
		ws.onerror = () => {};
	});
}

const results = await Promise.all(relays.map(check));
const lines = ["| Relay | Connects | Messages (kept) | Live (calls, online) |", "|---|---|---|---|"];
for (const r of results) lines.push(`| ${r.url} | ${r.connect}${r.ms ? " (" + r.ms + " ms)" : ""} | ${r.store} | ${r.live} |`);
const working = results.filter(r => r.connect === "yes" && r.store.startsWith("yes") && r.live === "yes").length;
lines.push("", `**${working} of ${results.length} relays fully work** (the built-in network needs at least 1).`);
console.log(lines.join("\n"));
if (process.env.GITHUB_STEP_SUMMARY) {
	fs.appendFileSync(process.env.GITHUB_STEP_SUMMARY, "### Built-in network: public relays\n\n" + lines.join("\n") + "\n");
}
process.exit(working > 0 ? 0 : 1);
