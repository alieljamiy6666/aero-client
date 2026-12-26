// Aero Client: the built-in network (no Aero server needed).
//
// Accounts, friends, chats, group chats, pictures, voice messages, the Friends
// Party and the "ringing" for calls all work through free public Nostr relays.
// Everything private is locked (encrypted) here, in the player's browser,
// before it leaves:
//   - Your account key is random. It's kept on the relays only locked with
//     your password (and once more with your recovery code), so your password
//     never leaves this computer and the relays can't open it.
//   - Chats are locked with a key only you and your friend can work out
//     (elliptic-curve Diffie-Hellman), groups and parties with their own key.
//   - Each message is sent under a throwaway identity with an "address" (tag)
//     that only means something to the people in that chat, so the relays
//     can't see who is talking to whom.
// Public on the relays: your name, your friend code and which built-in skin
// you use (so friends can find you). Nothing else.
//
// To the game this looks just like the Aero server: AeroNet.start() takes the
// same requests (/api/login, /api/social, ...) and AeroNet.live*() gives the
// same live events, so the Java side barely changes.
(function (root) {
	"use strict";

	// ---------------- bytes ----------------

	const te = new TextEncoder(), td = new TextDecoder();
	const utf8 = s => te.encode(s);
	const unutf8 = b => td.decode(b);
	const hex = b => Array.from(b, x => x.toString(16).padStart(2, "0")).join("");
	const unhex = h => {
		const out = new Uint8Array(h.length / 2);
		for (let i = 0; i < out.length; i++) out[i] = parseInt(h.substr(i * 2, 2), 16);
		return out;
	};
	const concat = (...arrs) => {
		let n = 0;
		for (const a of arrs) n += a.length;
		const out = new Uint8Array(n);
		let o = 0;
		for (const a of arrs) { out.set(a, o); o += a.length; }
		return out;
	};
	const b64 = b => {
		let s = "";
		for (let i = 0; i < b.length; i += 0x8000) s += String.fromCharCode.apply(null, b.subarray(i, i + 0x8000));
		return btoa(s);
	};
	const unb64 = s => {
		const bin = atob(s);
		const out = new Uint8Array(bin.length);
		for (let i = 0; i < bin.length; i++) out[i] = bin.charCodeAt(i);
		return out;
	};
	const rand = n => {
		const b = new Uint8Array(n);
		root.crypto.getRandomValues(b);
		return b;
	};
	const bigOf = b => BigInt("0x" + (hex(b) || "0"));
	const bytesOf = (x, n = 32) => unhex(x.toString(16).padStart(n * 2, "0"));
	const now = () => Date.now();
	const secs = () => Math.floor(Date.now() / 1000);

	// ---------------- secp256k1 (for BIP-340 signatures and shared keys) ----------------

	const P = 0xFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFEFFFFFC2Fn;
	const N = 0xFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFEBAAEDCE6AF48A03BBFD25E8CD0364141n;
	const G = [0x79BE667EF9DCBBAC55A06295CE870B07029BFCDB2DCE28D959F2815B16F81798n,
		0x483ADA7726A3C4655DA4FBFC0E1108A8FD17B448A68554199C47D08FFB10D4B8n, 1n];
	const mod = (a, m = P) => { const r = a % m; return r >= 0n ? r : r + m; };
	const pow = (b, e, m = P) => {
		let r = 1n;
		b = mod(b, m);
		while (e > 0n) {
			if (e & 1n) r = r * b % m;
			b = b * b % m;
			e >>= 1n;
		}
		return r;
	};
	const inv = (a, m = P) => {
		let lm = 1n, hm = 0n, low = mod(a, m), high = m;
		while (low > 1n) {
			const r = high / low;
			[lm, low, hm, high] = [hm - lm * r, high - low * r, lm, low];
		}
		return mod(lm, m);
	};
	// points in Jacobian coordinates [X, Y, Z]; Z = 0 is "no point"
	function dbl(p) {
		const [X, Y, Z] = p;
		if (Z === 0n || Y === 0n) return [0n, 1n, 0n];
		const A = X * X % P, B = Y * Y % P, C = B * B % P;
		const D = mod(2n * (mod((X + B) * (X + B) - A - C)));
		const E = 3n * A % P, F = E * E % P;
		const X3 = mod(F - 2n * D);
		return [X3, mod(E * (D - X3) - 8n * C), 2n * Y * Z % P];
	}
	function add(p, q) {
		if (p[2] === 0n) return q;
		if (q[2] === 0n) return p;
		const Z1Z1 = p[2] * p[2] % P, Z2Z2 = q[2] * q[2] % P;
		const U1 = p[0] * Z2Z2 % P, U2 = q[0] * Z1Z1 % P;
		const S1 = p[1] * q[2] % P * Z2Z2 % P, S2 = q[1] * p[2] % P * Z1Z1 % P;
		if (U1 === U2) return S1 === S2 ? dbl(p) : [0n, 1n, 0n];
		const H = mod(U2 - U1), I = 4n * H * H % P, J = H * I % P, r = mod(2n * (S2 - S1)), V = U1 * I % P;
		const X3 = mod(r * r - J - 2n * V);
		return [X3, mod(r * (V - X3) - 2n * S1 * J), mod(((p[2] + q[2]) ** 2n - Z1Z1 - Z2Z2) * H)];
	}
	function mul(p, k) {
		let r = [0n, 1n, 0n];
		let a = p;
		while (k > 0n) {
			if (k & 1n) r = add(r, a);
			a = dbl(a);
			k >>= 1n;
		}
		return r;
	}
	// k * G with a table made once (64 rows of 16 points): about 4x faster than mulG(k), for Chromebooks
	let GTAB = null;
	function mulG(k) {
		if (!GTAB) {
			GTAB = [];
			let base = G;
			for (let w = 0; w < 64; w++) {
				const row = [[0n, 1n, 0n]];
				for (let j = 1; j < 16; j++) row.push(add(row[j - 1], base));
				GTAB.push(row);
				for (let d = 0; d < 4; d++) base = dbl(base);
			}
		}
		let r = [0n, 1n, 0n];
		for (let w = 0; k > 0n; w++, k >>= 4n) {
			const j = Number(k & 15n);
			if (j) r = add(r, GTAB[w][j]);
		}
		return r;
	}
	function affine(p) {
		if (p[2] === 0n) return null;
		const zi = inv(p[2]), zi2 = zi * zi % P;
		return [p[0] * zi2 % P, p[1] * zi2 % P * zi % P];
	}
	function lift(x) {
		if (x >= P) throw new Error("bad point");
		const c = mod(x * x % P * x + 7n);
		const y = pow(c, (P + 1n) / 4n);
		if (y * y % P !== c) throw new Error("bad point");
		return [x, (y & 1n) === 0n ? y : P - y, 1n];
	}

	// ---------------- hashing and locking (the browser's own WebCrypto) ----------------

	const subtle = root.crypto && root.crypto.subtle;
	const sha256 = async b => new Uint8Array(await subtle.digest("SHA-256", b));
	const hmac = async (key, data) => {
		const k = await subtle.importKey("raw", key, { name: "HMAC", hash: "SHA-256" }, false, ["sign"]);
		return new Uint8Array(await subtle.sign("HMAC", k, data));
	};
	const hkdf = async (ikm, info, len = 32) => {
		const k = await subtle.importKey("raw", ikm, "HKDF", false, ["deriveBits"]);
		return new Uint8Array(await subtle.deriveBits({ name: "HKDF", hash: "SHA-256", salt: utf8("aeroclient-v1"),
			info: utf8(info) }, k, len * 8));
	};
	const pbkdf2 = async (password, salt) => {
		const k = await subtle.importKey("raw", utf8(password), "PBKDF2", false, ["deriveBits"]);
		return new Uint8Array(await subtle.deriveBits({ name: "PBKDF2", hash: "SHA-256", salt: utf8(salt),
			iterations: 210000 }, k, 256));
	};
	const keyCache = new Map();
	async function aesKey(raw) {
		const id = hex(raw);
		let k = keyCache.get(id);
		if (!k) {
			k = await subtle.importKey("raw", raw, "AES-GCM", false, ["encrypt", "decrypt"]);
			if (keyCache.size > 500) keyCache.clear();
			keyCache.set(id, k);
		}
		return k;
	}
	/** Locks bytes with a 32-byte key: base64(iv + locked). */
	async function lock(raw, data) {
		const iv = rand(12);
		const ct = new Uint8Array(await subtle.encrypt({ name: "AES-GCM", iv }, await aesKey(raw), data));
		return b64(concat(iv, ct));
	}
	/** Opens what lock() made; throws if the key is wrong or it was changed. */
	async function unlock(raw, text) {
		const all = unb64(text);
		return new Uint8Array(await subtle.decrypt({ name: "AES-GCM", iv: all.subarray(0, 12) }, await aesKey(raw),
			all.subarray(12)));
	}
	const lockJson = (raw, obj) => lock(raw, utf8(JSON.stringify(obj)));
	const unlockJson = async (raw, text) => JSON.parse(unutf8(await unlock(raw, text)));

	// ---------------- BIP-340 (Schnorr) signatures, as Nostr uses ----------------

	const tagHashes = new Map();
	async function taggedHash(tag, ...msgs) {
		let t = tagHashes.get(tag);
		if (!t) {
			t = await sha256(utf8(tag));
			tagHashes.set(tag, t);
		}
		return sha256(concat(t, t, ...msgs));
	}
	function pubOf(sk32) {
		const d = bigOf(sk32);
		if (d <= 0n || d >= N) throw new Error("bad key");
		return bytesOf(affine(mulG(d))[0]);
	}
	async function sign(msg, sk32) {
		const d0 = bigOf(sk32);
		const Pt = affine(mulG(d0));
		const d = (Pt[1] & 1n) === 0n ? d0 : N - d0;
		const px = bytesOf(Pt[0]);
		const t = bytesOf(d ^ bigOf(await taggedHash("BIP0340/aux", rand(32))));
		const k0 = bigOf(await taggedHash("BIP0340/nonce", t, px, msg)) % N;
		if (k0 === 0n) throw new Error("bad nonce");
		const R = affine(mulG(k0));
		const k = (R[1] & 1n) === 0n ? k0 : N - k0;
		const rx = bytesOf(R[0]);
		const e = bigOf(await taggedHash("BIP0340/challenge", rx, px, msg)) % N;
		return concat(rx, bytesOf(mod(k + e * d, N)));
	}
	async function verify(sig, msg, pk32) {
		try {
			const Pt = lift(bigOf(pk32));
			const r = bigOf(sig.subarray(0, 32)), s = bigOf(sig.subarray(32, 64));
			if (r >= P || s >= N) return false;
			const e = bigOf(await taggedHash("BIP0340/challenge", sig.subarray(0, 32), pk32, msg)) % N;
			const R = affine(add(mulG(s), mul(Pt, N - e)));
			return !!R && (R[1] & 1n) === 0n && R[0] === r;
		} catch (err) {
			return false;
		}
	}
	/** A throwaway signer whose point is worked out once: for many small live events (voice, screen pictures). */
	function fastSigner() {
		const sk = newSecret(), d0 = bigOf(sk), Pt = affine(mulG(d0));
		return { pub: hex(bytesOf(Pt[0])), px: bytesOf(Pt[0]), d: (Pt[1] & 1n) === 0n ? d0 : N - d0 };
	}
	async function signFast(msg, sg) {
		const t = bytesOf(sg.d ^ bigOf(await taggedHash("BIP0340/aux", rand(32))));
		const k0 = bigOf(await taggedHash("BIP0340/nonce", t, sg.px, msg)) % N;
		if (k0 === 0n) throw new Error("bad nonce");
		const R = affine(mulG(k0));
		const k = (R[1] & 1n) === 0n ? k0 : N - k0;
		const rx = bytesOf(R[0]);
		const e = bigOf(await taggedHash("BIP0340/challenge", rx, sg.px, msg)) % N;
		return concat(rx, bytesOf(mod(k + e * sg.d, N)));
	}
	async function fastEvent(sg, kind, tags, content) {
		const created_at = secs();
		const id = hex(await sha256(utf8(JSON.stringify([0, sg.pub, created_at, kind, tags, content]))));
		return { id, pubkey: sg.pub, created_at, kind, tags, content, sig: hex(await signFast(unhex(id), sg)) };
	}
	/** The shared secret of my key and their public key (x of sk * their point). */
	function ecdh(sk32, pk32) {
		return bytesOf(affine(mul(lift(bigOf(pk32)), bigOf(sk32)))[0]);
	}
	function newSecret() {
		for (;;) {
			const sk = rand(32), d = bigOf(sk);
			if (d > 0n && d < N) return sk;
		}
	}

	// ---------------- Nostr events ----------------

	async function makeEvent(sk32, kind, tags, content, at) {
		const pubkey = hex(pubOf(sk32));
		const created_at = at || secs();
		const id = hex(await sha256(utf8(JSON.stringify([0, pubkey, created_at, kind, tags, content]))));
		const sig = hex(await sign(unhex(id), sk32));
		return { id, pubkey, created_at, kind, tags, content, sig };
	}
	async function eventOk(ev) {
		if (!ev || typeof ev.id !== "string" || typeof ev.pubkey !== "string" || typeof ev.sig !== "string") return false;
		const id = hex(await sha256(utf8(JSON.stringify([0, ev.pubkey, ev.created_at, ev.kind, ev.tags, ev.content]))));
		return id === ev.id && verify(unhex(ev.sig), unhex(ev.id), unhex(ev.pubkey));
	}
	const tagOf = (ev, name) => { const t = (ev.tags || []).find(x => x[0] === name); return t ? t[1] : null; };

	// export the pieces the tests check
	const crypto_ = { pubOf, sign, verify, ecdh, sha256, hex, unhex, lock, unlock, makeEvent, eventOk, pbkdf2, hkdf, hmac,
		fastSigner, fastEvent };

	// ---------------- the relays ----------------

	// the free public relays (checked by tests/net/publiccheck.mjs, and the "Relay check" workflow for new ones):
	// the last two are backups, so one or two being down or saying "slow down" doesn't stop anything
	const DEFAULT_RELAYS = ["wss://relay.damus.io", "wss://nos.lol", "wss://relay.primal.net", "wss://nostr.mom",
		"wss://relay.snort.social", "wss://offchain.pub", "wss://nostr.bitcoiner.social"];

	function RelayPool(urls, log) {
		const relays = urls.map(url => ({ url, ws: null, open: false, backoff: 2000, retryAt: 0, queue: [], tries: 0, fails: 0 }));
		let lastReject = ""; // why a relay last said no to a message (like "rate-limited: slow down")
		const subs = new Map(); // id -> { filters, onEvent, onEose, seen:Set, eose:Set }
		const waiting = new Map(); // event id -> { resolve, timer, oks }
		let closed = false;
		let seq = 0;

		function send(r, msg) {
			const text = JSON.stringify(msg);
			if (r.open) {
				try { r.ws.send(text); return true; } catch (e) { return false; }
			}
			if (r.queue.length < 300) r.queue.push(text);
			return false;
		}
		function connect(r) {
			if (closed || r.ws) return;
			let ws;
			try {
				ws = new root.WebSocket(r.url);
			} catch (e) {
				r.retryAt = now() + r.backoff;
				return;
			}
			r.ws = ws;
			r.tries++;
			ws.onopen = () => {
				r.open = true;
				r.fails = 0;
				r.backoff = 2000;
				for (const [id, s] of subs) ws.send(JSON.stringify(["REQ", id, ...s.filters]));
				const q = r.queue;
				r.queue = [];
				for (const t of q) { try { ws.send(t); } catch (e) {} }
			};
			ws.onmessage = m => {
				let msg;
				try { msg = JSON.parse(typeof m.data === "string" ? m.data : unutf8(new Uint8Array(m.data))); } catch (e) { return; }
				if (!Array.isArray(msg)) return;
				if (msg[0] === "EVENT") {
					const s = subs.get(msg[1]);
					const ev = msg[2];
					if (s && ev && typeof ev.id === "string" && !s.seen.has(ev.id)) {
						s.seen.add(ev.id);
						try { s.onEvent(ev, r.url); } catch (e) { log("event handler: " + e); }
					}
				} else if (msg[0] === "EOSE") {
					const s = subs.get(msg[1]);
					if (s && !s.eose.has(r.url)) {
						s.eose.add(r.url);
						if (s.onEose && s.eose.size >= openCount()) { const f = s.onEose; s.onEose = null; f(); }
					}
				} else if (msg[0] === "OK") {
					if (!msg[2] && /rate|slow|limit/i.test(String(msg[3] || ""))) r.slowUntil = now() + 30000;
					const w = waiting.get(msg[1]);
					if (w) {
						if (msg[2]) {
							clearTimeout(w.timer);
							waiting.delete(msg[1]);
							w.resolve(true);
						} else if ((lastReject = String(msg[3] || "")), ++w.fails >= openCount()) {
							clearTimeout(w.timer);
							waiting.delete(msg[1]);
							w.resolve(false);
						}
					}
				} else if (msg[0] === "CLOSED") {
					const s = subs.get(msg[1]);
					if (s && s.onEose && !s.eose.has(r.url)) {
						s.eose.add(r.url);
						if (s.eose.size >= openCount()) { const f = s.onEose; s.onEose = null; f(); }
					}
				}
			};
			const gone = () => {
				if (r.ws !== ws) return;
				if (!r.open) r.fails++; // never opened: blocked, down or too slow
				r.ws = null;
				r.open = false;
				r.retryAt = now() + r.backoff;
				r.backoff = Math.min(60000, r.backoff * 2);
				// a relay going away shouldn't hold up anyone waiting for it
				for (const s of subs.values()) {
					if (s.onEose && s.eose.size >= openCount()) { const f = s.onEose; s.onEose = null; f(); }
				}
			};
			ws.onclose = gone;
			ws.onerror = gone;
		}
		function openCount() {
			let n = 0;
			for (const r of relays) if (r.open) n++;
			return Math.max(1, n);
		}
		const timer = setInterval(() => {
			for (const r of relays) if (!r.ws && now() >= r.retryAt) connect(r);
		}, 1000);
		for (const r of relays) connect(r);

		return {
			connected: () => relays.filter(r => r.open).length,
			/** Each relay: is it open, and how many tries in a row failed (for "which relays can't I reach?"). */
			status: () => relays.map(r => ({ url: r.url, open: r.open, tries: r.tries, fails: r.fails })),
			lastReject: () => lastReject,
			/** Sends an event to every relay. Resolves true once one says OK (false if none does in 8 s). */
			publish(ev) {
				return new Promise(resolve => {
					const w = { resolve, fails: 0, timer: setTimeout(() => { waiting.delete(ev.id); resolve(false); }, 8000) };
					waiting.set(ev.id, w);
					for (const r of relays) send(r, ["EVENT", ev]);
				});
			},
			/**
			 * Sends an event to a few open relays without waiting for an answer: for voice and screen pictures (many
			 * small live events, so not to every relay). A relay that's behind gets skipped (old sound is no use).
			 */
			publishSome(ev, n, start) {
				const text = JSON.stringify(["EVENT", ev]);
				let sent = 0;
				for (let i = 0; i < relays.length && sent < n; i++) {
					const r = relays[((start || 0) + i) % relays.length];
					if (!r.open || (r.ws.bufferedAmount || 0) > 200000 || (r.slowUntil || 0) > now()) continue;
					try { r.ws.send(text); sent++; } catch (e) {}
				}
				return sent;
			},
			/** Keeps a subscription open (on every relay, also after reconnecting). */
			sub(filters, onEvent, onEose) {
				const id = "a" + (++seq).toString(36) + hex(rand(3));
				subs.set(id, { filters, onEvent, onEose, seen: new Set(), eose: new Set() });
				for (const r of relays) send(r, ["REQ", id, ...filters]);
				return {
					id,
					close() {
						subs.delete(id);
						for (const r of relays) if (r.open) send(r, ["CLOSE", id]);
					},
				};
			},
			/** Asks every relay once; resolves with what came back (after all say "that's all", or 4 s). */
			query(filters, wait = 4000) {
				return new Promise(resolve => {
					const got = [];
					let done = false;
					let s = null;
					const finish = () => {
						if (done) return;
						done = true;
						clearTimeout(t);
						if (s) s.close();
						resolve(got);
					};
					const t = setTimeout(finish, wait);
					s = this.sub(filters, ev => got.push(ev), () => setTimeout(finish, 150));
				});
			},
			close() {
				closed = true;
				clearInterval(timer);
				for (const r of relays) {
					if (r.ws) { try { r.ws.close(); } catch (e) {} }
					r.ws = null;
					r.open = false;
				}
				subs.clear();
			},
		};
	}

	root.AeroNetCrypto = crypto_;
	const parts = { RelayPool, DEFAULT_RELAYS, lock, unlock, lockJson, unlockJson, hkdf, hmac, sha256, pbkdf2,
		hex, unhex, b64, unb64, utf8, unutf8, rand, concat, newSecret, pubOf, ecdh, sign, verify, makeEvent, eventOk,
		tagOf, now, secs, fastSigner, fastEvent };
	root.AeroNetParts = parts;

	// =====================================================================
	// The service: answers the game the way the Aero server would
	// =====================================================================

	const KIND_MSG = 4444, KIND_CHUNK = 4445, KIND_LIVE = 24444, KIND_APP = 30078;
	const VOICE_RELAYS = 3; // voice goes to this many relays (not all: it's many small events)
	const voiceListeners = [];
	const NAME_RE = /^[A-Za-z0-9_]{3,16}$/;
	const MAX_FRIENDS = 200, MAX_TEXT = 500, MAX_GROUP = 24, MAX_GROUPS = 20, MAX_PARTY = 8, PAGE = 50;
	const MAX_MEDIA = 1536 * 1024, CHUNK = 24 * 1024;
	const SKINS = 29;
	const BEAT_MS = 45000, AWAY_MS = 120000;
	const PARTY_BEAT_MS = 15000, PARTY_AWAY_MS = 45000, PARTY_DROP_MS = 10 * 60000;
	const B32 = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // no 0/O or 1/I to mix up

	const log = m => { try { console.log("[aeronet] " + m); } catch (e) {} };
	const lower = s => String(s || "").toLowerCase();
	const sleep = ms => new Promise(r => setTimeout(r, ms));
	const clean = (s, max) => typeof s !== "string" ? "" : s.replace(/[\u0000-\u0008\u000b-\u001f\u007f]/g, "")
		.replace(/\u00a7/g, "").trim().slice(0, max);
	const randInt = () => 1 + Math.floor(Math.random() * 2147483646);
	const newMsgId = () => now() * 1000 + Math.floor(Math.random() * 1000);
	const ok = data => ({ status: 200, data: Object.assign({ ok: true }, data || {}) });
	const bad = (status, error) => ({ status, data: { error } });
	/**
	 * What to say when the relays didn't take a message. Nothing open: the network can't reach any of them (a
	 * school or work filter, no internet, or very slow Wi-Fi). Open but saying no: usually "slow down".
	 */
	function offline() {
		const p = pool;
		const st = p ? p.status() : [];
		if (!p || !p.connected()) {
			const names = st.map(r => r.url.replace(/^wss?:\/\//, "")).join(", ");
			log("no relay answered: " + st.map(r => r.url + " (" + r.tries + " tries)").join(", "));
			return { status: 0, data: { error: "Can't reach the relays (0 of " + (st.length || 5) + "). This network may block them,"
				+ " like school networks sometimes do. Try again or try another network.", detail: "Couldn't reach: " + names + ".",
				relays: st, reach: 0 } };
		}
		const why = p.lastReject();
		if (/rate|slow|limit/i.test(why)) {
			return { status: 0, data: { error: "The relays are busy and asked us to slow down. Wait a minute and try again.",
				relays: st, reach: p.connected() } };
		}
		return { status: 0, data: { error: "The relays didn't take it" + (why ? " (" + why.slice(0, 60) + ")" : "")
			+ ". Try again in a minute.", relays: st, reach: p.connected() } };
	}

	function relayList() {
		try {
			const v = root.localStorage && root.localStorage.getItem("aeroRelays");
			if (v) {
				const l = v.split(/[\s,]+/).filter(u => /^wss?:\/\//.test(u));
				if (l.length) return l;
			}
		} catch (e) {}
		return root.AERO_RELAYS || DEFAULT_RELAYS;
	}
	let pool = null;
	function getPool() {
		if (!pool) pool = RelayPool(relayList(), log);
		return pool;
	}
	async function connected(ms = 7000) {
		const p = getPool(), end = now() + ms;
		while (p.connected() === 0 && now() < end) await sleep(100);
		return p.connected() > 0;
	}

	// ---------------- keys ----------------

	async function scalarFrom(seed, info) {
		for (let i = 0; ; i++) {
			const k = await hkdf(seed, info + (i ? "|" + i : ""));
			const d = bigOf(k);
			if (d > 0n && d < N) return k;
		}
	}
	/** The keys that come from a name + password (or recovery code): they only find and open your account box. */
	async function boxKeys(name, secret, what) {
		const seed = await pbkdf2(secret, "aeroclient-" + what + "|" + lower(name));
		const sk = await scalarFrom(seed, what + "-sign");
		return { sk, pk: hex(pubOf(sk)), lock: await hkdf(seed, what + "-lock") };
	}
	function newRecoveryCode() {
		const b = rand(12);
		let s = "";
		for (let i = 0; i < 12; i++) {
			s += B32[b[i] % 32];
			if (i % 4 === 3 && i < 11) s += "-";
		}
		return s;
	}
	const normCode = c => String(c || "").toUpperCase().replace(/[^A-Z0-9]/g, "");
	/**
	 * Your friend code: 5 numbers that come from your account's key (which is random), like Ali_93028.
	 * Names aren't unique here, so the code tells two "Sam"s apart; it can't be copied onto another
	 * account, because it comes from the key itself.
	 */
	const codeOf = pk => String(parseInt(String(pk).slice(0, 8), 16) % 100000).padStart(5, "0");
	async function friendCode(pk) {
		return codeOf(pk);
	}
	/** The 6-letter codes from before 2.10.2 (Ali#K7Q2M9): still found, so old profiles keep working. */
	async function oldFriendCode(pk) {
		const h = await sha256(utf8("aero-code|" + pk));
		let s = "";
		for (let i = 0; i < 6; i++) s += B32[h[i] % 32];
		return s;
	}
	const withCode = (name, code) => name + "_" + code;
	/**
	 * What someone typed: "Sam", "Sam_12345" (name and friend code) or the old "Sam#K7Q2M9".
	 * "plain" is set when it could also just be a name (names can have _ and numbers in them).
	 */
	function splitCode(raw) {
		raw = String(raw || "").trim();
		let m = /^(.+)#([A-Za-z0-9]{4,8})$/.exec(raw);
		if (m) return { name: m[1], code: normCode(m[2]), plain: "" };
		m = /^(.+)_(\d{5})$/.exec(raw);
		if (m && NAME_RE.test(m[1])) return { name: m[1], code: m[2], plain: NAME_RE.test(raw) ? raw : "" };
		return { name: raw, code: "", plain: "" };
	}
	/** Does this account (key pk, stored code c) have this code? New 5-number codes, or an old stored one. */
	const codeMatches = (pk, c, code) => !code || codeOf(pk) === code || (!!c && c === code);
	const inboxTag = async pk => hex(await sha256(utf8("aero-inbox|" + pk)));
	const tagFrom = async (key, what) => hex(await hmac(key, utf8(what)));

	// ---------------- app data on the relays (kind 30078, newest one counts) ----------------

	const lastAt = new Map();
	function nextAt(pk, d) {
		const k = pk + "|" + d;
		const at = Math.max(secs(), (lastAt.get(k) || 0) + 1);
		lastAt.set(k, at);
		return at;
	}
	async function latestApp(author, d, wait) {
		const evs = await getPool().query([{ kinds: [KIND_APP], authors: [author], "#d": [d] }], wait);
		let best = null;
		for (const ev of evs) {
			if (ev.pubkey !== author || tagOf(ev, "d") !== d) continue;
			if (best && ev.created_at <= best.created_at) continue;
			if (!(await eventOk(ev))) continue;
			best = ev;
		}
		if (best) lastAt.set(author + "|" + d, Math.max(lastAt.get(author + "|" + d) || 0, best.created_at));
		return best;
	}
	async function publishApp(sk, d, content, extraTags) {
		const pk = hex(pubOf(sk));
		const ev = await makeEvent(sk, KIND_APP, [["d", d]].concat(extraTags || []), content, nextAt(pk, d));
		return getPool().publish(ev);
	}
	async function findProfiles(name) {
		const evs = await getPool().query([{ kinds: [KIND_APP], "#d": ["aeroclient/profile"], "#n": [lower(name)] }], 5000);
		const byPk = new Map();
		for (const ev of evs) {
			const prev = byPk.get(ev.pubkey);
			if (prev && prev.created_at >= ev.created_at) continue;
			if (!(await eventOk(ev))) continue;
			byPk.set(ev.pubkey, ev);
		}
		const out = [];
		for (const ev of byPk.values()) {
			try {
				const p = JSON.parse(ev.content);
				if (!p.deleted && lower(p.name) === lower(name)
					&& (p.code === codeOf(ev.pubkey) || p.code === await oldFriendCode(ev.pubkey))) {
					out.push({ pk: ev.pubkey, name: p.name, code: codeOf(ev.pubkey), old: p.code });
				}
			} catch (e) {}
		}
		return out;
	}

	// ---------------- sealed messages ----------------

	/** A message only the key holders can open, signed inside by me, sent under a throwaway identity. */
	async function seal(S, tag, key, body, kind, signer) {
		const b = JSON.stringify(body);
		const s = hex(await sign(await sha256(utf8(tag + "|" + b)), S.sk));
		const content = await lock(key, utf8(JSON.stringify({ f: S.pk, s, b })));
		return makeEvent(signer || newSecret(), kind, [["z", tag]], content);
	}
	async function unseal(tag, key, ev) {
		const o = JSON.parse(unutf8(await unlock(key, ev.content)));
		if (typeof o.f !== "string" || typeof o.b !== "string" || typeof o.s !== "string") throw new Error("bad");
		if (!(await verify(unhex(o.s), await sha256(utf8(tag + "|" + o.b)), unhex(o.f)))) throw new Error("bad sig");
		const body = JSON.parse(o.b);
		if (!body || typeof body !== "object") throw new Error("bad");
		return { from: o.f, body };
	}
	/** To someone's inbox (friend requests): locked to their key with the throwaway key. */
	async function sendInbox(S, pk, body) {
		const e = newSecret();
		const key = await hkdf(ecdh(e, unhex(pk)), "inbox");
		const ev = await seal(S, await inboxTag(pk), key, body, KIND_MSG, e);
		return getPool().publish(ev);
	}

	// ---------------- accounts ----------------

	function checkName(n) {
		return typeof n === "string" && NAME_RE.test(n) ? "" : "Usernames are 3-16 letters, numbers or _.";
	}
	function checkPassword(pw) {
		if (typeof pw !== "string" || pw.length < 8) return "Passwords need at least 8 characters.";
		if (pw.length > 128) return "That password is too long.";
		if (/^(.)\1+$/.test(pw) || /^(12345678|password|qwerty)/i.test(pw)) return "That password is too easy to guess. Try another.";
		return "";
	}
	const tokenOf = (name, sk) => "net1." + name + "." + hex(sk);
	function parseToken(t) {
		const m = /^net1\.([A-Za-z0-9_]{3,16})\.([0-9a-f]{64})$/.exec(String(t || ""));
		return m ? { name: m[1], sk: unhex(m[2]) } : null;
	}
	const stateLockOf = sk => hkdf(sk, "state-lock");

	async function writeBox(keys, sk, name) {
		return publishApp(keys.sk, "aeroclient/box", await lockJson(keys.lock, { sk: hex(sk), name }));
	}
	async function openBox(keys) {
		const ev = await latestApp(keys.pk, "aeroclient/box", 5000);
		if (!ev) return null;
		try {
			const o = await unlockJson(keys.lock, ev.content);
			return o && o.sk ? { sk: unhex(o.sk), name: o.name } : null;
		} catch (e) {
			return null; // emptied (password changed or account deleted)
		}
	}
	async function readState(sk) {
		const ev = await latestApp(hex(pubOf(sk)), "aeroclient/state", 5000);
		if (!ev) return null;
		try { return await unlockJson(await stateLockOf(sk), ev.content); } catch (e) { return null; }
	}
	function freshState(name, code) {
		return { v: 1, saved: now(), name, code, loginPk: "", recPk: "", status: "", skin: 0, presKey: hex(rand(32)),
			friends: {}, incoming: {}, outgoing: {}, blocked: {}, groups: {}, left: {}, reads: {}, done: [] };
	}
	async function publishProfile(sk, name, code) {
		return publishApp(sk, "aeroclient/profile", JSON.stringify({ name, code }), [["n", lower(name)]]);
	}

	async function signup(b) {
		const name = typeof b.username === "string" ? b.username.trim() : "";
		const e = checkName(name) || checkPassword(b.password);
		if (e) return bad(400, e);
		if (!(await connected(15000))) return offline();
		if ((await findProfiles(name)).length) return bad(409, "That name is taken. Try another one.");
		const sk = newSecret(), pk = hex(pubOf(sk));
		const code = await friendCode(pk);
		const recovery = newRecoveryCode();
		const login = await boxKeys(name, b.password, "login");
		const rec = await boxKeys(name, normCode(recovery), "recover");
		const st = freshState(name, code);
		st.loginPk = login.pk;
		st.recPk = rec.pk;
		const sent = await Promise.all([writeBox(login, sk, name), writeBox(rec, sk, name), publishProfile(sk, name, code),
			publishApp(sk, "aeroclient/state", await lockJson(await stateLockOf(sk), st))]);
		if (!sent[0] || !sent[2]) return offline();
		saveLocal(pk, st, await stateLockOf(sk));
		log("signed up");
		return ok({ token: tokenOf(name, sk), username: name, recoveryCode: recovery, code: withCode(name, code) });
	}

	async function login(b) {
		const name = typeof b.username === "string" ? b.username.trim() : "";
		if (checkName(name) || typeof b.password !== "string" || !b.password) return bad(401, "Wrong name or password.");
		if (!(await connected(15000))) return offline();
		const keys = await boxKeys(name, b.password, "login");
		const box = await openBox(keys);
		if (!box) return bad(401, "Wrong name or password.");
		const st = await readState(box.sk);
		if (st && st.loginPk && st.loginPk !== keys.pk) return bad(401, "Wrong name or password.");
		const realName = (st && st.name) || box.name || name;
		if (st) saveLocal(hex(pubOf(box.sk)), st, await stateLockOf(box.sk));
		log("logged in");
		return ok({ token: tokenOf(realName, box.sk), username: realName });
	}

	async function recover(b) {
		const name = typeof b.username === "string" ? b.username.trim() : "";
		const e = checkPassword(b.newPassword);
		if (e) return bad(400, e);
		if (checkName(name)) return bad(401, "That recovery code didn't work.");
		if (!(await connected(15000))) return offline();
		const old = await boxKeys(name, normCode(b.recoveryCode), "recover");
		const box = await openBox(old);
		if (!box) return bad(401, "That recovery code didn't work.");
		const S = await sessionFor(tokenOf(box.name || name, box.sk), true);
		const recovery = newRecoveryCode();
		const login = await boxKeys(S.name, b.newPassword, "login");
		const rec = await boxKeys(S.name, normCode(recovery), "recover");
		S.st.loginPk = login.pk;
		S.st.recPk = rec.pk;
		await Promise.all([writeBox(login, S.sk, S.name), writeBox(rec, S.sk, S.name),
			publishApp(old.sk, "aeroclient/box", "x"), S.saveNow()]);
		return ok({ token: S.token, username: S.name, recoveryCode: recovery });
	}

	async function changePassword(S, b) {
		const e = checkPassword(b.newPassword);
		if (e) return bad(400, e);
		const old = await boxKeys(S.name, String(b.oldPassword || ""), "login");
		if (S.st.loginPk && old.pk !== S.st.loginPk) return bad(401, "That isn't your current password.");
		const fresh = await boxKeys(S.name, b.newPassword, "login");
		S.st.loginPk = fresh.pk;
		const r = await Promise.all([writeBox(fresh, S.sk, S.name), publishApp(old.sk, "aeroclient/box", "x"), S.saveNow()]);
		return r[0] ? ok({}) : offline();
	}

	async function deleteAccount(S, b) {
		const keys = await boxKeys(S.name, String(b.password || ""), "login");
		if (S.st.loginPk && keys.pk !== S.st.loginPk) return bad(401, "That isn't your password.");
		for (const pk of Object.keys(S.st.friends)) sendInbox(S, pk, { k: "rem" });
		await S.leaveParty();
		await Promise.all([publishApp(keys.sk, "aeroclient/box", "x"),
			publishApp(S.sk, "aeroclient/profile", JSON.stringify({ deleted: true })),
			publishApp(S.sk, "aeroclient/state", "x")]);
		S.close(false);
		forgetLocal(S.pk);
		return ok({});
	}

	// a copy of your (locked) state in this browser, so it loads fast and survives a relay losing it
	function localKey(pk) { return "aeroNet." + pk.slice(0, 16); }
	async function saveLocal(pk, st, key) {
		try { if (root.localStorage) root.localStorage.setItem(localKey(pk), await lockJson(key, st)); } catch (e) {}
	}
	async function readLocal(pk, key) {
		try {
			const v = root.localStorage && root.localStorage.getItem(localKey(pk));
			return v ? await unlockJson(key, v) : null;
		} catch (e) { return null; }
	}
	function forgetLocal(pk) {
		try { if (root.localStorage) root.localStorage.removeItem(localKey(pk)); } catch (e) {}
	}

	// ---------------- a logged-in player ----------------

	const sessions = new Map();

	async function sessionFor(token, wait) {
		let S = sessions.get(token);
		if (!S) {
			const t = parseToken(token);
			if (!t) return null;
			S = new Session(token, t.name, t.sk);
			sessions.set(token, S);
			S.ready = S.start();
		}
		if (wait) await S.ready;
		return S;
	}

	function Session(token, name, sk) {
		this.token = token;
		this.name = name;
		this.sk = sk;
		this.pk = hex(pubOf(sk));
		this.st = null;
		this.chats = new Map(); // "dm:<pk>" | "g:<id>" -> Map(id -> message)
		this.seen = new Set();
		this.tags = new Map(); // tag -> what it is
		this.fetched = new Set(); // stored tags whose history we have
		this.online = new Map(); // pk -> { on, at }
		this.media = new Map(); // id -> { key, n, kind, mime, w, h, dur }
		this.mediaCache = new Map();
		this.lives = new Set();
		this.invites = new Map(); // party id -> invite
		this.party = null;
		this.contacts = new Map();
		this.closed = false;
		this.liveSince = secs();
		this.sendTimes = [];
		this.lastAskReply = 0;
		this.voiceWith = new Set(); // friends you're in a call with (their voice tag is listened to)
		this.worldWith = new Set(); // friends in your hosted world, or whose world you're in (Host World)
		this.partyVoice = false; // in the party's voice chat (its voice tag is listened to)
		this.vtags = new Map(); // pk -> voice tag
		this.vsigner = null;
	}
	const SP = Session.prototype;

	SP.start = async function () {
		const key = await stateLockOf(this.sk);
		this.stateKey = key;
		this.code = await friendCode(this.pk);
		const local = await readLocal(this.pk, key);
		let remote = null;
		if (await connected()) remote = await readState(this.sk);
		this.st = remote && (!local || (remote.saved || 0) >= (local.saved || 0)) ? remote : local;
		this.stateSure = !!remote || (getPool().connected() > 0);
		if (!this.st) this.st = freshState(this.name, this.code);
		const st = this.st;
		for (const k of ["friends", "incoming", "outgoing", "blocked", "groups", "left", "reads"]) if (!st[k]) st[k] = {};
		if (!Array.isArray(st.done)) st.done = [];
		if (!st.presKey) st.presKey = hex(rand(32));
		if (st.name) this.name = st.name;
		this.inbox = await inboxTag(this.pk);
		this.rebuildContacts();
		await this.rebuildTags();
		if (this.historyP) await this.historyP; // old messages first, so the chat list is right straight away
		this.beatTimer = setInterval(() => this.tick(), 5000);
		this.beat(true);
		// keep people able to find you (and put up the new 5-number friend code once, for accounts from before 2.10.2)
		if (now() - (st.profileAt || 0) > 86400000 || st.code !== this.code) {
			if (await publishProfile(this.sk, this.name, this.code)) {
				st.profileAt = now();
				st.code = this.code;
				this.save();
			}
		}
	};

	SP.close = function (sayBye) {
		if (this.closed) return;
		if (sayBye) this.beat(false, false);
		this.closed = true;
		clearInterval(this.beatTimer);
		if (this.sub) this.sub.close();
		for (const l of this.lives) l.state = 2;
		this.lives.clear();
		sessions.delete(this.token);
	};

	SP.save = function () {
		if (this.saveTimer) return;
		this.saveTimer = setTimeout(() => { this.saveTimer = null; this.saveNow(); }, 1500);
	};
	SP.saveNow = async function () {
		if (this.saveTimer) { clearTimeout(this.saveTimer); this.saveTimer = null; }
		const st = this.st;
		st.saved = now();
		if (st.done.length > 400) st.done = st.done.slice(-300);
		await saveLocal(this.pk, st, this.stateKey);
		if (!this.stateSure) return true; // don't overwrite what's on the relays before we've read it
		return publishApp(this.sk, "aeroclient/state", await lockJson(this.stateKey, st));
	};

	SP.emit = function (obj) {
		const text = JSON.stringify(obj);
		for (const l of this.lives) if (l.state === 1 && l.q.length < 2000) l.q.push(text);
	};
	SP.changed = function () { this.emit({ type: "social-changed" }); };

	// names: friends show as their name, with "#CODE" only when two people share one
	SP.rebuildContacts = function () {
		const c = new Map(), st = this.st;
		const put = (pk, n, code) => { if (pk && n && !c.has(pk)) c.set(pk, { n, c: code || "" }); };
		for (const m of [st.friends, st.incoming, st.outgoing, st.blocked]) for (const pk in m) put(pk, m[pk].n, m[pk].c);
		for (const id in st.groups) for (const m of st.groups[id].members || []) put(m.pk, m.n, m.c);
		if (this.party) for (const [pk, m] of this.party.members) put(pk, m.n, m.c);
		this.contacts = c;
		const count = new Map();
		count.set(lower(this.name), 1);
		for (const v of c.values()) count.set(lower(v.n), (count.get(lower(v.n)) || 0) + 1);
		this.nameCount = count;
	};
	SP.disp = function (pk) {
		if (pk === this.pk) return this.name;
		const c = this.contacts.get(pk);
		if (!c) return "Someone";
		return (this.nameCount.get(lower(c.n)) || 0) > 1 ? withCode(c.n, codeOf(pk)) : c.n;
	};
	/** "Sam" or "Sam_12345" (or the old "Sam#K7Q2M9") to a key, among people you know (in "which" lists, or all). */
	SP.resolve = function (name, which) {
		const find = (n, code) => {
			const found = [];
			for (const [pk, v] of this.contacts) {
				if (lower(v.n) !== lower(n) || !codeMatches(pk, v.c, code)) continue;
				if (which && !which.some(m => m[pk])) continue;
				found.push(pk);
			}
			return found;
		};
		const sc = splitCode(name);
		let found = find(sc.name, sc.code);
		if (!found.length && sc.plain) found = find(sc.plain, "");
		return found.length === 1 ? found[0] : found.length > 1 ? "?" : null;
	};

	// ---------------- what to listen to ----------------

	SP.dmKey = async function (pk) {
		this.dmKeys = this.dmKeys || new Map();
		let k = this.dmKeys.get(pk);
		if (!k) {
			k = await hkdf(ecdh(this.sk, unhex(pk)), "dm");
			this.dmKeys.set(pk, k);
		}
		return k;
	};
	SP.rebuildTags = async function () {
		const t = new Map(), st = this.st;
		t.set(this.inbox, { t: "in" });
		for (const pk in st.friends) {
			const k = await this.dmKey(pk);
			t.set(await tagFrom(k, "dm-tag"), { t: "dm", pk, key: k });
			t.set(await tagFrom(k, "dm-live"), { t: "dml", pk, key: k });
			if (st.friends[pk].p) {
				const pkey = unhex(st.friends[pk].p);
				t.set(await tagFrom(pkey, "pres"), { t: "pr", pk, key: pkey });
			}
		}
		for (const id in st.groups) {
			const g = st.groups[id], k = unhex(g.key);
			t.set(await tagFrom(k, "group-tag"), { t: "g", gid: Number(id), key: k });
		}
		if (this.party) t.set(this.party.tag, { t: "pt", key: this.party.key });
		// voice and screen pictures: only while in a call with that friend, or in the party's voice chat
		for (const pk of this.voiceWith) {
			if (st.friends[pk]) t.set(await this.voiceTag(pk), { t: "dmv", pk, key: await this.dmKey(pk) });
		}
		for (const pk of this.worldWith) {
			if (st.friends[pk]) t.set(await this.voiceTag(pk, "dm-world"), { t: "dmw", pk, key: await this.dmKey(pk) });
		}
		if (this.party && this.partyVoice) t.set(this.party.vtag, { t: "pv", key: this.party.key });
		this.tags = t;
		const stored = [], live = [];
		for (const [tag, v] of t) (v.t === "dml" || v.t === "pr" || v.t === "pt" || v.t === "dmv" || v.t === "pv" || v.t === "dmw" ? live : stored).push(tag);
		const sig = stored.slice().sort().join() + "|" + live.slice().sort().join();
		if (sig === this.subSig || this.closed) return;
		this.subSig = sig;
		const filters = [];
		for (let i = 0; i < stored.length; i += 100) {
			filters.push({ kinds: [KIND_MSG], "#z": stored.slice(i, i + 100), since: secs() - 120 });
		}
		for (let i = 0; i < live.length; i += 100) {
			filters.push({ kinds: [KIND_LIVE], "#z": live.slice(i, i + 100), since: secs() - 30 });
		}
		const old = this.sub;
		this.sub = getPool().sub(filters, ev => this.onEvent(ev, true));
		if (old) old.close();
		const fresh = stored.filter(x => !this.fetched.has(x));
		if (fresh.length) {
			for (const x of fresh) this.fetched.add(x);
			const hist = [];
			for (let i = 0; i < fresh.length; i += 100) {
				hist.push({ kinds: [KIND_MSG], "#z": fresh.slice(i, i + 100), limit: 500 });
			}
			const wasUp = getPool().connected() > 0;
			this.historyP = getPool().query(hist, 5000).then(async evs => {
				if (!wasUp && !evs.length) {
					for (const x of fresh) this.fetched.delete(x); // no relays yet: get it when they're back
					this.needHistory = true;
					return;
				}
				evs.sort((a, b) => a.created_at - b.created_at);
				for (const ev of evs) await this.onEvent(ev, false);
				this.changed();
			});
		}
	};

	SP.onEvent = async function (ev, live) {
		if (this.closed || !ev || this.seen.has(ev.id)) return;
		this.seen.add(ev.id);
		if (this.seen.size > 20000) this.seen.clear();
		const tag = tagOf(ev, "z"), info = this.tags.get(tag);
		if (!info) return;
		if (info.t === "dmv" || info.t === "pv" || info.t === "dmw") return this.voiceIn(info, ev);
		let key = info.key;
		try {
			if (info.t === "in") key = await hkdf(ecdh(this.sk, unhex(ev.pubkey)), "inbox");
			const o = await unseal(tag, key, ev);
			const isLive = live && ev.created_at >= this.liveSince - 5;
			await this.handle(info, o.from, o.body, ev, isLive);
		} catch (e) {
			// not for us, or broken: ignore
		}
	};

	// ---------------- chats ----------------

	SP.chat = function (key) {
		let c = this.chats.get(key);
		if (!c) {
			c = new Map();
			this.chats.set(key, c);
		}
		return c;
	};
	const mediaOut = m => m ? { id: m.id, kind: m.kind, w: m.w | 0, h: m.h | 0, dur: m.dur | 0 } : undefined;
	SP.addMessage = function (chatKey, from, b) {
		const id = Number(b.id);
		if (!isFinite(id) || id <= 0) return null;
		const c = this.chat(chatKey);
		if (c.has(id)) return null;
		let media = null;
		if (b.media && typeof b.media.id === "string" && typeof b.media.key === "string") {
			media = { id: b.media.id.slice(0, 40), kind: ["voice", "gif", "image", "replay", "plan"].includes(b.media.kind) ? b.media.kind : "image",
				mime: String(b.media.mime || "").slice(0, 40), w: b.media.w | 0, h: b.media.h | 0, dur: b.media.dur | 0,
				key: b.media.key, n: Math.min(80, b.media.n | 0) };
			this.media.set(media.id, media);
		}
		const m = { id, from, text: clean(b.text, MAX_TEXT), at: Math.min(Number(b.at) || now(), now() + 60000), media };
		c.set(id, m);
		if (c.size > 600) c.delete(c.keys().next().value);
		return m;
	};
	SP.sorted = function (chatKey) {
		return Array.from(this.chat(chatKey).values()).sort((a, b) => a.at - b.at || a.id - b.id);
	};
	SP.lastMsg = function (chatKey) {
		const l = this.sorted(chatKey);
		return l.length ? l[l.length - 1] : null;
	};
	SP.unread = function (chatKey) {
		const since = this.st.reads[chatKey] || 0;
		let n = 0;
		for (const m of this.chat(chatKey).values()) if (m.at > since && m.from && m.from !== this.pk) n++;
		return n;
	};
	SP.preview = function (m) {
		if (!m) return null;
		const from = !m.from ? "" : m.from === this.pk ? "You" : this.disp(m.from);
		let text = m.text;
		if (m.media) {
			const what = m.media.kind === "voice" ? "[voice message]" : m.media.kind === "gif" ? "[GIF]" : m.media.kind === "replay" ? "[replay]" : m.media.kind === "plan" ? "[build plan]" : "[picture]";
			text = text ? what + " " + text : what;
		}
		return { from, text: text.length > 60 ? text.slice(0, 60) + "..." : text, at: m.at };
	};
	SP.isOnline = function (pk) {
		const o = this.online.get(pk);
		return !!o && o.on && now() - o.at < AWAY_MS;
	};

	SP.overview = function () {
		const st = this.st, skins = {};
		const friends = Object.keys(st.friends).map(pk => {
			const f = st.friends[pk], name = this.disp(pk), chat = "dm:" + pk, last = this.lastMsg(chat);
			const online = this.isOnline(pk);
			skins[name] = f.skin | 0;
			return { name, online, status: f.st || "", lastSeen: online ? now() : f.seen || 0, since: f.since || 0,
				unread: this.unread(chat), last: last ? last.at : 0, preview: this.preview(last) };
		});
		friends.sort((x, y) => (y.online - x.online) || (y.last - x.last) || x.name.localeCompare(y.name));
		const list = m => Object.keys(m).map(pk => ({ name: this.disp(pk), created: m[pk].at || 0 }))
			.sort((a, b) => b.created - a.created);
		const groups = Object.keys(st.groups).map(id => {
			const g = st.groups[id], chat = "g:" + id, last = this.lastMsg(chat);
			return { id: Number(id), name: g.name, owner: this.disp(g.owner), members: (g.members || []).map(m => this.disp(m.pk)),
				unread: this.unread(chat), last: last ? last.at : 0, preview: this.preview(last) };
		});
		skins[this.name] = st.skin | 0;
		return { me: this.name, code: withCode(this.name, this.code), status: st.status || "", friends, incoming: list(st.incoming),
			outgoing: list(st.outgoing), blocked: Object.keys(st.blocked).map(pk => this.disp(pk)).sort(), groups, skins,
			maxGroup: MAX_GROUP };
	};

	SP.messages = function (q) {
		let chatKey;
		if (q.get("group")) {
			if (!this.st.groups[q.get("group")]) return bad(404, "That group isn't there.");
			chatKey = "g:" + Number(q.get("group"));
		} else {
			const pk = this.resolve(q.get("with"), [this.st.friends]);
			if (!pk || pk === "?") return bad(404, "You're not friends with them.");
			chatKey = "dm:" + pk;
		}
		const before = Number(q.get("before")) || 0;
		let l = this.sorted(chatKey);
		if (chatKey.startsWith("g:")) l = l.filter(m => !this.st.blocked[m.from]);
		if (before) l = l.filter(m => m.id < before);
		const page = l.slice(-PAGE);
		if (!before && l.length) {
			const last = l[l.length - 1].at;
			if ((this.st.reads[chatKey] || 0) < last) {
				this.st.reads[chatKey] = last;
				this.save();
			}
		}
		return ok({ messages: page.map(m => ({ id: m.id, from: m.from ? this.disp(m.from) : "", text: m.text, at: m.at,
			media: mediaOut(m.media) })), more: l.length > page.length });
	};

	SP.target = function (b) {
		if (b.group !== undefined && b.group !== null) {
			const g = this.st.groups[Number(b.group)];
			if (!g) return { error: bad(404, "That group isn't there.") };
			return { chatKey: "g:" + Number(b.group), key: unhex(g.key), gid: Number(b.group) };
		}
		const pk = this.resolve(b.with, [this.st.friends]);
		if (!pk || pk === "?") return { error: bad(400, "You can only message your friends.") };
		return { chatKey: "dm:" + pk, pk };
	};
	SP.publishTo = async function (t, body) {
		let tag, key;
		if (t.gid) {
			key = t.key;
			tag = await tagFrom(key, "group-tag");
		} else {
			key = await this.dmKey(t.pk);
			tag = await tagFrom(key, "dm-tag");
		}
		return getPool().publish(await seal(this, tag, key, body, KIND_MSG));
	};
	SP.publishLive = async function (pk, body) {
		const key = await this.dmKey(pk);
		return getPool().publish(await seal(this, await tagFrom(key, "dm-live"), key, body, KIND_LIVE));
	};

	SP.send = async function (b) {
		const text = clean(b.text, MAX_TEXT);
		let media = null;
		if (b.media) {
			media = this.uploads && this.uploads.get(String(b.media));
			if (!media) return bad(400, "That picture didn't upload. Try again.");
		}
		if (!text && !media) return bad(400, "Type a message first.");
		const t = this.target(b);
		if (t.error) return t.error;
		const t0 = now();
		this.sendTimes = this.sendTimes.filter(x => t0 - x < 60000);
		if (this.sendTimes.length >= 40) return bad(429, "You're sending messages too fast.");
		this.sendTimes.push(t0);
		const body = { k: "m", id: newMsgId(), text, at: now(), media: media || undefined };
		this.addMessage(t.chatKey, this.pk, body);
		this.st.reads[t.chatKey] = Math.max(this.st.reads[t.chatKey] || 0, body.at);
		this.save();
		if (!(await this.publishTo(t, body))) return bad(503, "Couldn't send that. Check your internet and try again.");
		return ok({ id: body.id, at: body.at });
	};

	SP.note = async function (gid, text) {
		const g = this.st.groups[gid];
		if (!g) return;
		const body = { k: "note", id: newMsgId(), text, at: now() };
		this.addMessage("g:" + gid, "", body);
		await this.publishTo({ gid, key: unhex(g.key) }, body);
	};

	// ---------------- pictures, GIFs and voice messages ----------------

	SP.upload = async function (b) {
		let data;
		try { data = unb64(String(b.data || "")); } catch (e) { return bad(400, "That file didn't work."); }
		if (!data.length) return bad(400, "That file is empty.");
		if (data.length > MAX_MEDIA) return bad(400, "That file is too big (1.5 MB at most).");
		const kind = b.kind === "voice" ? "voice" : b.kind === "gif" ? "gif" : b.kind === "replay" ? "replay" : b.kind === "plan" ? "plan" : "image";
		const id = hex(rand(12)), key = rand(32), n = Math.ceil(data.length / CHUNK);
		const tag = await tagFrom(key, "media|" + id);
		let next = 0, failed = false;
		const worker = async () => { // 3 pieces on the way at a time: quick, but easy on the relays
			while (!failed && next < n) {
				const i = next++;
				const piece = data.subarray(i * CHUNK, Math.min(data.length, (i + 1) * CHUNK));
				const head = new Uint8Array([i >> 8, i & 255, n >> 8, n & 255]);
				const ev = await makeEvent(newSecret(), KIND_CHUNK, [["z", tag]], await lock(key, concat(head, piece)));
				if (!(await getPool().publish(ev))) failed = true;
				else if (n > 6) await sleep(60);
			}
		};
		await Promise.all([worker(), worker(), worker()]);
		if (failed) return bad(503, "That didn't upload. Check your internet.");
		const m = { id, kind, mime: String(b.mime || "").slice(0, 40), w: b.w | 0, h: b.h | 0, dur: b.dur | 0, key: b64(key), n };
		this.uploads = this.uploads || new Map();
		this.uploads.set(id, m);
		this.media.set(id, m);
		this.mediaCache.set(id, { kind, mime: m.mime, data: b64(data) });
		return ok({ id, kind, w: m.w, h: m.h, dur: m.dur });
	};

	SP.download = async function (id) {
		const hit = this.mediaCache.get(id);
		if (hit) return ok(hit);
		const m = this.media.get(id);
		if (!m) return bad(404, "Not found.");
		const key = unb64(m.key), tag = await tagFrom(key, "media|" + id);
		const evs = await getPool().query([{ kinds: [KIND_CHUNK], "#z": [tag], limit: 100 }], 6000);
		const parts = new Array(m.n);
		for (const ev of evs) {
			try {
				const raw = await unlock(key, ev.content);
				const i = (raw[0] << 8) | raw[1];
				if (i < m.n) parts[i] = raw.subarray(4);
			} catch (e) {}
		}
		for (let i = 0; i < m.n; i++) if (!parts[i]) return bad(404, "That isn't there any more.");
		const out = { kind: m.kind, mime: m.mime, data: b64(concat(...parts)) };
		if (this.mediaCache.size > 30) this.mediaCache.delete(this.mediaCache.keys().next().value);
		this.mediaCache.set(id, out);
		return ok(out);
	};

	// ---------------- friends ----------------

	SP.friendCount = function () { return Object.keys(this.st.friends).length; };
	SP.makeFriends = function (pk, n, c, p, skin) {
		const st = this.st;
		st.friends[pk] = { n, c, since: now(), p: p || "", skin: skin | 0, seen: 0, st: "" };
		delete st.incoming[pk];
		delete st.outgoing[pk];
		this.rebuildContacts();
		this.rebuildTags();
		this.save();
	};

	SP.request = async function (b) {
		const raw = String(b.name || "").trim();
		const sc = splitCode(raw);
		let name = sc.name, code = sc.code;
		if (checkName(name)) return bad(400, "Type their name, like Sam or Sam_12345.");
		if (lower(name) === lower(this.name) && codeMatches(this.pk, "", code)) return bad(400, "That's you!");
		const st = this.st;
		let pk = this.resolve(raw, [st.friends, st.incoming, st.outgoing]);
		if (pk && pk !== "?") {
			if (st.friends[pk]) return bad(400, "You're already friends.");
			if (st.outgoing[pk]) return bad(400, "You already asked them.");
			if (st.incoming[pk]) {
				const name = this.disp(pk), r = await this.accept({ name });
				return r.status === 200 ? ok({ name, friends: true }) : r;
			}
		}
		if (this.friendCount() >= MAX_FRIENDS) {
			return bad(400, "You have " + MAX_FRIENDS + " friends, the most there can be. Remove one first.");
		}
		if (!(await connected())) return offline();
		let found = (await findProfiles(name)).filter(p => codeMatches(p.pk, p.old, code) && p.pk !== this.pk);
		if (!found.length && sc.plain) { // "Ali_12345" can also just be someone's name
			const asName = (await findProfiles(sc.plain)).filter(p => p.pk !== this.pk);
			if (asName.length) { found = asName; name = sc.plain; code = ""; }
		}
		if (!found.length) return bad(404, code ? "No one has that friend code. Check it and try again."
			: "There's no Aero account called " + name + ".");
		if (found.length > 1) return bad(409, "More than one player is called " + name
			+ ". Ask them for their friend code (like " + withCode(name, "12345") + ").");
		const p = found[0];
		if (st.blocked[p.pk]) delete st.blocked[p.pk];
		st.outgoing[p.pk] = { n: p.name, c: p.code, at: now() };
		this.rebuildContacts();
		this.save();
		const sent = await sendInbox(this, p.pk, { k: "req", n: this.name, c: this.code, p: st.presKey, skin: st.skin | 0 });
		return sent ? ok({ name: this.disp(p.pk), friends: false }) : offline();
	};

	SP.accept = async function (b) {
		const st = this.st, pk = this.resolve(b.name, [st.incoming]);
		if (!pk || pk === "?") return bad(404, "That friend request isn't there any more.");
		if (this.friendCount() >= MAX_FRIENDS) {
			return bad(400, "You have " + MAX_FRIENDS + " friends, the most there can be. Remove one first.");
		}
		const r = st.incoming[pk];
		this.makeFriends(pk, r.n, r.c, r.p, r.skin);
		await sendInbox(this, pk, { k: "acc", n: this.name, c: this.code, p: st.presKey, skin: st.skin | 0 });
		this.beat(true);
		return ok({});
	};
	SP.decline = async function (b) {
		const st = this.st, pk = this.resolve(b.name, [st.incoming]);
		if (pk && pk !== "?") {
			delete st.incoming[pk];
			this.save();
			sendInbox(this, pk, { k: "dec" });
		}
		return ok({});
	};
	SP.cancel = async function (b) {
		const st = this.st, pk = this.resolve(b.name, [st.outgoing]);
		if (pk && pk !== "?") {
			delete st.outgoing[pk];
			this.save();
			sendInbox(this, pk, { k: "can" });
		}
		return ok({});
	};
	SP.remove = async function (b) {
		const st = this.st, pk = this.resolve(b.name, [st.friends]);
		if (!pk || pk === "?") return bad(400, "You're not friends with them.");
		delete st.friends[pk];
		this.online.delete(pk);
		this.rebuildContacts();
		await this.newPresenceKey();
		sendInbox(this, pk, { k: "rem" });
		return ok({});
	};
	SP.block = async function (b) {
		const st = this.st, pk = this.resolve(b.name);
		if (!pk || pk === "?") return bad(404, "Couldn't find them.");
		const c = this.contacts.get(pk);
		const wasFriend = !!st.friends[pk];
		st.blocked[pk] = { n: c.n, c: c.c };
		delete st.friends[pk];
		delete st.incoming[pk];
		delete st.outgoing[pk];
		this.online.delete(pk);
		this.rebuildContacts();
		if (wasFriend) {
			await this.newPresenceKey();
			sendInbox(this, pk, { k: "rem" });
		} else {
			this.rebuildTags();
			this.save();
		}
		return ok({});
	};
	SP.unblock = async function (b) {
		const pk = this.resolve(b.name, [this.st.blocked]);
		if (pk && pk !== "?") {
			delete this.st.blocked[pk];
			this.rebuildContacts();
			this.save();
		}
		return ok({});
	};
	/** A new "online" key, given only to the friends you still have (so someone you removed can't watch it). */
	SP.newPresenceKey = async function () {
		this.st.presKey = hex(rand(32));
		await this.rebuildTags();
		this.save();
		for (const pk in this.st.friends) this.publishTo({ pk }, { k: "pkey", p: this.st.presKey });
		this.beat(true);
	};

	SP.setStatus = async function (b) {
		const st = this.st;
		if (b.status !== undefined) {
			const s = clean(b.status, 48);
			st.status = s;
		}
		if (b.skin !== undefined) {
			const skin = Math.floor(Number(b.skin));
			st.skin = skin >= 0 && skin < SKINS ? skin : 0;
		}
		this.save();
		this.beat(false);
		return ok({ status: st.status, skin: st.skin });
	};

	// ---------------- group chats ----------------

	SP.memberEntry = function (pk) {
		if (pk === this.pk) return { pk, n: this.name, c: this.code };
		const c = this.contacts.get(pk) || { n: "Someone", c: "" };
		return { pk, n: c.n, c: c.c };
	};
	SP.groupInfo = function (id) {
		const g = this.st.groups[id];
		return { id: Number(id), name: g.name, key: g.key, owner: g.owner, members: g.members };
	};
	SP.createGroup = async function (b) {
		const st = this.st, name = clean(b.name, 32) || "Group chat";
		if (Object.keys(st.groups).length >= MAX_GROUPS) {
			return bad(400, "You're in " + MAX_GROUPS + " group chats, the most there can be. Leave one first.");
		}
		const members = [this.memberEntry(this.pk)];
		for (const n of Array.isArray(b.members) ? b.members.slice(0, MAX_GROUP) : []) {
			const pk = this.resolve(n, [st.friends]);
			if (pk && pk !== "?" && !members.some(m => m.pk === pk)) members.push(this.memberEntry(pk));
		}
		if (members.length < 2) return bad(400, "Pick at least one friend.");
		const id = randInt();
		st.groups[id] = { name, key: hex(rand(32)), owner: this.pk, members: members.slice(0, MAX_GROUP), at: now() };
		this.rebuildContacts();
		await this.rebuildTags();
		this.save();
		const info = this.groupInfo(id);
		for (const m of st.groups[id].members) if (m.pk !== this.pk) this.publishTo({ pk: m.pk }, { k: "ginv", g: info });
		await this.note(id, this.name + " made the group");
		return ok({ id });
	};
	SP.addToGroup = async function (b) {
		const st = this.st, g = st.groups[Number(b.id)];
		if (!g) return bad(404, "That group isn't there.");
		const pk = this.resolve(b.name, [st.friends]);
		if (!pk || pk === "?") return bad(400, "You can only add your friends.");
		if (g.members.some(m => m.pk === pk)) return bad(400, "They're already in the group.");
		if (g.members.length >= MAX_GROUP) return bad(400, "Groups have " + MAX_GROUP + " people at most.");
		g.members.push(this.memberEntry(pk));
		this.save();
		const info = this.groupInfo(Number(b.id));
		await this.publishTo({ pk }, { k: "ginv", g: info });
		await this.publishTo({ gid: Number(b.id), key: unhex(g.key) }, { k: "gmem", g: info });
		await this.note(Number(b.id), this.name + " added " + this.disp(pk));
		this.rebuildContacts();
		return ok({});
	};
	SP.leaveGroup = async function (b) {
		const st = this.st, id = Number(b.id), g = st.groups[id];
		if (!g) return ok({});
		await this.note(id, this.name + " left");
		await this.publishTo({ gid: id, key: unhex(g.key) }, { k: "gleave" });
		delete st.groups[id];
		st.left[id] = now();
		this.chats.delete("g:" + id);
		this.rebuildContacts();
		this.rebuildTags();
		this.save();
		return ok({});
	};
	SP.renameGroup = async function (b) {
		const st = this.st, id = Number(b.id), g = st.groups[id];
		if (!g) return bad(404, "That group isn't there.");
		const name = clean(b.name, 32);
		if (!name) return bad(400, "Type a name first.");
		g.name = name;
		this.save();
		await this.publishTo({ gid: id, key: unhex(g.key) }, { k: "gmem", g: this.groupInfo(id) });
		await this.note(id, this.name + " renamed the group to " + name);
		return ok({});
	};
	SP.joinGroup = async function (from, g) {
		const st = this.st;
		const id = Number(g && g.id);
		if (!id || typeof g.key !== "string" || !/^[0-9a-f]{64}$/.test(g.key) || !Array.isArray(g.members)) return;
		if (st.left[id] && st.left[id] > (Number(g.at) || 0) && !st.groups[id]) return; // you left it
		if (!g.members.some(m => m && m.pk === this.pk)) return;
		const cur = st.groups[id];
		st.groups[id] = { name: clean(g.name, 32) || "Group chat", key: g.key, owner: String(g.owner || from),
			members: g.members.slice(0, MAX_GROUP).map(m => ({ pk: String(m.pk), n: clean(m.n, 16), c: String(m.c || "").slice(0, 6) })),
			at: (cur && cur.at) || now() };
		delete st.left[id];
		this.rebuildContacts();
		await this.rebuildTags();
		this.save();
		this.changed();
	};

	// ---------------- events from the relays ----------------

	SP.doneWith = function (ev) {
		const short = ev.id.slice(0, 16);
		if (this.st.done.includes(short)) return true;
		this.st.done.push(short);
		this.save();
		return false;
	};

	SP.handle = async function (info, from, b, ev, live) {
		const st = this.st;
		const k = b.k;
		if (info.t === "in") {
			if (from === this.pk || st.blocked[from] || this.doneWith(ev)) return;
			const n = clean(b.n, 16), c = normCode(b.c).slice(0, 6);
			if ((k === "req" || k === "acc") && (!NAME_RE.test(n) || c !== await friendCode(from))) return;
			if (k === "req") {
				if (st.friends[from]) {
					st.friends[from].p = typeof b.p === "string" ? b.p : st.friends[from].p;
					this.rebuildTags();
					sendInbox(this, from, { k: "acc", n: this.name, c: this.code, p: st.presKey, skin: st.skin | 0 });
				} else if (st.outgoing[from]) {
					this.makeFriends(from, n, c, b.p, b.skin);
					sendInbox(this, from, { k: "acc", n: this.name, c: this.code, p: st.presKey, skin: st.skin | 0 });
					if (live) this.emit({ type: "friend-accepted", name: this.disp(from) });
				} else {
					st.incoming[from] = { n, c, at: (ev.created_at || secs()) * 1000, p: typeof b.p === "string" ? b.p : "", skin: b.skin | 0 };
					this.rebuildContacts();
					this.save();
					if (live) this.emit({ type: "friend-request", name: this.disp(from) });
				}
			} else if (k === "acc" && st.outgoing[from]) {
				this.makeFriends(from, n, c, b.p, b.skin);
				this.beat(true);
				if (live) this.emit({ type: "friend-accepted", name: this.disp(from) });
			} else if (k === "dec" && st.outgoing[from]) {
				delete st.outgoing[from];
				this.save();
			} else if (k === "can" && st.incoming[from]) {
				delete st.incoming[from];
				this.save();
			} else if (k === "rem" && st.friends[from]) {
				delete st.friends[from];
				this.online.delete(from);
				this.rebuildContacts();
				this.rebuildTags();
				this.save();
			}
			this.changed();
			return;
		}
		if (info.t === "dm") {
			if (from !== this.pk && from !== info.pk) return;
			if (k === "m") {
				const m = this.addMessage("dm:" + info.pk, from, b);
				if (m && live && from !== this.pk) {
					this.emit({ type: "message", id: m.id, chat: "dm:" + lower(this.disp(info.pk)), from: this.disp(from), text: m.text,
						at: m.at, media: mediaOut(m.media) });
				} else if (m && live) {
					this.changed(); // you, on another device
				}
			} else if (k === "ginv" && from === info.pk) {
				await this.joinGroup(from, b.g);
			} else if (k === "pkey" && from === info.pk && typeof b.p === "string" && st.friends[from]) {
				st.friends[from].p = b.p;
				this.rebuildTags();
				this.save();
			}
			return;
		}
		if (info.t === "g") {
			const g = st.groups[info.gid];
			if (!g) return;
			const member = g.members.some(m => m.pk === from);
			if (k === "m" || k === "note") {
				if (!member && from !== this.pk) return;
				const m = this.addMessage("g:" + info.gid, k === "note" ? "" : from, b);
				if (m && live && from !== this.pk && k === "m" && !st.blocked[from]) {
					this.emit({ type: "message", id: m.id, chat: "g:" + info.gid, from: this.disp(from), text: m.text, at: m.at,
						media: mediaOut(m.media) });
				} else if (m && live) {
					this.changed();
				}
			} else if (k === "gmem" && member && b.g && Number(b.g.id) === info.gid) {
				if (!b.g.members.some(m => m && m.pk === this.pk)) {
					delete st.groups[info.gid];
					this.rebuildTags();
				} else {
					g.name = clean(b.g.name, 32) || g.name;
					g.members = b.g.members.slice(0, MAX_GROUP).map(m => ({ pk: String(m.pk), n: clean(m.n, 16), c: String(m.c || "").slice(0, 6) }));
				}
				this.rebuildContacts();
				this.save();
				if (live) this.changed();
			} else if (k === "gleave" && member) {
				g.members = g.members.filter(m => m.pk !== from);
				if (g.owner === from && g.members.length) g.owner = g.members[0].pk;
				this.save();
				if (live) this.changed();
			}
			return;
		}
		if (info.t === "pr") {
			if (from !== info.pk || !st.friends[from]) return;
			const f = st.friends[from];
			const was = this.isOnline(from), wasSt = f.st, wasSkin = f.skin;
			this.online.set(from, { on: !!b.on, at: now() });
			f.seen = now();
			if (typeof b.st === "string") f.st = clean(b.st, 48);
			if (b.skin !== undefined) f.skin = Math.max(0, Math.min(SKINS - 1, b.skin | 0));
			const on = this.isOnline(from);
			const e = { type: "presence", name: this.disp(from) };
			if (on !== was) e.online = on;
			if (f.st !== wasSt) e.status = f.st;
			if (f.skin !== wasSkin) e.skin = f.skin;
			if (Object.keys(e).length > 2) {
				this.emit(e);
				this.save();
			}
			if (b.ask && now() - this.lastAskReply > 10000) {
				this.lastAskReply = now();
				setTimeout(() => this.beat(false), 300 + Math.random() * 1500);
			}
			return;
		}
		if (info.t === "dml") {
			if (from !== info.pk || st.blocked[from]) return;
			const name = this.disp(from);
			if (k === "call" || k === "call-answer" || k === "call-end" || k === "rtc") {
				const e = { type: k, from: name, id: String(b.id || "") };
				if (k === "call") e.kind = b.kind === "screen" ? "screen" : "voice";
				if (k === "call-answer") { e.accept = !!b.accept; if (b.kind) e.kind = b.kind; }
				if (k === "rtc") e.data = b.data;
				this.emit(e);
				if (k === "call") this.online.set(from, { on: true, at: now() });
			} else if (k === "pinv" && b.party && /^[0-9a-f]{64}$/.test(b.party.key || "")) {
				const id = Number(b.party.id);
				if (!id || (this.party && this.party.id === id)) return;
				this.invites.set(id, { id, key: b.party.key, from, size: Math.max(1, Math.min(MAX_PARTY, b.size | 0)), at: now() });
				this.emit({ type: "party-invite", party: id, from: name, size: b.size | 0 });
			} else if (k === "pdec") {
				this.emit({ type: "party-declined", name });
			} else if (k === "winv" || k === "wrtc" || k === "wend") {
				// Host World: an invite to a friend's world, its connection details, or "the world closed"
				const e = { type: k === "winv" ? "world-invite" : k === "wrtc" ? "world-rtc" : "world-end", from: name,
					id: String(b.id || "").slice(0, 40) };
				if (k === "winv") e.world = clean(b.world, 64);
				if (k === "wrtc") e.data = b.data;
				this.emit(e);
			}
			return;
		}
		if (info.t === "pt") {
			this.partyEvent(from, b);
		}
	};

	// ---------------- voice and screen pictures (calls and party voice, with no TURN relay) ----------------
	//
	// Small live events on their own tags: "dm-voice" for you and one friend, "party-voice" for a party. They're
	// locked with AES-GCM by that pair's (or party's) key, so only that friend (or party) can open them, and opening
	// one proves it came from them: no second signature to check (that's what makes it light enough for a
	// Chromebook). Inside: [1][kind][id length][call id][sender length][sender][data]. kind 1 = sound (AeroVoice
	// packets), 2 = a piece of a screen picture, 3 = a small JSON note ("hello", "stopped sharing").

	SP.voiceTag = async function (pk, which) {
		const w = which || "dm-voice", k = w + "|" + pk;
		let t = this.vtags.get(k);
		if (!t) {
			t = await tagFrom(await this.dmKey(pk), w);
			this.vtags.set(k, t);
		}
		return t;
	};
	/** scope: "call" or "world" (to friend pk) or "party". relays: how many; start: which relay to begin with. */
	SP.voiceSend = async function (scope, pk, id, kind, payload, relays, start) {
		let key, tag;
		if (scope === "call" || scope === "world") {
			if (!this.st.friends[pk]) return false;
			key = await this.dmKey(pk);
			tag = await this.voiceTag(pk, scope === "world" ? "dm-world" : "dm-voice");
		} else {
			const p = this.party;
			if (!p || !p.joined) return false;
			key = p.key;
			tag = p.vtag;
		}
		const idb = utf8(String(id || "").slice(0, 40)), fb = utf8(this.pk.slice(0, 16));
		const data = concat(new Uint8Array([1, kind & 255, idb.length]), idb, new Uint8Array([fb.length]), fb,
			payload instanceof Uint8Array ? payload : new Uint8Array(payload || 0));
		if (!this.vsigner) this.vsigner = fastSigner();
		const ev = await fastEvent(this.vsigner, KIND_LIVE, [["z", tag]], await lock(key, data));
		stats.voiceOut++;
		return getPool().publishSome(ev, relays || VOICE_RELAYS, start || 0) > 0;
	};
	SP.voiceIn = async function (info, ev) {
		// old sound is no use (but Host World's data is always needed, however late a busy computer reads it)
		if (info.t !== "dmw" && ev.created_at < secs() - 15) return;
		let data;
		try { data = await unlock(info.key, ev.content); } catch (e) { return; }
		if (data.length < 5 || data[0] !== 1) return;
		const kind = data[1];
		let o = 2;
		const idLen = data[o++];
		const id = unutf8(data.subarray(o, o + idLen));
		o += idLen;
		const fromLen = data[o++];
		const fromPart = unutf8(data.subarray(o, o + fromLen));
		o += fromLen;
		if (fromPart.length < 16 || this.pk.startsWith(fromPart)) return; // our own, coming back
		let from = null;
		if (info.t === "dmv" || info.t === "dmw") {
			if (info.pk.startsWith(fromPart) && !this.st.blocked[info.pk]) from = info.pk;
		} else if (this.party) {
			for (const k of this.party.members.keys()) if (k.startsWith(fromPart)) from = k;
		}
		if (!from) return;
		stats.voiceIn++;
		const e = { scope: info.t === "dmv" ? "call" : info.t === "dmw" ? "world" : "party", from: this.disp(from), id, kind,
			payload: data.slice(o) };
		for (const fn of voiceListeners.slice()) {
			try { fn(e); } catch (err) { log("voice listener: " + err); }
		}
	};

	// ---------------- "online" ----------------

	SP.beat = function (ask, on) {
		if (this.closed) return;
		const st = this.st;
		if (!st) return;
		const key = unhex(st.presKey);
		tagFrom(key, "pres").then(async tag => {
			const body = { on: on !== false && this.lives.size > 0, st: st.status || "", skin: st.skin | 0 };
			if (ask) body.ask = 1;
			getPool().publish(await seal(this, tag, key, body, KIND_LIVE));
		});
		this.lastBeat = now();
	};
	SP.tick = function () {
		if (this.closed) return;
		const t = now();
		if (this.lives.size && t - (this.lastBeat || 0) > BEAT_MS) this.beat(false);
		// friends that went quiet are offline now
		for (const [pk, o] of this.online) {
			if (o.on && t - o.at >= AWAY_MS && !o.told) {
				o.told = true;
				this.emit({ type: "presence", name: this.disp(pk), online: false });
			}
		}
		if (!this.stateSure && getPool().connected() > 0 && !this.checking) {
			this.checking = true;
			readState(this.sk).then(remote => {
				this.checking = false;
				if (remote && (remote.saved || 0) > (this.st.saved || 0)) {
					this.st = remote;
					this.rebuildContacts();
					this.rebuildTags();
					this.changed();
				}
				this.stateSure = true;
			});
		}
		if (this.needHistory && getPool().connected() > 0) {
			this.needHistory = false;
			this.subSig = "";
			this.rebuildTags();
		}
		this.partyTick();
	};

	// ---------------- the Friends Party ----------------
	//
	// The leader keeps the party's list of people and sends it out; everyone
	// says "still here" now and then. If the leader goes quiet, the next person
	// takes over. It all goes on the party's own locked channel.

	SP.partyJson = function () {
		const p = this.party;
		if (!p || !p.joined) return null;
		const t = now();
		const members = [];
		for (const [pk, m] of p.members) {
			members.push({ name: this.disp(pk), skin: m.skin | 0, online: pk === this.pk || t - m.at < PARTY_AWAY_MS,
				voice: !!m.voice, muted: !!m.muted });
		}
		return { id: p.id, leader: this.disp(p.leader), max: MAX_PARTY, members };
	};
	SP.partySend = async function (body) {
		const p = this.party;
		if (!p) return false;
		return getPool().publish(await seal(this, p.tag, p.key, body, KIND_LIVE));
	};
	SP.partyBroadcast = function (extra) {
		const p = this.party;
		if (!p || p.leader !== this.pk) return;
		p.seq++;
		p.lastState = now();
		const members = [];
		for (const [pk, m] of p.members) members.push({ pk, n: m.n, c: m.c, skin: m.skin | 0, voice: !!m.voice, muted: !!m.muted,
			ago: Math.max(0, now() - m.at) });
		this.partySend(Object.assign({ k: "ps", id: p.id, leader: p.leader, seq: p.seq, members }, extra || {}));
	};
	SP.newParty = async function (id, key, leader) {
		const p = { id, key, tag: await tagFrom(key, "party"), vtag: await tagFrom(key, "party-voice"), leader, seq: 0,
			members: new Map(), joined: false, lastState: now(), lastBeat: 0 };
		this.party = p;
		await this.rebuildTags();
		return p;
	};
	SP.me = function (voice, muted) {
		return { n: this.name, c: this.code, skin: this.st.skin | 0, voice: !!voice, muted: !!muted, at: now() };
	};
	SP.partyEvent = function (from, b) {
		const p = this.party;
		if (!p || Number(b.id || p.id) !== p.id) return;
		const k = b.k;
		if (k === "ps") {
			if (!Array.isArray(b.members) || !b.members.some(m => m && m.pk === b.leader)) return;
			if (from !== b.leader && from !== p.leader) return; // only the leader (or the one handing it over)
			const seq = b.seq | 0;
			const newer = seq > p.seq || (seq === p.seq && from < p.leader) || !p.joined;
			if (!newer) return;
			const wasIn = p.joined, oldLeader = p.leader;
			if (Array.isArray(b.kicked) && b.kicked.includes(this.pk)) {
				this.dropParty();
				this.emit({ type: "party", party: null, kicked: true, by: this.disp(from) });
				return;
			}
			if (b.full === this.pk && !p.joined) {
				p.full = true;
				return;
			}
			if (!b.members.some(m => m && m.pk === this.pk)) {
				if (!p.joined) return; // they haven't added us yet
				this.dropParty();
				this.emit({ type: "party", party: null });
				return;
			}
			p.seq = seq;
			p.leader = b.leader;
			p.lastState = now();
			const old = p.members;
			p.members = new Map();
			for (const m of b.members.slice(0, MAX_PARTY)) {
				if (!m || typeof m.pk !== "string") continue;
				const prev = old.get(m.pk);
				p.members.set(m.pk, { n: clean(m.n, 16), c: String(m.c || "").slice(0, 6), skin: m.skin | 0, voice: !!m.voice,
					muted: !!m.muted, at: m.pk === this.pk ? now() : Math.max(prev ? prev.at : 0, now() - (Number(m.ago) || 0)) });
			}
			p.joined = true;
			this.rebuildContacts();
			const e = { type: "party", party: this.partyJson() };
			if (b.left && b.left !== this.pk && wasIn) e.left = clean(b.leftName, 16) || "Someone";
			void oldLeader; // the game says "You lead the party now" by itself
			this.emit(e);
			return;
		}
		if (!p.joined) return;
		const m = p.members.get(from);
		if (k === "pj") {
			if (p.leader !== this.pk) return;
			if (!m && p.members.size >= MAX_PARTY) {
				this.partySend({ k: "ps", id: p.id, leader: p.leader, seq: p.seq, members: [{ pk: this.pk, n: this.name }], full: from });
				return;
			}
			p.members.set(from, { n: clean(b.n, 16), c: String(b.c || "").slice(0, 6), skin: b.skin | 0, voice: false, muted: false,
				at: now() });
			this.rebuildContacts();
			this.partyBroadcast();
			this.emit({ type: "party", party: this.partyJson() });
		} else if (k === "pb" || k === "pv") {
			if (!m) {
				if (p.leader === this.pk && k === "pb") this.partyBroadcast(); // they think they're in: tell them
				return;
			}
			const changed = !!b.voice !== m.voice || !!b.muted !== m.muted || (b.skin | 0) !== m.skin || now() - m.at > PARTY_AWAY_MS;
			m.at = now();
			m.voice = !!b.voice;
			m.muted = !!b.muted;
			m.skin = b.skin | 0;
			if (changed) {
				if (p.leader === this.pk) this.partyBroadcast();
				this.emit({ type: "party", party: this.partyJson() });
			}
		} else if (k === "pl") {
			if (!m) return;
			p.members.delete(from);
			if (p.leader === from && b.next) p.leader = b.next;
			if (p.leader === this.pk) this.partyBroadcast({ left: from, leftName: m.n });
			this.emit({ type: "party", party: this.partyJson(), left: m.n });
		} else if (k === "pc" && m) {
			const text = clean(b.text, 200);
			if (text && !this.st.blocked[from]) this.emit({ type: "party-chat", from: this.disp(from), text, at: now() });
		} else if (k === "pp" && m && from === p.leader) {
			this.emit({ type: "party-play", by: this.disp(from), address: clean(b.address, 200), name: clean(b.name, 64) });
		} else if (k === "pr" && m && b.to === this.pk) {
			this.emit({ type: "party-rtc", from: this.disp(from), data: b.data });
		} else if (k === "pq" && m && p.leader === this.pk) {
			this.partyBroadcast();
		}
	};
	SP.partyTick = function () {
		const p = this.party;
		if (!p || !p.joined) return;
		const t = now();
		const mine = p.members.get(this.pk);
		if (mine) mine.at = t;
		if (t - p.lastBeat > PARTY_BEAT_MS) {
			p.lastBeat = t;
			if (p.leader === this.pk) {
				let dropped = false;
				for (const [pk, m] of p.members) {
					if (pk !== this.pk && t - m.at > PARTY_DROP_MS) {
						p.members.delete(pk);
						dropped = true;
					}
				}
				this.partyBroadcast();
				if (dropped) this.emit({ type: "party", party: this.partyJson() });
			} else {
				this.partySend({ k: "pb", id: p.id, voice: mine && mine.voice, muted: mine && mine.muted, skin: this.st.skin | 0 });
			}
		}
		// the leader went quiet: the first one still here takes over
		if (p.leader !== this.pk && t - p.lastState > PARTY_AWAY_MS) {
			const here = Array.from(p.members.keys()).filter(pk => pk !== p.leader && (pk === this.pk || t - p.members.get(pk).at < PARTY_AWAY_MS)).sort();
			if (here[0] === this.pk) {
				p.leader = this.pk;
				this.partyBroadcast();
				this.emit({ type: "party", party: this.partyJson() });
			} else {
				p.lastState = t - PARTY_AWAY_MS / 2; // give them a moment
			}
		}
	};
	SP.dropParty = function () {
		this.party = null;
		this.rebuildContacts();
		this.rebuildTags();
	};
	SP.leaveParty = async function () {
		const p = this.party;
		if (!p) return;
		if (p.joined) {
			let next = "";
			if (p.leader === this.pk) {
				const t = now();
				const here = Array.from(p.members.keys()).filter(pk => pk !== this.pk && t - p.members.get(pk).at < PARTY_AWAY_MS).sort();
				next = here[0] || "";
				if (next) {
					p.members.delete(this.pk);
					p.leader = next;
					p.seq++;
					const members = [];
					for (const [pk, m] of p.members) members.push({ pk, n: m.n, c: m.c, skin: m.skin | 0, voice: !!m.voice, muted: !!m.muted,
						ago: Math.max(0, t - m.at) });
					await this.partySend({ k: "ps", id: p.id, leader: next, seq: p.seq, members, left: this.pk, leftName: this.name });
				}
			}
			await this.partySend({ k: "pl", id: p.id, next });
		}
		this.dropParty();
	};

	SP.partyApi = async function (path, b) {
		const st = this.st;
		const p = this.party;
		if (path === "/api/party") {
			const invites = [];
			for (const inv of this.invites.values()) {
				if (now() - inv.at < 10 * 60000) invites.push({ party: inv.id, from: this.disp(inv.from), size: inv.size });
			}
			return ok({ party: this.partyJson(), invites, max: MAX_PARTY });
		}
		if (path === "/api/party/invite") {
			const pk = this.resolve(b.name, [st.friends]);
			if (!pk || pk === "?") return bad(400, "You can only invite your friends.");
			if (!this.party || !this.party.joined) {
				const np = await this.newParty(randInt(), rand(32), this.pk);
				np.members.set(this.pk, this.me(false, false));
				np.joined = true;
				np.seq = 1;
				this.rebuildContacts();
			}
			const q = this.party;
			if (q.members.size >= MAX_PARTY) return bad(400, "Your party is full (" + MAX_PARTY + " people).");
			if (q.leader === this.pk) this.partyBroadcast();
			const sent = await this.publishLive(pk, { k: "pinv", party: { id: q.id, key: hex(q.key) }, size: q.members.size });
			if (!sent) return offline();
			return ok({ party: this.partyJson() });
		}
		if (path === "/api/party/accept") {
			const inv = this.invites.get(Number(b.party));
			if (!inv) return bad(404, "That invite has run out. Ask for a new one.");
			this.invites.delete(inv.id);
			await this.leaveParty();
			const np = await this.newParty(inv.id, unhex(inv.key), inv.from);
			const end = now() + 7000;
			let asked = 0;
			while (now() < end && !np.joined && !np.full && this.party === np) {
				if (now() - asked > 2500) {
					asked = now();
					await this.partySend({ k: "pj", id: np.id, n: this.name, c: this.code, skin: st.skin | 0 });
				}
				await sleep(100);
			}
			if (np.full) {
				this.dropParty();
				return bad(400, "That party is full.");
			}
			if (!np.joined) {
				if (this.party === np) this.dropParty();
				return bad(404, "That party isn't there any more.");
			}
			return ok({ party: this.partyJson() });
		}
		if (path === "/api/party/decline") {
			const inv = this.invites.get(Number(b.party));
			if (inv) {
				this.invites.delete(inv.id);
				this.publishLive(inv.from, { k: "pdec" });
			}
			return ok({});
		}
		if (!p || !p.joined) return bad(400, "You're not in a party.");
		if (path === "/api/party/leave") {
			await this.leaveParty();
			return ok({ party: null });
		}
		if (path === "/api/party/chat") {
			const text = clean(b.text, 200);
			if (!text) return bad(400, "Type a message first.");
			await this.partySend({ k: "pc", id: p.id, text });
			return ok({});
		}
		if (path === "/api/party/voice") {
			const m = p.members.get(this.pk);
			if (m) {
				if (b.voice !== undefined) m.voice = !!b.voice;
				if (b.muted !== undefined) m.muted = !!b.muted;
				if (p.leader === this.pk) this.partyBroadcast();
				else this.partySend({ k: "pv", id: p.id, voice: m.voice, muted: m.muted, skin: st.skin | 0 });
			}
			return ok({ party: this.partyJson() });
		}
		if (p.leader !== this.pk) return bad(403, "Only the party leader can do that.");
		if (path === "/api/party/kick" || path === "/api/party/promote") {
			let pk = null;
			for (const k of p.members.keys()) if (lower(this.disp(k)) === lower(b.name)) pk = k;
			if (!pk || pk === this.pk) return bad(400, "They're not in your party.");
			if (path === "/api/party/kick") {
				p.members.delete(pk);
				this.partyBroadcast({ kicked: [pk] });
			} else {
				p.leader = pk;
				p.seq++;
				const t = now(), members = [];
				for (const [k, m] of p.members) members.push({ pk: k, n: m.n, c: m.c, skin: m.skin | 0, voice: !!m.voice, muted: !!m.muted,
					ago: Math.max(0, t - m.at) });
				await this.partySend({ k: "ps", id: p.id, leader: pk, seq: p.seq, members });
				p.lastState = now();
			}
			return ok({ party: this.partyJson() });
		}
		if (path === "/api/party/play") {
			const address = clean(b.address, 200);
			if (!address) return bad(400, "That isn't a server address.");
			await this.partySend({ k: "pp", id: p.id, address, name: clean(b.name, 64) });
			return ok({});
		}
		return bad(404, "Not found.");
	};

	// things the game sends on the live connection (calls, party voice)
	SP.liveIn = async function (text) {
		let o;
		try { o = JSON.parse(text); } catch (e) { return; }
		const type = o && o.type;
		if (type === "ping" || !type) return;
		if (type === "party-rtc") {
			const p = this.party;
			if (!p || !p.joined) return;
			let to = null;
			for (const k of p.members.keys()) if (lower(this.disp(k)) === lower(o.to)) to = k;
			if (to) this.partySend({ k: "pr", id: p.id, to, data: o.data });
			return;
		}
		if (type === "world-invite" || type === "world-rtc" || type === "world-end") {
			const pk = this.resolve(o.to, [this.st.friends]);
			if (!pk || pk === "?") return;
			const body = { k: type === "world-invite" ? "winv" : type === "world-rtc" ? "wrtc" : "wend", id: String(o.id || "").slice(0, 40) };
			if (type === "world-invite") body.world = clean(o.world, 64);
			if (type === "world-rtc") body.data = o.data;
			this.publishLive(pk, body);
			return;
		}
		if (type === "call" || type === "call-answer" || type === "call-end" || type === "rtc") {
			const pk = this.resolve(o.to, [this.st.friends]);
			if (!pk || pk === "?") {
				if (type === "call") this.emit({ type: "call-failed", id: o.id, reason: "You can only call your friends." });
				return;
			}
			if (type === "call" && !this.isOnline(pk)) {
				this.emit({ type: "call-failed", id: o.id, reason: this.disp(pk) + " isn't online right now." });
				return;
			}
			const body = { k: type, id: String(o.id || "").slice(0, 40) };
			if (type === "call") body.kind = o.kind === "screen" ? "screen" : "voice";
			if (type === "call-answer") { body.accept = !!o.accept; if (o.kind) body.kind = o.kind; }
			if (type === "rtc") body.data = o.data;
			const sent = await this.publishLive(pk, body);
			if (!sent && type === "call") this.emit({ type: "call-failed", id: o.id, reason: "Couldn't reach the message relays." });
		}
	};

	// ---------------- the requests ----------------

	// Calls, screen sharing and party voice never go straight between two computers, so friends never see your
	// internet address (IP). They go through the built-in network ("net": see SP.voiceSend), the same free
	// relays as chat, locked so only your friend (or party) can open them. (Open Relay's shared free login
	// stopped working in 2026, and every other TURN relay needs an account, so there's none by default.)
	function turnServers() {
		// someone's own TURN relay, if they want one: localStorage "aeroTurn" = a JSON list of iceServers (or window.AERO_TURN)
		try {
			const v = root.localStorage && root.localStorage.getItem("aeroTurn");
			const l = v ? JSON.parse(v) : null;
			if (Array.isArray(l) && l.length) return l;
		} catch (e) {}
		if (Array.isArray(root.AERO_TURN) && root.AERO_TURN.length) return root.AERO_TURN;
		return [];
	}

	async function ice() {
		// only for tests on this computer: straight between two pages, no relay
		const local = root.location && /^(localhost|127\.0\.0\.1)$/.test(root.location.hostname);
		if (root.AERO_TEST_DIRECT && local) return { iceServers: [], policy: "all" };
		// someone's own TURN relay, if they set one; otherwise calls go through the built-in network ("net")
		const own = turnServers();
		return own.length ? { iceServers: own, policy: "relay" } : { iceServers: [], policy: "relay", net: true };
	}

	const stats = { requests: {}, delivered: 0, voiceOut: 0, voiceIn: 0 };

	async function route(method, url, bodyText, token) {
		const u = new URL(url, "http://aero.local");
		const path = u.pathname;
		stats.requests[path] = (stats.requests[path] || 0) + 1;
		let b = {};
		if (bodyText) {
			try { b = JSON.parse(bodyText) || {}; } catch (e) { return bad(400, "Bad request."); }
		}
		if (path === "/api/signup") return signup(b);
		if (path === "/api/login") return login(b);
		if (path === "/api/recover") return recover(b);
		if (path === "/api/health") return ok({ net: true });
		// the account screens call this when they open, so the relays are ready by the time you press the button
		if (path === "/api/warm") return ok({ reach: getPool().connected(), relays: getPool().status() });
		if (path === "/api/relays") {
			if (!(await connected(Number(u.searchParams.get("wait")) || 3000))) return ok({ reach: 0, relays: getPool().status() });
			return ok({ reach: getPool().connected(), relays: getPool().status() });
		}
		const S = await sessionFor(token, true);
		if (!S) return bad(401, "Log in again.");
		if (path === "/api/me") return ok({ username: S.name, code: withCode(S.name, S.code) });
		if (path === "/api/logout") {
			S.close(true);
			return ok({});
		}
		if (path === "/api/password") return changePassword(S, b);
		if (path === "/api/delete") return deleteAccount(S, b);
		if (path === "/api/social") return ok(S.overview());
		if (path === "/api/messages") return S.messages(u.searchParams);
		if (path === "/api/messages/send") return S.send(b);
		if (path === "/api/media/upload") return S.upload(b);
		if (path === "/api/media") return S.download(String(u.searchParams.get("id") || ""));
		if (path === "/api/status") return S.setStatus(b);
		if (path === "/api/friends/request") return S.request(b);
		if (path === "/api/friends/accept") return S.accept(b);
		if (path === "/api/friends/decline") return S.decline(b);
		if (path === "/api/friends/cancel") return S.cancel(b);
		if (path === "/api/friends/remove") return S.remove(b);
		if (path === "/api/block" || path === "/api/report") return S.block(b); // no one to report to: block them
		if (path === "/api/unblock") return S.unblock(b);
		if (path === "/api/groups/create") return S.createGroup(b);
		if (path === "/api/groups/add") return S.addToGroup(b);
		if (path === "/api/groups/leave") return S.leaveGroup(b);
		if (path === "/api/groups/rename") return S.renameGroup(b);
		if (path === "/api/turn") return ok(await ice());
		if (path === "/api/presence") return ok({ players: [] }); // no "who's on this server" without a server
		if (path.startsWith("/api/party")) return S.partyApi(path, b);
		return bad(404, "Not found.");
	}

	// ---------------- what the game calls ----------------

	const lives = new Map();
	let liveSeq = 0;
	/** The logged-in session the game's live connection uses (for voice from calls.js and party.js). */
	function liveSession() {
		for (const l of lives.values()) if (l.state === 1 && l.S && !l.S.closed) return l.S;
		return null;
	}

	function supported() {
		return !!(root.WebSocket && root.crypto && root.crypto.subtle && typeof BigInt === "function" && root.TextEncoder);
	}

	const AeroNet = {
		supported,
		/** Like fetch: the answer goes where AeroExtras.httpStatus/httpText look (window.__aeroHttp). */
		request(method, url, body, token) {
			const g = root.__aeroHttp || (root.__aeroHttp = { n: 0, r: {} });
			const id = ++g.n;
			const r = { s: -1, t: "" };
			g.r[id] = r;
			route(method, url, body, token).then(res => {
				r.t = JSON.stringify(res.data || {});
				r.s = res.status;
			}, err => {
				log("request failed: " + url.split("?")[0] + ": " + (err && err.message));
				r.t = JSON.stringify({ error: "Something went wrong. Try again." });
				r.s = 500;
			});
			return id;
		},
		/** route() for tests and other scripts: resolves to { status, data }. */
		call: route,
		liveOpen(token) {
			const id = ++liveSeq;
			const l = { id, state: 0, q: [], S: null };
			lives.set(id, l);
			sessionFor(token, true).then(S => {
				if (!S || l.state === 2) {
					l.state = 2;
					return;
				}
				l.S = S;
				l.state = 1;
				S.lives.add(l);
				S.liveSince = Math.min(S.liveSince, secs());
				S.beat(true);
			}, () => { l.state = 2; });
			return id;
		},
		/** 0 = connecting, 1 = open, 2 = closed. */
		liveState(id) {
			const l = lives.get(id);
			if (!l) return 2;
			if (l.state === 1 && getPool().connected() === 0) return 0;
			return l.state;
		},
		liveNext(id) {
			const l = lives.get(id);
			if (!l || !l.q.length) return null;
			stats.delivered++;
			return l.q.shift();
		},
		liveSend(id, text) {
			const l = lives.get(id);
			if (l && l.S && l.state === 1) l.S.liveIn(String(text));
		},
		liveClose(id) {
			const l = lives.get(id);
			if (!l) return;
			l.state = 2;
			lives.delete(id);
			if (l.S) {
				l.S.lives.delete(l);
				if (!l.S.lives.size) l.S.beat(false, false);
			}
		},
		relays: () => relayList(),
		/**
		 * Voice and screen pictures for calls (calls.js) and party voice (party.js), through the built-in network.
		 * Only works with the game's live connection open (logged in). kind: 1 sound, 2 picture piece, 3 note.
		 */
		voice: {
			/** fn({ scope: "call"|"party", from, id, kind, payload: Uint8Array }) for everything that comes in. Returns "stop listening". */
			on(fn) {
				voiceListeners.push(fn);
				return () => { const i = voiceListeners.indexOf(fn); if (i >= 0) voiceListeners.splice(i, 1); };
			},
			ready: () => !!liveSession(),
			/** Starts listening for a friend's voice (in a call with them). False if they're not your friend. */
			start(name) {
				const S = liveSession();
				const pk = S && S.resolve(name, [S.st.friends]);
				if (!pk || pk === "?") return false;
				S.voiceWith.add(pk);
				S.rebuildTags();
				return true;
			},
			stop(name) {
				const S = liveSession();
				const pk = S && S.resolve(name, [S.st.friends]);
				if (pk && pk !== "?" && S.voiceWith.delete(pk)) S.rebuildTags();
			},
			/** To a friend you're in a call with. relays: how many relays (default 3). */
			send(name, id, kind, bytes, relays) {
				const S = liveSession();
				const pk = S && S.resolve(name, [S.st.friends]);
				if (!pk || pk === "?") return Promise.resolve(false);
				return S.voiceSend("call", pk, id, kind, bytes, relays).catch(() => false);
			},
			/** Listen to the party's voice chat (on) or stop. */
			party(on) {
				const S = liveSession();
				if (S && S.partyVoice !== !!on) {
					S.partyVoice = !!on;
					S.rebuildTags();
				}
			},
			partySend(kind, bytes) {
				const S = liveSession();
				return S ? S.voiceSend("party", null, "", kind, bytes).catch(() => false) : Promise.resolve(false);
			},
		},
		/**
		 * Host World's game data, through the built-in network (world.js keeps it in order and resends what's lost).
		 * Same listener as voice (scope "world"). kind 1 data, 2 receipt, 3 goodbye.
		 */
		world: {
			start(name) {
				const S = liveSession();
				const pk = S && S.resolve(name, [S.st.friends]);
				if (!pk || pk === "?") return false;
				S.worldWith.add(pk);
				S.rebuildTags();
				return true;
			},
			stop(name) {
				const S = liveSession();
				const pk = S && S.resolve(name, [S.st.friends]);
				if (pk && pk !== "?" && S.worldWith.delete(pk)) S.rebuildTags();
			},
			/** To one relay at a time (start picks which), so the free relays share the load. */
			send(name, id, kind, bytes, start) {
				const S = liveSession();
				const pk = S && S.resolve(name, [S.st.friends]);
				if (!pk || pk === "?") return Promise.resolve(false);
				return S.voiceSend("world", pk, id, kind, bytes, 1, start).catch(() => false);
			},
			relays: () => (pool ? pool.connected() : 0),
		},
		/** Counts only (no names, keys or messages): for tests and for "is it working?". */
		debug: () => ({ sessions: sessions.size, lives: lives.size, relays: pool ? pool.connected() : 0,
			requests: Object.assign({}, stats.requests), delivered: stats.delivered, voiceOut: stats.voiceOut,
			voiceIn: stats.voiceIn }),
		connectedRelays: () => (pool ? pool.connected() : 0),
		/** For tests: start over with other relays. */
		reset(urls) {
			for (const S of Array.from(sessions.values())) S.close(false);
			if (pool) pool.close();
			pool = null;
			if (urls) root.AERO_RELAYS = urls;
		},
	};
	root.AeroNet = AeroNet;
	try {
		root.addEventListener && root.addEventListener("pagehide", () => {
			for (const S of sessions.values()) {
				S.beat(false, false);
				if (S.party) S.leaveParty();
			}
		});
	} catch (e) {}
})(typeof globalThis !== "undefined" ? globalThis : this);

// ---------------- AeroVoice: microphone -> small sound packets -> speakers ----------------
//
// For calls and party voice through the built-in network (AeroNet.voice). Opus (the browser's WebCodecs) where
// the browser has it: Chrome (so every Chromebook), Edge, Firefox, new Safari. Plain 8 kHz sound (u-law) where
// it doesn't. It only sends while you talk (and half a second after), so a quiet call costs almost nothing.
// A packet: [codec][seq hi][seq lo][count], then for Opus each 20 ms frame as [len hi][len lo][bytes], for
// u-law the sound bytes. About 200 ms of sound per packet.
(function (root) {
	"use strict";
	if (root.AeroVoice) return;
	const OPUS = 1, ULAW = 2, BUNDLE = 10;
	let ctx = null, workletP = null;

	function audioCtx() {
		if (!ctx) {
			const AC = root.AudioContext || root.webkitAudioContext;
			if (!AC) return null;
			try { ctx = new AC({ sampleRate: 48000 }); } catch (e) { try { ctx = new AC(); } catch (e2) { return null; } }
			// browsers keep sound off until you click or press a key on the page: turn it on then
			const wake = () => { if (ctx && ctx.state === "suspended" && ctx.resume) ctx.resume().catch(() => {}); };
			try { ["pointerdown", "mousedown", "keydown", "touchstart"].forEach(t => root.addEventListener(t, wake, true)); } catch (e) {}
		}
		if (ctx.state === "suspended" && ctx.resume) ctx.resume().catch(() => {});
		return ctx;
	}

	// gets the microphone's sound in 20 ms pieces, off the game's thread where the browser can
	const WORKLET = "class C extends AudioWorkletProcessor{constructor(o){super();this.n=(o&&o.processorOptions&&o.processorOptions.n)||960;"
		+ "this.b=new Float32Array(this.n);this.i=0}process(inp){const c=inp[0]&&inp[0][0];if(c){for(let k=0;k<c.length;k++){"
		+ "this.b[this.i++]=c[k];if(this.i===this.n){this.port.postMessage(this.b);this.b=new Float32Array(this.n);this.i=0}}}return true}}"
		+ "registerProcessor('aero-capture',C)";
	function captureNode(c, n, onFrame) {
		if (c.audioWorklet && root.AudioWorkletNode && root.Blob && root.URL && root.URL.createObjectURL) {
			if (!workletP) {
				workletP = c.audioWorklet.addModule(root.URL.createObjectURL(new root.Blob([WORKLET], { type: "application/javascript" })));
			}
			return workletP.then(() => {
				const node = new root.AudioWorkletNode(c, "aero-capture", { processorOptions: { n } });
				node.port.onmessage = m => onFrame(m.data);
				return node;
			});
		}
		const sp = c.createScriptProcessor(4096, 1, 1); // older browsers
		let buf = new Float32Array(n), i = 0;
		sp.onaudioprocess = ev => {
			const d = ev.inputBuffer.getChannelData(0);
			for (let k = 0; k < d.length; k++) {
				buf[i++] = d[k];
				if (i === n) { onFrame(buf); buf = new Float32Array(n); i = 0; }
			}
		};
		return Promise.resolve(sp);
	}

	function ulawEnc(x) {
		let s = Math.max(-32635, Math.min(32635, Math.round(x * 32767)));
		const sign = s < 0 ? 0x80 : 0;
		if (s < 0) s = -s;
		s += 132;
		let exp = 7;
		for (let m = 0x4000; (s & m) === 0 && exp > 0; m >>= 1) exp--;
		return ~(sign | (exp << 4) | ((s >> (exp + 3)) & 0x0f)) & 0xff;
	}
	function ulawDec(u) {
		u = ~u & 0xff;
		const s = ((((u & 0x0f) << 3) + 132) << ((u >> 4) & 7)) - 132;
		return ((u & 0x80) ? -s : s) / 32768;
	}
	function rms(f) {
		let sum = 0;
		for (let i = 0; i < f.length; i++) sum += f[i] * f[i];
		return f.length ? Math.sqrt(sum / f.length) : 0;
	}

	/**
	 * Turns a microphone stream into packets: onPacket(Uint8Array) about every 200 ms while you talk.
	 * opts.opus: false to send plain sound (the other side can't play Opus). Returns null without Web Audio.
	 */
	function recorder(stream, onPacket, opts) {
		const c = audioCtx();
		if (!c) return null;
		const rate = c.sampleRate, n = Math.round(rate / 50);
		const r = { muted: false, lvl: 0, wantOpus: !opts || opts.opus !== false, enc: null, frames: [], seq: Math.floor(Math.random() * 65536),
			ts: 0, talkUntil: 0, closed: false, src: null, node: null, sink: null, ul: [], phase: 0, lastFlush: Date.now(), timer: null };
		function packet(codec, count, body) {
			r.seq = (r.seq + 1) & 0xffff;
			const p = new Uint8Array(4 + body.length);
			p[0] = codec; p[1] = r.seq >> 8; p[2] = r.seq & 255; p[3] = count;
			p.set(body, 4);
			r.lastFlush = Date.now();
			try { onPacket(p); } catch (e) {}
		}
		function flushOpus() {
			if (!r.frames.length) return;
			const fr = r.frames;
			r.frames = [];
			let len = 0;
			for (const f of fr) len += 2 + f.length;
			const body = new Uint8Array(len);
			let o = 0;
			for (const f of fr) { body[o++] = f.length >> 8; body[o++] = f.length & 255; body.set(f, o); o += f.length; }
			packet(OPUS, fr.length, body);
		}
		function flushUlaw() {
			if (!r.ul.length) return;
			const body = Uint8Array.from(r.ul);
			r.ul = [];
			packet(ULAW, 0, body);
		}
		function flush() { flushOpus(); flushUlaw(); }
		if (typeof root.AudioEncoder === "function" && rate === 48000) {
			const cfg = { codec: "opus", sampleRate: 48000, numberOfChannels: 1, bitrate: 16000, opus: { frameDuration: 20000, application: "voip" } };
			root.AudioEncoder.isConfigSupported(cfg).then(res => {
				if (!res || !res.supported || r.closed) return;
				const enc = new root.AudioEncoder({
					output: chunk => {
						const b = new Uint8Array(chunk.byteLength);
						chunk.copyTo(b);
						r.frames.push(b);
						if (r.frames.length >= BUNDLE) flushOpus();
					},
					error: () => { r.enc = null; },
				});
				enc.configure(cfg);
				r.enc = enc;
			}).catch(() => {});
		}
		function onFrame(f) {
			if (r.closed) return;
			r.lvl = rms(f);
			const now = Date.now();
			if (r.muted) { flush(); return; }
			if (r.lvl > 0.004) r.talkUntil = now + 700;
			if (now > r.talkUntil) { flush(); return; } // quiet: nothing to send
			if (r.wantOpus && r.enc && r.enc.state === "configured") {
				try {
					r.enc.encode(new root.AudioData({ format: "f32-planar", sampleRate: 48000, numberOfFrames: f.length,
						numberOfChannels: 1, timestamp: r.ts, data: f }));
					r.ts += 20000;
					return;
				} catch (e) {}
			}
			flushOpus();
			const step = rate / 8000; // down to 8 kHz, averaging
			let p = r.phase;
			while (p < f.length) {
				const a = Math.floor(p), b = Math.max(a + 1, Math.min(f.length, Math.floor(p + step)));
				let sum = 0;
				for (let i = a; i < b; i++) sum += f[i];
				r.ul.push(ulawEnc(sum / (b - a)));
				p += step;
			}
			r.phase = p - f.length;
			if (r.ul.length >= 1600) flushUlaw();
		}
		r.timer = setInterval(() => { if (Date.now() - r.lastFlush > 240) flush(); }, 120); // the end of what you said
		try {
			r.src = c.createMediaStreamSource(stream);
			r.sink = c.createGain();
			r.sink.gain.value = 0;
			r.sink.connect(c.destination);
		} catch (e) {
			return null;
		}
		captureNode(c, n, onFrame).then(node => {
			if (r.closed) return;
			r.node = node;
			r.src.connect(node);
			node.connect(r.sink);
		}).catch(() => {});
		return {
			setMuted(b) { r.muted = !!b; },
			useOpus(b) { r.wantOpus = !!b; },
			opus: () => !!(r.enc && r.wantOpus),
			level: () => (r.muted ? 0 : r.lvl),
			close() {
				r.closed = true;
				clearInterval(r.timer);
				try { r.src.disconnect(); } catch (e) {}
				try { if (r.node) r.node.disconnect(); r.sink.disconnect(); } catch (e) {}
				try { if (r.enc) r.enc.close(); } catch (e) {}
			},
		};
	}

	/** Plays one person's packets, with a small cushion so uneven arrival doesn't stutter. */
	function player() {
		const c = audioCtx();
		if (!c) return null;
		// sound -> analyser (how loud they talk) -> volume (proximity voice) -> left/right -> speakers
		const out = c.createGain(), an = c.createAnalyser();
		const pan = typeof c.createStereoPanner === "function" ? c.createStereoPanner() : null;
		an.fftSize = 512;
		an.connect(out);
		if (pan) {
			out.connect(pan);
			pan.connect(c.destination);
		} else {
			out.connect(c.destination);
		}
		const pl = { t: 0, lastSeq: -1, lastAt: 0, dec: null, ts: 0, buf: new Uint8Array(512), closed: false };
		function play(f32, sampleRate) {
			if (pl.closed || !f32.length) return;
			const b = c.createBuffer(1, f32.length, sampleRate);
			b.getChannelData(0).set(f32);
			const s = c.createBufferSource();
			s.buffer = b;
			s.connect(an);
			const now = c.currentTime;
			if (pl.t < now + 0.03 || pl.t > now + 1.2) pl.t = now + 0.22; // after a pause (or too far behind)
			s.start(pl.t);
			pl.t += b.duration;
		}
		function decoder() {
			if (pl.dec || typeof root.AudioDecoder !== "function") return pl.dec;
			try {
				const dec = new root.AudioDecoder({
					output: d => {
						const f = new Float32Array(d.numberOfFrames);
						try { d.copyTo(f, { planeIndex: 0, format: "f32-planar" }); } catch (e) { try { d.copyTo(f, { planeIndex: 0 }); } catch (e2) {} }
						play(f, d.sampleRate);
						d.close();
					},
					error: () => { pl.dec = null; },
				});
				dec.configure({ codec: "opus", sampleRate: 48000, numberOfChannels: 1 });
				pl.dec = dec;
			} catch (e) {
				pl.dec = null;
			}
			return pl.dec;
		}
		return {
			push(pkt) {
				if (pl.closed || !pkt || pkt.length < 4) return;
				const seq = (pkt[1] << 8) | pkt[2], now = Date.now();
				if (pl.lastSeq >= 0 && now - pl.lastAt < 3000) {
					const d = (seq - pl.lastSeq) & 0xffff;
					if (d === 0 || d > 0x8000) return; // came twice, or late (packets can take different relays)
				}
				pl.lastSeq = seq;
				pl.lastAt = now;
				if (pkt[0] === OPUS) {
					const dec = decoder();
					if (!dec) return;
					let o = 4;
					for (let i = 0; i < pkt[3] && o + 2 <= pkt.length; i++) {
						const len = (pkt[o] << 8) | pkt[o + 1];
						o += 2;
						try {
							dec.decode(new root.EncodedAudioChunk({ type: "key", timestamp: (pl.ts += 20000), data: pkt.subarray(o, o + len) }));
						} catch (e) {}
						o += len;
					}
				} else if (pkt[0] === ULAW) {
					const f = new Float32Array(pkt.length - 4);
					for (let i = 4; i < pkt.length; i++) f[i - 4] = ulawDec(pkt[i]);
					play(f, 8000);
				}
			},
			level() {
				if (Date.now() - pl.lastAt > 600) return 0;
				an.getByteTimeDomainData(pl.buf);
				let sum = 0;
				for (let i = 0; i < pl.buf.length; i++) { const v = (pl.buf[i] - 128) / 128; sum += v * v; }
				return Math.sqrt(sum / pl.buf.length);
			},
			heardAt: () => pl.lastAt,
			/** Proximity voice: how loud (0 to 1) and from where (-1 left to 1 right), changing smoothly. */
			setVolume(vol, side) {
				const t = c.currentTime;
				const v = Math.max(0, Math.min(1, Number(vol) || 0)), p = Math.max(-1, Math.min(1, Number(side) || 0));
				try { out.gain.setTargetAtTime(v, t, 0.08); } catch (e) { out.gain.value = v; }
				if (pan) {
					try { pan.pan.setTargetAtTime(p, t, 0.08); } catch (e) { pan.pan.value = p; }
				}
			},
			close() {
				pl.closed = true;
				try { out.disconnect(); an.disconnect(); if (pan) pan.disconnect(); } catch (e) {}
				try { if (pl.dec) pl.dec.close(); } catch (e) {}
			},
		};
	}

	root.AeroVoice = {
		/** True when the browser is holding sound back until you click or press a key. */
		blocked: () => !!(ctx && ctx.state === "suspended"),
		supported: () => !!((root.AudioContext || root.webkitAudioContext) && root.navigator && root.navigator.mediaDevices
			&& root.navigator.mediaDevices.getUserMedia),
		canOpus: () => typeof root.AudioDecoder === "function",
		recorder,
		player,
		bytes: s => new TextEncoder().encode(s),
		text: b => new TextDecoder().decode(b),
	};
})(typeof globalThis !== "undefined" ? globalThis : this);
