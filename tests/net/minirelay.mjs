// A tiny Nostr relay for testing the built-in network (aeronet.js) on this
// computer and on GitHub, without the internet. It keeps events in memory,
// answers REQ with matching events, then EOSE, and sends new events to open
// subscriptions, like the public relays do (NIP-01). Ephemeral events (kinds
// 20000-29999) are passed on but not kept; replaceable ones (30000-39999)
// keep only the newest for each author + "d" tag.
//
//   node tests/net/minirelay.mjs 7447        (or import { startRelay })

import http from "node:http";
import crypto from "node:crypto";

function frame(text) {
	const data = Buffer.from(text, "utf8");
	let head;
	if (data.length < 126) {
		head = Buffer.from([0x81, data.length]);
	} else if (data.length < 65536) {
		head = Buffer.alloc(4);
		head[0] = 0x81;
		head[1] = 126;
		head.writeUInt16BE(data.length, 2);
	} else {
		head = Buffer.alloc(10);
		head[0] = 0x81;
		head[1] = 127;
		head.writeBigUInt64BE(BigInt(data.length), 2);
	}
	return Buffer.concat([head, data]);
}

function matches(f, ev) {
	if (f.ids && !f.ids.includes(ev.id)) return false;
	if (f.authors && !f.authors.includes(ev.pubkey)) return false;
	if (f.kinds && !f.kinds.includes(ev.kind)) return false;
	if (f.since && ev.created_at < f.since) return false;
	if (f.until && ev.created_at > f.until) return false;
	for (const k of Object.keys(f)) {
		if (k[0] === "#" && k.length === 2) {
			const want = f[k];
			if (!ev.tags.some(t => t[0] === k[1] && want.includes(t[1]))) return false;
		}
	}
	return true;
}

export function startRelay(port, opts = {}) {
	const events = [];
	const conns = new Set();
	const maxSize = opts.maxSize || 131072;
	const stats = { published: 0, rejected: 0 };
	const server = http.createServer((req, res) => {
		res.writeHead(200, { "Content-Type": "text/plain" });
		res.end("Aero test relay");
	});
	server.on("upgrade", (req, socket) => {
		const accept = crypto.createHash("sha1").update(req.headers["sec-websocket-key"]
			+ "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").digest("base64");
		socket.write("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n"
			+ "Sec-WebSocket-Accept: " + accept + "\r\n\r\n");
		const conn = { subs: new Map(), send: m => { try { socket.write(frame(JSON.stringify(m))); } catch (e) {} } };
		conns.add(conn);
		let buf = Buffer.alloc(0), parts = [];
		const close = () => { conns.delete(conn); socket.destroy(); };
		const onText = text => {
			let m;
			try { m = JSON.parse(text); } catch (e) { return; }
			if (!Array.isArray(m)) return;
			if (m[0] === "EVENT") {
				const ev = m[1];
				if (!ev || typeof ev.id !== "string" || text.length > maxSize) {
					stats.rejected++;
					conn.send(["OK", ev && ev.id, false, "invalid: too big or bad"]);
					return;
				}
				stats.published++;
				conn.send(["OK", ev.id, true, ""]);
				if (ev.kind >= 20000 && ev.kind < 30000) {
					// ephemeral: just pass it on
				} else if (events.some(e => e.id === ev.id)) {
					return;
				} else if (ev.kind >= 30000 && ev.kind < 40000) {
					const d = (ev.tags.find(t => t[0] === "d") || [])[1] || "";
					for (let i = events.length - 1; i >= 0; i--) {
						const e = events[i];
						const ed = (e.tags.find(t => t[0] === "d") || [])[1] || "";
						if (e.kind === ev.kind && e.pubkey === ev.pubkey && ed === d) {
							if (e.created_at > ev.created_at) return;
							events.splice(i, 1);
						}
					}
					events.push(ev);
				} else {
					events.push(ev);
				}
				for (const c of conns) {
					for (const [id, filters] of c.subs) {
						if (filters.some(f => matches(f, ev))) c.send(["EVENT", id, ev]);
					}
				}
			} else if (m[0] === "REQ") {
				const id = m[1], filters = m.slice(2);
				conn.subs.set(id, filters);
				for (const f of filters) {
					let found = events.filter(e => matches(f, e)).sort((a, b) => b.created_at - a.created_at);
					if (f.limit) found = found.slice(0, f.limit);
					for (const e of found.reverse()) conn.send(["EVENT", id, e]);
				}
				conn.send(["EOSE", id]);
			} else if (m[0] === "CLOSE") {
				conn.subs.delete(m[1]);
			}
		};
		socket.on("data", d => {
			buf = Buffer.concat([buf, d]);
			while (buf.length >= 2) {
				const fin = (buf[0] & 0x80) !== 0, op = buf[0] & 0x0f, masked = (buf[1] & 0x80) !== 0;
				let len = buf[1] & 0x7f, off = 2;
				if (len === 126) {
					if (buf.length < 4) return;
					len = buf.readUInt16BE(2);
					off = 4;
				} else if (len === 127) {
					if (buf.length < 10) return;
					len = Number(buf.readBigUInt64BE(2));
					off = 10;
				}
				const need = off + (masked ? 4 : 0) + len;
				if (buf.length < need) return;
				const mask = masked ? buf.subarray(off, off + 4) : null;
				const payload = Buffer.from(buf.subarray(off + (masked ? 4 : 0), need));
				if (mask) for (let i = 0; i < payload.length; i++) payload[i] ^= mask[i % 4];
				buf = buf.subarray(need);
				if (op === 0x8) { close(); return; }
				if (op === 0x9) { socket.write(Buffer.concat([Buffer.from([0x8a, payload.length]), payload])); continue; }
				if (op === 0x1 || op === 0x0) {
					parts.push(payload);
					if (fin) {
						const text = Buffer.concat(parts).toString("utf8");
						parts = [];
						onText(text);
					}
				}
			}
		});
		socket.on("close", close);
		socket.on("error", close);
	});
	return new Promise(resolve => server.listen(port, () => resolve({
		url: "ws://localhost:" + port, events, stats,
		close: () => { for (const c of conns) c.subs.clear(); server.close(); for (const s of [...conns]) conns.delete(s); },
		dropAll: () => { events.length = 0; },
	})));
}

if (import.meta.url === "file://" + process.argv[1]) {
	const port = Number(process.argv[2] || 7447);
	startRelay(port).then(r => console.log("Aero test relay on " + r.url));
}
