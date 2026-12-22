// Tests for the built-in network (aeronet.js) with three pretend players on a
// local test relay: accounts, friends, chats, groups, pictures, "online",
// calls ringing and the Friends Party. Also checks the relay only ever sees
// scrambled data.
//
//   node --test tests/net/

import test from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs";
import vm from "node:vm";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { startRelay } from "./minirelay.mjs";

const here = path.dirname(fileURLToPath(import.meta.url));
const CODE = fs.readFileSync(path.join(here, "../../desktopRuntime/resources/assets/minecraft/aeroclient/aeronet.js"), "utf8");
const sleep = ms => new Promise(r => setTimeout(r, ms));

/** A separate "browser tab" with its own storage. */
function player(relayUrl) {
	const store = new Map();
	const ctx = {
		crypto: globalThis.crypto, TextEncoder, TextDecoder, btoa, atob, URL, console: { log() {} },
		setTimeout, clearTimeout, setInterval, clearInterval, WebSocket: globalThis.WebSocket,
		localStorage: { getItem: k => store.has(k) ? store.get(k) : null, setItem: (k, v) => store.set(k, String(v)),
			removeItem: k => store.delete(k) },
		AERO_RELAYS: [relayUrl],
	};
	ctx.globalThis = ctx;
	vm.createContext(ctx);
	vm.runInContext(CODE, ctx);
	const net = ctx.AeroNet;
	const p = {
		net, store, token: "",
		call: async (url, body) => {
			const r = await net.call(body ? "POST" : "GET", url, body ? JSON.stringify(body) : "", p.token);
			return { status: r.status, data: JSON.parse(JSON.stringify(r.data)) };
		},
		live: null, events: [],
		openLive() {
			p.live = net.liveOpen(p.token);
		},
		pump() {
			let s;
			while (p.live && (s = net.liveNext(p.live)) !== null) p.events.push(JSON.parse(s));
		},
		async waitFor(pred, ms = 6000) {
			const end = Date.now() + ms;
			while (Date.now() < end) {
				p.pump();
				const i = p.events.findIndex(pred);
				if (i >= 0) return p.events.splice(i, 1)[0];
				await sleep(40);
			}
			throw new Error("timed out waiting; got " + JSON.stringify(p.events.map(e => e.type)));
		},
		send: obj => net.liveSend(p.live, JSON.stringify(obj)),
		close() { net.reset(); },
	};
	return p;
}

async function until(fn, ms = 6000) {
	const end = Date.now() + ms;
	for (;;) {
		const v = await fn();
		if (v) return v;
		if (Date.now() > end) throw new Error("timed out");
		await sleep(60);
	}
}

let relay, ali, sam, zoe;
const PW = "correct horse 42";

test.before(async () => {
	relay = await startRelay(7461);
	ali = player(relay.url);
	sam = player(relay.url);
	zoe = player(relay.url);
});
test.after(() => {
	for (const p of [ali, sam, zoe]) p.close();
	relay.close();
	setTimeout(() => process.exit(0), 200); // the relay's sockets
});

test("sign up, log in, wrong password, names", async () => {
	let r = await ali.call("/api/signup", { username: "Ali", password: "short" });
	assert.equal(r.status, 400);
	r = await ali.call("/api/signup", { username: "Ali", password: PW });
	assert.equal(r.status, 200, JSON.stringify(r.data));
	assert.match(r.data.token, /^net1\.Ali\./);
	assert.match(r.data.recoveryCode, /^[A-Z2-9]{4}-[A-Z2-9]{4}-[A-Z2-9]{4}$/);
	assert.match(r.data.code, /^Ali#[A-Z2-9]{6}$/);
	ali.recovery = r.data.recoveryCode;
	// the same name can't be taken twice (any case)
	r = await sam.call("/api/signup", { username: "ALI", password: PW });
	assert.equal(r.status, 409);
	// logging in on another "computer"
	const other = player(relay.url);
	r = await other.call("/api/login", { username: "ali", password: PW });
	assert.equal(r.status, 200, JSON.stringify(r.data));
	assert.equal(r.data.username, "Ali");
	ali.token = r.data.token;
	r = await other.call("/api/login", { username: "Ali", password: "wrong password!" });
	assert.equal(r.status, 401);
	other.close();
	for (const [p, n] of [[sam, "Sam"], [zoe, "Zoe"]]) {
		r = await p.call("/api/signup", { username: n, password: PW });
		assert.equal(r.status, 200);
		p.token = r.data.token;
	}
	r = await ali.call("/api/me");
	assert.equal(r.data.username, "Ali");
});

test("the relay never sees passwords, names in chats, or what's said", async () => {
	const all = JSON.stringify(relay.events);
	assert.ok(!all.includes(PW));
	assert.ok(!all.includes(ali.recovery));
	// only the public profile says "Ali": the box and state are locked
	const boxes = relay.events.filter(e => e.tags.some(t => t[0] === "d" && t[1] === "aeroclient/box"));
	assert.ok(boxes.length >= 2);
	for (const b of boxes) assert.throws(() => JSON.parse(b.content)); // just scrambled bytes
});

test("friend requests: send, get, accept, both see each other", async () => {
	for (const p of [ali, sam, zoe]) p.openLive();
	await sleep(300);
	let r = await ali.call("/api/friends/request", { name: "sam" });
	assert.equal(r.status, 200, JSON.stringify(r.data));
	assert.deepEqual([r.data.name, r.data.friends], ["Sam", false], "the game says who it went to");
	r = await ali.call("/api/friends/request", { name: "Nobody_here" });
	assert.equal(r.status, 404);
	r = await ali.call("/api/friends/request", { name: "Ali" });
	assert.equal(r.status, 400);
	const req = await sam.waitFor(e => e.type === "friend-request");
	assert.equal(req.name, "Ali");
	r = await sam.call("/api/social");
	assert.deepEqual(r.data.incoming.map(x => x.name), ["Ali"]);
	r = await sam.call("/api/friends/accept", { name: "Ali" });
	assert.equal(r.status, 200);
	const acc = await ali.waitFor(e => e.type === "friend-accepted");
	assert.equal(acc.name, "Sam");
	r = await ali.call("/api/social");
	assert.deepEqual(r.data.friends.map(f => f.name), ["Sam"]);
	assert.equal(r.data.outgoing.length, 0);
	// Zoe adds both, with a friend code for Sam
	const samCode = (await sam.call("/api/me")).data.code;
	r = await zoe.call("/api/friends/request", { name: samCode });
	assert.equal(r.status, 200, JSON.stringify(r.data));
	r = await zoe.call("/api/friends/request", { name: "Ali" });
	assert.equal(r.status, 200);
	await sam.waitFor(e => e.type === "friend-request" && e.name === "Zoe");
	await ali.waitFor(e => e.type === "friend-request" && e.name === "Zoe");
	await sam.call("/api/friends/accept", { name: "Zoe" });
	await ali.call("/api/friends/accept", { name: "Zoe" });
	await zoe.waitFor(e => e.type === "friend-accepted" && e.name === "Sam");
	await zoe.waitFor(e => e.type === "friend-accepted" && e.name === "Ali");
});

test("friends see each other online, with status and skin", async () => {
	await until(async () => (await ali.call("/api/social")).data.friends.find(f => f.name === "Sam" && f.online));
	let r = await sam.call("/api/status", { status: "building a castle", skin: 5 });
	assert.equal(r.status, 200);
	const e = await ali.waitFor(x => x.type === "presence" && x.name === "Sam" && x.status === "building a castle");
	assert.equal(e.skin, 5);
	r = await ali.call("/api/social");
	assert.equal(r.data.skins.Sam, 5);
});

test("direct messages arrive straight away and count as unread", async () => {
	const t0 = Date.now();
	let r = await ali.call("/api/messages/send", { with: "Sam", text: "hi sam 👋" });
	assert.equal(r.status, 200, JSON.stringify(r.data));
	const m = await sam.waitFor(e => e.type === "message");
	const took = Date.now() - t0;
	assert.equal(m.chat, "dm:ali");
	assert.equal(m.from, "Ali");
	assert.equal(m.text, "hi sam 👋");
	assert.ok(took < 3000, "took " + took + " ms");
	r = await sam.call("/api/social");
	const ali_ = r.data.friends.find(f => f.name === "Ali");
	assert.equal(ali_.unread, 1);
	assert.equal(ali_.preview.text, "hi sam 👋");
	r = await sam.call("/api/messages?with=Ali");
	assert.equal(r.data.messages.length, 1);
	assert.equal(r.data.messages[0].from, "Ali");
	r = await sam.call("/api/social");
	assert.equal(r.data.friends.find(f => f.name === "Ali").unread, 0);
	// not friends: can't message
	r = await ali.call("/api/messages/send", { with: "Nobody", text: "x" });
	assert.equal(r.status, 400);
	// the relay can't read it
	assert.ok(!JSON.stringify(relay.events).includes("hi sam"));
	console.log("  message took " + took + " ms");
});

test("group chats: make, talk, add, rename, leave", async () => {
	let r = await ali.call("/api/groups/create", { name: "Builders", members: ["Sam"] });
	assert.equal(r.status, 200, JSON.stringify(r.data));
	const id = r.data.id;
	await until(async () => (await sam.call("/api/social")).data.groups.find(g => g.id === id));
	r = await sam.call("/api/messages/send", { group: id, text: "group hello" });
	assert.equal(r.status, 200);
	const m = await ali.waitFor(e => e.type === "message" && e.chat === "g:" + id);
	assert.equal(m.from, "Sam");
	r = await ali.call("/api/groups/add", { id, name: "Zoe" });
	assert.equal(r.status, 200, JSON.stringify(r.data));
	await until(async () => (await zoe.call("/api/social")).data.groups.find(g => g.id === id && g.members.length === 3));
	r = await ali.call("/api/groups/rename", { id, name: "Castle crew" });
	assert.equal(r.status, 200);
	await until(async () => (await zoe.call("/api/social")).data.groups.find(g => g.id === id && g.name === "Castle crew"));
	await until(async () => (await zoe.call("/api/messages?group=" + id)).data.messages
		.some(x => x.from === "" && /renamed the group/.test(x.text)));
	r = await sam.call("/api/groups/leave", { id });
	assert.equal(r.status, 200);
	await until(async () => (await ali.call("/api/social")).data.groups.find(g => g.id === id && g.members.length === 2));
	r = await sam.call("/api/social");
	assert.ok(!r.data.groups.find(g => g.id === id));
});

test("pictures go in locked pieces and come back the same", async () => {
	const bytes = new Uint8Array(60000);
	for (let i = 0; i < bytes.length; i++) bytes[i] = (i * 7) & 255;
	const data = Buffer.from(bytes).toString("base64");
	let r = await ali.call("/api/media/upload", { kind: "image", mime: "image/png", data, w: 64, h: 32, dur: 0 });
	assert.equal(r.status, 200, JSON.stringify(r.data));
	const id = r.data.id;
	r = await ali.call("/api/messages/send", { with: "Sam", text: "", media: id });
	assert.equal(r.status, 200);
	const m = await sam.waitFor(e => e.type === "message" && e.media);
	assert.equal(m.media.id, id);
	assert.equal(m.media.w, 64);
	r = await sam.call("/api/media?id=" + id);
	assert.equal(r.status, 200, JSON.stringify(r.data));
	assert.equal(r.data.data, data);
	assert.equal(r.data.mime, "image/png");
	r = await zoe.call("/api/media?id=" + id);
	assert.equal(r.status, 404); // Zoe wasn't sent it: she has no key
});

test("calls ring the friend (only friends who are online)", async () => {
	ali.send({ type: "call", to: "Sam", id: "c1", kind: "voice" });
	const ring = await sam.waitFor(e => e.type === "call");
	assert.deepEqual([ring.from, ring.id, ring.kind], ["Ali", "c1", "voice"]);
	sam.send({ type: "call-answer", to: "Ali", id: "c1", accept: true, kind: "voice" });
	const ans = await ali.waitFor(e => e.type === "call-answer");
	assert.equal(ans.accept, true);
	ali.send({ type: "rtc", to: "Sam", id: "c1", data: { sdp: "v=0 test" } });
	const rtc = await sam.waitFor(e => e.type === "rtc");
	assert.equal(rtc.data.sdp, "v=0 test");
	sam.send({ type: "call-end", to: "Ali", id: "c1" });
	await ali.waitFor(e => e.type === "call-end");
	ali.send({ type: "call", to: "Stranger", id: "c2", kind: "voice" });
	const f = await ali.waitFor(e => e.type === "call-failed");
	assert.equal(f.id, "c2");
	// voice and screens only ever go through the relay, so friends never see your IP
	const t = await ali.call("/api/turn");
	assert.equal(t.data.policy, "relay");
	const srv = t.data.iceServers[0];
	assert.ok(srv.urls.some(u => u.startsWith("turn:staticauth.openrelay.metered.ca")));
	assert.match(srv.username, /^\d+:aero[0-9a-f]+$/);
	assert.ok(Number(srv.username.split(":")[0]) > Date.now() / 1000, "the relay login hasn't run out");
	const crypto = await import("node:crypto");
	assert.equal(srv.credential, crypto.createHmac("sha1", "openrelayprojectsecret").update(srv.username).digest("base64"));
	assert.ok(!JSON.stringify(relay.events).includes("v=0 test"));
});

test("the Friends Party: invite, join, chat, play, voice, leave", async () => {
	let r = await ali.call("/api/party/invite", { name: "Sam" });
	assert.equal(r.status, 200, JSON.stringify(r.data));
	assert.equal(r.data.party.leader, "Ali");
	const inv = await sam.waitFor(e => e.type === "party-invite");
	assert.equal(inv.from, "Ali");
	r = await sam.call("/api/party");
	assert.equal(r.data.invites.length, 1);
	r = await sam.call("/api/party/accept", { party: inv.party });
	assert.equal(r.status, 200, JSON.stringify(r.data));
	assert.deepEqual(r.data.party.members.map(m => m.name).sort(), ["Ali", "Sam"]);
	await ali.waitFor(e => e.type === "party" && e.party && e.party.members.length === 2);
	// Zoe gets invited by Sam, then says no
	r = await sam.call("/api/party/invite", { name: "Zoe" });
	assert.equal(r.status, 200);
	const zinv = await zoe.waitFor(e => e.type === "party-invite");
	await zoe.call("/api/party/decline", { party: zinv.party });
	await sam.waitFor(e => e.type === "party-declined" && e.name === "Zoe");
	// chat
	await sam.call("/api/party/chat", { text: "ready?" });
	const c = await ali.waitFor(e => e.type === "party-chat");
	assert.deepEqual([c.from, c.text], ["Sam", "ready?"]);
	// only the leader picks where to play
	r = await sam.call("/api/party/play", { address: "play.example.net", name: "Example" });
	assert.equal(r.status, 403);
	await ali.call("/api/party/play", { address: "play.example.net", name: "Example" });
	const pl = await sam.waitFor(e => e.type === "party-play");
	assert.equal(pl.address, "play.example.net");
	// voice
	await sam.call("/api/party/voice", { voice: true, muted: false });
	await ali.waitFor(e => e.type === "party" && e.party.members.some(m => m.name === "Sam" && m.voice));
	sam.send({ type: "party-rtc", to: "Ali", data: { candidate: "x" } });
	const prtc = await ali.waitFor(e => e.type === "party-rtc");
	assert.equal(prtc.from, "Sam");
	// promote, then the new leader kicks
	r = await ali.call("/api/party/promote", { name: "Sam" });
	assert.equal(r.status, 200, JSON.stringify(r.data));
	await sam.waitFor(e => e.type === "party" && e.party && e.party.leader === "Sam");
	r = await sam.call("/api/party/kick", { name: "Ali" });
	assert.equal(r.status, 200, JSON.stringify(r.data));
	const k = await ali.waitFor(e => e.type === "party" && e.kicked);
	assert.equal(k.by, "Sam");
	r = await ali.call("/api/party");
	assert.equal(r.data.party, null);
	r = await sam.call("/api/party/leave", {});
	assert.equal(r.status, 200);
});

test("remove and block: they're gone and can't message you", async () => {
	let r = await zoe.call("/api/friends/remove", { name: "Sam" });
	assert.equal(r.status, 200);
	await until(async () => !(await sam.call("/api/social")).data.friends.find(f => f.name === "Zoe"));
	r = await ali.call("/api/block", { name: "Zoe" });
	assert.equal(r.status, 200);
	r = await ali.call("/api/social");
	assert.deepEqual(r.data.blocked, ["Zoe"]);
	await until(async () => !(await zoe.call("/api/social")).data.friends.find(f => f.name === "Ali"));
	r = await zoe.call("/api/messages/send", { with: "Ali", text: "x" });
	assert.equal(r.status, 400);
});

test("change password, recovery code, and logging in again keeps your friends", async () => {
	let r = await ali.call("/api/password", { oldPassword: "nope nope nope", newPassword: "another one 77" });
	assert.equal(r.status, 401);
	r = await ali.call("/api/password", { oldPassword: PW, newPassword: "another one 77" });
	assert.equal(r.status, 200, JSON.stringify(r.data));
	await sleep(300);
	const other = player(relay.url);
	r = await other.call("/api/login", { username: "Ali", password: PW });
	assert.equal(r.status, 401, "the old password stops working");
	r = await other.call("/api/login", { username: "Ali", password: "another one 77" });
	assert.equal(r.status, 200);
	r = await other.call("/api/recover", { username: "Ali", recoveryCode: ali.recovery.toLowerCase(), newPassword: "third time 333" });
	assert.equal(r.status, 200, JSON.stringify(r.data));
	assert.notEqual(r.data.recoveryCode, ali.recovery);
	other.close();
	const fresh = player(relay.url);
	r = await fresh.call("/api/login", { username: "Ali", password: "third time 333" });
	assert.equal(r.status, 200);
	fresh.token = r.data.token;
	r = await fresh.call("/api/social");
	assert.deepEqual(r.data.friends.map(f => f.name), ["Sam"]);
	assert.deepEqual(r.data.blocked, ["Zoe"]);
	r = await fresh.call("/api/messages?with=Sam");
	assert.ok(r.data.messages.some(m => m.text === "hi sam 👋"), "old messages come back from the relay");
	fresh.close();
});
