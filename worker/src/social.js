// Aero Client server: friends, friend requests, blocking, reports, group
// chats and messages.
//
// Rules that keep it safe:
// - Direct messages and calls only go between friends.
// - Group chats only have friends of whoever adds you, and anyone can leave.
// - Blocking someone ends the friendship, cancels requests both ways, and
//   stops them from finding you, messaging you, calling you or adding you
//   to a group (they aren't told).
// - "Report" saves the last messages they sent you, for whoever runs the
//   server to look at.
// - Messages are plain text, at most 500 characters, and only the newest 200
//   of each chat are kept (and nothing older than 30 days).

import { attach, claim, info as mediaInfo, prune as pruneMedia } from "./media.js";

const DAY = 24 * 60 * 60 * 1000;
const MAX_FRIENDS = 200;
const MAX_TEXT = 500;
const KEEP_PER_CHAT = 200;
const KEEP_DAYS = 30;
const MAX_GROUP_MEMBERS = 24;
const MAX_GROUPS = 20;
const PAGE = 50;
const GROUP_NAME = /^[^\u0000-\u001f]{1,32}$/;
const STATUS = /^[^\u0000-\u001f]{0,48}$/;

export const SOCIAL_SCHEMA = `
CREATE TABLE IF NOT EXISTS friends (
	a INTEGER NOT NULL,
	b INTEGER NOT NULL,
	since INTEGER NOT NULL,
	PRIMARY KEY (a, b)
);
CREATE TABLE IF NOT EXISTS friend_requests (
	from_id INTEGER NOT NULL,
	to_id INTEGER NOT NULL,
	created INTEGER NOT NULL,
	PRIMARY KEY (from_id, to_id)
);
CREATE INDEX IF NOT EXISTS requests_to ON friend_requests(to_id);
CREATE TABLE IF NOT EXISTS blocks (
	who INTEGER NOT NULL,
	blocked INTEGER NOT NULL,
	created INTEGER NOT NULL,
	PRIMARY KEY (who, blocked)
);
CREATE TABLE IF NOT EXISTS reports (
	id INTEGER PRIMARY KEY AUTOINCREMENT,
	reporter INTEGER NOT NULL,
	reported INTEGER NOT NULL,
	reason TEXT NOT NULL,
	evidence TEXT NOT NULL,
	created INTEGER NOT NULL
);
CREATE TABLE IF NOT EXISTS groups (
	id INTEGER PRIMARY KEY AUTOINCREMENT,
	name TEXT NOT NULL,
	owner INTEGER NOT NULL,
	created INTEGER NOT NULL
);
CREATE TABLE IF NOT EXISTS group_members (
	group_id INTEGER NOT NULL,
	account_id INTEGER NOT NULL,
	joined INTEGER NOT NULL,
	PRIMARY KEY (group_id, account_id)
);
CREATE INDEX IF NOT EXISTS members_by_account ON group_members(account_id);
CREATE TABLE IF NOT EXISTS messages (
	id INTEGER PRIMARY KEY AUTOINCREMENT,
	chat TEXT NOT NULL,
	sender INTEGER NOT NULL,
	text TEXT NOT NULL,
	created INTEGER NOT NULL,
	media TEXT
);
CREATE INDEX IF NOT EXISTS messages_by_chat ON messages(chat, id);
CREATE TABLE IF NOT EXISTS reads (
	account_id INTEGER NOT NULL,
	chat TEXT NOT NULL,
	last_read INTEGER NOT NULL,
	PRIMARY KEY (account_id, chat)
);
CREATE TABLE IF NOT EXISTS statuses (
	account_id INTEGER PRIMARY KEY,
	status TEXT NOT NULL,
	updated INTEGER NOT NULL,
	skin INTEGER NOT NULL DEFAULT 0,
	last_seen INTEGER NOT NULL DEFAULT 0
);`;

const SKINS = 29; // Eaglercraft's preset skins (custom skins show as the default)

// ---------------- small helpers ----------------

function one(hub, query, ...values) {
	return hub.sql.exec(query, ...values).toArray()[0] || null;
}

function all(hub, query, ...values) {
	return hub.sql.exec(query, ...values).toArray();
}

function accountByName(hub, name) {
	if (typeof name !== "string" || name.length < 1 || name.length > 32) {
		return null;
	}
	return one(hub, "SELECT id, username FROM accounts WHERE username_lc = ?", name.trim().toLowerCase());
}

function nameOf(hub, id) {
	const r = one(hub, "SELECT username FROM accounts WHERE id = ?", id);
	return r ? r.username : null;
}

export function areFriends(hub, x, y) {
	const [a, b] = x < y ? [x, y] : [y, x];
	return !!one(hub, "SELECT 1 AS ok FROM friends WHERE a = ? AND b = ?", a, b);
}

/** True if either one blocked the other. */
export function blockedEitherWay(hub, x, y) {
	return !!one(hub, "SELECT 1 AS ok FROM blocks WHERE (who = ? AND blocked = ?) OR (who = ? AND blocked = ?)", x, y, y,
		x);
}

function addFriendship(hub, x, y, t) {
	const [a, b] = x < y ? [x, y] : [y, x];
	hub.sql.exec("INSERT OR IGNORE INTO friends (a, b, since) VALUES (?, ?, ?)", a, b, t);
	hub.sql.exec("DELETE FROM friend_requests WHERE (from_id = ? AND to_id = ?) OR (from_id = ? AND to_id = ?)", x, y,
		y, x);
}

function removeFriendship(hub, x, y) {
	const [a, b] = x < y ? [x, y] : [y, x];
	hub.sql.exec("DELETE FROM friends WHERE a = ? AND b = ?", a, b);
}

function friendIds(hub, id) {
	return all(hub, "SELECT CASE WHEN a = ? THEN b ELSE a END AS id, since FROM friends WHERE a = ? OR b = ?", id, id,
		id);
}

/** The chat key for two people ("dm:3:7"), or a group ("g:12"). */
export function dmKey(x, y) {
	return x < y ? "dm:" + x + ":" + y : "dm:" + y + ":" + x;
}

function isMember(hub, groupId, id) {
	return !!one(hub, "SELECT 1 AS ok FROM group_members WHERE group_id = ? AND account_id = ?", groupId, id);
}

export function groupMemberIds(hub, groupId) {
	return all(hub, "SELECT account_id AS id FROM group_members WHERE group_id = ?", groupId).map(r => r.id);
}

function unread(hub, me, chat) {
	const r = one(hub, "SELECT last_read FROM reads WHERE account_id = ? AND chat = ?", me, chat);
	const last = r ? r.last_read : 0;
	const c = one(hub, "SELECT COUNT(*) AS n FROM messages WHERE chat = ? AND id > ? AND sender != ? AND sender != 0", chat,
		last, me); // notes like "Ali made the group" don't count
	return c ? c.n : 0;
}

function lastMessage(hub, chat) {
	return one(hub, "SELECT id, sender, text, created, media FROM messages WHERE chat = ? ORDER BY id DESC LIMIT 1", chat);
}

/** The last message of a chat, short, for the chat list ("Sam: see you"). */
function preview(hub, me, last) {
	if (!last) {
		return null;
	}
	const from = last.sender === 0 ? "" : last.sender === me ? "You" : nameOf(hub, last.sender) || "";
	let text = last.text;
	if (last.media) {
		const m = mediaInfo(hub, last.media);
		const what = !m ? "" : m.kind === "voice" ? "[voice message]" : m.kind === "gif" ? "[GIF]" : m.kind === "replay" ? "[replay]" : m.kind === "plan" ? "[build plan]" : "[picture]";
		text = text ? what + " " + text : what;
	}
	return { from, text: text.length > 60 ? text.slice(0, 60) + "..." : text, at: last.created };
}

/** Marks when someone was last online (for "Last seen 3 days ago"). */
export function touchSeen(hub, id, t) {
	hub.sql.exec("INSERT INTO statuses (account_id, status, updated, last_seen) VALUES (?, '', ?, ?) ON CONFLICT(account_id) "
		+ "DO UPDATE SET last_seen = excluded.last_seen", id, t, t);
}

function cleanText(s) {
	if (typeof s !== "string") {
		return "";
	}
	// no control characters (keeps chat lines tidy), trimmed
	return s.replace(/[\u0000-\u0008\u000b-\u001f\u007f]/g, "").replace(/\u00a7/g, "").trim();
}

// ---------------- the whole picture ----------------

/**
 * Everything the Social screen shows: friends (with whether they're online,
 * their status and unread messages), friend requests both ways, the people
 * you blocked and your group chats.
 */
export function overview(hub, me, isOnline) {
	const skins = {};
	const skinOf = (id, name) => {
		if (name && !(name in skins)) {
			const st = one(hub, "SELECT skin FROM statuses WHERE account_id = ?", id);
			skins[name] = st ? st.skin : 0;
		}
	};
	const friends = friendIds(hub, me.id).map(f => {
		const name = nameOf(hub, f.id);
		const st = one(hub, "SELECT status, last_seen FROM statuses WHERE account_id = ?", f.id);
		const chat = dmKey(me.id, f.id);
		const last = lastMessage(hub, chat);
		skinOf(f.id, name);
		const online = !!isOnline(f.id);
		return {
			name,
			online,
			status: st ? st.status : "",
			lastSeen: online ? Date.now() : st ? st.last_seen : 0,
			since: f.since,
			unread: unread(hub, me.id, chat),
			last: last ? last.created : 0,
			preview: preview(hub, me.id, last),
		};
	}).filter(f => f.name);
	friends.sort((x, y) => (y.online - x.online) || (y.last - x.last) || x.name.localeCompare(y.name));
	const incoming = all(hub, "SELECT a.username AS name, r.created AS created FROM friend_requests r JOIN accounts a ON "
		+ "a.id = r.from_id WHERE r.to_id = ? ORDER BY r.created DESC", me.id);
	const outgoing = all(hub, "SELECT a.username AS name, r.created AS created FROM friend_requests r JOIN accounts a ON "
		+ "a.id = r.to_id WHERE r.from_id = ? ORDER BY r.created DESC", me.id);
	const blocked = all(hub, "SELECT a.username AS name FROM blocks b JOIN accounts a ON a.id = b.blocked WHERE b.who = ? "
		+ "ORDER BY a.username_lc", me.id).map(r => r.name);
	const groups = all(hub, "SELECT g.id AS id, g.name AS name, g.owner AS owner FROM groups g JOIN group_members m ON "
		+ "m.group_id = g.id WHERE m.account_id = ? ORDER BY g.id", me.id).map(g => {
		const chat = "g:" + g.id;
		const last = lastMessage(hub, chat);
		const ids = groupMemberIds(hub, g.id);
		for (const id of ids) {
			skinOf(id, nameOf(hub, id));
		}
		return {
			id: g.id,
			name: g.name,
			owner: nameOf(hub, g.owner),
			members: ids.map(id => nameOf(hub, id)).filter(Boolean),
			unread: unread(hub, me.id, chat),
			last: last ? last.created : 0,
			preview: preview(hub, me.id, last),
		};
	});
	for (const r of incoming.concat(outgoing)) {
		const a = accountByName(hub, r.name);
		if (a) {
			skinOf(a.id, a.username);
		}
	}
	const mine = one(hub, "SELECT status, skin FROM statuses WHERE account_id = ?", me.id);
	skins[me.username] = mine ? mine.skin : 0;
	return {
		me: me.username, status: mine ? mine.status : "", friends, incoming, outgoing, blocked, groups, skins,
		maxGroup: MAX_GROUP_MEMBERS
	};
}

// ---------------- friends ----------------

/**
 * Sends a friend request, or accepts theirs if they already sent you one.
 * Returns { status, data, notify: [{ to, event }] }.
 */
export function sendRequest(hub, me, body, t) {
	const them = accountByName(hub, body.name);
	// a blocked player looks the same as one that doesn't exist (they aren't told)
	if (!them || them.id === me.id || blockedEitherWay(hub, me.id, them.id)) {
		return them && them.id === me.id ? err(400, "That's you!") : err(404, "There's no Aero account with that name.");
	}
	if (areFriends(hub, me.id, them.id)) {
		return err(409, "You're already friends with " + them.username + ".");
	}
	if (friendIds(hub, me.id).length >= MAX_FRIENDS) {
		return err(400, "You have " + MAX_FRIENDS + " friends, the most there can be. Remove one first.");
	}
	if (one(hub, "SELECT 1 AS ok FROM friend_requests WHERE from_id = ? AND to_id = ?", them.id, me.id)) {
		addFriendship(hub, me.id, them.id, t); // they asked first: you're friends now
		return ok({ friends: true, name: them.username },
			[{ to: them.id, event: { type: "friend-accepted", name: me.username } }]);
	}
	hub.sql.exec("INSERT OR IGNORE INTO friend_requests (from_id, to_id, created) VALUES (?, ?, ?)", me.id, them.id, t);
	return ok({ sent: true, name: them.username }, [{ to: them.id, event: { type: "friend-request", name: me.username } }]);
}

export function answerRequest(hub, me, body, accept, t) {
	const them = accountByName(hub, body.name);
	if (!them || !one(hub, "SELECT 1 AS ok FROM friend_requests WHERE from_id = ? AND to_id = ?", them.id, me.id)) {
		return err(404, "That friend request isn't there any more.");
	}
	if (accept) {
		if (friendIds(hub, me.id).length >= MAX_FRIENDS) {
			return err(400, "You have " + MAX_FRIENDS + " friends, the most there can be. Remove one first.");
		}
		addFriendship(hub, me.id, them.id, t);
		return ok({ friends: true, name: them.username },
			[{ to: them.id, event: { type: "friend-accepted", name: me.username } }]);
	}
	hub.sql.exec("DELETE FROM friend_requests WHERE from_id = ? AND to_id = ?", them.id, me.id);
	return ok({ declined: true }); // they aren't told
}

export function cancelRequest(hub, me, body) {
	const them = accountByName(hub, body.name);
	if (them) {
		hub.sql.exec("DELETE FROM friend_requests WHERE from_id = ? AND to_id = ?", me.id, them.id);
	}
	return ok({ ok: true }, them ? [{ to: them.id, event: { type: "social-changed" } }] : []);
}

export function removeFriend(hub, me, body) {
	const them = accountByName(hub, body.name);
	if (!them || !areFriends(hub, me.id, them.id)) {
		return err(404, "You aren't friends with that player.");
	}
	removeFriendship(hub, me.id, them.id);
	return ok({ ok: true }, [{ to: them.id, event: { type: "social-changed" } }]);
}

export function block(hub, me, body, t) {
	const them = accountByName(hub, body.name);
	if (!them || them.id === me.id) {
		return err(404, "There's no Aero account with that name.");
	}
	hub.sql.exec("INSERT OR IGNORE INTO blocks (who, blocked, created) VALUES (?, ?, ?)", me.id, them.id, t);
	removeFriendship(hub, me.id, them.id);
	hub.sql.exec("DELETE FROM friend_requests WHERE (from_id = ? AND to_id = ?) OR (from_id = ? AND to_id = ?)", me.id,
		them.id, them.id, me.id);
	return ok({ ok: true, name: them.username }, [{ to: them.id, event: { type: "social-changed" } }]);
}

export function unblock(hub, me, body) {
	const them = accountByName(hub, body.name);
	if (them) {
		hub.sql.exec("DELETE FROM blocks WHERE who = ? AND blocked = ?", me.id, them.id);
	}
	return ok({ ok: true });
}

/** Saves a report with the last 20 things they said to you (in DMs and your shared groups). */
export function report(hub, me, body, t) {
	const them = accountByName(hub, body.name);
	if (!them || them.id === me.id) {
		return err(404, "There's no Aero account with that name.");
	}
	const reason = cleanText(body.reason).slice(0, 300) || "(no reason given)";
	const chats = [dmKey(me.id, them.id)].concat(all(hub, "SELECT a.group_id AS g FROM group_members a JOIN group_members b "
		+ "ON a.group_id = b.group_id WHERE a.account_id = ? AND b.account_id = ?", me.id, them.id).map(r => "g:" + r.g));
	const said = [];
	for (const chat of chats) {
		for (const m of all(hub, "SELECT text, created, media FROM messages WHERE chat = ? AND sender = ? ORDER BY id DESC "
			+ "LIMIT 20", chat, them.id)) {
			said.push({ chat, text: m.text, at: m.created, media: m.media || undefined });
		}
	}
	said.sort((x, y) => y.at - x.at);
	hub.sql.exec("INSERT INTO reports (reporter, reported, reason, evidence, created) VALUES (?, ?, ?, ?, ?)", me.id,
		them.id, reason, JSON.stringify(said.slice(0, 20)), t);
	return ok({ ok: true });
}

/** Your status line and/or your skin (which of Eaglercraft's preset skins your friends see as your head). */
export function setStatus(hub, me, body, t) {
	const cur = one(hub, "SELECT status, skin FROM statuses WHERE account_id = ?", me.id) || { status: "", skin: 0 };
	const status = body.status === undefined ? cur.status : cleanText(body.status).slice(0, 48);
	if (!STATUS.test(status)) {
		return err(400, "That status didn't work. Keep it short.");
	}
	let skin = body.skin === undefined ? cur.skin : Math.floor(Number(body.skin));
	if (!(skin >= 0 && skin < SKINS)) {
		skin = 0;
	}
	hub.sql.exec("INSERT INTO statuses (account_id, status, updated, skin) VALUES (?, ?, ?, ?) ON CONFLICT(account_id) DO "
		+ "UPDATE SET status = excluded.status, updated = excluded.updated, skin = excluded.skin", me.id, status, t, skin);
	if (status === cur.status && skin === cur.skin) {
		return ok({ ok: true, status, skin });
	}
	return ok({ ok: true, status, skin }, friendIds(hub, me.id).map(f => ({
		to: f.id, event: { type: "presence", name: me.username, status, skin }
	})));
}

// ---------------- groups ----------------

export function createGroup(hub, me, body, t) {
	const name = cleanText(body.name).slice(0, 32) || "Group chat";
	if (!GROUP_NAME.test(name)) {
		return err(400, "Group names are 1 to 32 letters.");
	}
	const mine = one(hub, "SELECT COUNT(*) AS n FROM group_members WHERE account_id = ?", me.id);
	if (mine && mine.n >= MAX_GROUPS) {
		return err(400, "You're in " + MAX_GROUPS + " group chats, the most there can be. Leave one first.");
	}
	const members = [];
	for (const n of Array.isArray(body.members) ? body.members.slice(0, MAX_GROUP_MEMBERS) : []) {
		const f = accountByName(hub, n);
		if (f && f.id !== me.id && areFriends(hub, me.id, f.id) && !members.includes(f.id)) {
			members.push(f.id);
		}
	}
	if (members.length < 1) {
		return err(400, "Pick at least one friend for the group.");
	}
	hub.sql.exec("INSERT INTO groups (name, owner, created) VALUES (?, ?, ?)", name, me.id, t);
	const g = one(hub, "SELECT id FROM groups WHERE owner = ? ORDER BY id DESC LIMIT 1", me.id);
	for (const id of [me.id].concat(members).slice(0, MAX_GROUP_MEMBERS)) {
		hub.sql.exec("INSERT OR IGNORE INTO group_members (group_id, account_id, joined) VALUES (?, ?, ?)", g.id, id, t);
	}
	systemMessage(hub, g.id, me.username + " made the group", t);
	return ok({ ok: true, id: g.id, name }, members.map(id => ({ to: id, event: { type: "social-changed" } })));
}

export function addToGroup(hub, me, body, t) {
	const g = one(hub, "SELECT id, name FROM groups WHERE id = ?", Number(body.id) || 0);
	if (!g || !isMember(hub, g.id, me.id)) {
		return err(404, "That group isn't there any more.");
	}
	const them = accountByName(hub, body.name);
	if (!them || !areFriends(hub, me.id, them.id)) {
		return err(400, "You can only add your friends.");
	}
	if (isMember(hub, g.id, them.id)) {
		return err(409, them.username + " is already in the group.");
	}
	// nobody in the group may have blocked them (or been blocked by them)
	for (const id of groupMemberIds(hub, g.id)) {
		if (blockedEitherWay(hub, id, them.id)) {
			return err(400, them.username + " can't join this group.");
		}
	}
	if (groupMemberIds(hub, g.id).length >= MAX_GROUP_MEMBERS) {
		return err(400, "Groups have " + MAX_GROUP_MEMBERS + " people at most.");
	}
	hub.sql.exec("INSERT INTO group_members (group_id, account_id, joined) VALUES (?, ?, ?)", g.id, them.id, t);
	const msg = systemMessage(hub, g.id, me.username + " added " + them.username, t);
	return ok({ ok: true }, groupMemberIds(hub, g.id).filter(id => id !== me.id).map(id => ({
		to: id, event: id === them.id ? { type: "social-changed" } : { type: "message", ...msg }
	})));
}

export function leaveGroup(hub, me, body, t) {
	const g = one(hub, "SELECT id, owner FROM groups WHERE id = ?", Number(body.id) || 0);
	if (!g || !isMember(hub, g.id, me.id)) {
		return err(404, "That group isn't there any more.");
	}
	hub.sql.exec("DELETE FROM group_members WHERE group_id = ? AND account_id = ?", g.id, me.id);
	hub.sql.exec("DELETE FROM reads WHERE account_id = ? AND chat = ?", me.id, "g:" + g.id);
	const left = groupMemberIds(hub, g.id);
	if (left.length === 0) { // the last one out: the group and its messages go
		hub.sql.exec("DELETE FROM messages WHERE chat = ?", "g:" + g.id);
		hub.sql.exec("DELETE FROM groups WHERE id = ?", g.id);
		return ok({ ok: true });
	}
	if (g.owner === me.id) {
		hub.sql.exec("UPDATE groups SET owner = ? WHERE id = ?", left[0], g.id);
	}
	const msg = systemMessage(hub, g.id, (me.username || "Someone") + " left", t);
	return ok({ ok: true }, left.map(id => ({ to: id, event: { type: "message", ...msg } })));
}

export function renameGroup(hub, me, body, t) {
	const g = one(hub, "SELECT id FROM groups WHERE id = ?", Number(body.id) || 0);
	if (!g || !isMember(hub, g.id, me.id)) {
		return err(404, "That group isn't there any more.");
	}
	const name = cleanText(body.name).slice(0, 32);
	if (!name || !GROUP_NAME.test(name)) {
		return err(400, "Group names are 1 to 32 letters.");
	}
	hub.sql.exec("UPDATE groups SET name = ? WHERE id = ?", name, g.id);
	const msg = systemMessage(hub, g.id, me.username + " renamed the group to " + name, t);
	return ok({ ok: true }, groupMemberIds(hub, g.id).filter(id => id !== me.id).map(id => ({
		to: id, event: { type: "message", ...msg }
	})));
}

// ---------------- messages ----------------

function systemMessage(hub, groupId, text, t) {
	return store(hub, "g:" + groupId, 0, text, t);
}

function store(hub, chat, sender, text, t, media = null) {
	hub.sql.exec("INSERT INTO messages (chat, sender, text, created, media) VALUES (?, ?, ?, ?, ?)", chat, sender, text, t,
		media);
	const m = one(hub, "SELECT id FROM messages WHERE chat = ? ORDER BY id DESC LIMIT 1", chat);
	// keep each chat small: the newest 200, nothing older than 30 days (pictures go with their messages)
	hub.sql.exec("DELETE FROM messages WHERE chat = ? AND id <= ?", chat, m.id - KEEP_PER_CHAT);
	hub.sql.exec("DELETE FROM messages WHERE created < ?", t - KEEP_DAYS * DAY);
	pruneMedia(hub, chat, t);
	return { id: m.id, chat, from: "", text, at: t };
}

/** True if this account can see a chat ("dm:3:7" or "g:12"). */
export function canSeeChat(hub, id, chat) {
	if (chat.startsWith("g:")) {
		return isMember(hub, Number(chat.slice(2)) || 0, id);
	}
	const parts = chat.split(":");
	return parts.length === 3 && (Number(parts[1]) === id || Number(parts[2]) === id);
}

/** Works out which chat `to` means: { key, members, dmWith } or an error. */
function resolveChat(hub, me, body) {
	if (body.group !== undefined && body.group !== null) {
		const g = one(hub, "SELECT id FROM groups WHERE id = ?", Number(body.group) || 0);
		if (!g || !isMember(hub, g.id, me.id)) {
			return { error: err(404, "That group isn't there any more.") };
		}
		return { key: "g:" + g.id, members: groupMemberIds(hub, g.id), group: g.id };
	}
	const them = accountByName(hub, body.with);
	if (!them || !areFriends(hub, me.id, them.id) || blockedEitherWay(hub, me.id, them.id)) {
		return { error: err(403, "You can only message your friends.") };
	}
	return { key: dmKey(me.id, them.id), members: [me.id, them.id], dmWith: them };
}

export function sendMessage(hub, me, body, t) {
	const text = cleanText(body.text).slice(0, MAX_TEXT);
	const media = body.media ? claim(hub, me, body.media) : null;
	if (body.media && !media) {
		return err(400, "That picture didn't upload. Try again.");
	}
	if (!text && !media) {
		return err(400, "Type a message first.");
	}
	const c = resolveChat(hub, me, body);
	if (c.error) {
		return c.error;
	}
	if (media) {
		attach(hub, media.id, c.key);
	}
	const m = store(hub, c.key, me.id, text, t, media ? media.id : null);
	const mediaOut = media ? { id: media.id, kind: media.kind, w: media.w, h: media.h, dur: media.dur } : undefined;
	hub.sql.exec("INSERT INTO reads (account_id, chat, last_read) VALUES (?, ?, ?) ON CONFLICT(account_id, chat) DO "
		+ "UPDATE SET last_read = excluded.last_read", me.id, c.key, m.id);
	const notify = [];
	for (const id of c.members) {
		if (id === me.id) {
			continue;
		}
		if (c.group !== undefined && blockedEitherWay(hub, id, me.id)) {
			continue; // someone who blocked you doesn't get your group messages pushed to them
		}
		notify.push({
			to: id, event: {
				type: "message", id: m.id, chat: c.group !== undefined ? "g:" + c.group : "dm:" + me.username,
				from: me.username, text, at: t, media: mediaOut
			}
		});
	}
	return ok({ ok: true, id: m.id, at: t, media: mediaOut }, notify);
}

/** The newest 50 messages of a chat (or the 50 before `before`). */
export function readMessages(hub, me, params) {
	const c = resolveChat(hub, me, params);
	if (c.error) {
		return c.error;
	}
	const before = Number(params.before) || 0;
	const rows = before > 0
		? all(hub, "SELECT id, sender, text, created, media FROM messages WHERE chat = ? AND id < ? ORDER BY id DESC LIMIT ?",
			c.key, before, PAGE)
		: all(hub, "SELECT id, sender, text, created, media FROM messages WHERE chat = ? ORDER BY id DESC LIMIT ?", c.key,
			PAGE);
	const names = {};
	const name = id => {
		if (id === 0) {
			return "";
		}
		if (!(id in names)) {
			names[id] = nameOf(hub, id) || "(gone)";
		}
		return names[id];
	};
	// in a group, hide messages from people you blocked
	const hidden = c.group !== undefined
		? new Set(all(hub, "SELECT blocked FROM blocks WHERE who = ?", me.id).map(r => r.blocked)) : new Set();
	const messages = rows.filter(r => !hidden.has(r.sender)).reverse().map(r => ({
		id: r.id, from: name(r.sender), text: r.text, at: r.created, media: mediaInfo(hub, r.media) || undefined
	}));
	if (rows.length && !before) {
		hub.sql.exec("INSERT INTO reads (account_id, chat, last_read) VALUES (?, ?, ?) ON CONFLICT(account_id, chat) DO "
			+ "UPDATE SET last_read = MAX(last_read, excluded.last_read)", me.id, c.key, rows[0].id);
	}
	return ok({ messages, more: rows.length === PAGE });
}

/** Forget everything about an account (it was deleted). */
export function forgetSocial(hub, id) {
	hub.sql.exec("DELETE FROM friends WHERE a = ? OR b = ?", id, id);
	hub.sql.exec("DELETE FROM friend_requests WHERE from_id = ? OR to_id = ?", id, id);
	hub.sql.exec("DELETE FROM blocks WHERE who = ? OR blocked = ?", id, id);
	hub.sql.exec("DELETE FROM statuses WHERE account_id = ?", id);
	hub.sql.exec("DELETE FROM reads WHERE account_id = ?", id);
	for (const g of all(hub, "SELECT group_id AS id FROM group_members WHERE account_id = ?", id)) {
		leaveGroup(hub, { id, username: "" }, { id: g.id }, Date.now());
	}
	hub.sql.exec("DELETE FROM messages WHERE chat LIKE ? OR chat LIKE ?", "dm:" + id + ":%", "dm:%:" + id);
}

/** Friend ids, for telling friends when someone comes online or goes offline. */
export function friendsOf(hub, id) {
	return friendIds(hub, id).map(f => f.id);
}

export { nameOf, accountByName };

function ok(data, notify = []) {
	return { status: 200, data, notify };
}

function err(status, message) {
	return { status, data: { error: message }, notify: [] };
}
