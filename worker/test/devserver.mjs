// Runs the Aero server on this computer for testing: node test/devserver.mjs [port] [db-file]
// Then start the desktop client with -Daero.server=http://localhost:8787
// It also answers the game's live connection (/api/live) with a small
// WebSocket server, like the real hub. Calls connect directly here (there's
// no TURN relay on a test computer), and only to localhost.

import http from "node:http";
import crypto from "node:crypto";
import { handleApi, ready, whoToken } from "../src/api.js";
import { liveClosed, liveMessage, liveOpened } from "../src/live.js";
import { makeSql } from "./shim.mjs";

const port = parseInt(process.argv[2] || "8787", 10);
const sockets = new Map(); // account id -> Set of connections
const hub = {
	sql: makeSql(process.argv[3] || ":memory:"),
	env: { PBKDF2_ITERATIONS: "100000", TURN_TEST: "direct" },
	socketCount: id => (sockets.get(id) || new Set()).size,
	liveSend: (id, obj) => {
		for (const c of sockets.get(id) || []) {
			c.send(obj);
		}
	},
};

const server = http.createServer(async (req, res) => {
	const chunks = [];
	for await (const c of req) {
		chunks.push(c);
	}
	const body = Buffer.concat(chunks);
	const request = new Request("http://localhost:" + port + req.url, {
		method: req.method,
		headers: req.headers,
		body: req.method === "GET" || req.method === "HEAD" || body.length === 0 ? undefined : body
	});
	let response;
	if (!req.url.startsWith("/api/")) {
		response = new Response("Aero Client server is running.\n");
	} else {
		response = await handleApi(hub, request);
	}
	res.writeHead(response.status, Object.fromEntries(response.headers));
	res.end(Buffer.from(await response.arrayBuffer()));
	console.log(new Date().toISOString(), req.method, req.url.replace(/t=[^&]+/, "t=..."), response.status);
});

// ---------------- a tiny WebSocket server (text frames only) ----------------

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

server.on("upgrade", async (req, socket) => {
	const url = new URL(req.url, "http://localhost");
	ready(hub);
	const me = url.pathname === "/api/live" ? await whoToken(hub, url.searchParams.get("t")) : null;
	if (!me) {
		socket.end("HTTP/1.1 401 Unauthorized\r\n\r\n");
		return;
	}
	const accept = crypto.createHash("sha1").update(req.headers["sec-websocket-key"]
		+ "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").digest("base64");
	socket.write("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n"
		+ "Sec-WebSocket-Accept: " + accept + "\r\n\r\n");
	let windowStart = Date.now(), count = 0, open = true;
	const conn = {
		me: { id: me.id, username: me.username },
		send: obj => {
			if (open) {
				socket.write(frame(JSON.stringify(obj)));
			}
		},
		allow: max => {
			if (Date.now() - windowStart > 10000) {
				windowStart = Date.now();
				count = 0;
			}
			return ++count <= max;
		},
	};
	if (!sockets.has(me.id)) {
		sockets.set(me.id, new Set());
	}
	sockets.get(me.id).add(conn);
	liveOpened(hub, me);
	console.log(new Date().toISOString(), "live: " + me.username + " connected");
	let buf = Buffer.alloc(0), parts = [];
	const close = () => {
		if (!open) {
			return;
		}
		open = false;
		sockets.get(me.id).delete(conn);
		liveClosed(hub, me, sockets.get(me.id).size);
		console.log(new Date().toISOString(), "live: " + me.username + " left");
		socket.destroy();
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
			if (buf.length < need) {
				return;
			}
			const mask = masked ? buf.subarray(off, off + 4) : null;
			const payload = Buffer.from(buf.subarray(off + (masked ? 4 : 0), need));
			if (mask) {
				for (let i = 0; i < payload.length; i++) payload[i] ^= mask[i % 4];
			}
			buf = buf.subarray(need);
			if (op === 0x8) {
				close();
				return;
			} else if (op === 0x9) { // ping -> pong
				socket.write(Buffer.concat([Buffer.from([0x8a, payload.length]), payload]));
			} else if (op === 0x1 || op === 0x0) {
				parts.push(payload);
				if (fin) {
					const text = Buffer.concat(parts).toString("utf8");
					parts = [];
					liveMessage(hub, conn, text);
				}
			}
		}
	});
	socket.on("close", close);
	socket.on("error", close);
});

server.listen(port, () => console.log("Aero test server on http://localhost:" + port));
