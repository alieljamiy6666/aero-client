// Aero+: lets Aero players on the same Minecraft server see each other's
// Aero cosmetics and the Aero badge.
//
// Each logged-in player sends one small request a minute while they're on a
// multiplayer server. The game sends a hash of the server address (never the
// address itself), its in-game name and the cosmetics it's wearing, and gets
// back the other Aero players on the same server. Players who turn off
// "Share My Look" are removed straight away and never stored.

const FRESH_MS = 3 * 60 * 1000; // a player counts as "here" for 3 minutes after their last request
const MAX_PLAYERS = 200; // most other players sent back
const COSMETIC = /^[A-Za-z0-9 _-]{1,32}$/;
const MC_NAME = /^[A-Za-z0-9_]{1,16}$/;
const SERVER_HASH = /^[a-f0-9]{64}$/;

export const PRESENCE_SCHEMA = `
CREATE TABLE IF NOT EXISTS presence (
	account_id INTEGER PRIMARY KEY,
	server_hash TEXT NOT NULL,
	mc_name TEXT NOT NULL,
	cape TEXT,
	hat TEXT,
	wings TEXT,
	updated INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS presence_by_server ON presence(server_hash, updated);`;

function cosmetic(v) {
	return typeof v === "string" && COSMETIC.test(v) ? v : null;
}

/**
 * Body: { server: <sha-256 hex>, name: <in-game name>, share: bool, cape, hat, wings }.
 * Returns { players: [{ name, cape, hat, wings }] } for the other Aero players on that server.
 */
export function presence(hub, me, body, t) {
	const server = typeof body.server === "string" ? body.server.toLowerCase() : "";
	const name = typeof body.name === "string" ? body.name : "";
	if (!SERVER_HASH.test(server) || !MC_NAME.test(name)) {
		return { status: 400, data: { error: "That request didn't make sense." } };
	}
	hub.sql.exec("DELETE FROM presence WHERE updated < ?", t - FRESH_MS);
	if (body.share === false) {
		hub.sql.exec("DELETE FROM presence WHERE account_id = ?", me.id);
	} else {
		hub.sql.exec("INSERT INTO presence (account_id, server_hash, mc_name, cape, hat, wings, updated) "
			+ "VALUES (?, ?, ?, ?, ?, ?, ?) ON CONFLICT(account_id) DO UPDATE SET server_hash = excluded.server_hash, "
			+ "mc_name = excluded.mc_name, cape = excluded.cape, hat = excluded.hat, wings = excluded.wings, "
			+ "updated = excluded.updated", me.id, server, name, cosmetic(body.cape), cosmetic(body.hat),
			cosmetic(body.wings), t);
	}
	const rows = hub.sql.exec("SELECT mc_name, cape, hat, wings FROM presence WHERE server_hash = ? AND account_id != ? "
		+ "AND updated >= ? ORDER BY updated DESC LIMIT ?", server, me.id, t - FRESH_MS, MAX_PLAYERS).toArray();
	return {
		status: 200,
		data: {
			every: 60,
			players: rows.map(r => ({ name: r.mc_name, cape: r.cape, hat: r.hat, wings: r.wings })),
		},
	};
}

/** Forget this account's presence (it logged out or was deleted). */
export function forgetPresence(hub, accountId) {
	hub.sql.exec("DELETE FROM presence WHERE account_id = ?", accountId);
}
