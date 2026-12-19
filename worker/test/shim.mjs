// Test helper: runs the Aero server's API in plain Node (no Cloudflare needed).
// `sql.exec` works like a Durable Object's SQLite, backed by node:sqlite.

import { DatabaseSync } from "node:sqlite";
import { handleApi } from "../src/api.js";

export function makeSql(file = ":memory:") {
	const db = new DatabaseSync(file);
	return {
		exec(query, ...values) {
			if (values.length === 0 && query.trim().split(";").filter((s) => s.trim()).length > 1) {
				db.exec(query);
				return { toArray: () => [], rowsWritten: 0 };
			}
			const st = db.prepare(query);
			if (/^\s*(SELECT|WITH)\b/i.test(query) || /\bRETURNING\b/i.test(query)) {
				const rows = st.all(...values).map((r) => ({ ...r }));
				return { toArray: () => rows, one: () => rows[0], rowsWritten: 0 };
			}
			const info = st.run(...values);
			return { toArray: () => [], rowsWritten: Number(info.changes) };
		}
	};
}

/** A hub like the Durable Object, for tests. `clock` can move time forward. */
export function makeHub(env = {}, file) {
	const hub = { sql: makeSql(file), env: { PBKDF2_ITERATIONS: "2000", ...env }, clock: Date.now() };
	hub.now = () => hub.clock;
	// live connections, pretend: who's "online", and the events that would be sent to each account
	hub.online = new Set();
	hub.sent = [];
	hub.socketCount = id => (hub.online.has(id) ? 1 : 0);
	hub.liveSend = (id, obj) => hub.sent.push({ to: id, ...obj });
	hub.call = async (method, path, body, token, ip = "1.2.3.4") => {
		const headers = { "CF-Connecting-IP": ip };
		if (body !== undefined) {
			headers["Content-Type"] = "application/json";
		}
		if (token) {
			headers.Authorization = "Bearer " + token;
		}
		const res = await handleApi(hub, new Request("http://aero.test" + path, {
			method, headers, body: body === undefined ? undefined : JSON.stringify(body)
		}));
		const text = await res.text();
		return { status: res.status, data: text ? JSON.parse(text) : null, headers: res.headers };
	};
	return hub;
}
