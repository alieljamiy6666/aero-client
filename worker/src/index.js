// Aero Client server: the Cloudflare Worker in front of the hub.
// Every /api/ request goes to the one AeroHub Durable Object.

import { CORS } from "./api.js";
export { AeroHub } from "./hub.js";

export default {
	async fetch(request, env) {
		const url = new URL(request.url);
		if (url.pathname === "/" || url.pathname === "") {
			return new Response("Aero Client server is running.\n", {
				headers: { "Content-Type": "text/plain; charset=utf-8", ...CORS }
			});
		}
		if (!url.pathname.startsWith("/api/")) {
			return new Response("Not found.\n", { status: 404, headers: CORS });
		}
		const hub = env.HUB.get(env.HUB.idFromName("main"));
		return hub.fetch(request);
	}
};
