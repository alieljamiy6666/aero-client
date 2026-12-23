// Aero Client server: the live connection. While the game is open it keeps
// one WebSocket to the hub, so messages, friend requests and calls arrive
// straight away, and friends can see who's online.
//
// Calls (voice and screen sharing) are set up through here: the two games
// swap their WebRTC "offer", "answer" and connection details through the
// hub, only between friends. The sound and picture itself then goes through
// a TURN relay (Cloudflare's), never straight between the two computers, so
// nobody sees anyone else's IP address.

import { areFriends, blockedEitherWay, friendsOf, accountByName, touchSeen } from "./social.js";
import { partyOffline, partyOnline, samePartyVoice } from "./party.js";

const MAX_FRAME = 16 * 1024; // a WebRTC offer is a few KB
const BURST = 200; // messages per 10 seconds per connection (connection details come in bursts)
const CALL_ID = /^[A-Za-z0-9_-]{6,40}$/;

/** A player connected: tell their friends they're online (if this is their first connection). */
export function liveOpened(hub, me) {
	touchSeen(hub, me.id, Date.now());
	if (hub.socketCount(me.id) === 1) {
		for (const f of friendsOf(hub, me.id)) {
			hub.liveSend(f, { type: "presence", name: me.username, online: true });
		}
		send(hub, partyOnline(hub, me.id, id => hub.socketCount(id) > 0));
	}
}

function send(hub, notify) {
	for (const n of notify) {
		hub.liveSend(n.to, n.event);
	}
}

/** A connection closed: tell friends they're offline if it was their last one. */
export function liveClosed(hub, me, remaining) {
	touchSeen(hub, me.id, Date.now());
	if (remaining === 0) {
		for (const f of friendsOf(hub, me.id)) {
			hub.liveSend(f, { type: "presence", name: me.username, online: false });
		}
		// out of the party's voice chat (still in the party for a while, shown offline)
		send(hub, partyOffline(hub, me.id, id => id !== me.id && hub.socketCount(id) > 0));
	}
}

/**
 * One message from a game. `conn` is { me: { id, username }, send(obj),
 * allow() } where allow() counts toward the burst limit.
 */
export function liveMessage(hub, conn, text) {
	if (typeof text !== "string" || text.length > MAX_FRAME) {
		return;
	}
	if (!conn.allow(BURST)) {
		return; // too many, too fast: dropped
	}
	let m;
	try {
		m = JSON.parse(text);
	} catch (e) {
		return;
	}
	if (!m || typeof m !== "object") {
		return;
	}
	const me = conn.me;
	switch (m.type) {
		case "ping":
			conn.send({ type: "pong" });
			return;
		case "call":
		case "call-answer":
		case "call-end":
		case "rtc": {
			if (typeof m.id !== "string" || !CALL_ID.test(m.id)) {
				return;
			}
			const them = accountByName(hub, m.to);
			if (!them || !areFriends(hub, me.id, them.id) || blockedEitherWay(hub, me.id, them.id)) {
				conn.send({ type: "call-failed", id: m.id, reason: "You can only call your friends." });
				return;
			}
			if (m.type === "call" && hub.socketCount(them.id) === 0) {
				conn.send({ type: "call-failed", id: m.id, reason: them.username + " isn't online right now." });
				return;
			}
			const out = { type: m.type, from: me.username, id: m.id };
			if (m.type === "call") {
				out.kind = m.kind === "screen" ? "screen" : "voice";
			} else if (m.type === "call-answer") {
				out.accept = m.accept === true;
				out.kind = m.kind === "screen" ? "screen" : "voice";
			} else if (m.type === "rtc") {
				if (!m.data || typeof m.data !== "object") {
					return;
				}
				out.data = m.data;
			}
			hub.liveSend(them.id, out);
			return;
		}
		case "world-invite":
		case "world-rtc":
		case "world-end": {
			// Host World: invites and connection details for a shared world, only between friends
			if (typeof m.id !== "string" || !CALL_ID.test(m.id)) {
				return;
			}
			const them = accountByName(hub, m.to);
			if (!them || !areFriends(hub, me.id, them.id) || blockedEitherWay(hub, me.id, them.id)) {
				return;
			}
			const out = { type: m.type, from: me.username, id: m.id };
			if (m.type === "world-invite") {
				out.world = typeof m.world === "string" ? m.world.slice(0, 64) : "";
			} else if (m.type === "world-rtc") {
				if (!m.data || typeof m.data !== "object") {
					return;
				}
				out.data = m.data;
			}
			hub.liveSend(them.id, out);
			return;
		}
		case "party-rtc": {
			// party voice chat: connection details, only between two people in the same party's voice chat
			const them = accountByName(hub, m.to);
			if (!them || !m.data || typeof m.data !== "object" || !samePartyVoice(hub, me.id, them.id)) {
				return;
			}
			hub.liveSend(them.id, { type: "party-rtc", from: me.username, data: m.data });
			return;
		}
		default:
			return;
	}
}
