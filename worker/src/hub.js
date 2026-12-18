// Aero Client server: the "hub", one Durable Object that keeps every account
// in its own SQLite database. Later steps add friends, chat and calls here.

import { DurableObject } from "cloudflare:workers";
import { handleApi } from "./api.js";

export class AeroHub extends DurableObject {
	constructor(ctx, env) {
		super(ctx, env);
		this.sql = ctx.storage.sql;
		this.env = env;
	}

	async fetch(request) {
		return handleApi(this, request);
	}
}
