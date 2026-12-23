import test from "node:test";
import assert from "node:assert/strict";
import { makeHub } from "./shim.mjs";
import { liveMessage } from "../src/live.js";

async function people(hub, ...names) {
	const out = {};
	let ip = 60;
	for (const n of names) {
		const r = await hub.call("POST", "/api/signup", { username: n, password: "password " + n }, undefined, "9.9.7." + ip++);
		assert.equal(r.status, 200, JSON.stringify(r.data));
		const id = hub.sql.exec("SELECT id FROM accounts WHERE username = ?", n).toArray()[0].id;
		out[n] = { token: r.data.token, id, name: n };
		hub.online.add(id);
	}
	return out;
}

test("host world: invites and connection details pass only between friends", async () => {
	const hub = makeHub();
	const { Ali, Sam, Max } = await people(hub, "Ali", "Sam", "Max");
	assert.equal((await hub.call("POST", "/api/friends/request", { name: "Sam" }, Ali.token)).status, 200);
	assert.equal((await hub.call("POST", "/api/friends/accept", { name: "Ali" }, Sam.token)).status, 200);
	const conn = { me: { id: Ali.id, username: "Ali" }, send: () => {}, allow: () => true };
	hub.sent.length = 0;
	liveMessage(hub, conn, JSON.stringify({ type: "world-invite", to: "Sam", id: "world123", world: "Castle" }));
	liveMessage(hub, conn, JSON.stringify({ type: "world-rtc", to: "Sam", id: "world123", data: { sdp: "v=0" } }));
	liveMessage(hub, conn, JSON.stringify({ type: "world-end", to: "Sam", id: "world123" }));
	assert.deepEqual(hub.sent, [
		{ to: Sam.id, type: "world-invite", from: "Ali", id: "world123", world: "Castle" },
		{ to: Sam.id, type: "world-rtc", from: "Ali", id: "world123", data: { sdp: "v=0" } },
		{ to: Sam.id, type: "world-end", from: "Ali", id: "world123" },
	]);
	hub.sent.length = 0;
	liveMessage(hub, conn, JSON.stringify({ type: "world-invite", to: "Max", id: "world123", world: "Castle" }));
	liveMessage(hub, conn, JSON.stringify({ type: "world-rtc", to: "Sam", id: "bad id!", data: {} }));
	assert.equal(hub.sent.length, 0, "not a friend, or a bad id: nothing sent");
});
