import test from "node:test";
import assert from "node:assert/strict";
import { makeHub } from "./shim.mjs";
import { liveClosed, liveMessage } from "../src/live.js";

async function people(hub, ...names) {
	const out = {};
	let ip = 40;
	for (const n of names) {
		const r = await hub.call("POST", "/api/signup", { username: n, password: "password " + n }, undefined,
			"9.9.8." + ip++);
		assert.equal(r.status, 200, JSON.stringify(r.data));
		const id = hub.sql.exec("SELECT id FROM accounts WHERE username = ?", n).toArray()[0].id;
		out[n] = { token: r.data.token, id, name: n };
		hub.online.add(id);
	}
	return out;
}

async function befriend(hub, a, b) {
	assert.equal((await hub.call("POST", "/api/friends/request", { name: b.name }, a.token)).status, 200);
	assert.equal((await hub.call("POST", "/api/friends/accept", { name: a.name }, b.token)).status, 200);
}

const sentTo = (hub, who, type) => hub.sent.filter(e => e.to === who.id && e.type === type);

test("party: invite a friend, they join, everyone sees the party", async () => {
	const hub = makeHub();
	const { Ali, Sam, Max } = await people(hub, "Ali", "Sam", "Max");
	await befriend(hub, Ali, Sam);

	let r = await hub.call("POST", "/api/party/invite", { name: "Max" }, Ali.token);
	assert.equal(r.status, 400, "Max isn't Ali's friend");
	r = await hub.call("POST", "/api/party/invite", { name: "sam" }, Ali.token);
	assert.equal(r.status, 200, JSON.stringify(r.data));
	assert.equal(r.data.party.leader, "Ali");
	const inv = sentTo(hub, Sam, "party-invite").at(-1);
	assert.equal(inv.from, "Ali");

	let p = await hub.call("GET", "/api/party", undefined, Sam.token);
	assert.equal(p.data.party, null);
	assert.deepEqual(p.data.invites.map(i => i.from), ["Ali"]);

	hub.sent.length = 0;
	r = await hub.call("POST", "/api/party/accept", { party: inv.party }, Sam.token);
	assert.equal(r.status, 200);
	assert.deepEqual(r.data.party.members.map(m => m.name), ["Ali", "Sam"]);
	assert.equal(sentTo(hub, Ali, "party").at(-1).party.members.length, 2, "Ali hears Sam joined");

	r = await hub.call("POST", "/api/party/accept", { party: inv.party }, Sam.token);
	assert.equal(r.status, 404, "an invite works once");
	p = await hub.call("GET", "/api/party", undefined, Ali.token);
	assert.equal(p.data.party.members[1].online, true);
});

test("party: anyone can invite their own friends, 8 people at most", async () => {
	const hub = makeHub();
	const names = ["Pal0", "Pal1", "Pal2", "Pal3", "Pal4", "Pal5", "Pal6", "Pal7", "Pal8"];
	const ps = await people(hub, ...names);
	for (let i = 1; i < names.length; i++) {
		await befriend(hub, ps.Pal0, ps[names[i]]);
	}
	await befriend(hub, ps.Pal1, ps.Pal8);
	const r0 = await hub.call("POST", "/api/party/invite", { name: "Pal1" }, ps.Pal0.token);
	const pid = r0.data.party.id;
	await hub.call("POST", "/api/party/accept", { party: pid }, ps.Pal1.token);
	for (let i = 2; i < 8; i++) {
		assert.equal((await hub.call("POST", "/api/party/invite", { name: names[i] }, ps.Pal0.token)).status, 200);
		assert.equal((await hub.call("POST", "/api/party/accept", { party: pid }, ps[names[i]].token)).status, 200);
	}
	const full = await hub.call("POST", "/api/party/invite", { name: "Pal8" }, ps.Pal1.token);
	assert.equal(full.status, 400);
	assert.match(full.data.error, /full/);
});

test("party: leaving, a new leader, kick and promote", async () => {
	const hub = makeHub();
	const { Ali, Sam, Zoe } = await people(hub, "Ali", "Sam", "Zoe");
	await befriend(hub, Ali, Sam);
	await befriend(hub, Ali, Zoe);
	const pid = (await hub.call("POST", "/api/party/invite", { name: "Sam" }, Ali.token)).data.party.id;
	await hub.call("POST", "/api/party/accept", { party: pid }, Sam.token);
	await hub.call("POST", "/api/party/invite", { name: "Zoe" }, Ali.token);
	await hub.call("POST", "/api/party/accept", { party: pid }, Zoe.token);

	assert.equal((await hub.call("POST", "/api/party/kick", { name: "Zoe" }, Sam.token)).status, 403, "only the leader");
	assert.equal((await hub.call("POST", "/api/party/promote", { name: "Sam" }, Ali.token)).status, 200);
	let p = await hub.call("GET", "/api/party", undefined, Zoe.token);
	assert.equal(p.data.party.leader, "Sam");

	hub.sent.length = 0;
	assert.equal((await hub.call("POST", "/api/party/kick", { name: "Zoe" }, Sam.token)).status, 200);
	assert.equal(sentTo(hub, Zoe, "party").at(-1).kicked, true);
	p = await hub.call("GET", "/api/party", undefined, Zoe.token);
	assert.equal(p.data.party, null);

	await hub.call("POST", "/api/party/leave", {}, Sam.token);
	p = await hub.call("GET", "/api/party", undefined, Ali.token);
	assert.equal(p.data.party.leader, "Ali", "the one left leads");
	await hub.call("POST", "/api/party/leave", {}, Ali.token);
	assert.equal(hub.sql.exec("SELECT COUNT(*) AS n FROM parties").toArray()[0].n, 0, "an empty party is gone");
});

test("party: the leader's Play sends everyone to the server", async () => {
	const hub = makeHub();
	const { Ali, Sam } = await people(hub, "Ali", "Sam");
	await befriend(hub, Ali, Sam);
	const pid = (await hub.call("POST", "/api/party/invite", { name: "Sam" }, Ali.token)).data.party.id;
	await hub.call("POST", "/api/party/accept", { party: pid }, Sam.token);

	assert.equal((await hub.call("POST", "/api/party/play", { address: "wss://mc.example.net", name: "Example" },
		Sam.token)).status, 403, "only the leader picks");
	assert.equal((await hub.call("POST", "/api/party/play", { address: "javascript:alert(1)" }, Ali.token)).status, 400);
	hub.sent.length = 0;
	const r = await hub.call("POST", "/api/party/play", { address: "wss://mc.example.net", name: "Example" }, Ali.token);
	assert.equal(r.status, 200);
	assert.deepEqual(sentTo(hub, Sam, "party-play")[0], { to: Sam.id, type: "party-play", by: "Ali",
		address: "wss://mc.example.net", name: "Example" });
	assert.equal(sentTo(hub, Ali, "party-play").length, 0);
});

test("party: voice details only pass between people in the party's voice chat", async () => {
	const hub = makeHub();
	const { Ali, Sam, Max } = await people(hub, "Ali", "Sam", "Max");
	await befriend(hub, Ali, Sam);
	const pid = (await hub.call("POST", "/api/party/invite", { name: "Sam" }, Ali.token)).data.party.id;
	await hub.call("POST", "/api/party/accept", { party: pid }, Sam.token);
	const conn = { me: { id: Ali.id, username: "Ali" }, send: () => {}, allow: () => true };

	hub.sent.length = 0;
	liveMessage(hub, conn, JSON.stringify({ type: "party-rtc", to: "Sam", data: { sdp: "v=0" } }));
	assert.equal(hub.sent.length, 0, "not in voice yet");
	await hub.call("POST", "/api/party/voice", { voice: true }, Ali.token);
	const v = await hub.call("POST", "/api/party/voice", { voice: true, muted: true }, Sam.token);
	assert.deepEqual(v.data.party.members.map(m => [m.name, m.voice, m.muted]), [["Ali", true, false], ["Sam", true, true]]);
	hub.sent.length = 0;
	liveMessage(hub, conn, JSON.stringify({ type: "party-rtc", to: "Sam", data: { sdp: "v=0" } }));
	assert.deepEqual(hub.sent, [{ to: Sam.id, type: "party-rtc", from: "Ali", data: { sdp: "v=0" } }]);
	hub.sent.length = 0;
	liveMessage(hub, conn, JSON.stringify({ type: "party-rtc", to: "Max", data: { sdp: "v=0" } }));
	assert.equal(hub.sent.length, 0, "Max isn't in the party");

	// Sam's game closes: out of voice, still in the party (shown offline)
	hub.online.delete(Sam.id);
	hub.sent.length = 0;
	liveClosed(hub, { id: Sam.id, username: "Sam" }, 0);
	const seen = sentTo(hub, Ali, "party").at(-1).party.members.find(m => m.name === "Sam");
	assert.deepEqual([seen.online, seen.voice], [false, false]);
});

test("party: someone offline for 10 minutes drops out; invites run out", async () => {
	const hub = makeHub();
	const { Ali, Sam, Zoe } = await people(hub, "Ali", "Sam", "Zoe");
	await befriend(hub, Ali, Sam);
	await befriend(hub, Ali, Zoe);
	const pid = (await hub.call("POST", "/api/party/invite", { name: "Sam" }, Ali.token)).data.party.id;
	await hub.call("POST", "/api/party/accept", { party: pid }, Sam.token);
	await hub.call("POST", "/api/party/invite", { name: "Zoe" }, Ali.token);

	hub.online.delete(Sam.id);
	liveClosed(hub, { id: Sam.id, username: "Sam" }, 0);
	hub.clock += 11 * 60 * 1000;
	const p = await hub.call("GET", "/api/party", undefined, Ali.token);
	assert.deepEqual(p.data.party.members.map(m => m.name), ["Ali"]);
	const z = await hub.call("GET", "/api/party", undefined, Zoe.token);
	assert.equal(z.data.invites.length, 0, "the invite ran out");
	assert.equal((await hub.call("POST", "/api/party/accept", { party: pid }, Zoe.token)).status, 404);
});

test("party: someone who never opened the game isn't dropped straight away", async () => {
	const hub = makeHub();
	const { Ali, Sam } = await people(hub, "Ali", "Sam");
	await befriend(hub, Ali, Sam);
	hub.online.delete(Ali.id); // Ali only used the website, never the live connection
	const pid = (await hub.call("POST", "/api/party/invite", { name: "Sam" }, Ali.token)).data.party.id;
	await hub.call("POST", "/api/party/accept", { party: pid }, Sam.token);
	let p = await hub.call("GET", "/api/party", undefined, Ali.token);
	assert.deepEqual(p.data.party.members.map(m => m.name), ["Ali", "Sam"]);
	hub.clock += 11 * 60 * 1000;
	p = await hub.call("GET", "/api/party", undefined, Sam.token);
	assert.deepEqual(p.data.party.members.map(m => m.name), ["Sam"], "after 10 minutes offline, out");
});

test("party: declining tells the inviter; deleting an account leaves the party", async () => {
	const hub = makeHub();
	const { Ali, Sam, Zoe } = await people(hub, "Ali", "Sam", "Zoe");
	await befriend(hub, Ali, Sam);
	await befriend(hub, Ali, Zoe);
	const pid = (await hub.call("POST", "/api/party/invite", { name: "Sam" }, Ali.token)).data.party.id;
	await hub.call("POST", "/api/party/invite", { name: "Zoe" }, Ali.token);
	hub.sent.length = 0;
	await hub.call("POST", "/api/party/decline", { party: pid }, Zoe.token);
	assert.equal(sentTo(hub, Ali, "party-declined")[0].name, "Zoe");

	await hub.call("POST", "/api/party/accept", { party: pid }, Sam.token);
	hub.sent.length = 0;
	const d = await hub.call("POST", "/api/delete", { password: "password Sam" }, Sam.token);
	assert.equal(d.status, 200, JSON.stringify(d.data));
	const p = await hub.call("GET", "/api/party", undefined, Ali.token);
	assert.deepEqual(p.data.party.members.map(m => m.name), ["Ali"]);
	assert.equal(sentTo(hub, Ali, "party").length, 1, "Ali hears Sam is gone");
});

test("party: party chat goes to everyone else in the party, and isn't kept", async () => {
	const hub = makeHub();
	const { Ali, Sam, Max } = await people(hub, "Ali", "Sam", "Max");
	await befriend(hub, Ali, Sam);
	assert.equal((await hub.call("POST", "/api/party/chat", { text: "hi" }, Ali.token)).status, 400, "no party yet");
	const pid = (await hub.call("POST", "/api/party/invite", { name: "Sam" }, Ali.token)).data.party.id;
	await hub.call("POST", "/api/party/accept", { party: pid }, Sam.token);
	hub.sent.length = 0;
	const r = await hub.call("POST", "/api/party/chat", { text: "  ready? \u0007 " }, Ali.token);
	assert.equal(r.status, 200);
	assert.deepEqual(hub.sent.map(e => [e.to, e.type, e.from, e.text]), [[Sam.id, "party-chat", "Ali", "ready?"]]);
	assert.equal((await hub.call("POST", "/api/party/chat", { text: "   " }, Ali.token)).status, 400);
	assert.equal((await hub.call("POST", "/api/party/chat", { text: "hey" }, Max.token)).status, 400, "Max isn't in it");
	const long = await hub.call("POST", "/api/party/chat", { text: "x".repeat(500) }, Sam.token);
	assert.equal(long.status, 200);
	assert.equal(hub.sent.at(-1).text.length, 200);
});
