// Aero Client server: the account API. Works on any object with
// `sql.exec(query, ...values)` (Cloudflare's Durable Object SQLite, or the
// Node test shim) and `env` (settings).

import {
	checkPassword, checkSecret, checkUsername, hashSecret, newRecoveryCode, newToken, normalizeCode, sha256
} from "./accounts.js";
import { forgetPresence, presence, PRESENCE_SCHEMA } from "./presence.js";
import {
	addToGroup, answerRequest, block, cancelRequest, canSeeChat, createGroup, forgetSocial, leaveGroup, overview,
	readMessages, removeFriend, renameGroup, report, sendMessage, sendRequest, setStatus, SOCIAL_SCHEMA, unblock
} from "./social.js";
import { download, forgetMedia, MAX_MEDIA, MEDIA_SCHEMA, upload } from "./media.js";
import { accept as partyAccept, decline as partyDecline, forgetParty, invite as partyInvite, kick as partyKick,
	leave as partyLeave, myParty, PARTY_SCHEMA, play as partyPlay, promote as partyPromote, voice as partyVoice,
	chat as partyChat
} from "./party.js";

export const SERVER_VERSION = 4;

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

export function ready(hub) {
	if (!hub.schemaReady) {
		hub.sql.exec(SCHEMA);
		hub.sql.exec(PRESENCE_SCHEMA);
		hub.sql.exec(SOCIAL_SCHEMA);
		hub.sql.exec(MEDIA_SCHEMA);
		hub.sql.exec(PARTY_SCHEMA);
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
	return whoToken(hub, m[1]);
}

/** The account a session token belongs to, or null (the live connection sends its token this way). */
export async function whoToken(hub, token) {
	if (typeof token !== "string" || !/^[A-Za-z0-9_-]{20,100}$/.test(token)) {
		return null;
	}
	const hash = await sha256(token);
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

async function readBody(request, max = MAX_BODY) {
	const text = await request.text();
	if (text.length > max) {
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
			// uploads (pictures, voice messages) may be big; everything else is small
			body = await readBody(request, path === "/api/media/upload" ? Math.ceil(MAX_MEDIA * 4 / 3) + 1024 : MAX_BODY);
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
		case "GET /api/turn":
			return turn(hub, request);
		case "POST /api/delete":
			return deleteAccount(hub, request, body);
		default:
			return social(hub, request, path, url, body);
	}
}

// ---------------- friends, groups and messages ----------------

const SOCIAL_POSTS = {
	"/api/friends/request": (hub, me, b, t) => sendRequest(hub, me, b, t),
	"/api/friends/accept": (hub, me, b, t) => answerRequest(hub, me, b, true, t),
	"/api/friends/decline": (hub, me, b, t) => answerRequest(hub, me, b, false, t),
	"/api/friends/cancel": (hub, me, b) => cancelRequest(hub, me, b),
	"/api/friends/remove": (hub, me, b) => removeFriend(hub, me, b),
	"/api/block": (hub, me, b, t) => block(hub, me, b, t),
	"/api/unblock": (hub, me, b) => unblock(hub, me, b),
	"/api/report": (hub, me, b, t) => report(hub, me, b, t),
	"/api/status": (hub, me, b, t) => setStatus(hub, me, b, t),
	"/api/groups/create": (hub, me, b, t) => createGroup(hub, me, b, t),
	"/api/groups/add": (hub, me, b, t) => addToGroup(hub, me, b, t),
	"/api/groups/leave": (hub, me, b, t) => leaveGroup(hub, me, b, t),
	"/api/groups/rename": (hub, me, b, t) => renameGroup(hub, me, b, t),
	"/api/messages/send": (hub, me, b, t) => sendMessage(hub, me, b, t),
	"/api/media/upload": (hub, me, b, t) => ({ ...upload(hub, me, b, t), notify: [] }),
	// Friends Party (Step 39)
	"/api/party/invite": (hub, me, b, t) => partyInvite(hub, me, b, t, online(hub)),
	"/api/party/accept": (hub, me, b, t) => partyAccept(hub, me, b, t, online(hub)),
	"/api/party/decline": (hub, me, b) => partyDecline(hub, me, b),
	"/api/party/leave": (hub, me, b, t) => partyLeave(hub, me, b, t, online(hub)),
	"/api/party/kick": (hub, me, b, t) => partyKick(hub, me, b, t, online(hub)),
	"/api/party/promote": (hub, me, b, t) => partyPromote(hub, me, b, t, online(hub)),
	"/api/party/play": (hub, me, b, t) => partyPlay(hub, me, b, t, online(hub)),
	"/api/party/voice": (hub, me, b, t) => partyVoice(hub, me, b, t, online(hub)),
	"/api/party/chat": (hub, me, b, t) => partyChat(hub, me, b, t, online(hub)),
};

/** Who has the game open (a live connection) right now. */
function online(hub) {
	return id => hub.socketCount ? hub.socketCount(id) > 0 : false;
}

// how many of each a player may do (per window), so nobody can flood others
const SOCIAL_LIMITS = {
	"/api/friends/request": [30, DAY],
	"/api/report": [10, DAY],
	"/api/groups/create": [10, DAY],
	"/api/messages/send": [40, 60 * 1000],
	"/api/media/upload": [30, 60 * 60 * 1000],
	"/api/party/invite": [60, DAY],
	"/api/party/play": [30, 60 * 60 * 1000],
	"/api/party/voice": [120, 60 * 60 * 1000],
	"/api/party/chat": [30, 60 * 1000],
};

async function social(hub, request, path, url, body) {
	const isPost = request.method === "POST" && SOCIAL_POSTS[path];
	const isGet = request.method === "GET" && (path === "/api/social" || path === "/api/messages" || path === "/api/media"
		|| path === "/api/party");
	if (!isPost && !isGet) {
		return fail(404, "Not found.");
	}
	const me = await who(hub, request);
	if (!me) {
		return fail(401, "Please log in again.");
	}
	const t = now(hub);
	if (!allow(hub, "social:" + me.id, 300, 60 * 1000)) {
		return fail(429, "Slow down a little.");
	}
	if (path === "/api/social") {
		return json(200, overview(hub, me, id => hub.socketCount ? hub.socketCount(id) > 0 : false));
	}
	if (path === "/api/party") {
		return json(200, myParty(hub, me, online(hub), t));
	}
	if (path === "/api/media") {
		const r = download(hub, me, url.searchParams.get("id"), chat => canSeeChat(hub, me.id, chat));
		return json(r.status, r.data);
	}
	if (path === "/api/messages") {
		const r = readMessages(hub, me, {
			with: url.searchParams.get("with"),
			group: url.searchParams.get("group"),
			before: url.searchParams.get("before"),
		});
		return json(r.status, r.data);
	}
	const lim = SOCIAL_LIMITS[path];
	if (lim && !allow(hub, path + ":" + me.id, lim[0], lim[1])) {
		return fail(429, path === "/api/messages/send" ? "You're sending messages too fast." : "That's too many for today.");
	}
	const r = SOCIAL_POSTS[path](hub, me, body, t);
	if (r.status === 200 && hub.liveSend) {
		for (const n of r.notify) {
			hub.liveSend(n.to, n.event);
		}
	}
	return json(r.status, r.data);
}

// ---------------- calls: the TURN relay ----------------

/**
 * Short-lived TURN relay logins for a call. Calls only ever go through the
 * relay (so no one sees anyone's IP address); when the server has no TURN
 * key set up, calls are off.
 */
async function turn(hub, request) {
	const me = await who(hub, request);
	if (!me) {
		return fail(401, "Please log in again.");
	}
	if (!allow(hub, "turn:" + me.id, 30, 60 * 60 * 1000)) {
		return fail(429, "Too many calls. Wait a little.");
	}
	const env = hub.env || {};
	if (env.TURN_TEST === "direct") { // local tests only (no relay on a test computer)
		return json(200, { iceServers: [], policy: "all", test: true });
	}
	if (!env.TURN_KEY_ID || !env.TURN_KEY_API_TOKEN) {
		return fail(503, "Voice calls and screen sharing aren't turned on for this Aero server yet.");
	}
	try {
		const res = await fetch("https://rtc.live.cloudflare.com/v1/turn/keys/" + encodeURIComponent(env.TURN_KEY_ID)
			+ "/credentials/generate-ice-servers", {
			method: "POST",
			headers: { "Authorization": "Bearer " + env.TURN_KEY_API_TOKEN, "Content-Type": "application/json" },
			body: JSON.stringify({ ttl: 4 * 60 * 60 }),
		});
		if (!res.ok) {
			return fail(502, "The call relay didn't answer. Try again in a minute.");
		}
		const data = await res.json();
		// browsers can't use port 53, so leave those addresses out
		const servers = (data.iceServers || []).map(s => ({
			...s, urls: (Array.isArray(s.urls) ? s.urls : [s.urls]).filter(u => !/:53\b/.test(u))
		})).filter(s => s.urls.length);
		return json(200, { iceServers: servers, policy: "relay" });
	} catch (e) {
		return fail(502, "The call relay didn't answer. Try again in a minute.");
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
	for (const n of forgetParty(hub, account.id, online(hub))) {
		if (hub.liveSend) {
			hub.liveSend(n.to, n.event);
		}
	}
	forgetSocial(hub, account.id);
	forgetMedia(hub, account.id);
	hub.sql.exec("DELETE FROM accounts WHERE id = ?", account.id);
	return json(200, { ok: true });
}
