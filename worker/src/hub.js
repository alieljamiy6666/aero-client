// Aero Client server: the "hub", one Durable Object that keeps every account
// in its own SQLite database, and the games' live connections (WebSockets
// that can sleep while nothing is happening, so they cost almost nothing).

import { DurableObject } from "cloudflare:workers";
import { handleApi, ready, whoToken } from "./api.js";
import { liveClosed, liveMessage, liveOpened } from "./live.js";

export class AeroHub extends DurableObject {
	constructor(ctx, env) {
		super(ctx, env);
		this.ctx = ctx;
		this.sql = ctx.storage.sql;
		this.env = env;
	}

	async fetch(request) {
		const url = new URL(request.url);
		if (url.pathname === "/api/live") {
			return this.openLive(request, url);
		}
		return handleApi(this, request);
	}

	// ---------------- live connections ----------------

	async openLive(request, url) {
		if (request.headers.get("Upgrade") !== "websocket") {
			return new Response("This address is for the game's live connection.", { status: 426 });
		}
		ready(this);
		const me = await whoToken(this, url.searchParams.get("t"));
		if (!me) {
			return new Response("Please log in again.", { status: 401 });
		}
		if (this.socketCount(me.id) >= 4) { // a few tabs at most
			for (const old of this.ctx.getWebSockets(String(me.id)).slice(0, 1)) {
				old.close(4000, "Opened somewhere else");
			}
		}
		const pair = new WebSocketPair();
		const [client, server] = Object.values(pair);
		this.ctx.acceptWebSocket(server, [String(me.id)]);
		server.serializeAttachment({ id: me.id, username: me.username, windowStart: Date.now(), count: 0 });
		liveOpened(this, me);
		return new Response(null, { status: 101, webSocket: client });
	}

	async webSocketMessage(ws, message) {
		const a = ws.deserializeAttachment();
		if (!a) {
			return;
		}
		ready(this);
		const conn = {
			me: { id: a.id, username: a.username },
			send: obj => ws.send(JSON.stringify(obj)),
			allow: max => {
				const t = Date.now();
				if (t - a.windowStart > 10000) {
					a.windowStart = t;
					a.count = 0;
				}
				a.count++;
				ws.serializeAttachment(a);
				return a.count <= max;
			},
		};
		liveMessage(this, conn, typeof message === "string" ? message : "");
	}

	async webSocketClose(ws) {
		this.closed(ws);
	}

	async webSocketError(ws) {
		this.closed(ws);
	}

	closed(ws) {
		const a = ws.deserializeAttachment();
		if (!a) {
			return;
		}
		ready(this);
		const remaining = this.ctx.getWebSockets(String(a.id)).filter(s => s !== ws && s.readyState === 1).length;
		liveClosed(this, { id: a.id, username: a.username }, remaining);
	}

	/** How many live connections an account has open. */
	socketCount(id) {
		return this.ctx.getWebSockets(String(id)).filter(s => s.readyState === 1).length;
	}

	/** Sends an event to every live connection of an account. */
	liveSend(id, obj) {
		const text = JSON.stringify(obj);
		for (const ws of this.ctx.getWebSockets(String(id))) {
			try {
				ws.send(text);
			} catch (e) {
				// it's closing; fine
			}
		}
	}
}
