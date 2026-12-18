// Runs the Aero server on this computer for testing: node test/devserver.mjs [port] [db-file]
// Then start the desktop client with -Daero.server=http://localhost:8787

import http from "node:http";
import { handleApi } from "../src/api.js";
import { makeSql } from "./shim.mjs";

const port = parseInt(process.argv[2] || "8787", 10);
const hub = { sql: makeSql(process.argv[3] || ":memory:"), env: { PBKDF2_ITERATIONS: "100000" } };

http.createServer(async (req, res) => {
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
	console.log(new Date().toISOString(), req.method, req.url, response.status);
}).listen(port, () => console.log("Aero test server on http://localhost:" + port));
