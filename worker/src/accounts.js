// Aero Client server: account helpers (no storage here, just the rules).
//
// Passwords and recovery codes are never stored as text. They are run through
// PBKDF2-SHA256 with a random salt, and only that result is kept.

export const USERNAME_RULE = "3-16 letters, numbers or _";
const USERNAME_RE = /^[A-Za-z0-9_]{3,16}$/;
const RESERVED = new Set(["admin", "administrator", "aero", "aeroclient", "aero_client", "moderator", "mod", "owner",
	"staff", "system", "support", "server", "null", "undefined", "guest"]);

/** Returns an error message, or null if the username is OK. */
export function checkUsername(name) {
	if (typeof name !== "string" || !USERNAME_RE.test(name)) {
		return "Usernames are " + USERNAME_RULE + ".";
	}
	if (RESERVED.has(name.toLowerCase())) {
		return "That username is saved for Aero Client. Pick another one.";
	}
	return null;
}

/** Returns an error message, or null if the password is OK. */
export function checkPassword(pw, username) {
	if (typeof pw !== "string" || pw.length < 8) {
		return "Passwords need at least 8 characters.";
	}
	if (pw.length > 128) {
		return "That password is too long (128 characters at most).";
	}
	if (username && pw.toLowerCase() === String(username).toLowerCase()) {
		return "Your password can't be your username.";
	}
	return null;
}

const enc = new TextEncoder();

function b64(bytes) {
	let s = "";
	for (const b of bytes) {
		s += String.fromCharCode(b);
	}
	return btoa(s);
}

function unb64(text) {
	const s = atob(text);
	const out = new Uint8Array(s.length);
	for (let i = 0; i < s.length; i++) {
		out[i] = s.charCodeAt(i);
	}
	return out;
}

function b64url(bytes) {
	return b64(bytes).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

async function pbkdf2(secret, salt, iterations) {
	const key = await crypto.subtle.importKey("raw", enc.encode(secret), "PBKDF2", false, ["deriveBits"]);
	const bits = await crypto.subtle.deriveBits({ name: "PBKDF2", hash: "SHA-256", salt, iterations }, key, 256);
	return new Uint8Array(bits);
}

/** Scrambles a secret (password or recovery code) for storage: "pbkdf2$iterations$salt$hash". */
export async function hashSecret(secret, iterations) {
	const salt = crypto.getRandomValues(new Uint8Array(16));
	const hash = await pbkdf2(secret, salt, iterations);
	return "pbkdf2$" + iterations + "$" + b64(salt) + "$" + b64(hash);
}

/** True if the secret matches what was stored. Takes the same time whether it matches or not. */
export async function checkSecret(secret, stored) {
	const parts = String(stored || "").split("$");
	if (parts.length !== 4 || parts[0] !== "pbkdf2") {
		return false;
	}
	const iterations = parseInt(parts[1], 10);
	const want = unb64(parts[3]);
	const got = await pbkdf2(secret, unb64(parts[2]), iterations);
	if (got.length !== want.length) {
		return false;
	}
	let diff = 0;
	for (let i = 0; i < got.length; i++) {
		diff |= got[i] ^ want[i];
	}
	return diff === 0;
}

/** A new random session token (given to the player once) and its SHA-256 (what the server keeps). */
export async function newToken() {
	const token = b64url(crypto.getRandomValues(new Uint8Array(32)));
	return { token, hash: await sha256(token) };
}

export async function sha256(text) {
	const digest = await crypto.subtle.digest("SHA-256", enc.encode(text));
	return b64(new Uint8Array(digest));
}

// No 0/O, 1/I/L: easy to copy by hand.
const CODE_LETTERS = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";

/** A new recovery code like "K7QM-3XRA-9PZT-WD4H" (about 80 bits of randomness). */
export function newRecoveryCode() {
	const bytes = crypto.getRandomValues(new Uint8Array(16));
	let s = "";
	for (let i = 0; i < 16; i++) {
		if (i > 0 && i % 4 === 0) {
			s += "-";
		}
		s += CODE_LETTERS[bytes[i] % CODE_LETTERS.length];
	}
	return s;
}

/** Recovery codes typed in any way ("k7qm 3xra...") count the same. */
export function normalizeCode(code) {
	const s = String(code || "").toUpperCase().replace(/[^A-Z0-9]/g, "");
	return s.length === 16 ? s.replace(/(.{4})(?=.)/g, "$1-") : s;
}
