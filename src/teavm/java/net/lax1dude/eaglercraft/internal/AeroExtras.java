package net.lax1dude.eaglercraft.internal;

import org.teavm.jso.JSBody;
import org.teavm.jso.typedarrays.ArrayBuffer;

import net.lax1dude.eaglercraft.internal.teavm.TeaVMBlobURLHandle;
import net.lax1dude.eaglercraft.internal.teavm.TeaVMBlobURLManager;
import net.lax1dude.eaglercraft.internal.teavm.TeaVMUtils;

/**
 * Aero Client: browser features for the Music Player (playing your own songs
 * with an HTML audio element) and Screenshot to Clipboard. Every platform has
 * a class with this name; this one is for the browser.
 */
public class AeroExtras {

	public static final int MUSIC_STOPPED = 0, MUSIC_PLAYING = 1, MUSIC_PAUSED = 2, MUSIC_ENDED = 3, MUSIC_FAILED = 4;
	public static final int CLIP_PENDING = 0, CLIP_DONE = 1, CLIP_FAILED = 2;

	private static TeaVMBlobURLHandle musicUrl;

	@JSBody(script = "return typeof Audio !== \"undefined\";")
	private static native boolean hasAudio();

	public static boolean musicSupported() {
		try {
			return hasAudio();
		} catch (Throwable t) {
			return false;
		}
	}

	@JSBody(params = { "url", "vol" }, script = "var g = window.__aeroMusic; if (g && g.a) { try { g.a.pause(); } catch (e) {} }"
			+ "g = window.__aeroMusic = { a: new Audio(url), ended: false, failed: false };"
			+ "g.a.volume = Math.max(0, Math.min(1, vol));"
			+ "g.a.onended = function() { g.ended = true; }; g.a.onerror = function() { g.failed = true; };"
			+ "var p = g.a.play(); if (p && p.catch) { p.catch(function() { g.failed = true; }); }")
	private static native void playUrl(String url, float vol);

	@JSBody(script = "var g = window.__aeroMusic; if (g && g.a) { g.a.pause(); }")
	private static native void pauseImpl();

	@JSBody(script = "var g = window.__aeroMusic; if (g && g.a) { g.ended = false; var p = g.a.play(); if (p && p.catch) { p.catch(function() {}); } }")
	private static native void resumeImpl();

	@JSBody(script = "var g = window.__aeroMusic; if (g && g.a) { try { g.a.pause(); g.a.src = \"\"; } catch (e) {} } window.__aeroMusic = null;")
	private static native void stopImpl();

	@JSBody(params = { "v" }, script = "var g = window.__aeroMusic; if (g && g.a) { g.a.volume = Math.max(0, Math.min(1, v)); }")
	private static native void volumeImpl(float v);

	@JSBody(script = "var g = window.__aeroMusic; if (!g || !g.a) { return 0; } if (g.failed) { return 4; } if (g.ended) { return 3; } return g.a.paused ? 2 : 1;")
	private static native int stateImpl();

	@JSBody(script = "var g = window.__aeroMusic; return (g && g.a && isFinite(g.a.currentTime)) ? g.a.currentTime : 0;")
	private static native double positionImpl();

	@JSBody(script = "var g = window.__aeroMusic; return (g && g.a && isFinite(g.a.duration)) ? g.a.duration : 0;")
	private static native double durationImpl();

	/** Starts playing a song (the bytes of an mp3, ogg, wav... file), replacing the one playing. */
	public static void musicPlay(byte[] data, String mime, float volume) {
		musicStop();
		musicUrl = TeaVMBlobURLManager.registerNewURLByte(data, mime);
		playUrl(musicUrl.toExternalForm(), volume);
	}

	public static void musicPause() {
		pauseImpl();
	}

	public static void musicResume() {
		resumeImpl();
	}

	public static void musicStop() {
		stopImpl();
		if (musicUrl != null) {
			musicUrl.release();
			musicUrl = null;
		}
	}

	public static void musicSetVolume(float volume) {
		volumeImpl(volume);
	}

	/** One of the MUSIC_ values. */
	public static int musicState() {
		return stateImpl();
	}

	/** Seconds into the song, and the song's length (0 if not known yet). */
	public static float musicPosition() {
		return (float) positionImpl();
	}

	public static float musicDuration() {
		return (float) durationImpl();
	}

	@JSBody(params = { "buf" }, script = "window.__aeroClip = 0; try { if (!navigator.clipboard || !navigator.clipboard.write || typeof ClipboardItem === \"undefined\") { window.__aeroClip = 2; return; }"
			+ "var b = new Blob([buf], { type: \"image/png\" });"
			+ "navigator.clipboard.write([new ClipboardItem({ \"image/png\": b })]).then(function() { window.__aeroClip = 1; }, function() { window.__aeroClip = 2; });"
			+ "} catch (e) { window.__aeroClip = 2; }")
	private static native void copyPng(ArrayBuffer buf);

	/** Starts copying a PNG picture to the clipboard; check {@link #copyImageState()}. */
	public static void copyImage(byte[] png) {
		copyPng(TeaVMUtils.unwrapArrayBuffer(png));
	}

	@JSBody(script = "return window.__aeroClip | 0;")
	private static native int clipState();

	/** One of the CLIP_ values. */
	public static int copyImageState() {
		return clipState();
	}
	// ---------------- web requests (Aero accounts) ----------------

	public static final int HTTP_PENDING = -1, HTTP_FAILED = 0;

	@JSBody(params = { "m", "url", "body", "token" }, script = "var g = window.__aeroHttp || (window.__aeroHttp = { n: 0, r: {} });"
			+ "var id = ++g.n; g.r[id] = { s: -1, t: \"\" };"
			+ "var h = {}; if (body !== null) { h[\"Content-Type\"] = \"application/json\"; }"
			+ "if (token !== null) { h[\"Authorization\"] = \"Bearer \" + token; }"
			+ "try { fetch(url, { method: m, headers: h, body: body === null ? undefined : body, mode: \"cors\", cache: \"no-store\", credentials: \"omit\" })"
			+ ".then(function(res) { return res.text().then(function(t) { g.r[id] = { s: res.status, t: t }; }); })"
			+ ".catch(function() { g.r[id] = { s: 0, t: \"\" }; }); } catch (e) { g.r[id] = { s: 0, t: \"\" }; }"
			+ "return id;")
	private static native int httpStartImpl(String m, String url, String body, String token);

	@JSBody(params = { "id" }, script = "var g = window.__aeroHttp; var r = g && g.r[id]; return r ? r.s : 0;")
	private static native int httpStatusImpl(int id);

	@JSBody(params = { "id" }, script = "var g = window.__aeroHttp; var r = g && g.r[id]; return r ? r.t : \"\";")
	private static native String httpTextImpl(int id);

	@JSBody(params = { "id" }, script = "var g = window.__aeroHttp; if (g) { delete g.r[id]; }")
	private static native void httpForgetImpl(int id);

	/**
	 * Starts a web request (body and token may be null). Returns its number;
	 * check {@link #httpStatus(int)} until it isn't HTTP_PENDING.
	 */
	public static int httpStart(String method, String url, String body, String token) {
		try {
			return httpStartImpl(method, url, body, token);
		} catch (Throwable t) {
			return -1;
		}
	}

	/** HTTP_PENDING while waiting, HTTP_FAILED (0) if it couldn't connect, else the HTTP status. */
	public static int httpStatus(int id) {
		return id < 0 ? HTTP_FAILED : httpStatusImpl(id);
	}

	public static String httpText(int id) {
		return id < 0 ? "" : httpTextImpl(id);
	}

	/** Forget a finished request. */
	public static void httpForget(int id) {
		if (id >= 0) {
			httpForgetImpl(id);
		}
	}

	@JSBody(params = { "p", "text" }, script = "try { if (typeof window.__aeroBoot === \"function\") window.__aeroBoot(p, text); } catch (e) {}")
	private static native void bootImpl(float p, String text);

	/** Tells the Aero Launcher page how far the game has started (0 to 1), for its "Starting Up" screen. */
	public static void bootProgress(float p, String text) {
		try {
			bootImpl(p, text);
		} catch (Throwable t) {
		}
	}

	@JSBody(script = "try { if (typeof window.__aeroNeedKey === \"function\") window.__aeroNeedKey(); } catch (e) {}")
	private static native void needKeyImpl();

	/** The game is about to wait for a key press or click: the launcher page must get out of the way. */
	public static void needKey() {
		try {
			needKeyImpl();
		} catch (Throwable t) {
		}
	}

	@JSBody(script = "try { if (window.AERO_DATA) { window.location.reload(); } else { window.location.href = \"index.html\"; } } catch (e) {}")
	private static native void toLauncherImpl();

	/** Leaves the game for the Aero Launcher (this page's own launcher, or the website's). */
	public static void backToLauncher() {
		try {
			toLauncherImpl();
		} catch (Throwable t) {
		}
	}

	@JSBody(script = "try { if (typeof window.__aeroReady === \"function\") window.__aeroReady(); } catch (e) {}")
	private static native void readyImpl();

	/** Tells the Aero Launcher page the game is on screen, so it can fade its "Starting Up" screen away. */
	public static void gameReady() {
		try {
			readyImpl();
		} catch (Throwable t) {
		}
	}

	@JSBody(script = "try { var v = window.localStorage.getItem(\"aeroServerOverride\"); return v ? v : null; } catch (e) { return null; }")
	private static native String overrideImpl();

	/** For testing only: a different Aero server set in this browser's storage (null = none). */
	public static String serverOverride() {
		try {
			return overrideImpl();
		} catch (Throwable t) {
			return null;
		}
	}
}
