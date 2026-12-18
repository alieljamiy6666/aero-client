import test from "node:test";
import assert from "node:assert/strict";
import { makeHub } from "./shim.mjs";
import { checkUsername, normalizeCode } from "../src/accounts.js";

test("health", async () => {
	const hub = makeHub();
	const r = await hub.call("GET", "/api/health");
	assert.equal(r.status, 200);
	assert.equal(r.data.ok, true);
	assert.equal(r.headers.get("Access-Control-Allow-Origin"), "*");
});

test("sign up, me, log out, log in", async () => {
	const hub = makeHub();
	const s = await hub.call("POST", "/api/signup", { username: "AliEljamiy6666", password: "correct horse" });
	assert.equal(s.status, 200, JSON.stringify(s.data));
	assert.equal(s.data.username, "AliEljamiy6666");
	assert.match(s.data.recoveryCode, /^[A-Z2-9]{4}-[A-Z2-9]{4}-[A-Z2-9]{4}-[A-Z2-9]{4}$/);
	assert.ok(s.data.token.length >= 40);

	const me = await hub.call("GET", "/api/me", undefined, s.data.token);
	assert.equal(me.status, 200);
	assert.equal(me.data.username, "AliEljamiy6666");

	assert.equal((await hub.call("POST", "/api/logout", {}, s.data.token)).status, 200);
	assert.equal((await hub.call("GET", "/api/me", undefined, s.data.token)).status, 401);

	const l = await hub.call("POST", "/api/login", { username: "alieljamiy6666", password: "correct horse" });
	assert.equal(l.status, 200);
	assert.equal(l.data.username, "AliEljamiy6666", "keeps the capitals it was made with");
	assert.equal((await hub.call("GET", "/api/me", undefined, l.data.token)).status, 200);
});

test("passwords are not stored as text", async () => {
	const hub = makeHub();
	await hub.call("POST", "/api/signup", { username: "Steve", password: "my secret pw" });
	const row = hub.sql.exec("SELECT pass, recovery FROM accounts").toArray()[0];
	assert.ok(!row.pass.includes("my secret pw"));
	assert.match(row.pass, /^pbkdf2\$\d+\$/);
	assert.match(row.recovery, /^pbkdf2\$\d+\$/);
});

test("username and password rules", async () => {
	const hub = makeHub();
	assert.equal((await hub.call("POST", "/api/signup", { username: "ab", password: "12345678" })).status, 400);
	assert.equal((await hub.call("POST", "/api/signup", { username: "bad name", password: "12345678" })).status, 400);
	assert.equal((await hub.call("POST", "/api/signup", { username: "Admin", password: "12345678" })).status, 400);
	assert.equal((await hub.call("POST", "/api/signup", { username: "Alex", password: "short" })).status, 400);
	assert.equal((await hub.call("POST", "/api/signup", { username: "Alex", password: "alex" })).status, 400);
	assert.equal((await hub.call("POST", "/api/signup", { username: "Alex_99", password: "12345678" })).status, 200);
	const dup = await hub.call("POST", "/api/signup", { username: "ALEX_99", password: "12345678" }, undefined, "5.6.7.8");
	assert.equal(dup.status, 409);
	assert.equal(checkUsername("x".repeat(17)) !== null, true);
});

test("wrong password and unknown user look the same", async () => {
	const hub = makeHub();
	await hub.call("POST", "/api/signup", { username: "Steve", password: "my secret pw" });
	const a = await hub.call("POST", "/api/login", { username: "Steve", password: "nope nope" });
	const b = await hub.call("POST", "/api/login", { username: "Nobody", password: "nope nope" });
	assert.equal(a.status, 401);
	assert.equal(b.status, 401);
	assert.equal(a.data.error, b.data.error);
});

test("too many wrong logins wait 15 minutes", async () => {
	const hub = makeHub();
	await hub.call("POST", "/api/signup", { username: "Steve", password: "my secret pw" });
	for (let i = 0; i < 10; i++) {
		assert.equal((await hub.call("POST", "/api/login", { username: "Steve", password: "wrong " + i })).status, 401);
	}
	assert.equal((await hub.call("POST", "/api/login", { username: "Steve", password: "my secret pw" })).status, 429);
	hub.clock += 16 * 60 * 1000;
	assert.equal((await hub.call("POST", "/api/login", { username: "Steve", password: "my secret pw" })).status, 200);
});

test("sign-ups per IP are limited", async () => {
	const hub = makeHub();
	for (let i = 0; i < 5; i++) {
		assert.equal((await hub.call("POST", "/api/signup", { username: "Player" + i, password: "12345678" })).status, 200);
	}
	assert.equal((await hub.call("POST", "/api/signup", { username: "Player9", password: "12345678" })).status, 429);
	assert.equal((await hub.call("POST", "/api/signup", { username: "Player9", password: "12345678" }, undefined,
		"9.9.9.9")).status, 200);
});

test("recovery code resets the password once and ends old logins", async () => {
	const hub = makeHub();
	const s = await hub.call("POST", "/api/signup", { username: "Steve", password: "old password" });
	const typed = s.data.recoveryCode.toLowerCase().replace(/-/g, " ");
	assert.equal(normalizeCode(typed), s.data.recoveryCode);
	const r = await hub.call("POST", "/api/recover", { username: "steve", recoveryCode: typed, newPassword: "new password" });
	assert.equal(r.status, 200, JSON.stringify(r.data));
	assert.notEqual(r.data.recoveryCode, s.data.recoveryCode);
	assert.equal((await hub.call("GET", "/api/me", undefined, s.data.token)).status, 401, "old login ended");
	assert.equal((await hub.call("POST", "/api/login", { username: "Steve", password: "old password" })).status, 401);
	assert.equal((await hub.call("POST", "/api/login", { username: "Steve", password: "new password" })).status, 200);
	const again = await hub.call("POST", "/api/recover", { username: "Steve", recoveryCode: s.data.recoveryCode,
		newPassword: "another one" });
	assert.equal(again.status, 401, "a used recovery code doesn't work again");
});

test("change password keeps this login, ends others", async () => {
	const hub = makeHub();
	const s = await hub.call("POST", "/api/signup", { username: "Steve", password: "old password" });
	const other = await hub.call("POST", "/api/login", { username: "Steve", password: "old password" });
	assert.equal((await hub.call("POST", "/api/password", { oldPassword: "wrong", newPassword: "new password" },
		s.data.token)).status, 401);
	assert.equal((await hub.call("POST", "/api/password", { oldPassword: "old password", newPassword: "new password" },
		s.data.token)).status, 200);
	assert.equal((await hub.call("GET", "/api/me", undefined, s.data.token)).status, 200);
	assert.equal((await hub.call("GET", "/api/me", undefined, other.data.token)).status, 401);
});

test("delete account", async () => {
	const hub = makeHub();
	const s = await hub.call("POST", "/api/signup", { username: "Steve", password: "my password" });
	assert.equal((await hub.call("POST", "/api/delete", { password: "wrong" }, s.data.token)).status, 401);
	assert.equal((await hub.call("POST", "/api/delete", { password: "my password" }, s.data.token)).status, 200);
	assert.equal((await hub.call("GET", "/api/me", undefined, s.data.token)).status, 401);
	assert.equal(hub.sql.exec("SELECT COUNT(*) AS n FROM accounts").toArray()[0].n, 0);
	assert.equal((await hub.call("POST", "/api/signup", { username: "Steve", password: "my password" }, undefined,
		"8.8.8.8")).status, 200, "the name is free again");
});

test("sessions end after 60 days without use", async () => {
	const hub = makeHub();
	const s = await hub.call("POST", "/api/signup", { username: "Steve", password: "my password" });
	hub.clock += 61 * 24 * 60 * 60 * 1000;
	assert.equal((await hub.call("GET", "/api/me", undefined, s.data.token)).status, 401);
});

test("bad requests", async () => {
	const hub = makeHub();
	const r = await hub.call("POST", "/api/signup", { username: "x".repeat(5000), password: "12345678" });
	assert.equal(r.status, 400);
	assert.equal((await hub.call("GET", "/api/nope")).status, 404);
	assert.equal((await hub.call("GET", "/api/me", undefined, "not-a-real-token-but-long-enough")).status, 401);
});
