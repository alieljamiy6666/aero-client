// Aero Client server: pictures, GIFs and voice messages in chats.
//
// The game uploads the file first (it's kept "unattached", only its owner
// can see it), then sends a message that points to it. From then on only the
// people in that chat can download it. Files are small (1.5 MB at most), are
// checked to really be a picture or a recording, and go away with their
// message (only the newest 200 messages of a chat are kept, nothing older
// than 30 days). Uploads nobody sent within an hour are deleted.

export const MAX_MEDIA = 1536 * 1024;
const HOUR = 60 * 60 * 1000;

export const MEDIA_SCHEMA = `
CREATE TABLE IF NOT EXISTS media (
	id TEXT PRIMARY KEY,
	owner INTEGER NOT NULL,
	chat TEXT,
	kind TEXT NOT NULL,
	mime TEXT NOT NULL,
	data BLOB NOT NULL,
	size INTEGER NOT NULL,
	w INTEGER NOT NULL DEFAULT 0,
	h INTEGER NOT NULL DEFAULT 0,
	dur INTEGER NOT NULL DEFAULT 0,
	created INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS media_by_chat ON media(chat);`;

const KINDS = {
	image: ["image/png", "image/jpeg", "image/webp"],
	gif: ["image/gif"],
	voice: ["audio/webm", "audio/ogg", "audio/mp4", "audio/mpeg"],
	replay: ["application/x-aero-replay"],
	plan: ["application/x-aero-plan"],
};

function b64decode(s) {
	const bin = atob(s);
	const out = new Uint8Array(bin.length);
	for (let i = 0; i < bin.length; i++) {
		out[i] = bin.charCodeAt(i);
	}
	return out;
}

function b64encode(bytes) {
	let s = "";
	const chunk = 0x8000;
	for (let i = 0; i < bytes.length; i += chunk) {
		s += String.fromCharCode.apply(null, bytes.subarray(i, i + chunk));
	}
	return btoa(s);
}

/** True if the bytes really start like that kind of file. */
function looksRight(mime, b) {
	const at = (i, ...v) => v.every((x, k) => b[i + k] === x);
	switch (mime) {
		case "image/png":
			return at(0, 0x89, 0x50, 0x4e, 0x47);
		case "image/jpeg":
			return at(0, 0xff, 0xd8, 0xff);
		case "image/gif":
			return at(0, 0x47, 0x49, 0x46, 0x38);
		case "image/webp":
			return at(0, 0x52, 0x49, 0x46, 0x46) && at(8, 0x57, 0x45, 0x42, 0x50);
		case "audio/webm":
			return at(0, 0x1a, 0x45, 0xdf, 0xa3);
		case "audio/ogg":
			return at(0, 0x4f, 0x67, 0x67, 0x53);
		case "audio/mp4":
			return at(4, 0x66, 0x74, 0x79, 0x70);
		case "audio/mpeg":
			return at(0, 0x49, 0x44, 0x33) || (b[0] === 0xff && (b[1] & 0xe0) === 0xe0);
		default:
			return false;
	}
}

function newId() {
	const a = new Uint8Array(12);
	crypto.getRandomValues(a);
	return Array.from(a, x => "abcdefghijklmnopqrstuvwxyz0123456789"[x % 36]).join("");
}

/** Keeps a new upload (not in any chat yet). Returns { status, data }. */
export function upload(hub, me, body, t) {
	const kind = String(body.kind || "");
	const mime = String(body.mime || "").split(";")[0].trim().toLowerCase();
	if (!KINDS[kind] || !KINDS[kind].includes(mime)) {
		return { status: 400, data: { error: "That kind of file can't be sent. Try a PNG, JPG, GIF or WebP picture." } };
	}
	let bytes;
	try {
		bytes = b64decode(String(body.data || ""));
	} catch (e) {
		return { status: 400, data: { error: "That file didn't come through right." } };
	}
	if (bytes.length === 0) {
		return { status: 400, data: { error: "That file is empty." } };
	}
	if (bytes.length > MAX_MEDIA) {
		return { status: 413, data: { error: "That's too big. Pick a file under 1.5 MB." } };
	}
	if (!looksRight(mime, bytes)) {
		return { status: 400, data: { error: "That file isn't really a " + (kind === "voice" ? "recording" : "picture") + "." } };
	}
	// clean up uploads nobody sent
	hub.sql.exec("DELETE FROM media WHERE chat IS NULL AND created < ?", t - HOUR);
	const id = newId();
	const num = (v, max) => Math.max(0, Math.min(max, Math.floor(Number(v) || 0)));
	hub.sql.exec("INSERT INTO media (id, owner, chat, kind, mime, data, size, w, h, dur, created) VALUES "
		+ "(?, ?, NULL, ?, ?, ?, ?, ?, ?, ?, ?)", id, me.id, kind, mime, bytes, bytes.length, num(body.w, 10000),
		num(body.h, 10000), num(body.dur, 600000), t);
	return { status: 200, data: { id } };
}

/** The upload a message points to, if it's yours and not sent yet; null otherwise. */
export function claim(hub, me, id) {
	if (typeof id !== "string" || !/^[a-z0-9]{12}$/.test(id)) {
		return null;
	}
	return hub.sql.exec("SELECT id, kind, w, h, dur FROM media WHERE id = ? AND owner = ? AND chat IS NULL", id, me.id)
		.toArray()[0] || null;
}

export function attach(hub, id, chat) {
	hub.sql.exec("UPDATE media SET chat = ? WHERE id = ?", chat, id);
}

/** What a message's picture or recording is, for the game: { id, kind, w, h, dur }, or null. */
export function info(hub, id) {
	if (!id) {
		return null;
	}
	const r = hub.sql.exec("SELECT id, kind, w, h, dur FROM media WHERE id = ?", id).toArray()[0];
	return r ? { id: r.id, kind: r.kind, w: r.w, h: r.h, dur: r.dur } : null;
}

/** Removes files whose messages are gone. */
export function prune(hub, chat, t) {
	hub.sql.exec("DELETE FROM media WHERE chat = ? AND id NOT IN (SELECT media FROM messages WHERE chat = ? AND media IS "
		+ "NOT NULL)", chat, chat);
	hub.sql.exec("DELETE FROM media WHERE created < ?", t - 31 * 24 * HOUR);
}

/** Downloads a file, for someone in its chat (or its owner). `canSee(chat)` says if they're in that chat. */
export function download(hub, me, id, canSee) {
	if (typeof id !== "string" || !/^[a-z0-9]{12}$/.test(id)) {
		return { status: 404, data: { error: "Not found." } };
	}
	const r = hub.sql.exec("SELECT owner, chat, kind, mime, data FROM media WHERE id = ?", id).toArray()[0];
	if (!r || !(r.owner === me.id || (r.chat && canSee(r.chat)))) {
		return { status: 404, data: { error: "That isn't there any more." } };
	}
	const bytes = r.data instanceof Uint8Array ? r.data : new Uint8Array(r.data);
	return { status: 200, data: { kind: r.kind, mime: r.mime, data: b64encode(bytes) } };
}

export function forgetMedia(hub, id) {
	hub.sql.exec("DELETE FROM media WHERE owner = ?", id);
}
