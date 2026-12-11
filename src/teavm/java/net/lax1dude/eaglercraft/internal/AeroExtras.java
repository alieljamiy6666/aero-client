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
}
