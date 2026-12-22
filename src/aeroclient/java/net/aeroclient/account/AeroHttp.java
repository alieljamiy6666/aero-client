package net.aeroclient.account;

import java.util.ArrayList;
import java.util.List;

import org.json.JSONObject;

import net.aeroclient.AeroClient;
import net.aeroclient.event.TickEvent;
import net.lax1dude.eaglercraft.internal.AeroExtras;

/**
 * Requests to the Aero server (or the built-in network, which answers the
 * same way when there's no server). They run in the background, and the
 * answer comes back on the game's own thread a moment later (checked every
 * tick), so screens can use it right away.
 */
public final class AeroHttp {

	/** What came back. {@code status} is 0 when the server couldn't be reached. */
	public interface Callback {
		void done(int status, JSONObject json);
	}

	private static final class Pending {
		final int id;
		final Callback callback;
		final long started = System.currentTimeMillis();

		Pending(int id, Callback callback) {
			this.id = id;
			this.callback = callback;
		}
	}

	private static final List<Pending> pending = new ArrayList<>();
	private static boolean installed = false;
	private static final long TIMEOUT_MS = 20000L;

	private AeroHttp() {
	}

	private static void install() {
		if (!installed) {
			installed = true;
			AeroClient.EVENTS.subscribe(TickEvent.class, e -> tick());
		}
	}

	/** Sends a request (GET when body is null, POST otherwise) to a path like "/api/login". */
	public static void request(String path, JSONObject body, String token, Callback callback) {
		install();
		if (!AeroServer.isSetUp()) {
			callback.done(0, new JSONObject().put("error", "Aero accounts need the browser version of Aero Client."));
			return;
		}
		String method = body == null ? "GET" : "POST", text = body == null ? null : body.toString();
		int id = AeroServer.builtIn() ? AeroExtras.netStart(method, path, text, token)
				: AeroExtras.httpStart(method, AeroServer.url() + path, text, token);
		pending.add(new Pending(id, callback));
	}

	private static void tick() {
		if (pending.isEmpty()) {
			return;
		}
		List<Pending> finished = new ArrayList<>();
		for (Pending p : pending) {
			int status = AeroExtras.httpStatus(p.id);
			boolean late = System.currentTimeMillis() - p.started > (AeroServer.builtIn() ? 60000L : TIMEOUT_MS);
			if (status != AeroExtras.HTTP_PENDING || late) {
				finished.add(p);
			}
		}
		pending.removeAll(finished);
		for (Pending p : finished) {
			int status = AeroExtras.httpStatus(p.id);
			if (status == AeroExtras.HTTP_PENDING) {
				status = 0; // took too long
			}
			JSONObject json;
			try {
				String text = AeroExtras.httpText(p.id);
				json = text == null || text.isEmpty() ? new JSONObject() : new JSONObject(text);
			} catch (Throwable t) {
				json = new JSONObject();
			}
			AeroExtras.httpForget(p.id);
			if (status == 0 && !json.has("error")) {
				json.put("error", AeroServer.builtIn() ? "Couldn't connect. Check your internet and try again."
						: "Couldn't reach the Aero server. Check your internet and try again.");
			}
			try {
				p.callback.done(status, json);
			} catch (Throwable t) {
				AeroClient.LOGGER.error("Aero account request failed");
				AeroClient.LOGGER.error(t);
			}
		}
	}

	/** True while a request is waiting for its answer (for spinners). */
	public static boolean busy() {
		return !pending.isEmpty();
	}
}
