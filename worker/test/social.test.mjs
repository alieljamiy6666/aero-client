import test from "node:test";
import assert from "node:assert/strict";
import { makeHub } from "./shim.mjs";
import { liveMessage } from "../src/live.js";

async function people(hub, ...names) {
	const out = {};
	let ip = 10;
	for (const n of names) {
		const r = await hub.call("POST", "/api/signup", { username: n, password: "password " + n }, undefined,
			"9.9.9." + ip++);
		assert.equal(r.status, 200, JSON.stringify(r.data));
		const id = hub.sql.exec("SELECT id FROM accounts WHERE username = ?", n).toArray()[0].id;
		out[n] = { token: r.data.token, id, name: n };
	}
	return out;
}

async function befriend(hub, a, b) {
	assert.equal((await hub.call("POST", "/api/friends/request", { name: b.name }, a.token)).status, 200);
	assert.equal((await hub.call("POST", "/api/friends/accept", { name: a.name }, b.token)).status, 200);
}

test("friend requests: send, see, accept, remove", async () => {
	const hub = makeHub();
	const { Ali, Sam } = await people(hub, "Ali", "Sam");
	const r = await hub.call("POST", "/api/friends/request", { name: "sam" }, Ali.token);
	assert.equal(r.status, 200);
	assert.equal(r.data.name, "Sam");
	assert.deepEqual(hub.sent.at(-1), { to: Sam.id, type: "friend-request", name: "Ali" });

	let s = await hub.call("GET", "/api/social", undefined, Sam.token);
	assert.deepEqual(s.data.incoming.map(x => x.name), ["Ali"]);
	s = await hub.call("GET", "/api/social", undefined, Ali.token);
	assert.deepEqual(s.data.outgoing.map(x => x.name), ["Sam"]);

	assert.equal((await hub.call("POST", "/api/friends/accept", { name: "Ali" }, Sam.token)).status, 200);
	assert.deepEqual(hub.sent.at(-1), { to: Ali.id, type: "friend-accepted", name: "Sam" });
	s = await hub.call("GET", "/api/social", undefined, Ali.token);
	assert.deepEqual(s.data.friends.map(f => f.name), ["Sam"]);
	assert.equal(s.data.outgoing.length, 0);

	hub.online.add(Sam.id);
	s = await hub.call("GET", "/api/social", undefined, Ali.token);
	assert.equal(s.data.friends[0].online, true);

	assert.equal((await hub.call("POST", "/api/friends/remove", { name: "Sam" }, Ali.token)).status, 200);
	s = await hub.call("GET", "/api/social", undefined, Sam.token);
	assert.equal(s.data.friends.length, 0);
});

test("asking someone who already asked you makes you friends", async () => {
	const hub = makeHub();
	const { Ali, Sam } = await people(hub, "Ali", "Sam");
	await hub.call("POST", "/api/friends/request", { name: "Sam" }, Ali.token);
	const r = await hub.call("POST", "/api/friends/request", { name: "Ali" }, Sam.token);
	assert.equal(r.data.friends, true);
});

test("can't add yourself, nobody, or someone twice", async () => {
	const hub = makeHub();
	const { Ali, Sam } = await people(hub, "Ali", "Sam");
	assert.equal((await hub.call("POST", "/api/friends/request", { name: "Ali" }, Ali.token)).status, 400);
	assert.equal((await hub.call("POST", "/api/friends/request", { name: "Nobody" }, Ali.token)).status, 404);
	await befriend(hub, Ali, Sam);
	assert.equal((await hub.call("POST", "/api/friends/request", { name: "Sam" }, Ali.token)).status, 409);
	assert.equal((await hub.call("GET", "/api/social")).status, 401, "needs a login");
});

test("blocking: ends the friendship, hides you, stops messages", async () => {
	const hub = makeHub();
	const { Ali, Sam } = await people(hub, "Ali", "Sam");
	await befriend(hub, Ali, Sam);
	assert.equal((await hub.call("POST", "/api/block", { name: "Sam" }, Ali.token)).status, 200);
	let s = await hub.call("GET", "/api/social", undefined, Ali.token);
	assert.equal(s.data.friends.length, 0);
	assert.deepEqual(s.data.blocked, ["Sam"]);
	// Sam can't find Ali any more, or message them
	assert.equal((await hub.call("POST", "/api/friends/request", { name: "Ali" }, Sam.token)).status, 404);
	assert.equal((await hub.call("POST", "/api/messages/send", { with: "Ali", text: "hi" }, Sam.token)).status, 403);
	// unblocking doesn't make you friends again
	assert.equal((await hub.call("POST", "/api/unblock", { name: "Sam" }, Ali.token)).status, 200);
	s = await hub.call("GET", "/api/social", undefined, Ali.token);
	assert.equal(s.data.blocked.length, 0);
	assert.equal(s.data.friends.length, 0);
});

test("direct messages: friends only, unread counts, history, live event", async () => {
	const hub = makeHub();
	const { Ali, Sam, Max } = await people(hub, "Ali", "Sam", "Max");
	assert.equal((await hub.call("POST", "/api/messages/send", { with: "Sam", text: "hi" }, Ali.token)).status, 403,
		"not friends yet");
	await befriend(hub, Ali, Sam);
	const m = await hub.call("POST", "/api/messages/send", { with: "Sam", text: "  hello §cthere\u0007  " }, Ali.token);
	assert.equal(m.status, 200);
	const ev = hub.sent.at(-1);
	assert.equal(ev.to, Sam.id);
	assert.equal(ev.type, "message");
	assert.equal(ev.chat, "dm:Ali");
	assert.equal(ev.text, "hello cthere", "no color codes or control characters");

	let s = await hub.call("GET", "/api/social", undefined, Sam.token);
	assert.equal(s.data.friends[0].unread, 1);
	const h = await hub.call("GET", "/api/messages?with=Ali", undefined, Sam.token);
	assert.deepEqual(h.data.messages.map(x => [x.from, x.text]), [["Ali", "hello cthere"]]);
	s = await hub.call("GET", "/api/social", undefined, Sam.token);
	assert.equal(s.data.friends[0].unread, 0, "reading clears it");

	assert.equal((await hub.call("GET", "/api/messages?with=Ali", undefined, Max.token)).status, 403,
		"others can't read it");
	assert.equal((await hub.call("POST", "/api/messages/send", { with: "Sam", text: "   " }, Ali.token)).status, 400);
	const long = await hub.call("POST", "/api/messages/send", { with: "Sam", text: "x".repeat(900) }, Ali.token);
	assert.equal(long.status, 200);
	const h2 = await hub.call("GET", "/api/messages?with=Sam", undefined, Ali.token);
	assert.equal(h2.data.messages.at(-1).text.length, 500, "cut to 500 characters");
});

test("only the newest 200 messages of a chat are kept", async () => {
	const hub = makeHub();
	const { Ali, Sam } = await people(hub, "Ali", "Sam");
	await befriend(hub, Ali, Sam);
	for (let i = 0; i < 230; i++) {
		hub.clock += 2000; // stay under the send limit
		hub.sql.exec("DELETE FROM limits");
		await hub.call("POST", "/api/messages/send", { with: "Sam", text: "m" + i }, Ali.token);
	}
	const n = hub.sql.exec("SELECT COUNT(*) AS n FROM messages").toArray()[0].n;
	assert.equal(n, 200);
	const h = await hub.call("GET", "/api/messages?with=Sam", undefined, Ali.token);
	assert.equal(h.data.messages.length, 50);
	assert.equal(h.data.messages.at(-1).text, "m229");
	assert.equal(h.data.more, true);
	const older = await hub.call("GET", "/api/messages?with=Sam&before=" + h.data.messages[0].id, undefined, Ali.token);
	assert.equal(older.data.messages.at(-1).text, "m179");
});

test("sending too fast is slowed down", async () => {
	const hub = makeHub();
	const { Ali, Sam } = await people(hub, "Ali", "Sam");
	await befriend(hub, Ali, Sam);
	let last;
	for (let i = 0; i < 45; i++) {
		last = await hub.call("POST", "/api/messages/send", { with: "Sam", text: "spam" }, Ali.token);
	}
	assert.equal(last.status, 429);
});

test("group chats: friends only, messages to everyone, leaving", async () => {
	const hub = makeHub();
	const { Ali, Sam, Max, Zed } = await people(hub, "Ali", "Sam", "Max", "Zed");
	await befriend(hub, Ali, Sam);
	await befriend(hub, Ali, Max);
	const g = await hub.call("POST", "/api/groups/create", { name: "Builders", members: ["Sam", "Max", "Zed"] },
		Ali.token);
	assert.equal(g.status, 200, JSON.stringify(g.data));
	let s = await hub.call("GET", "/api/social", undefined, Sam.token);
	assert.equal(s.data.groups.length, 1);
	assert.deepEqual(s.data.groups[0].members.sort(), ["Ali", "Max", "Sam"], "Zed isn't Ali's friend");
	s = await hub.call("GET", "/api/social", undefined, Zed.token);
	assert.equal(s.data.groups.length, 0);

	hub.sent.length = 0;
	assert.equal((await hub.call("POST", "/api/messages/send", { group: g.data.id, text: "hi all" }, Sam.token)).status,
		200);
	assert.deepEqual(hub.sent.map(e => e.to).sort(), [Ali.id, Max.id].sort());
	assert.equal(hub.sent[0].chat, "g:" + g.data.id);
	assert.equal((await hub.call("POST", "/api/messages/send", { group: g.data.id, text: "x" }, Zed.token)).status, 404);

	const h = await hub.call("GET", "/api/messages?group=" + g.data.id, undefined, Max.token);
	assert.deepEqual(h.data.messages.map(m => m.text), ["Ali made the group", "hi all"]);

	assert.equal((await hub.call("POST", "/api/groups/add", { id: g.data.id, name: "Zed" }, Ali.token)).status, 400,
		"only friends");
	assert.equal((await hub.call("POST", "/api/groups/rename", { id: g.data.id, name: "Crew" }, Sam.token)).status, 200);
	for (const p of [Ali, Sam, Max]) {
		assert.equal((await hub.call("POST", "/api/groups/leave", { id: g.data.id }, p.token)).status, 200);
	}
	assert.equal(hub.sql.exec("SELECT COUNT(*) AS n FROM groups").toArray()[0].n, 0, "empty groups go away");
	assert.equal(hub.sql.exec("SELECT COUNT(*) AS n FROM messages").toArray()[0].n, 0, "with their messages");
});

test("reports keep what they said to you", async () => {
	const hub = makeHub();
	const { Ali, Sam } = await people(hub, "Ali", "Sam");
	await befriend(hub, Ali, Sam);
	await hub.call("POST", "/api/messages/send", { with: "Ali", text: "something mean" }, Sam.token);
	assert.equal((await hub.call("POST", "/api/report", { name: "Sam", reason: "rude" }, Ali.token)).status, 200);
	const row = hub.sql.exec("SELECT reason, evidence FROM reports").toArray()[0];
	assert.equal(row.reason, "rude");
	assert.equal(JSON.parse(row.evidence)[0].text, "something mean");
});

test("deleting an account removes its friends and chats", async () => {
	const hub = makeHub();
	const { Ali, Sam } = await people(hub, "Ali", "Sam");
	await befriend(hub, Ali, Sam);
	await hub.call("POST", "/api/messages/send", { with: "Sam", text: "bye" }, Ali.token);
	assert.equal((await hub.call("POST", "/api/delete", { password: "password Ali" }, Ali.token)).status, 200);
	const s = await hub.call("GET", "/api/social", undefined, Sam.token);
	assert.equal(s.data.friends.length, 0);
	assert.equal(hub.sql.exec("SELECT COUNT(*) AS n FROM messages").toArray()[0].n, 0);
});

test("status shows to friends", async () => {
	const hub = makeHub();
	const { Ali, Sam } = await people(hub, "Ali", "Sam");
	await befriend(hub, Ali, Sam);
	assert.equal((await hub.call("POST", "/api/status", { status: "Building a castle" }, Ali.token)).status, 200);
	const s = await hub.call("GET", "/api/social", undefined, Sam.token);
	assert.equal(s.data.friends[0].status, "Building a castle");
	assert.equal((await hub.call("POST", "/api/status", { skin: 5 }, Ali.token)).status, 200);
	const s2 = await hub.call("GET", "/api/social", undefined, Sam.token);
	assert.equal(s2.data.skins.Ali, 5, "friends see your skin");
	assert.equal(s2.data.friends[0].status, "Building a castle", "changing the skin keeps the status");
	await hub.call("POST", "/api/status", { skin: 999 }, Ali.token);
	assert.equal((await hub.call("GET", "/api/social", undefined, Sam.token)).data.skins.Ali, 0, "unknown skins: the default");
});

test("the chat list shows the last message", async () => {
	const hub = makeHub();
	const { Ali, Sam } = await people(hub, "Ali", "Sam");
	await befriend(hub, Ali, Sam);
	await hub.call("POST", "/api/messages/send", { with: "Ali", text: "see you later" }, Sam.token);
	const s = await hub.call("GET", "/api/social", undefined, Ali.token);
	assert.deepEqual([s.data.friends[0].preview.from, s.data.friends[0].preview.text], ["Sam", "see you later"]);
	assert.equal(s.data.maxGroup, 24);
});

test("calls: only friends, only when they're online, messages passed along", async () => {
	const hub = makeHub();
	const { Ali, Sam, Max } = await people(hub, "Ali", "Sam", "Max");
	await befriend(hub, Ali, Sam);
	const replies = [];
	const conn = { me: { id: Ali.id, username: "Ali" }, send: o => replies.push(o), allow: () => true };
	liveMessage(hub, conn, JSON.stringify({ type: "call", to: "Sam", id: "call123456", kind: "voice" }));
	assert.equal(replies.at(-1).type, "call-failed", "Sam is offline");
	hub.online.add(Sam.id);
	hub.sent.length = 0;
	liveMessage(hub, conn, JSON.stringify({ type: "call", to: "Sam", id: "call123456", kind: "voice" }));
	assert.deepEqual(hub.sent[0], { to: Sam.id, type: "call", from: "Ali", id: "call123456", kind: "voice" });
	liveMessage(hub, conn, JSON.stringify({ type: "rtc", to: "Sam", id: "call123456", data: { sdp: "v=0" } }));
	assert.deepEqual(hub.sent[1].data, { sdp: "v=0" });
	hub.online.add(Max.id);
	liveMessage(hub, conn, JSON.stringify({ type: "call", to: "Max", id: "call654321", kind: "screen" }));
	assert.equal(replies.at(-1).reason, "You can only call your friends.");
	liveMessage(hub, conn, JSON.stringify({ type: "ping" }));
	assert.equal(replies.at(-1).type, "pong");
	liveMessage(hub, conn, "not json");
	liveMessage(hub, conn, JSON.stringify({ type: "call", to: "Sam", id: "bad id!" }));
	assert.equal(hub.sent.length, 2, "bad messages are ignored");
});

test("TURN: off without a key, relay-only with one", async () => {
	const hub = makeHub();
	const { Ali } = await people(hub, "Ali");
	const r = await hub.call("GET", "/api/turn", undefined, Ali.token);
	assert.equal(r.status, 503);
	const test = makeHub({ TURN_TEST: "direct" });
	const { Sam } = await people(test, "Sam");
	const t = await test.call("GET", "/api/turn", undefined, Sam.token);
	assert.equal(t.data.policy, "all");
});

const PNG = Buffer.from("89504e470d0a1a0a0000000d49484452000000010000000108060000001f15c4890000000d4944415478da63f8cfc0f01f0005000"
	+ "1ff89993d1d0000000049454e44ae426082", "hex").toString("base64");

test("pictures: upload, send, only the chat can see them, go with their message", async () => {
	const hub = makeHub();
	const { Ali, Sam, Max } = await people(hub, "Ali", "Sam", "Max");
	await befriend(hub, Ali, Sam);
	const up = await hub.call("POST", "/api/media/upload", { kind: "image", mime: "image/png", data: PNG, w: 1, h: 1 },
		Ali.token);
	assert.equal(up.status, 200, JSON.stringify(up.data));
	// before it's sent, only Ali can see it
	assert.equal((await hub.call("GET", "/api/media?id=" + up.data.id, undefined, Sam.token)).status, 404);
	const sent = await hub.call("POST", "/api/messages/send", { with: "Sam", text: "", media: up.data.id }, Ali.token);
	assert.equal(sent.status, 200, JSON.stringify(sent.data));
	assert.equal(hub.sent.at(-1).media.kind, "image");
	const got = await hub.call("GET", "/api/media?id=" + up.data.id, undefined, Sam.token);
	assert.equal(got.status, 200);
	assert.equal(got.data.data, PNG);
	assert.equal((await hub.call("GET", "/api/media?id=" + up.data.id, undefined, Max.token)).status, 404, "not Max");
	const h = await hub.call("GET", "/api/messages?with=Ali", undefined, Sam.token);
	assert.equal(h.data.messages[0].media.id, up.data.id);
	const s = await hub.call("GET", "/api/social", undefined, Sam.token);
	assert.equal(s.data.friends[0].preview.text, "[picture]");
	// can't be sent twice
	assert.equal((await hub.call("POST", "/api/messages/send", { with: "Sam", media: up.data.id }, Ali.token)).status, 400);
});

test("pictures: wrong kinds, fakes and big files are refused", async () => {
	const hub = makeHub();
	const { Ali } = await people(hub, "Ali");
	const fake = Buffer.from("not a png at all").toString("base64");
	assert.equal((await hub.call("POST", "/api/media/upload", { kind: "image", mime: "image/png", data: fake },
		Ali.token)).status, 400);
	assert.equal((await hub.call("POST", "/api/media/upload", { kind: "image", mime: "text/html", data: PNG },
		Ali.token)).status, 400);
	const big = Buffer.alloc(1600 * 1024);
	big[0] = 0x89; big[1] = 0x50; big[2] = 0x4e; big[3] = 0x47;
	const r = await hub.call("POST", "/api/media/upload", { kind: "image", mime: "image/png", data: big.toString("base64") },
		Ali.token);
	assert.ok(r.status === 413 || r.status === 400, "too big: " + r.status);
});
