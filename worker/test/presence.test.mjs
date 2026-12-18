import test from "node:test";
import assert from "node:assert/strict";
import { makeHub } from "./shim.mjs";

const SERVER_A = "a".repeat(64), SERVER_B = "b".repeat(64);

async function account(hub, name, ip) {
	const s = await hub.call("POST", "/api/signup", { username: name, password: "password " + name }, undefined, ip);
	assert.equal(s.status, 200, JSON.stringify(s.data));
	return s.data.token;
}

test("Aero players on the same server see each other's look", async () => {
	const hub = makeHub();
	const ali = await account(hub, "AliEljamiy6666", "1.1.1.1");
	const sam = await account(hub, "SamPlays", "2.2.2.2");
	const kim = await account(hub, "KimBuilds", "3.3.3.3");

	let r = await hub.call("POST", "/api/presence", { server: SERVER_A, name: "Ali", share: true, cape: "aero",
		hat: "Crown", wings: null }, ali);
	assert.equal(r.status, 200, JSON.stringify(r.data));
	assert.deepEqual(r.data.players, [], "nobody else yet");

	await hub.call("POST", "/api/presence", { server: SERVER_B, name: "Kim", share: true, hat: "Halo" }, kim);
	r = await hub.call("POST", "/api/presence", { server: SERVER_A, name: "Sam", share: true, wings: "Dragon" }, sam);
	assert.equal(r.status, 200);
	assert.deepEqual(r.data.players, [{ name: "Ali", cape: "aero", hat: "Crown", wings: null }],
		"sees Ali (same server), not Kim (another server)");

	r = await hub.call("POST", "/api/presence", { server: SERVER_A, name: "Ali", share: true, hat: "Crown" }, ali);
	assert.deepEqual(r.data.players.map(p => p.name), ["Sam"]);
});

test("turning off sharing removes you, and you go away after 3 minutes", async () => {
	const hub = makeHub();
	const ali = await account(hub, "AliEljamiy6666", "1.1.1.1");
	const sam = await account(hub, "SamPlays", "2.2.2.2");
	await hub.call("POST", "/api/presence", { server: SERVER_A, name: "Ali", share: true }, ali);
	let r = await hub.call("POST", "/api/presence", { server: SERVER_A, name: "Sam", share: true }, sam);
	assert.equal(r.data.players.length, 1);

	await hub.call("POST", "/api/presence", { server: SERVER_A, name: "Ali", share: false }, ali);
	r = await hub.call("POST", "/api/presence", { server: SERVER_A, name: "Sam", share: true }, sam);
	assert.equal(r.data.players.length, 0, "Ali opted out");
	assert.equal(hub.sql.exec("SELECT COUNT(*) AS n FROM presence WHERE mc_name = 'Ali'").toArray()[0].n, 0);

	await hub.call("POST", "/api/presence", { server: SERVER_A, name: "Ali", share: true }, ali);
	hub.clock += 4 * 60 * 1000;
	r = await hub.call("POST", "/api/presence", { server: SERVER_A, name: "Sam", share: true }, sam);
	assert.equal(r.data.players.length, 0, "Ali left 4 minutes ago");
});

test("presence needs a login and checks what it's sent", async () => {
	const hub = makeHub();
	const ali = await account(hub, "AliEljamiy6666", "1.1.1.1");
	assert.equal((await hub.call("POST", "/api/presence", { server: SERVER_A, name: "Ali" })).status, 401);
	assert.equal((await hub.call("POST", "/api/presence", { server: "play.example.com", name: "Ali" }, ali)).status, 400);
	assert.equal((await hub.call("POST", "/api/presence", { server: SERVER_A, name: "bad name!" }, ali)).status, 400);
	const r = await hub.call("POST", "/api/presence", { server: SERVER_A, name: "Ali", hat: "<script>" }, ali);
	assert.equal(r.status, 200);
	assert.equal(hub.sql.exec("SELECT hat FROM presence").toArray()[0].hat, null, "odd cosmetic names are dropped");
});

test("logging out and deleting the account forget your presence", async () => {
	const hub = makeHub();
	const ali = await account(hub, "AliEljamiy6666", "1.1.1.1");
	await hub.call("POST", "/api/presence", { server: SERVER_A, name: "Ali" }, ali);
	assert.equal(hub.sql.exec("SELECT COUNT(*) AS n FROM presence").toArray()[0].n, 1);
	await hub.call("POST", "/api/logout", {}, ali);
	assert.equal(hub.sql.exec("SELECT COUNT(*) AS n FROM presence").toArray()[0].n, 0);

	const l = await hub.call("POST", "/api/login", { username: "AliEljamiy6666", password: "password AliEljamiy6666" });
	await hub.call("POST", "/api/presence", { server: SERVER_A, name: "Ali" }, l.data.token);
	assert.equal((await hub.call("POST", "/api/delete", { password: "password AliEljamiy6666" }, l.data.token)).status, 200);
	assert.equal(hub.sql.exec("SELECT COUNT(*) AS n FROM presence").toArray()[0].n, 0);
});

test("presence is rate limited", async () => {
	const hub = makeHub();
	const ali = await account(hub, "AliEljamiy6666", "1.1.1.1");
	let last;
	for (let i = 0; i < 21; i++) {
		last = await hub.call("POST", "/api/presence", { server: SERVER_A, name: "Ali" }, ali);
	}
	assert.equal(last.status, 429);
});
