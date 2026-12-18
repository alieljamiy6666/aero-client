// Aero Client server: the account API. Works on any object with
// `sql.exec(query, ...values)` (Cloudflare's Durable Object SQLite, or the
// Node test shim) and `env` (settings).

import {
	checkPassword, checkSecret, checkUsername, hashSecret, newRecoveryCode, newToken, normalizeCode, sha256
} from "./accounts.js";
import { forgetPresence, presence, PRESENCE_SCHEMA } from "./presence.js";

export const SERVER_VERSION = 2;

const DAY = 24 * 60 * 60 * 1000;
const SESSION_DAYS = 60;
const MAX_BODY = 4096;

const SCHEMA = `
CREATE TABLE IF NOT EXISTS accounts (
	id INTEGER PRIMARY KEY AUTOINCREMENT,
	username TEXT NOT NULL,
	username_lc TEXT NOT NULL UNIQUE,
	pass TEXT NOT NULL,
	recovery TEXT NOT NULL,
	created INTEGER NOT NULL
);
CREATE TABLE IF NOT EXISTS sessions (
	token_hash TEXT PRIMARY KEY,
	account_id INTEGER NOT NULL,
	created INTEGER NOT NULL,
	last_used INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS sessions_by_account ON sessions(account_id);
CREATE TABLE IF NOT EXISTS limits (
	key TEXT PRIMARY KEY,
	count INTEGER NOT NULL,
	reset_at INTEGER NOT NULL
);`;

function ready(hub) {
	if (!hub.schemaReady) {
		hub.sql.exec(SCHEMA);
		hub.sql.exec(PRESENCE_SCHEMA);
		hub.schemaReady = true;
	}
}

function iterations(hub) {
	const n = parseInt((hub.env && hub.env.PBKDF2_ITERATIONS) || "100000", 10);
	return Number.isFinite(n) && n >= 1000 ? n : 100000;
}

function now(hub) {
	return hub.now ? hub.now() : Date.now();
}

// ---------------- responses ----------------

export const CORS = {
	"Access-Control-Allow-Origin": "*",
	"Access-Control-Allow-Methods": "GET, POST, OPTIONS",
	"Access-Control-Allow-Headers": "Content-Type, Authorization",
	"Access-Control-Max-Age": "86400"
};

function json(status, data) {
	return new Response(JSON.stringify(data), {
		status,
		headers: { "Content-Type": "application/json; charset=utf-8", "Cache-Control": "no-store", ...CORS }
	});
}

function fail(status, message) {
	return json(status, { error: message });
}

// ---------------- rate limits ----------------

/** Counts one try against `key`. Returns false when there were too many in the time window. */
function allow(hub, key, max, windowMs) {
	const t = now(hub);
	const row = hub.sql.exec("SELECT count, reset_at FROM limits WHERE key = ?", key).toArray()[0];
	if (!row || row.reset_at <= t) {
		hub.sql.exec("INSERT OR REPLACE INTO limits (key, count, reset_at) VALUES (?, 1, ?)", key, t + windowMs);
		return true;
	}
	if (row.count >= max) {
		return false;
	}
	hub.sql.exec("UPDATE limits SET count = count + 1 WHERE key = ?", key);
	return true;
}

function clearLimit(hub, key) {
	hub.sql.exec("DELETE FROM limits WHERE key = ?", key);
}

// ---------------- sessions ----------------

async function startSession(hub, accountId) {
	const { token, hash } = await newToken();
	const t = now(hub);
	hub.sql.exec("INSERT INTO sessions (token_hash, account_id, created, last_used) VALUES (?, ?, ?, ?)", hash,
		accountId, t, t);
	// tidy up: sessions not used for 60 days end
	hub.sql.exec("DELETE FROM sessions WHERE last_used < ?", t - SESSION_DAYS * DAY);
	return token;
}

/** The signed-in account for this request, or null. */
async function who(hub, request) {
	const auth = request.headers.get("Authorization") || "";
	const m = /^Bearer ([A-Za-z0-9_-]{20,100})$/.exec(auth);
	if (!m) {
		return null;
	}
	const hash = await sha256(m[1]);
	const row = hub.sql.exec("SELECT s.account_id AS id, s.last_used AS last_used, a.username AS username, a.created AS "
		+ "created FROM sessions s JOIN accounts a ON a.id = s.account_id WHERE s.token_hash = ?", hash).toArray()[0];
	if (!row) {
		return null;
	}
	const t = now(hub);
	if (row.last_used < t - SESSION_DAYS * DAY) {
		hub.sql.exec("DELETE FROM sessions WHERE token_hash = ?", hash);
		return null;
	}
	if (t - row.last_used > 60 * 60 * 1000) {
		hub.sql.exec("UPDATE sessions SET last_used = ? WHERE token_hash = ?", t, hash);
	}
	return { id: row.id, username: row.username, created: row.created, tokenHash: hash };
}

function findAccount(hub, username) {
	if (typeof username !== "string") {
		return null;
	}
	return hub.sql.exec("SELECT id, username, pass, recovery, created FROM accounts WHERE username_lc = ?",
		username.toLowerCase()).toArray()[0] || null;
}

// A stored hash used when the account doesn't exist, so "no such user" takes as long as "wrong password".
let dummyHash = null;

async function slowNo(hub, secret) {
	if (!dummyHash) {
		dummyHash = await hashSecret("aero-client-dummy", iterations(hub));
	}
	await checkSecret(String(secret || ""), dummyHash);
	return false;
}

// ---------------- the API ----------------

async function readBody(request) {
	const text = await request.text();
	if (text.length > MAX_BODY) {
		throw new Error("too big");
	}
	return text ? JSON.parse(text) : {};
}

export async function handleApi(hub, request) {
	ready(hub);
	const url = new URL(request.url);
	const path = url.pathname.replace(/\/+$/, "");
	const ip = request.headers.get("CF-Connecting-IP") || "local";

	if (request.method === "OPTIONS") {
		return new Response(null, { status: 204, headers: CORS });
	}
	if (request.method === "GET" && path === "/api/health") {
		return json(200, { ok: true, server: "Aero Client", version: SERVER_VERSION });
	}

	let body = {};
	if (request.method === "POST") {
		try {
			body = await readBody(request);
		} catch (e) {
			return fail(400, "That request didn't make sense.");
		}
		if (body === null || typeof body !== "object") {
			return fail(400, "That request didn't make sense.");
		}
	}

	switch (request.method + " " + path) {
		case "POST /api/signup":
			return signup(hub, body, ip);
		case "POST /api/login":
			return login(hub, body, ip);
		case "POST /api/recover":
			return recover(hub, body, ip);
		case "GET /api/me": {
			const me = await who(hub, request);
			return me ? json(200, { username: me.username, created: me.created }) : fail(401, "Please log in again.");
		}
		case "POST /api/logout": {
			const me = await who(hub, request);
			if (me) {
				hub.sql.exec("DELETE FROM sessions WHERE token_hash = ?", me.tokenHash);
				forgetPresence(hub, me.id);
			}
			return json(200, { ok: true });
		}
		case "POST /api/presence": {
			const me = await who(hub, request);
			if (!me) {
				return fail(401, "Please log in again.");
			}
			if (!allow(hub, "presence:" + me.id, 20, 10 * 60 * 1000)) {
				return fail(429, "Slow down a little.");
			}
			const r = presence(hub, me, body, now(hub));
			return json(r.status, r.data);
		}
		case "POST /api/password":
			return changePassword(hub, request, body);
		case "POST /api/delete":
			return deleteAccount(hub, request, body);
		default:
			return fail(404, "Not found.");
	}
}

async function signup(hub, body, ip) {
	const username = typeof body.username === "string" ? body.username.trim() : "";
	const password = body.password;
	const bad = checkUsername(username) || checkPassword(password, username);
	if (bad) {
		return fail(400, bad);
	}
	if (!allow(hub, "signup:" + ip, 5, 60 * 60 * 1000)) {
		return fail(429, "Too many new accounts from here. Try again in an hour.");
	}
	if (findAccount(hub, username)) {
		return fail(409, "That username is taken. Try another one.");
	}
	const recoveryCode = newRecoveryCode();
	const pass = await hashSecret(password, iterations(hub));
	const recovery = await hashSecret(normalizeCode(recoveryCode), iterations(hub));
	try {
		hub.sql.exec("INSERT INTO accounts (username, username_lc, pass, recovery, created) VALUES (?, ?, ?, ?, ?)",
			username, username.toLowerCase(), pass, recovery, now(hub));
	} catch (e) {
		return fail(409, "That username is taken. Try another one.");
	}
	const account = findAccount(hub, username);
	const token = await startSession(hub, account.id);
	return json(200, { token, username: account.username, recoveryCode });
}

async function login(hub, body, ip) {
	const username = typeof body.username === "string" ? body.username.trim() : "";
	const userKey = "login:" + username.toLowerCase(), ipKey = "loginip:" + ip;
	if (!allow(hub, ipKey, 30, 15 * 60 * 1000) || !allow(hub, userKey, 10, 15 * 60 * 1000)) {
		return fail(429, "Too many tries. Wait 15 minutes and try again.");
	}
	const account = findAccount(hub, username);
	const ok = account ? await checkSecret(String(body.password || ""), account.pass) : await slowNo(hub, body.password);
	if (!ok) {
		return fail(401, "Wrong username or password.");
	}
	clearLimit(hub, userKey);
	const token = await startSession(hub, account.id);
	return json(200, { token, username: account.username });
}

async function recover(hub, body, ip) {
	const username = typeof body.username === "string" ? body.username.trim() : "";
	if (!allow(hub, "recoverip:" + ip, 10, 60 * 60 * 1000) || !allow(hub, "recover:" + username.toLowerCase(), 5,
		60 * 60 * 1000)) {
		return fail(429, "Too many tries. Wait an hour and try again.");
	}
	const account = findAccount(hub, username);
	const code = normalizeCode(body.recoveryCode);
	const ok = account ? await checkSecret(code, account.recovery) : await slowNo(hub, code);
	if (!ok) {
		return fail(401, "That username and recovery code don't match.");
	}
	const bad = checkPassword(body.newPassword, account.username);
	if (bad) {
		return fail(400, bad);
	}
	// a recovery code works once: a new one replaces it, and every old login ends
	const recoveryCode = newRecoveryCode();
	hub.sql.exec("UPDATE accounts SET pass = ?, recovery = ? WHERE id = ?", await hashSecret(body.newPassword,
		iterations(hub)), await hashSecret(normalizeCode(recoveryCode), iterations(hub)), account.id);
	hub.sql.exec("DELETE FROM sessions WHERE account_id = ?", account.id);
	const token = await startSession(hub, account.id);
	return json(200, { token, username: account.username, recoveryCode });
}

async function changePassword(hub, request, body) {
	const me = await who(hub, request);
	if (!me) {
		return fail(401, "Please log in again.");
	}
	if (!allow(hub, "password:" + me.id, 10, 15 * 60 * 1000)) {
		return fail(429, "Too many tries. Wait 15 minutes and try again.");
	}
	const account = findAccount(hub, me.username);
	if (!(await checkSecret(String(body.oldPassword || ""), account.pass))) {
		return fail(401, "Your current password is wrong.");
	}
	const bad = checkPassword(body.newPassword, account.username);
	if (bad) {
		return fail(400, bad);
	}
	hub.sql.exec("UPDATE accounts SET pass = ? WHERE id = ?", await hashSecret(body.newPassword, iterations(hub)),
		account.id);
	// other devices have to log in again; this one stays logged in
	hub.sql.exec("DELETE FROM sessions WHERE account_id = ? AND token_hash != ?", account.id, me.tokenHash);
	return json(200, { ok: true });
}

async function deleteAccount(hub, request, body) {
	const me = await who(hub, request);
	if (!me) {
		return fail(401, "Please log in again.");
	}
	if (!allow(hub, "delete:" + me.id, 10, 15 * 60 * 1000)) {
		return fail(429, "Too many tries. Wait 15 minutes and try again.");
	}
	const account = findAccount(hub, me.username);
	if (!(await checkSecret(String(body.password || ""), account.pass))) {
		return fail(401, "Wrong password.");
	}
	hub.sql.exec("DELETE FROM sessions WHERE account_id = ?", account.id);
	forgetPresence(hub, account.id);
	hub.sql.exec("DELETE FROM accounts WHERE id = ?", account.id);
	return json(200, { ok: true });
}
