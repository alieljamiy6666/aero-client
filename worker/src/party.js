// Aero Client server: Friends Party (Step 39).
//
// A party is a few friends who play together: up to 8 people, one leader.
// Anyone in the party can invite their own friends. The leader picks a server
// and presses Play, and everyone's game goes there. The party also has a
// voice chat: the voice itself goes through the TURN relay (like calls); the
// hub only passes the connection details between people in the same party.
//
// A party lives only while people are in it: when the last person leaves it's
// gone. Someone who has been offline for 10 minutes drops out by themselves.

import { areFriends, blockedEitherWay } from "./social.js";

export const MAX_PARTY = 8;
const INVITE_MS = 10 * 60 * 1000; // an invite is good for 10 minutes
const AWAY_MS = 10 * 60 * 1000; // offline this long: out of the party

export const PARTY_SCHEMA = `
CREATE TABLE IF NOT EXISTS parties (
	id INTEGER PRIMARY KEY AUTOINCREMENT,
	leader INTEGER NOT NULL,
	created INTEGER NOT NULL
);
CREATE TABLE IF NOT EXISTS party_members (
	account_id INTEGER PRIMARY KEY,
	party_id INTEGER NOT NULL,
	joined INTEGER NOT NULL,
	voice INTEGER NOT NULL DEFAULT 0,
	muted INTEGER NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS party_members_party ON party_members (party_id);
CREATE TABLE IF NOT EXISTS party_invites (
	party_id INTEGER NOT NULL,
	from_id INTEGER NOT NULL,
	to_id INTEGER NOT NULL,
	created INTEGER NOT NULL,
	PRIMARY KEY (party_id, to_id)
);
CREATE INDEX IF NOT EXISTS party_invites_to ON party_invites (to_id);
`;

function one(hub, query, ...values) {
	return hub.sql.exec(query, ...values).toArray()[0] || null;
}

function all(hub, query, ...values) {
	return hub.sql.exec(query, ...values).toArray();
}

function byName(hub, name) {
	if (typeof name !== "string" || name.length < 1 || name.length > 32) {
		return null;
	}
	return one(hub, "SELECT id, username FROM accounts WHERE username_lc = ?", name.trim().toLowerCase());
}

function ok(data, notify = []) {
	return { status: 200, data, notify };
}

function bad(status, error) {
	return { status, data: { error }, notify: [] };
}

function partyIdOf(hub, id) {
	const r = one(hub, "SELECT party_id FROM party_members WHERE account_id = ?", id);
	return r ? r.party_id : null;
}

function memberIds(hub, partyId) {
	return all(hub, "SELECT account_id AS id FROM party_members WHERE party_id = ? ORDER BY joined, account_id", partyId)
		.map(r => r.id);
}

/** True if both are in the same party (for passing voice details between them). */
export function samePartyVoice(hub, x, y) {
	const a = one(hub, "SELECT party_id, voice FROM party_members WHERE account_id = ?", x);
	const b = one(hub, "SELECT party_id, voice FROM party_members WHERE account_id = ?", y);
	return !!(a && b && a.party_id === b.party_id && a.voice && b.voice);
}

/** Drops people who have been offline for a while (checked whenever a party is looked at). */
function dropAway(hub, partyId, online, t) {
	for (const id of memberIds(hub, partyId)) {
		if (online(id)) {
			continue;
		}
		const st = one(hub, "SELECT last_seen FROM statuses WHERE account_id = ?", id);
		const m = one(hub, "SELECT joined FROM party_members WHERE account_id = ?", id);
		// offline for 10 minutes, counting from when they joined too (someone who never opened the live connection)
		const seen = Math.max(st && st.last_seen ? st.last_seen : 0, m ? m.joined : 0);
		if (t - seen > AWAY_MS) {
			removeMember(hub, id, partyId);
		}
	}
}

/** What everyone in the party sees: the leader and each member. */
export function partyView(hub, partyId, online) {
	const p = one(hub, "SELECT id, leader FROM parties WHERE id = ?", partyId);
	if (!p) {
		return null;
	}
	const rows = all(hub, "SELECT m.account_id AS id, m.voice, m.muted, a.username, s.skin FROM party_members m "
		+ "JOIN accounts a ON a.id = m.account_id LEFT JOIN statuses s ON s.account_id = m.account_id "
		+ "WHERE m.party_id = ? ORDER BY m.joined, m.account_id", partyId);
	let leader = null;
	const members = rows.map(r => {
		if (r.id === p.leader) {
			leader = r.username;
		}
		return { name: r.username, skin: r.skin || 0, online: online(r.id), voice: !!r.voice, muted: !!r.muted };
	});
	return { id: p.id, leader, members, max: MAX_PARTY };
}

/** Sends the party (as it is now) to everyone in it, plus any extra events. */
function tellParty(hub, partyId, online, notify = []) {
	const view = partyView(hub, partyId, online);
	if (view) {
		for (const id of memberIds(hub, partyId)) {
			notify.push({ to: id, event: { type: "party", party: view } });
		}
	}
	return notify;
}

function removeMember(hub, id, partyId) {
	hub.sql.exec("DELETE FROM party_members WHERE account_id = ?", id);
	const left = memberIds(hub, partyId);
	if (left.length === 0) {
		hub.sql.exec("DELETE FROM parties WHERE id = ?", partyId);
		hub.sql.exec("DELETE FROM party_invites WHERE party_id = ?", partyId);
		return;
	}
	const p = one(hub, "SELECT leader FROM parties WHERE id = ?", partyId);
	if (p && p.leader === id) {
		hub.sql.exec("UPDATE parties SET leader = ? WHERE id = ?", left[0], partyId); // the one who joined first
	}
	hub.sql.exec("DELETE FROM party_invites WHERE party_id = ? AND from_id = ?", partyId, id);
}

/** GET /api/party: your party (or null) and the invites waiting for you. */
export function myParty(hub, me, online, t) {
	const pid = partyIdOf(hub, me.id);
	if (pid !== null) {
		dropAway(hub, pid, online, t);
	}
	const still = partyIdOf(hub, me.id);
	hub.sql.exec("DELETE FROM party_invites WHERE created < ?", t - INVITE_MS);
	const invites = all(hub, "SELECT i.party_id AS party, a.username AS from_name, i.created FROM party_invites i "
		+ "JOIN accounts a ON a.id = i.from_id WHERE i.to_id = ? ORDER BY i.created DESC", me.id)
		.map(r => ({ party: r.party, from: r.from_name, size: memberIds(hub, r.party).length, created: r.created }));
	return { party: still === null ? null : partyView(hub, still, online), invites, max: MAX_PARTY };
}

/** POST /api/party/invite { name }: invites a friend (makes a party first if you're not in one). */
export function invite(hub, me, body, t, online) {
	const them = byName(hub, body && body.name);
	if (!them || them.id === me.id || blockedEitherWay(hub, me.id, them.id) || !areFriends(hub, me.id, them.id)) {
		return bad(400, "You can only invite your friends.");
	}
	let pid = partyIdOf(hub, me.id);
	if (pid !== null && partyIdOf(hub, them.id) === pid) {
		return bad(400, them.username + " is already in your party.");
	}
	if (pid !== null && memberIds(hub, pid).length >= MAX_PARTY) {
		return bad(400, "Your party is full (" + MAX_PARTY + " people).");
	}
	const notify = [];
	if (pid === null) {
		hub.sql.exec("INSERT INTO parties (leader, created) VALUES (?, ?)", me.id, t);
		pid = one(hub, "SELECT last_insert_rowid() AS id").id;
		hub.sql.exec("INSERT INTO party_members (account_id, party_id, joined) VALUES (?, ?, ?)", me.id, pid, t);
		tellParty(hub, pid, online, notify);
	}
	hub.sql.exec("INSERT INTO party_invites (party_id, from_id, to_id, created) VALUES (?, ?, ?, ?) "
		+ "ON CONFLICT(party_id, to_id) DO UPDATE SET from_id = excluded.from_id, created = excluded.created", pid, me.id,
		them.id, t);
	notify.push({ to: them.id, event: { type: "party-invite", from: me.username, party: pid,
		size: memberIds(hub, pid).length } });
	return ok({ ok: true, party: partyView(hub, pid, online) }, notify);
}

/** POST /api/party/accept { party }: joins (leaving any party you were in). */
export function accept(hub, me, body, t, online) {
	const pid = body && Number.isInteger(body.party) ? body.party : -1;
	const inv = one(hub, "SELECT from_id, created FROM party_invites WHERE party_id = ? AND to_id = ?", pid, me.id);
	if (!inv || t - inv.created > INVITE_MS || !one(hub, "SELECT id FROM parties WHERE id = ?", pid)) {
		hub.sql.exec("DELETE FROM party_invites WHERE party_id = ? AND to_id = ?", pid, me.id);
		return bad(404, "That invite has run out. Ask for a new one.");
	}
	if (memberIds(hub, pid).length >= MAX_PARTY) {
		return bad(400, "That party is full.");
	}
	const notify = [];
	const old = partyIdOf(hub, me.id);
	if (old !== null && old !== pid) {
		removeMember(hub, me.id, old);
		tellParty(hub, old, online, notify);
	}
	hub.sql.exec("DELETE FROM party_invites WHERE party_id = ? AND to_id = ?", pid, me.id);
	hub.sql.exec("INSERT OR REPLACE INTO party_members (account_id, party_id, joined, voice, muted) VALUES (?, ?, ?, 0, 0)",
		me.id, pid, t);
	tellParty(hub, pid, online, notify);
	return ok({ ok: true, party: partyView(hub, pid, online) }, notify);
}

/** POST /api/party/decline { party } */
export function decline(hub, me, body) {
	const pid = body && Number.isInteger(body.party) ? body.party : -1;
	const inv = one(hub, "SELECT from_id FROM party_invites WHERE party_id = ? AND to_id = ?", pid, me.id);
	hub.sql.exec("DELETE FROM party_invites WHERE party_id = ? AND to_id = ?", pid, me.id);
	const notify = inv ? [{ to: inv.from_id, event: { type: "party-declined", name: me.username } }] : [];
	return ok({ ok: true }, notify);
}

/** POST /api/party/leave */
export function leave(hub, me, body, t, online) {
	const pid = partyIdOf(hub, me.id);
	if (pid === null) {
		return ok({ ok: true, party: null });
	}
	removeMember(hub, me.id, pid);
	const notify = tellParty(hub, pid, online);
	for (const n of notify) {
		n.event.left = me.username;
	}
	return ok({ ok: true, party: null }, notify);
}

function leaderOnly(hub, me) {
	const pid = partyIdOf(hub, me.id);
	if (pid === null) {
		return { error: bad(400, "You're not in a party.") };
	}
	const p = one(hub, "SELECT leader FROM parties WHERE id = ?", pid);
	if (!p || p.leader !== me.id) {
		return { error: bad(403, "Only the party leader can do that.") };
	}
	return { pid };
}

/** POST /api/party/kick { name }: the leader takes someone out. */
export function kick(hub, me, body, t, online) {
	const l = leaderOnly(hub, me);
	if (l.error) {
		return l.error;
	}
	const them = byName(hub, body && body.name);
	if (!them || them.id === me.id || partyIdOf(hub, them.id) !== l.pid) {
		return bad(400, "They're not in your party.");
	}
	removeMember(hub, them.id, l.pid);
	const notify = tellParty(hub, l.pid, online);
	notify.push({ to: them.id, event: { type: "party", party: null, kicked: true, by: me.username } });
	return ok({ ok: true, party: partyView(hub, l.pid, online) }, notify);
}

/** POST /api/party/promote { name }: the leader hands over leading. */
export function promote(hub, me, body, t, online) {
	const l = leaderOnly(hub, me);
	if (l.error) {
		return l.error;
	}
	const them = byName(hub, body && body.name);
	if (!them || partyIdOf(hub, them.id) !== l.pid) {
		return bad(400, "They're not in your party.");
	}
	hub.sql.exec("UPDATE parties SET leader = ? WHERE id = ?", them.id, l.pid);
	return ok({ ok: true, party: partyView(hub, l.pid, online) }, tellParty(hub, l.pid, online));
}

const ADDRESS = /^wss?:\/\/[^\s]{1,200}$/i;

/**
 * POST /api/party/play { address, name }: the leader picked a server and
 * pressed Play; everyone else in the party gets told to join it too.
 */
export function play(hub, me, body, t, online) {
	const l = leaderOnly(hub, me);
	if (l.error) {
		return l.error;
	}
	const address = body && typeof body.address === "string" ? body.address.trim() : "";
	if (!ADDRESS.test(address)) {
		return bad(400, "That isn't a server address.");
	}
	const name = body && typeof body.name === "string" ? body.name.trim().slice(0, 64) : "";
	const notify = [];
	for (const id of memberIds(hub, l.pid)) {
		if (id !== me.id) {
			notify.push({ to: id, event: { type: "party-play", by: me.username, address, name: name || address } });
		}
	}
	return ok({ ok: true, told: notify.length }, notify);
}

/**
 * POST /api/party/chat { text }: a message to everyone in the party. Party
 * chat isn't kept on the server: it's passed on to whoever is in the party
 * right now (like talking in a lobby).
 */
export function chat(hub, me, body, t, online) {
	const pid = partyIdOf(hub, me.id);
	if (pid === null) {
		return bad(400, "You're not in a party.");
	}
	const text = body && typeof body.text === "string" ? body.text.replace(/[\u0000-\u001f]/g, " ").trim().slice(0, 200) : "";
	if (!text) {
		return bad(400, "Write something first.");
	}
	const notify = [];
	for (const id of memberIds(hub, pid)) {
		if (id !== me.id) {
			notify.push({ to: id, event: { type: "party-chat", from: me.username, text, at: t } });
		}
	}
	return ok({ ok: true, at: t }, notify);
}

/** POST /api/party/voice { voice, muted }: joining or leaving the party's voice chat, and the mute button. */
export function voice(hub, me, body, t, online) {
	const pid = partyIdOf(hub, me.id);
	if (pid === null) {
		return bad(400, "You're not in a party.");
	}
	const row = one(hub, "SELECT voice, muted FROM party_members WHERE account_id = ?", me.id);
	const v = body && typeof body.voice === "boolean" ? body.voice : !!row.voice;
	const m = body && typeof body.muted === "boolean" ? body.muted : !!row.muted;
	hub.sql.exec("UPDATE party_members SET voice = ?, muted = ? WHERE account_id = ?", v ? 1 : 0, m ? 1 : 0, me.id);
	return ok({ ok: true, party: partyView(hub, pid, online) }, tellParty(hub, pid, online));
}

/** When someone's game closes: they leave the voice chat (they stay in the party for a while). */
export function partyOffline(hub, id, online) {
	const pid = partyIdOf(hub, id);
	if (pid === null) {
		return [];
	}
	hub.sql.exec("UPDATE party_members SET voice = 0 WHERE account_id = ?", id);
	return tellParty(hub, pid, online);
}

/** When someone's game opens again: the party sees them online. */
export function partyOnline(hub, id, online) {
	const pid = partyIdOf(hub, id);
	return pid === null ? [] : tellParty(hub, pid, online);
}

/** For deleting an account: out of any party, invites gone. */
export function forgetParty(hub, id, online) {
	const pid = partyIdOf(hub, id);
	if (pid !== null) {
		removeMember(hub, id, pid);
	}
	hub.sql.exec("DELETE FROM party_invites WHERE from_id = ? OR to_id = ?", id, id);
	return pid === null ? [] : tellParty(hub, pid, online);
}
