// Test: a hidden game tab kept awake for Host World keeps running.
//
// Browsers run a hidden tab's timers once a second (once a minute after 5 minutes), which froze Host World for
// friends when the host or a friend switched tabs. The game's keep-awake helper (AeroExtras.setKeepAwake) moves a
// hidden tab's timers to a small worker while Host World is on. Playwright keeps every tab "visible", so this test
// drives plain Chrome through its DevTools port, where a tab behind another one really is hidden.
//
//   node tests/browser/hiddentab.mjs http://localhost:8081/play.html
import { spawn, execFileSync } from "child_process";

const URL_ = process.argv[2] || "http://localhost:8081/play.html";
const PORT = 9333;
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
let failed = 0;
const check = (what, ok, extra) => { console.log((ok ? "  ok   " : "  FAIL ") + what + (extra ? " (" + extra + ")" : "")); if (!ok) failed++; };

const chromePath = ["/usr/bin/google-chrome", "/usr/bin/google-chrome-stable", "/usr/bin/chromium"].find((p) => { try { execFileSync("test", ["-x", p]); return true; } catch (e) { return false; } });
const chrome = spawn(chromePath, ["--remote-debugging-port=" + PORT, "--user-data-dir=/tmp/aero-hiddentab-" + Date.now(), "--no-first-run",
	"--no-default-browser-check", "--window-size=1182,661", "--autoplay-policy=no-user-gesture-required", "--use-angle=swiftshader",
	"--enable-unsafe-swiftshader", "--ignore-gpu-blocklist", "--force-device-scale-factor=0.5", URL_], { stdio: "ignore", detached: true });
const stop = () => { try { process.kill(-chrome.pid, "SIGKILL"); } catch (e) {} };

async function pages() {
	return (await (await fetch(`http://127.0.0.1:${PORT}/json/list`)).json()).filter((t) => t.type === "page");
}
async function connect(target) {
	const ws = new WebSocket(target.webSocketDebuggerUrl);
	await new Promise((r, j) => { ws.onopen = r; ws.onerror = j; });
	let id = 0; const wait = new Map(); const logs = [];
	ws.onmessage = (m) => {
		const d = JSON.parse(m.data);
		if (d.id && wait.has(d.id)) { wait.get(d.id)(d); wait.delete(d.id); }
		else if (d.method === "Runtime.consoleAPICalled") logs.push(d.params.args.map((a) => (a.value !== undefined ? String(a.value) : a.description || "")).join(" "));
	};
	const send = (method, params = {}) => new Promise((r) => { const i = ++id; wait.set(i, r); ws.send(JSON.stringify({ id: i, method, params })); });
	await send("Runtime.enable");
	return {
		logs,
		eval: async (expr) => { const d = await send("Runtime.evaluate", { expression: expr, returnByValue: true }); return d.result && d.result.result ? d.result.result.value : undefined; },
		key: async (key, code, vk) => { for (const type of ["keyDown", "keyUp"]) { await send("Input.dispatchKeyEvent", { type, key, code, windowsVirtualKeyCode: vk, nativeVirtualKeyCode: vk }); await sleep(50); } },
		click: async (x, y) => { for (const type of ["mouseMoved", "mousePressed", "mouseReleased"]) { await send("Input.dispatchMouseEvent", { type, x, y, button: type === "mouseMoved" ? "none" : "left", clickCount: 1 }); await sleep(60); } },
	};
}

try {
	let game = null;
	for (let i = 0; i < 30 && !game; i++) { await sleep(1000); try { game = (await pages()).find((t) => t.url.indexOf(new URL(URL_).pathname) >= 0); } catch (e) {} }
	check("plain Chrome opened the game", !!game);
	if (!game) throw new Error("no game tab");
	const g = await connect(game);
	let ready = false;
	for (let i = 0; i < 60 && !ready; i++) { // ("press any key to enable sound" first)
		await sleep(3000);
		if (i % 5 === 4) { await g.click(500, 300); await g.key(" ", "Space", 32); }
		ready = g.logs.some((l) => /Aero Client [\d.]+ loaded/.test(l));
	}
	check("the game started", ready);
	await sleep(5000);
	check("the keep-awake helper is installed (off until Host World turns it on)", await g.eval("!!window.__aeroAwakeShim"));
	// a 50 ms timer of the page's own, counted while the tab is hidden
	await g.eval("window.__testTicks = 0; (function t() { window.__testTicks++; setTimeout(t, 50); })();");
	const hiddenRun = async (awake) => {
		await g.eval("window.__aeroKeepAwake = " + awake);
		const other = (await (await fetch(`http://127.0.0.1:${PORT}/json/new?about:blank`, { method: "PUT" })).json()).id;
		await sleep(15000); // (Chrome slows a hidden tab's timers after about 10 seconds)
		const vis = await g.eval("document.visibilityState");
		const t0 = await g.eval("window.__testTicks");
		await sleep(10000);
		const t1 = await g.eval("window.__testTicks");
		await fetch(`http://127.0.0.1:${PORT}/json/activate/${game.id}`);
		await fetch(`http://127.0.0.1:${PORT}/json/close/${other}`);
		await sleep(1500);
		await g.eval("window.__aeroKeepAwake = false");
		return { vis, perSecond: (t1 - t0) / 10 };
	};
	const off = await hiddenRun(false);
	console.log("  hidden, keep-awake off: " + JSON.stringify(off));
	check("a tab behind another one is hidden", off.vis === "hidden");
	const on = await hiddenRun(true);
	console.log("  hidden, keep-awake on: " + JSON.stringify(on));
	// (off, a hidden tab's timers depend on the browser and on whether the page plays sound: some builds of Chrome
	// don't slow them at all, real Chrome does after about 10 seconds, and much more after 5 minutes. On, they run on
	// the worker, at most about 5 a second for game frames, which also keeps a hidden game light.)
	check("hidden with keep-awake on, the page's timers keep running (about 5 a second)", on.vis === "hidden" && on.perSecond >= 3,
		on.perSecond + " a second, " + off.perSecond + " with it off");
	check("visible again, the game still answers", (await g.eval("document.visibilityState")) === "visible" && (await g.eval("1 + 1")) === 2);
} catch (e) {
	check("the test ran to the end", false, e.message);
}
stop();
console.log(failed ? "\nFAILED: " + failed : "\nAll hidden-tab checks passed");
process.exit(failed ? 1 : 0);
