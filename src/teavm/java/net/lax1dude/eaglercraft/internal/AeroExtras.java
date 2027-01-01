package net.lax1dude.eaglercraft.internal;

import org.teavm.interop.Async;
import org.teavm.interop.AsyncCallback;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;
import org.teavm.jso.typedarrays.Float32Array;
import org.teavm.jso.webgl.WebGLFramebuffer;
import org.teavm.jso.typedarrays.ArrayBuffer;
import net.lax1dude.eaglercraft.internal.IFramebufferGL;
import org.teavm.jso.typedarrays.Int8Array;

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

	@JSBody(params = { "url", "vol" }, script = "var store = window.__aeroMusic; if (store && store.a) { try { store.a.pause(); } catch (e) {} }"
			+ "store = window.__aeroMusic = { a: new Audio(url), ended: false, failed: false };"
			+ "store.a.volume = Math.max(0, Math.min(1, vol));"
			+ "store.a.onended = function() { store.ended = true; }; store.a.onerror = function() { store.failed = true; };"
			+ "var playing = store.a.play(); if (playing && playing.catch) { playing.catch(function() { store.failed = true; }); }")
	private static native void playUrl(String url, float vol);

	@JSBody(script = "var g = window.__aeroMusic; if (g && g.a) { g.a.pause(); }")
	private static native void pauseImpl();

	@JSBody(script = "var g = window.__aeroMusic; if (g && g.a) { g.ended = false; var p = g.a.play(); if (p && p.catch) { p.catch(function() {}); } }")
	private static native void resumeImpl();

	@JSBody(script = "var g = window.__aeroMusic; if (g && g.a) { try { g.a.pause(); g.a.src = \"\"; } catch (e) {} } window.__aeroMusic = null;")
	private static native void stopImpl();

	@JSBody(params = { "v" }, script = "var store = window.__aeroMusic; if (store && store.a) { store.a.volume = Math.max(0, Math.min(1, v)); }")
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

	@JSBody(params = { "seconds" }, script = "var musicStore = window.__aeroMusic; if (musicStore && musicStore.a && isFinite(musicStore.a.duration)) { musi"
			+ "cStore.a.currentTime = Math.max(0, Math.min(musicStore.a.duration - 0.05, seconds)); musicStore.ended = false;"
			+ " }")
	private static native void seekImpl(float seconds);

	/** Music Player: jumps to this many seconds into the song. */
	public static void musicSeek(float seconds) {
		seekImpl(seconds);
	}

	/** Seconds into the song, and the song's length (0 if not known yet). */
	public static float musicPosition() {
		return (float) positionImpl();
	}

	public static float musicDuration() {
		return (float) durationImpl();
	}

	@JSBody(params = { "buf" }, script = "window.__aeroClip = 0; try { if (!navigator.clipboard || !navigator.clipboard.write || typeof ClipboardItem === \"undefined\") { window.__aeroClip = 2; return; }"
			+ "var blob = new Blob([buf], { type: \"image/png\" });"
			+ "navigator.clipboard.write([new ClipboardItem({ \"image/png\": blob })]).then(function() { window.__aeroClip = 1; }, function() { window.__aeroClip = 2; });"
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

	@JSBody(params = { "m", "url", "body", "token" }, script = "var store = window.__aeroHttp || (window.__aeroHttp = { n: 0, r: {} });"
			+ "var id = ++store.n; store.r[id] = { s: -1, t: \"\" };"
			+ "var hdrs = {}; if (body !== null) { hdrs[\"Content-Type\"] = \"application/json\"; }"
			+ "if (token !== null) { hdrs[\"Authorization\"] = \"Bearer \" + token; }"
			+ "try { fetch(url, { method: m, headers: hdrs, body: body === null ? undefined : body, mode: \"cors\", cache: \"no-store\", credentials: \"omit\" })"
			+ ".then(function(res) { return res.text().then(function(txt) { store.r[id] = { s: res.status, t: txt }; }); })"
			+ ".catch(function() { store.r[id] = { s: 0, t: \"\" }; }); } catch (e) { store.r[id] = { s: 0, t: \"\" }; }"
			+ "return id;")
	private static native int httpStartImpl(String m, String url, String body, String token);

	@JSBody(params = { "id" }, script = "var store = window.__aeroHttp; var req = store && store.r[id]; return req ? req.s : 0;")
	private static native int httpStatusImpl(int id);

	@JSBody(params = { "id" }, script = "var store = window.__aeroHttp; var req = store && store.r[id]; return req ? req.t : \"\";")
	private static native String httpTextImpl(int id);

	@JSBody(params = { "id" }, script = "var store = window.__aeroHttp; if (store) { delete store.r[id]; }")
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

	// ---------------- the built-in network (aeronet.js: accounts, chats and party without a server) ----------------

	@JSBody(params = { "code" }, script = "try { if (!window.AeroNet) { (new Function(code))(); } } catch (e) { console.error(\"[aeronet] \" + e); }")
	private static native void netInstallImpl(String code);

	@JSBody(script = "try { return !!(window.AeroNet && window.AeroNet.supported()); } catch (e) { return false; }")
	private static native boolean netSupportedImpl();

	@JSBody(params = { "m", "path", "body", "token" }, script = "return window.AeroNet.request(m, path, body, token);")
	private static native int netStartImpl(String m, String path, String body, String token);

	@JSBody(params = { "token" }, script = "return window.AeroNet.liveOpen(token);")
	private static native int netLiveOpenImpl(String token);

	@JSBody(params = { "id" }, script = "try { return window.AeroNet.liveState(id); } catch (e) { return 2; }")
	private static native int netLiveStateImpl(int id);

	@JSBody(params = { "id" }, script = "try { return window.AeroNet.liveNext(id); } catch (e) { return null; }")
	private static native String netLiveNextImpl(int id);

	@JSBody(params = { "id", "text" }, script = "try { window.AeroNet.liveSend(id, text); } catch (e) {}")
	private static native void netLiveSendImpl(int id, String text);

	@JSBody(params = { "id" }, script = "try { window.AeroNet.liveClose(id); } catch (e) {}")
	private static native void netLiveCloseImpl(int id);

	@JSBody(script = "try { return window.AeroNet ? window.AeroNet.connectedRelays() : 0; } catch (e) { return 0; }")
	private static native int netRelaysImpl();

	/** Loads aeronet.js into the page (once). */
	public static void netInstall(String code) {
		try {
			netInstallImpl(code);
		} catch (Throwable t) {
		}
	}

	/** True when this browser can run the built-in network. */
	public static boolean netSupported() {
		try {
			return netSupportedImpl();
		} catch (Throwable t) {
			return false;
		}
	}

	/** Like {@link #httpStart}, but answered by the built-in network; check it with httpStatus/httpText. */
	public static int netStart(String method, String path, String body, String token) {
		try {
			return netStartImpl(method, path, body, token);
		} catch (Throwable t) {
			return -1;
		}
	}

	public static int netLiveOpen(String token) {
		try {
			return netLiveOpenImpl(token);
		} catch (Throwable t) {
			return -1;
		}
	}

	/** 0 connecting, 1 open, 2 closed. */
	public static int netLiveState(int id) {
		return id < 0 ? 2 : netLiveStateImpl(id);
	}

	public static String netLiveNext(int id) {
		return id < 0 ? null : netLiveNextImpl(id);
	}

	public static void netLiveSend(int id, String text) {
		if (id >= 0) {
			netLiveSendImpl(id, text);
		}
	}

	public static void netLiveClose(int id) {
		if (id >= 0) {
			netLiveCloseImpl(id);
		}
	}

	// ---------------- Host World (world.js: friends join your world, through the relay) ----------------

	@JSBody(params = { "code" }, script = "try { if (!window.AeroWorld) { (new Function(code))(); } } catch (e) { console.error(\"[world] \" + e); }")
	private static native void worldInstallImpl(String code);

	@JSBody(script = "try { return !!(window.AeroWorld && window.AeroWorld.supported()); } catch (e) { return false; }")
	private static native boolean worldSupportedImpl();

	@JSBody(params = { "json" }, script = "try { window.AeroWorld.setIce(json); } catch (e) {}")
	private static native void worldSetIceImpl(String json);

	@JSBody(params = { "host", "id" }, script = "try { return !!window.AeroWorld.join(host, id); } catch (e) { return false; }")
	private static native boolean worldJoinImpl(String host, String id);

	@JSBody(params = { "from", "id", "json" }, script = "try { window.AeroWorld.signal(from, id, json); } catch (e) {}")
	private static native void worldSignalImpl(String from, String id, String json);

	@JSBody(params = { "peer" }, script = "try { window.AeroWorld.accept(peer); } catch (e) {}")
	private static native void worldAcceptImpl(String peer);

	@JSBody(params = { "peer" }, script = "try { window.AeroWorld.reject(peer); } catch (e) {}")
	private static native void worldRejectImpl(String peer);

	@JSBody(script = "try { return window.AeroWorld ? window.AeroWorld.take() : null; } catch (e) { return null; }")
	private static native String worldTakeImpl();

	@JSBody(script = "try { return window.AeroWorld ? window.AeroWorld.event() : null; } catch (e) { return null; }")
	private static native String worldEventImpl();

	@JSBody(script = "try { return window.AeroWorld ? window.AeroWorld.waiting() : \"[]\"; } catch (e) { return \"[]\"; }")
	private static native String worldWaitingImpl();

	@JSBody(params = { "peer" }, script = "try { return !!(window.AeroWorld && window.AeroWorld.isOpen(peer)); } catch (e) { return false; }")
	private static native boolean worldIsOpenImpl(String peer);

	@JSBody(params = { "peer", "bytes" }, script = "try { return !!window.AeroWorld.send(peer, bytes); } catch (e) { return false; }")
	private static native boolean worldSendImpl(String peer, Int8Array bytes);

	@JSBody(params = { "peer" }, script = "try { return window.AeroWorld ? window.AeroWorld.recv(peer) : null; } catch (e) { return null; }")
	private static native Int8Array worldRecvImpl(String peer);

	@JSBody(params = { "peer" }, script = "try { window.AeroWorld.close(peer); } catch (e) {}")
	private static native void worldCloseImpl(String peer);

	@JSBody(script = "try { if (window.AeroWorld) window.AeroWorld.closeAll(); } catch (e) {}")
	private static native void worldCloseAllImpl();

	public static void worldInstall(String code) {
		try {
			worldInstallImpl(code);
		} catch (Throwable t) {
		}
	}

	public static boolean worldSupported() {
		try {
			return worldSupportedImpl();
		} catch (Throwable t) {
			return false;
		}
	}

	public static void worldSetIce(String json) {
		worldSetIceImpl(json);
	}

	public static boolean worldJoin(String host, String id) {
		return worldJoinImpl(host, id);
	}

	public static void worldSignal(String from, String id, String json) {
		worldSignalImpl(from, id, json);
	}

	public static void worldAccept(String peer) {
		worldAcceptImpl(peer);
	}

	public static void worldReject(String peer) {
		worldRejectImpl(peer);
	}

	public static String worldTake() {
		return worldTakeImpl();
	}

	public static String worldEvent() {
		return worldEventImpl();
	}

	/** JSON list of the peers that have packets waiting. */
	public static String worldWaiting() {
		return worldWaitingImpl();
	}

	public static boolean worldIsOpen(String peer) {
		return worldIsOpenImpl(peer);
	}

	/** Sends one packet (the bytes are copied, so the array can be reused). */
	public static boolean worldSend(String peer, byte[] bytes) {
		return worldSendImpl(peer, TeaVMUtils.unwrapByteArray(bytes));
	}

	/** The next packet from a peer, or null. */
	public static byte[] worldRecv(String peer) {
		Int8Array a = worldRecvImpl(peer);
		return a == null ? null : TeaVMUtils.wrapByteArray(a);
	}

	public static void worldClose(String peer) {
		worldCloseImpl(peer);
	}

	public static void worldCloseAll() {
		worldCloseAllImpl();
	}

	/** How many message relays are connected right now. */
	public static int netRelays() {
		try {
			return netRelaysImpl();
		} catch (Throwable t) {
			return 0;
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

	// ---------------- the notch and rounded corners (iPhones and others) ----------------

	@JSBody(script = "var safeProbe = window.__aeroSafeProbe; if (!safeProbe && document.body) { safeProbe = document.createElement("
			+ "\"div\"); safeProbe.style.cssText = \"position:fixed;left:0;top:0;width:0;height:0;visibility:hidden;pointer-e"
			+ "vents:none;padding:env(safe-area-inset-top) env(safe-area-inset-right) env(safe-area-inset-bottom) env(safe-ar"
			+ "ea-inset-left);\"; document.body.appendChild(safeProbe); window.__aeroSafeProbe = safeProbe; } if (!safeProbe)"
			+ " { return \"0,0,0,0,0\"; } var probeStyle = window.getComputedStyle(safeProbe); return [parseFloat(probeStyle."
			+ "paddingTop) || 0, parseFloat(probeStyle.paddingRight) || 0, parseFloat(probeStyle.paddingBottom) || 0, parseFl"
			+ "oat(probeStyle.paddingLeft) || 0, window.innerWidth || 0].join(\",\");")
	private static native String safeAreaImpl();

	/** The screen's notch and rounded corners: "top,right,bottom,left,pageWidth" in page pixels (all 0 when none). */
	public static String safeArea() {
		try {
			return safeAreaImpl();
		} catch (Throwable t) {
			return "0,0,0,0,0";
		}
	}

	// ---------------- which device this is ----------------

	@JSBody(script = "var userAgentText = navigator.userAgent || \"\"; var touchPointCount = navigator.maxTouchPoints || 0; var mode"
			+ "lText = String(window.__aeroDeviceModel || \"\"); var isIPhone = /iPhone|iPod/.test(userAgentText); var isIPad"
			+ " = /iPad/.test(userAgentText) || (/Macintosh/.test(userAgentText) && touchPointCount > 1); var isAndroid = /An"
			+ "droid/i.test(userAgentText); var isSamsung = /SamsungBrowser|SAMSUNG|; SM-[A-Z0-9]/i.test(userAgentText) || /^"
			+ "SM-/i.test(modelText); var isFire = /Silk\\/|; KF[A-Z]{2,5}[ ;)]/.test(userAgentText); var isChromebook = /CrO"
			+ "S/.test(userAgentText); var coarsePointer = false; try { coarsePointer = window.matchMedia(\"(pointer: coarse)"
			+ "\").matches; } catch (mediaErr) { } var shortSide = Math.min(window.screen ? window.screen.width : 0, window.s"
			+ "creen ? window.screen.height : 0); var deviceKind = \"computer\"; if (isIPhone) { deviceKind = \"phone\"; } el"
			+ "se if (isIPad || isFire) { deviceKind = \"tablet\"; } else if (isAndroid) { deviceKind = /Mobile/i.test(userAg"
			+ "entText) ? \"phone\" : \"tablet\"; } else if (!isChromebook && coarsePointer && touchPointCount > 0) { deviceK"
			+ "ind = shortSide >= 600 ? \"tablet\" : \"phone\"; } var deviceMaker = (isIPhone || isIPad) ? \"Apple\" : isSams"
			+ "ung ? \"Samsung\" : isFire ? \"Amazon\" : /Pixel/.test(userAgentText + modelText) ? \"Google\" : isAndroid ? \""
			+ "Android\" : isChromebook ? \"Chromebook\" : \"\"; var deviceName = isIPhone ? \"iPhone\" : isIPad ? \"iPad\" :"
			+ " isFire ? \"Fire tablet\" : isSamsung ? (deviceKind === \"tablet\" ? \"Samsung Galaxy tablet\" : \"Samsung Gal"
			+ "axy phone\") : deviceMaker === \"Google\" ? (deviceKind === \"tablet\" ? \"Pixel tablet\" : \"Pixel phone\") :"
			+ " isAndroid ? (deviceKind === \"tablet\" ? \"Android tablet\" : \"Android phone\") : isChromebook ? \"Chromeboo"
			+ "k\" : deviceKind === \"computer\" ? \"computer\" : deviceKind; if (/OculusBrowser|Quest|Pico/.test(userAgentText)) { var rememberedModel = \"\"; try { rememberedModel = localStorage.getItem(\"aero.vrModel\") || \"\"; } catch (storeErr) { } deviceKind = \"headset\"; deviceMaker = /Pico/i.test(userAgentText) ? \"Pico\" : \"Meta\"; deviceName = /Quest Pro/.test(userAgentText) ? \"Meta Quest Pro\" : /Quest 3/.test(userAgentText) ? (/^Meta Quest 3S?$/.test(rememberedModel) ? rememberedModel : \"Meta Quest 3 or 3S\") : /Quest 2/.test(userAgentText) ? \"Meta Quest 2\" : /Quest/.test(userAgentText) ? \"Meta Quest\" : \"VR headset\"; } var homeScreen = false; try { homeScreen = navi"
			+ "gator.standalone === true || window.matchMedia(\"(display-mode: standalone)\").matches || window.matchMedia(\""
			+ "(display-mode: fullscreen)\").matches; } catch (standaloneErr) { } return deviceKind + \"|\" + deviceMaker + \""
			+ "|\" + deviceName + \"|\" + (homeScreen ? \"1\" : \"0\");")
	private static native String deviceInfoImpl();

	private static String deviceCached;

	/**
	 * This device: "kind|maker|name|home", kind being phone, tablet or computer (like "phone|Apple|iPhone|0" or
	 * "tablet|Samsung|Samsung Galaxy tablet|0"); home is 1 when opened from the home screen.
	 */
	public static String deviceInfo() {
		if (deviceCached == null) {
			try {
				deviceCached = deviceInfoImpl();
			} catch (Throwable t) {
				deviceCached = "computer|||0";
			}
		}
		return deviceCached;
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

	/** Back to the launcher: leaves VR first (a headset's browser can crash when a page goes away while it's in VR). */
	@JSBody(script = "try {"
			+ " var aeroGo = function () { try { if (window.AERO_DATA) { window.location.reload(); } else { window.location.href = \"index.html\"; } } catch (e2) {} };"
			+ " var aeroVrApi = window.aeroVR; var aeroInVr = !!(aeroVrApi && aeroVrApi.active && aeroVrApi.active());"
			+ " if (aeroInVr) { try { aeroVrApi.end(); } catch (e3) {} setTimeout(aeroGo, 500); } else { aeroGo(); }"
			+ " } catch (e) { try { window.location.reload(); } catch (e5) {} }")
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

	// ---------------- calls (voice and screen sharing) ----------------
	// The call engine is aeroclient/calls.js from the game's files (run once);
	// these just talk to window.AeroCalls.

	@JSBody(params = { "code" }, script = "try { if (!window.AeroCalls) { (new Function(code))(); } } catch (e) {}")
	private static native void callsInstallImpl(String code);

	public static void callsInstall(String code) {
		try {
			callsInstallImpl(code);
		} catch (Throwable t) {
		}
	}

	@JSBody(script = "try { return !!(window.AeroCalls && window.AeroCalls.supported()); } catch (e) { return false; }")
	private static native boolean callsSupportedImpl();

	public static boolean callsSupported() {
		try {
			return callsSupportedImpl();
		} catch (Throwable t) {
			return false;
		}
	}

	@JSBody(script = "try { return !!(window.AeroCalls && window.AeroCalls.canShare()); } catch (e) { return false; }")
	private static native boolean callCanShareImpl();

	public static boolean callCanShare() {
		try {
			return callCanShareImpl();
		} catch (Throwable t) {
			return false;
		}
	}

	@JSBody(params = { "json" }, script = "try { window.AeroCalls.start(json); } catch (e) {}")
	public static native void callStart(String json);

	@JSBody(params = { "json" }, script = "try { window.AeroCalls.signal(json); } catch (e) {}")
	public static native void callSignal(String json);

	@JSBody(script = "try { return window.AeroCalls ? window.AeroCalls.take() : null; } catch (e) { return null; }")
	public static native String callTake();

	@JSBody(script = "try { return window.AeroCalls ? String(window.AeroCalls.state()) : \"idle\"; } catch (e) { return \"idle\"; }")
	public static native String callState();

	@JSBody(params = { "on" }, script = "try { window.AeroCalls.mute(on); } catch (e) {}")
	public static native void callMute(boolean on);

	@JSBody(params = { "on" }, script = "try { window.AeroCalls.share(on); } catch (e) {}")
	public static native void callShare(boolean on);

	@JSBody(script = "try { window.AeroCalls.prepareShare(); } catch (e) {}")
	public static native void callPrepareShare();

	@JSBody(script = "try { return !!(window.AeroCalls && window.AeroCalls.sharing()); } catch (e) { return false; }")
	public static native boolean callSharing();

	@JSBody(script = "try { return !!(window.AeroCalls && window.AeroCalls.watching()); } catch (e) { return false; }")
	public static native boolean callWatching();

	@JSBody(script = "try { return !!(window.AeroCalls && window.AeroCalls.noMic()); } catch (e) { return false; }")
	public static native boolean callNoMic();

	@JSBody(script = "try { return window.AeroCalls && window.AeroCalls.micLevel ? +window.AeroCalls.micLevel() : 0; } catch (e) { return 0; }")
	public static native double callMicLevel();

	@JSBody(script = "try { return window.AeroCalls && window.AeroCalls.theirLevel ? +window.AeroCalls.theirLevel() : 0; } catch (e) { return 0; }")
	public static native double callTheirLevel();

	@JSBody(script = "try { return !!(window.AeroCalls && window.AeroCalls.soundBlocked && window.AeroCalls.soundBlocked()); } catch (e) { return false; }")
	public static native boolean callSoundBlocked();

	@JSBody(script = "try { window.AeroCalls.showViewer(); } catch (e) {}")
	public static native void callShowViewer();

	@JSBody(script = "try { if (window.AeroCalls) window.AeroCalls.hangup(); } catch (e) {}")
	public static native void callHangup();

	// ---------------- the Friends Party voice chat (party.js) ----------------

	@JSBody(script = "try { return !!(window.AeroParty && window.AeroParty.supported()); } catch (e) { return false; }")
	public static native boolean partySupported();

	@JSBody(params = { "json" }, script = "try { window.AeroParty.join(json); } catch (e) {}")
	public static native void partyJoin(String json);

	@JSBody(params = { "json" }, script = "try { window.AeroParty.peers(json); } catch (e) {}")
	public static native void partyPeers(String json);

	@JSBody(params = { "from", "json" }, script = "try { window.AeroParty.signal(from, json); } catch (e) {}")
	public static native void partySignal(String from, String json);

	@JSBody(script = "try { return window.AeroParty ? window.AeroParty.take() : null; } catch (e) { return null; }")
	public static native String partyTake();

	@JSBody(params = { "on" }, script = "try { window.AeroParty.mute(on); } catch (e) {}")
	public static native void partyMute(boolean on);

	@JSBody(script = "try { if (window.AeroParty) window.AeroParty.leave(); } catch (e) {}")
	public static native void partyLeave();

	@JSBody(script = "try { return window.AeroParty ? String(window.AeroParty.state()) : \"off\"; } catch (e) { return \"off\"; }")
	public static native String partyState();

	@JSBody(script = "try { return window.AeroParty ? window.AeroParty.talking() : \"[]\"; } catch (e) { return \"[]\"; }")
	public static native String partyTalking();

	@JSBody(script = "try { return window.AeroParty ? window.AeroParty.connected() : \"[]\"; } catch (e) { return \"[]\"; }")
	public static native String partyConnected();

	@JSBody(script = "try { return !!(window.AeroParty && window.AeroParty.noMic()); } catch (e) { return false; }")
	public static native boolean partyNoMic();

	/** Proximity voice: how loud one party friend is (0 to 1) and where from (-1 left to 1 right). */
	@JSBody(params = { "name", "vol", "pan" }, script = "try { if (window.AeroParty && window.AeroParty.volume) "
			+ "window.AeroParty.volume(name, vol, pan); } catch (e) {}")
	public static native void partyVolume(String name, float vol, float pan);

	// ---------------- emoji and voice messages (Aero Social) ----------------

	// The picture is written straight into the game's own int[] (unwrapIntArray gives its JS view), the usual
	// Eaglercraft way of getting pixels out of the browser. Returns "" when it worked, or what went wrong.
	// The script only uses long names of its own: TeaVM renames a script's inputs to one-letter names, which once
	// clashed with the script's own "c" (the canvas) so the size became NaN and every emoji fell back to the plain font
	@JSBody(params = { "text", "size", "out" }, script = "try { var emSize = Math.floor(Number(size)) || 32;"
			+ "var emCanvas = window.__aeroEmojiCanvas || (window.__aeroEmojiCanvas = document.createElement(\"canvas\"));"
			+ "emCanvas.width = emSize; emCanvas.height = emSize; var emCtx = emCanvas.getContext(\"2d\", { willReadFrequently: true });"
			+ "emCtx.clearRect(0, 0, emSize, emSize);"
			// white, so a computer without a color emoji font still shows a plain (white) emoji, not a black one on the dark menus
			+ "emCtx.textAlign = \"center\"; emCtx.textBaseline = \"middle\"; emCtx.fillStyle = \"#ffffff\";"
			+ "emCtx.font = Math.floor(emSize * 0.84) + \"px 'Apple Color Emoji','Segoe UI Emoji','Noto Color Emoji','Twemoji Mozilla','Segoe UI Symbol',sans-serif\";"
			+ "emCtx.fillText(String(text), emSize / 2, emSize / 2 + emSize * 0.07);"
			+ "var emData = emCtx.getImageData(0, 0, emSize, emSize).data; var emSeen = 0;"
			+ "for (var emAt = 0; emAt < emSize * emSize; emAt++) { var emAlpha = emData[emAt * 4 + 3]; if (emAlpha > 8) emSeen++;"
			+ "out[emAt] = (emAlpha << 24) | (emData[emAt * 4] << 16) | (emData[emAt * 4 + 1] << 8) | emData[emAt * 4 + 2]; }"
			+ "return emSeen > 0 ? \"\" : \"nothing was drawn\"; } catch (emErr) { return \"\" + emErr + \" (size \" + size + \")\"; }")
	private static native String emojiInto(String text, int size, org.teavm.jso.typedarrays.Int32Array out);

	private static boolean emojiLogged = false;

	/** A picture of an emoji in this computer's own emoji style (ARGB, size x size), or null. */
	public static int[] emojiPixels(String text, int size) {
		try {
			int[] px = new int[size * size];
			String problem = emojiInto(text, size, TeaVMUtils.unwrapIntArray(px));
			if (problem == null || problem.isEmpty()) {
				return px;
			}
			if (!emojiLogged) {
				emojiLogged = true;
				System.out.println("[emoji] using the plain emoji font (" + problem + ")"); // not an error: emoji still show
			}
			return null;
		} catch (Throwable t) {
			if (!emojiLogged) {
				emojiLogged = true;
				System.out.println("[emoji] using the plain emoji font (" + t + ")"); // not an error: emoji still show
			}
			return null;
		}
	}

	@JSBody(script = "return !!(window.MediaRecorder && navigator.mediaDevices && navigator.mediaDevices.getUserMedia);")
	private static native boolean voiceSupportedImpl();

	public static boolean voiceSupported() {
		try {
			return voiceSupportedImpl();
		} catch (Throwable t) {
			return false;
		}
	}

	@JSBody(script = "var g = window.__aeroRec; if (g && g.rec && g.rec.state === \"recording\") { return; }"
			+ "g = window.__aeroRec = { state: 0, chunks: [], mime: \"\", started: 0, bytes: null, cancel: false };"
			+ "navigator.mediaDevices.getUserMedia({ audio: { echoCancellation: true, noiseSuppression: true } }).then(function (s) {"
			+ "if (g !== window.__aeroRec || g.cancel) { s.getTracks().forEach(function (t) { t.stop(); }); return; }"
			+ "var types = [\"audio/webm;codecs=opus\", \"audio/ogg;codecs=opus\", \"audio/mp4\", \"audio/webm\"], mime = \"\";"
			+ "for (var i = 0; i < types.length; i++) { if (MediaRecorder.isTypeSupported && MediaRecorder.isTypeSupported(types[i])) { mime = types[i]; break; } }"
			+ "var r = new MediaRecorder(s, mime ? { mimeType: mime, audioBitsPerSecond: 24000 } : {}); g.rec = r; g.stream = s;"
			+ "r.ondataavailable = function (e) { if (e.data && e.data.size) g.chunks.push(e.data); };"
			+ "r.onstop = function () { s.getTracks().forEach(function (t) { t.stop(); }); g.mime = r.mimeType || mime || \"audio/webm\";"
			+ "if (g.cancel) { g.state = 0; return; } new Blob(g.chunks).arrayBuffer().then(function (b) { g.bytes = b; g.state = 2; }); };"
			+ "r.start(250); g.started = Date.now(); g.state = 1; g.timer = setTimeout(function () { if (r.state === \"recording\") r.stop(); }, 60000);"
			+ "}).catch(function () { g.state = 3; });")
	public static native void voiceRecStart();

	@JSBody(params = { "cancel" }, script = "var store = window.__aeroRec; if (!store) return; store.cancel = cancel; if (store.timer) clearTimeout(store.timer);"
			+ "if (store.rec && store.rec.state === \"recording\") { store.rec.stop(); } else if (cancel) { store.state = 0; }")
	public static native void voiceRecStop(boolean cancel);

	/** 0 = not recording, 1 = recording, 2 = done (bytes ready), 3 = no microphone. */
	@JSBody(script = "var g = window.__aeroRec; return g ? g.state : 0;")
	public static native int voiceRecState();

	@JSBody(script = "var g = window.__aeroRec; return g && g.started ? Date.now() - g.started : 0;")
	public static native double voiceRecMillisImpl();

	public static long voiceRecMillis() {
		return (long) voiceRecMillisImpl();
	}

	@JSBody(script = "var g = window.__aeroRec; return g && g.mime ? g.mime : \"audio/webm\";")
	public static native String voiceRecMime();

	@JSBody(script = "var g = window.__aeroRec; var b = g ? g.bytes : null; if (g) { g.bytes = null; g.state = 0; } return b;")
	private static native ArrayBuffer voiceRecTake();

	/** The finished recording (once, then it's forgotten), or null. */
	public static byte[] voiceRecBytes() {
		ArrayBuffer b = voiceRecTake();
		return b == null ? null : TeaVMUtils.wrapByteArrayBuffer(b);
	}

	@JSBody(params = { "buf", "mime" }, script = "var store = window.__aeroVoice; if (store && store.a) { try { store.a.pause(); URL.revokeObjectURL(store.url); } catch (e) {} }"
			+ "var url = URL.createObjectURL(new Blob([buf], { type: mime })); store = window.__aeroVoice = { a: new Audio(url), url: url, ended: false };"
			+ "store.a.onended = function () { store.ended = true; }; var playing = store.a.play(); if (playing && playing.catch) playing.catch(function () { store.ended = true; });")
	private static native void voicePlayImpl(ArrayBuffer buf, String mime);

	public static void voicePlay(byte[] data, String mime) {
		try {
			voicePlayImpl(TeaVMUtils.unwrapArrayBuffer(data), mime);
		} catch (Throwable t) {
		}
	}

	@JSBody(script = "var g = window.__aeroVoice; if (g && g.a) { g.a.pause(); g.ended = true; }")
	public static native void voiceStop();

	/** Where the voice message playing now is, 0..1 (or -1 when nothing is playing). */
	@JSBody(script = "var g = window.__aeroVoice; if (!g || !g.a || g.ended) return -1; var d = g.a.duration; return isFinite(d) && d > 0 ? g.a.currentTime / d : 0;")
	public static native double voiceProgress();

	/** The self-test only runs on the desktop test build. */
	public static void selfTestInstall() {
	}

	/**
	 * Host World: keep the game running when its tab is hidden. Browsers run a hidden tab's timers once a second (and
	 * only once a minute after 5 minutes), which froze the world for friends. While this is on and the tab is hidden,
	 * the page's timers run on a tiny worker's timers, which browsers don't slow down; timers of 50 ms or more wait at
	 * least 200 ms then (5 game frames a second is plenty for a hidden tab). Tested in a really hidden Chrome tab: the
	 * game woke about 5 times a second, and clicks landed right after coming back. (Long names only: TeaVM renames a
	 * script's inputs to short names, which once clashed with a script's own. And no "(function () { ... })()": TeaVM
	 * writes it without the outer brackets, a nameless function statement no browser runs; that stopped the first
	 * 3.2.4 test build from starting.)
	 */
	@JSBody(params = { "on" }, script = "if (!window.__aeroAwakeShim) { window.__aeroAwakeShim = { fired: 0 }; var nativeSet = window.setTimeout, nativ"
			+ "eClear = window.clearTimeout; var awakeWorker = null, awakeNext = 1, awakeWaiting = {}; var awakeOn = function"
			+ " () { return !!window.__aeroKeepAwake && document.visibilityState === \"hidden\"; }; var awakeStart = function"
			+ " () { try { var awakeSource = \"var awakeTimers = {}; onmessage = function (m) { var d = m.data; if (d.stop) {"
			+ " clearTimeout(awakeTimers[d.id]); delete awakeTimers[d.id]; return; }\" + \" awakeTimers[d.id] = setTimeout(fu"
			+ "nction () { delete awakeTimers[d.id]; postMessage(d.id); }, d.wait); };\"; awakeWorker = new Worker(URL.create"
			+ "ObjectURL(new Blob([awakeSource], { type: \"text/javascript\" }))); awakeWorker.onmessage = function (awakeMsg"
			+ ") { var awakeFn = awakeWaiting[awakeMsg.data]; delete awakeWaiting[awakeMsg.data]; if (awakeFn) { window.__aer"
			+ "oAwakeShim.fired++; awakeFn(); } }; } catch (awakeErr) { awakeWorker = false; } }; window.setTimeout = functio"
			+ "n (awakeCallback, awakeDelay) { if (typeof awakeCallback !== \"function\" || !awakeOn()) { return nativeSet.ap"
			+ "ply(window, arguments); } if (awakeWorker === null) { awakeStart(); } if (!awakeWorker) { return nativeSet.app"
			+ "ly(window, arguments); } var awakeArgs = Array.prototype.slice.call(arguments, 2), awakeId = \"aw\" + awakeNex"
			+ "t++; var awakeWait = +awakeDelay || 0; awakeWaiting[awakeId] = function () { awakeCallback.apply(window, awake"
			+ "Args); }; awakeWorker.postMessage({ id: awakeId, wait: awakeWait >= 50 ? Math.max(awakeWait, 200) : awakeWait "
			+ "}); return awakeId; }; window.clearTimeout = function (awakeId) { if (typeof awakeId === \"string\" && awakeId"
			+ ".indexOf(\"aw\") === 0) { delete awakeWaiting[awakeId]; if (awakeWorker) { awakeWorker.postMessage({ stop: tru"
			+ "e, id: awakeId }); } return; } return nativeClear.apply(window, arguments); }; } window.__aeroKeepAwake = !!on"
			+ ";")
	public static native void setKeepAwake(boolean on);

	private static TeaVMBlobURLHandle videoMusicUrl;

	@JSBody(params = { "fps", "bitsPerSecond", "musicUrl", "musicVolume", "musicStart" }, script = "if (window.__aeroVideoRec) { return true; } if (!window.MediaRecorder) { return false; } var canvasList = docu"
			+ "ment.getElementsByTagName(\"canvas\"); var gameCanvas = null; var biggestArea = 0; for (var canvasIndex = 0; c"
			+ "anvasIndex < canvasList.length; canvasIndex++) { var oneCanvas = canvasList[canvasIndex]; var canvasArea = one"
			+ "Canvas.width * oneCanvas.height; if (canvasArea > biggestArea && oneCanvas.captureStream) { biggestArea = canv"
			+ "asArea; gameCanvas = oneCanvas; } } if (!gameCanvas) { return false; } var songPlayer = null; var songContext "
			+ "= null; var songOut = null; try { var ContextKind = window.AudioContext || window.webkitAudioContext; if (musi"
			+ "cUrl && ContextKind) { songContext = new ContextKind(); songPlayer = new Audio(); songPlayer.src = musicUrl; s"
			+ "ongPlayer.preload = \"auto\"; var songSource = songContext.createMediaElementSource(songPlayer); var songGain "
			+ "= songContext.createGain(); songGain.gain.value = Math.max(0, Math.min(1, musicVolume)); songOut = songContext"
			+ ".createMediaStreamDestination(); songSource.connect(songGain); songGain.connect(songOut); songGain.connect(son"
			+ "gContext.destination); } } catch (songErr) { songPlayer = null; songOut = null; } var videoTypes = songOut ? ["
			+ "\"video/webm;codecs=vp9,opus\", \"video/webm;codecs=vp8,opus\", \"video/webm\", \"video/mp4;codecs=avc1,mp4a.4"
			+ "0.2\", \"video/mp4\"] : [\"video/webm;codecs=vp9\", \"video/webm;codecs=vp8\", \"video/webm\", \"video/mp4;cod"
			+ "ecs=avc1\", \"video/mp4\"]; var videoMime = \"\"; for (var typeIndex = 0; typeIndex < videoTypes.length; typeI"
			+ "ndex++) { if (MediaRecorder.isTypeSupported && MediaRecorder.isTypeSupported(videoTypes[typeIndex])) { videoMi"
			+ "me = videoTypes[typeIndex]; break; } } try { var videoStream = gameCanvas.captureStream(fps); if (songOut) { v"
			+ "ar songTracks = songOut.stream.getAudioTracks(); for (var trackIndex = 0; trackIndex < songTracks.length; trac"
			+ "kIndex++) { videoStream.addTrack(songTracks[trackIndex]); } } var recorderOptions = videoMime ? { mimeType: vi"
			+ "deoMime, videoBitsPerSecond: bitsPerSecond } : {}; if (songOut && videoMime) { recorderOptions.audioBitsPerSec"
			+ "ond = 128000; } var videoRec = new MediaRecorder(videoStream, recorderOptions); var videoChunks = []; videoRec"
			+ ".ondataavailable = function (videoEvt) { if (videoEvt.data && videoEvt.data.size > 0) { videoChunks.push(video"
			+ "Evt.data); } }; videoRec.onstop = function () { if (songPlayer) { try { songPlayer.pause(); songPlayer.src = \""
			+ "\"; } catch (stopErr) { } } if (songContext && songContext.close) { try { songContext.close(); } catch (closeE"
			+ "rr) { } } var videoType = videoRec.mimeType || videoMime || \"video/webm\"; var videoBlob = new Blob(videoChun"
			+ "ks, { type: videoType.split(\";\")[0] }); var videoName = window.__aeroVideoName || \"aero-replay.webm\"; if ("
			+ "videoType.indexOf(\"mp4\") >= 0) { videoName = videoName.replace(/\\.webm$/, \".mp4\"); } var videoUrl = URL.c"
			+ "reateObjectURL(videoBlob); var videoLink = document.createElement(\"a\"); videoLink.href = videoUrl; videoLink"
			+ ".download = videoName; document.body.appendChild(videoLink); videoLink.click(); document.body.removeChild(vide"
			+ "oLink); setTimeout(function () { URL.revokeObjectURL(videoUrl); }, 60000); videoStream.getTracks().forEach(fun"
			+ "ction (videoTrack) { videoTrack.stop(); }); }; videoRec.start(1000); window.__aeroVideoRec = videoRec; if (son"
			+ "gPlayer) { var startSong = function () { try { songPlayer.currentTime = Math.max(0, musicStart); } catch (seek"
			+ "Err) { } if (songContext.resume) { songContext.resume(); } var songPlaying = songPlayer.play(); if (songPlayin"
			+ "g && songPlaying.catch) { songPlaying.catch(function () { }); } }; if (songPlayer.readyState >= 1) { startSong"
			+ "(); } else { songPlayer.addEventListener(\"loadedmetadata\", startSong, { once: true }); } } return true; } ca"
			+ "tch (videoErr) { window.__aeroVideoRec = null; if (songPlayer) { try { songPlayer.pause(); } catch (pauseErr) "
			+ "{ } } return false; }")
	private static native boolean videoStartMusicImpl(int fps, int bitsPerSecond, String musicUrl, float musicVolume, float musicStart);

	/**
	 * Replay Editor export with music: like videoStartWith, and the song (the bytes of an mp3, ogg... file) plays under
	 * the video from {@code start} seconds in, at {@code volume} (you hear it too while it records).
	 */
	public static boolean videoStartWithMusic(int fps, int bitsPerSecond, byte[] song, String mime, float volume, float start) {
		if (videoMusicUrl != null) {
			videoMusicUrl.release();
			videoMusicUrl = null;
		}
		String url = null;
		if (song != null) {
			videoMusicUrl = TeaVMBlobURLManager.registerNewURLByte(song, mime);
			url = videoMusicUrl.toExternalForm();
		}
		return videoStartMusicImpl(fps, bitsPerSecond, url, volume, start);
	}

	/** Replay Editor export: like videoStart, with the quality (bits per second) too. */
	@JSBody(params = { "fps", "bitsPerSecond" }, script = "if (window.__aeroVideoRec) { return true; } if (!window.MediaRecorder) { return false; } var canvasList = docu"
			+ "ment.getElementsByTagName(\"canvas\"); var gameCanvas = null; var biggestArea = 0; for (var canvasIndex = 0; c"
			+ "anvasIndex < canvasList.length; canvasIndex++) { var oneCanvas = canvasList[canvasIndex]; var canvasArea = one"
			+ "Canvas.width * oneCanvas.height; if (canvasArea > biggestArea && oneCanvas.captureStream) { biggestArea = canv"
			+ "asArea; gameCanvas = oneCanvas; } } if (!gameCanvas) { return false; } var videoTypes = [\"video/webm;codecs=v"
			+ "p9\", \"video/webm;codecs=vp8\", \"video/webm\", \"video/mp4;codecs=avc1\", \"video/mp4\"]; var videoMime = \""
			+ "\"; for (var typeIndex = 0; typeIndex < videoTypes.length; typeIndex++) { if (MediaRecorder.isTypeSupported &&"
			+ " MediaRecorder.isTypeSupported(videoTypes[typeIndex])) { videoMime = videoTypes[typeIndex]; break; } } try { v"
			+ "ar videoStream = gameCanvas.captureStream(fps); var videoRec = new MediaRecorder(videoStream, videoMime ? { mi"
			+ "meType: videoMime, videoBitsPerSecond: bitsPerSecond } : {}); var videoChunks = []; videoRec.ondataavailable ="
			+ " function (videoEvt) { if (videoEvt.data && videoEvt.data.size > 0) { videoChunks.push(videoEvt.data); } }; vi"
			+ "deoRec.onstop = function () { var videoType = videoRec.mimeType || videoMime || \"video/webm\"; var videoBlob "
			+ "= new Blob(videoChunks, { type: videoType.split(\";\")[0] }); var videoName = window.__aeroVideoName || \"aero"
			+ "-replay.webm\"; if (videoType.indexOf(\"mp4\") >= 0) { videoName = videoName.replace(/\\.webm$/, \".mp4\"); } "
			+ "var videoUrl = URL.createObjectURL(videoBlob); var videoLink = document.createElement(\"a\"); videoLink.href ="
			+ " videoUrl; videoLink.download = videoName; document.body.appendChild(videoLink); videoLink.click(); document.b"
			+ "ody.removeChild(videoLink); setTimeout(function () { URL.revokeObjectURL(videoUrl); }, 60000); videoStream.get"
			+ "Tracks().forEach(function (videoTrack) { videoTrack.stop(); }); }; videoRec.start(1000); window.__aeroVideoRec"
			+ " = videoRec; return true; } catch (videoErr) { window.__aeroVideoRec = null; return false; }")
	public static native boolean videoStartWith(int fps, int bitsPerSecond);

	/**
	 * Replays, Save as Video: starts recording the game's picture (true if it started; the browser makes a WebM
	 * video, nothing leaves the computer).
	 */
	@JSBody(params = { "fps" }, script = "if (window.__aeroVideoRec) { return true; } if (!window.MediaRecorder) { return false; } var canvasList = docu"
			+ "ment.getElementsByTagName(\"canvas\"); var gameCanvas = null; var biggestArea = 0; for (var canvasIndex = 0; c"
			+ "anvasIndex < canvasList.length; canvasIndex++) { var oneCanvas = canvasList[canvasIndex]; var canvasArea = one"
			+ "Canvas.width * oneCanvas.height; if (canvasArea > biggestArea && oneCanvas.captureStream) { biggestArea = canv"
			+ "asArea; gameCanvas = oneCanvas; } } if (!gameCanvas) { return false; } var videoTypes = [\"video/webm;codecs=v"
			+ "p9\", \"video/webm;codecs=vp8\", \"video/webm\", \"video/mp4;codecs=avc1\", \"video/mp4\"]; var videoMime = \""
			+ "\"; for (var typeIndex = 0; typeIndex < videoTypes.length; typeIndex++) { if (MediaRecorder.isTypeSupported &&"
			+ " MediaRecorder.isTypeSupported(videoTypes[typeIndex])) { videoMime = videoTypes[typeIndex]; break; } } try { v"
			+ "ar videoStream = gameCanvas.captureStream(fps); var videoRec = new MediaRecorder(videoStream, videoMime ? { mi"
			+ "meType: videoMime, videoBitsPerSecond: 6000000 } : {}); var videoChunks = []; videoRec.ondataavailable = funct"
			+ "ion (videoEvt) { if (videoEvt.data && videoEvt.data.size > 0) { videoChunks.push(videoEvt.data); } }; videoRec"
			+ ".onstop = function () { var videoType = videoRec.mimeType || videoMime || \"video/webm\"; var videoBlob = new "
			+ "Blob(videoChunks, { type: videoType.split(\";\")[0] }); var videoName = window.__aeroVideoName || \"aero-repla"
			+ "y.webm\"; if (videoType.indexOf(\"mp4\") >= 0) { videoName = videoName.replace(/\\.webm$/, \".mp4\"); } var vi"
			+ "deoUrl = URL.createObjectURL(videoBlob); var videoLink = document.createElement(\"a\"); videoLink.href = video"
			+ "Url; videoLink.download = videoName; document.body.appendChild(videoLink); videoLink.click(); document.body.re"
			+ "moveChild(videoLink); setTimeout(function () { URL.revokeObjectURL(videoUrl); }, 60000); videoStream.getTracks"
			+ "().forEach(function (videoTrack) { videoTrack.stop(); }); }; videoRec.start(1000); window.__aeroVideoRec = vid"
			+ "eoRec; return true; } catch (videoErr) { window.__aeroVideoRec = null; return false; }")
	public static native boolean videoStart(int fps);

	/** Replays, Save as Video: stops and downloads the video with this file name (false if none was recording). */
	@JSBody(params = { "fileName" }, script = "var videoNow = window.__aeroVideoRec; window.__aeroVideoRec = null; if (!videoNow) { return false; } window.__"
			+ "aeroVideoName = fileName; try { videoNow.stop(); return true; } catch (stopErr) { return false; }")
	public static native boolean videoStop(String fileName);

	/**
	 * Read Chat Aloud: says the text with a voice that's on this computer (never an online voice, so nothing is sent
	 * anywhere). "ok", "busy" (too many waiting), "loading" (voices not ready yet), "online-only" (this computer has
	 * no offline voice) or "none" (no speech in this browser).
	 */
	@JSBody(params = { "text", "rate" }, script = "var synth = window.speechSynthesis; if (!synth || typeof SpeechSynthesisUtterance === \"undefined\") { return "
			+ "\"none\"; } var allVoices = synth.getVoices() || []; var localVoice = null; for (var voiceIndex = 0; voiceInde"
			+ "x < allVoices.length; voiceIndex++) { var oneVoice = allVoices[voiceIndex]; if (oneVoice.localService) { var l"
			+ "angNow = (navigator.language || \"en\").substring(0, 2); if (!localVoice || (oneVoice.lang && oneVoice.lang.su"
			+ "bstring(0, 2) === langNow && (!localVoice.lang || localVoice.lang.substring(0, 2) !== langNow))) { localVoice "
			+ "= oneVoice; } } } if (!localVoice) { return allVoices.length === 0 ? \"loading\" : \"online-only\"; } var sayT"
			+ "his = new SpeechSynthesisUtterance(text); sayThis.voice = localVoice; sayThis.rate = rate; if (synth.pending |"
			+ "| synth.speaking) { if (window.__aeroSpeakQueue === undefined) { window.__aeroSpeakQueue = 0; } if (window.__a"
			+ "eroSpeakQueue > 4) { return \"busy\"; } window.__aeroSpeakQueue++; sayThis.onend = function () { window.__aero"
			+ "SpeakQueue = Math.max(0, window.__aeroSpeakQueue - 1); }; } synth.speak(sayThis); return \"ok\";")
	public static native String speak(String text, float rate);

	/** Read Chat Aloud: stop talking. */
	@JSBody(script = "var synthStop = window.speechSynthesis; if (synthStop) { synthStop.cancel(); } window.__aeroSpeakQueue = 0;")
	public static native void speechStop();

	/**
	 * The battery, for Battery Saver: -1 if the browser doesn't say (Firefox and Safari don't, and the first call only
	 * asks), otherwise the charge in percent, plus 1000 while plugged in.
	 */
	@JSBody(script = "if (!window.__aeroBatteryAsked) { window.__aeroBatteryAsked = true; try { if (navigator.getBattery) { navigato"
			+ "r.getBattery().then(function (batteryObj) { window.__aeroBattery = batteryObj; }, function () {}); } } catch ("
			+ "batteryErr) { } } var batteryNow = window.__aeroBattery; if (!batteryNow) { return -1; } return (batteryNow.ch"
			+ "arging ? 1000 : 0) + Math.round(batteryNow.level * 100);")
	public static native int batteryState();

	/**
	 * How much browser storage the game uses and may use, as "used,allowed" in bytes ("" until the browser answers;
	 * again = ask it once more).
	 */
	@JSBody(params = { "again" }, script = "if (again || !window.__aeroStorageAsked) { window.__aeroStorageAsked = true; try { if (navigator.storage && na"
			+ "vigator.storage.estimate) { navigator.storage.estimate().then(function (stEst) { window.__aeroStorage = stEst;"
			+ " }, function () {}); } } catch (stErr) { } } var stNow = window.__aeroStorage; if (!stNow) { return \"\"; } re"
			+ "turn Math.round(stNow.usage || 0) + \",\" + Math.round(stNow.quota || 0);")
	public static native String storageEstimate(boolean again);

	/**
	 * The friendly bar on the browser crash screen: what happened in simple words, "Copy report" (the report given,
	 * already without private info) and "Reload game". (No "(function () { ... })()" in here: see setKeepAwake.)
	 */
	@JSBody(params = { "root", "report" }, script = "var crashBox = document.createElement(\"div\"); crashBox.setAttribute(\"style\", \"z-index:101;position:absolu"
			+ "te;top:135px;left:10%;right:10%;min-height:46px;display:flex;align-items:center;gap:10px;padding:6px 12px;box-"
			+ "sizing:border-box;background:#0e1218;color:#e6edf3;border:1px solid #2b3646;border-radius:10px;font:14px sans-"
			+ "serif;\"); var crashText = document.createElement(\"div\"); crashText.style.flex = \"1\"; crashText.textConten"
			+ "t = \"Aero Client crashed. Sorry! Copy the report and send it to the Aero Client team. It has no private info."
			+ "\"; crashBox.appendChild(crashText); var crashButtonStyle = \"background:#3b82f6;color:#fff;border:0;border-ra"
			+ "dius:8px;padding:8px 12px;font:bold 13px sans-serif;cursor:pointer;white-space:nowrap;\"; var crashCopy = docu"
			+ "ment.createElement(\"button\"); crashCopy.textContent = \"Copy report\"; crashCopy.setAttribute(\"style\", cra"
			+ "shButtonStyle); var crashFallback = function () { var crashArea = document.createElement(\"textarea\"); crashA"
			+ "rea.value = report; crashArea.setAttribute(\"style\", \"position:fixed;left:-9999px;top:0;\"); document.body.a"
			+ "ppendChild(crashArea); crashArea.select(); try { document.execCommand(\"copy\"); crashCopy.textContent = \"Cop"
			+ "ied!\"; } catch (crashErr) { crashCopy.textContent = \"Select the text below\"; } document.body.removeChild(cr"
			+ "ashArea); }; crashCopy.onclick = function () { if (navigator.clipboard && navigator.clipboard.writeText) { nav"
			+ "igator.clipboard.writeText(report).then(function () { crashCopy.textContent = \"Copied!\"; }, crashFallback); "
			+ "} else { crashFallback(); } }; crashBox.appendChild(crashCopy); var crashReload = document.createElement(\"but"
			+ "ton\"); crashReload.textContent = \"Reload game\"; crashReload.setAttribute(\"style\", crashButtonStyle + \"ba"
			+ "ckground:#2b3646;\"); crashReload.onclick = function () { location.reload(); }; crashBox.appendChild(crashRelo"
			+ "ad); root.appendChild(crashBox);")
	public static native void crashBar(org.teavm.jso.dom.html.HTMLElement root, String report);


	// ---------------- Aero Client 4.0.0: phones and tablets ----------------

	/** True if this device has a touch screen. */
	@JSBody(script = "return (\"ontouchstart\" in window) || (typeof navigator.maxTouchPoints === \"number\" && navigator.maxTouchPo"
			+ "ints > 0);")
	public static native boolean touchDevice();

	/** True if touch is the main way in (phones and tablets, not laptops with a touch screen). */
	@JSBody(script = "return !!(window.matchMedia && window.matchMedia(\"(pointer: coarse)\").matches);")
	public static native boolean touchPrimary();

	/** Starts listening to touches (once) and makes the hidden box the phone keyboard types into. */
	@JSBody(script = "if (window.__aeroTouch) { return true; } var touchState = { queue: [], typed: \"\", want: 0, rects: [], input:"
			+ " null, canvasEl: null, lastWant: 0 }; window.__aeroTouch = touchState; var findCanvas = function () { if (touc"
			+ "hState.canvasEl && touchState.canvasEl.isConnected) { return touchState.canvasEl; } var canvasList = document."
			+ "getElementsByTagName(\"canvas\"); var bestCanvas = null; var bestArea = 0; for (var canvasIndex = 0; canvasInd"
			+ "ex < canvasList.length; canvasIndex++) { var oneCanvas = canvasList[canvasIndex]; var oneArea = oneCanvas.widt"
			+ "h * oneCanvas.height; if (oneArea > bestArea) { bestArea = oneArea; bestCanvas = oneCanvas; } } touchState.can"
			+ "vasEl = bestCanvas; return bestCanvas; }; var pushTouch = function (touchType, oneTouch) { var gameCanvas = fi"
			+ "ndCanvas(); if (!gameCanvas) { return null; } var box = gameCanvas.getBoundingClientRect(); var touchX = Math."
			+ "round((oneTouch.clientX - box.left) * gameCanvas.width / Math.max(1, box.width)); var touchY = Math.round((one"
			+ "Touch.clientY - box.top) * gameCanvas.height / Math.max(1, box.height)); touchState.queue.push(touchType + \" "
			+ "\" + oneTouch.identifier + \" \" + touchX + \" \" + touchY); if (touchState.queue.length > 400) { touchState.q"
			+ "ueue.shift(); } return [touchX, touchY]; }; var focusTyping = function (forceAgain) { var typingInput = touchS"
			+ "tate.input; if (!typingInput) { return; } if (document.activeElement === typingInput) { if (!forceAgain) { ret"
			+ "urn; } typingInput.blur(); } try { typingInput.focus({ preventScroll: true }); } catch (focusErr) { } }; var i"
			+ "nRects = function (pointX, pointY) { for (var rectIndex = 0; rectIndex < touchState.rects.length; rectIndex++)"
			+ " { var oneRect = touchState.rects[rectIndex]; if (pointX >= oneRect[0] && pointY >= oneRect[1] && pointX < one"
			+ "Rect[0] + oneRect[2] && pointY < oneRect[1] + oneRect[3]) { return true; } } return false; }; var makeHandler "
			+ "= function (touchType) { return function (touchEvt) { var gameCanvas = findCanvas(); if (!gameCanvas) { return"
			+ "; } var touchTarget = touchEvt.target; if (touchTarget === touchState.input) { return; } var onGame = touchTar"
			+ "get === gameCanvas || touchTarget === document.body || touchTarget === document.documentElement || (touchTarge"
			+ "t && touchTarget.contains && touchTarget.contains(gameCanvas)); if (!onGame) { return; } if (touchEvt.cancelab"
			+ "le) { touchEvt.preventDefault(); } for (var touchIndex = 0; touchIndex < touchEvt.changedTouches.length; touch"
			+ "Index++) { var where = pushTouch(touchType, touchEvt.changedTouches[touchIndex]); if (touchType === 2 && where"
			+ ") { if (inRects(where[0], where[1])) { focusTyping(true); } else if (touchState.want === 1) { focusTyping(fals"
			+ "e); } } } }; }; window.addEventListener(\"touchstart\", makeHandler(0), { passive: false }); window.addEventLi"
			+ "stener(\"touchmove\", makeHandler(1), { passive: false }); window.addEventListener(\"touchend\", makeHandler(2"
			+ "), { passive: false }); window.addEventListener(\"touchcancel\", makeHandler(3), { passive: false }); var page"
			+ "Style = document.body.style; pageStyle.touchAction = \"none\"; pageStyle.overscrollBehavior = \"none\"; pageSt"
			+ "yle.webkitUserSelect = \"none\"; pageStyle.userSelect = \"none\"; pageStyle.webkitTouchCallout = \"none\"; doc"
			+ "ument.documentElement.style.overscrollBehavior = \"none\"; var typingBox = document.createElement(\"input\"); "
			+ "typingBox.type = \"text\"; typingBox.setAttribute(\"autocomplete\", \"off\"); typingBox.setAttribute(\"autocor"
			+ "rect\", \"off\"); typingBox.setAttribute(\"autocapitalize\", \"off\"); typingBox.setAttribute(\"spellcheck\", "
			+ "\"false\"); typingBox.setAttribute(\"enterkeyhint\", \"send\"); typingBox.setAttribute(\"aria-label\", \"Type "
			+ "here\"); typingBox.style.cssText = \"position:fixed;left:0;bottom:0;width:2px;height:2px;opacity:0.01;font-siz"
			+ "e:16px;border:0;padding:0;margin:0;z-index:-1;background:transparent;color:transparent;caret-color:transparent"
			+ ";\"; typingBox.value = \"  \"; var sentText = \"\"; var composingNow = false; var resetBox = function () { typ"
			+ "ingBox.value = \"  \"; sentText = \"\"; try { typingBox.setSelectionRange(2, 2); } catch (selErr) { } }; var s"
			+ "endBox = function () { var nowValue = typingBox.value; if (nowValue.length < 2) { for (var backIndex = 0; back"
			+ "Index < sentText.length + 2 - nowValue.length; backIndex++) { touchState.typed += \"\\b\"; } resetBox(); retur"
			+ "n; } var nowText = nowValue.substring(2); var sameCount = 0; while (sameCount < sentText.length && sameCount <"
			+ " nowText.length && sentText.charAt(sameCount) === nowText.charAt(sameCount)) { sameCount++; } for (var dropInd"
			+ "ex = sameCount; dropIndex < sentText.length; dropIndex++) { touchState.typed += \"\\b\"; } touchState.typed +="
			+ " nowText.substring(sameCount); sentText = nowText; if (!composingNow) { resetBox(); } }; typingBox.addEventLis"
			+ "tener(\"compositionstart\", function () { composingNow = true; }); typingBox.addEventListener(\"compositionend"
			+ "\", function () { composingNow = false; sendBox(); }); typingBox.addEventListener(\"input\", function () { sen"
			+ "dBox(); }); typingBox.addEventListener(\"keydown\", function (keyEvt) { keyEvt.stopPropagation(); if (keyEvt.k"
			+ "eyCode === 13) { keyEvt.preventDefault(); touchState.typed += \"\\n\"; } }); typingBox.addEventListener(\"keyu"
			+ "p\", function (keyEvt) { keyEvt.stopPropagation(); }); typingBox.addEventListener(\"keypress\", function (keyE"
			+ "vt) { keyEvt.stopPropagation(); }); typingBox.addEventListener(\"focus\", resetBox); document.body.appendChild"
			+ "(typingBox); touchState.input = typingBox; try { history.pushState({ aeroBack: 1 }, \"\"); window.addEventList"
			+ "ener(\"popstate\", function () { touchState.typed += String.fromCharCode(27); history.pushState({ aeroBack: 1 "
			+ "}, \"\"); }); } catch (historyErr) { } return true;")
	public static native boolean touchStart();

	/** The touches since last time: "type id x y" (0 start, 1 move, 2 end, 3 cancel; screen pixels), split by ";". */
	@JSBody(script = "var touchState = window.__aeroTouch; if (!touchState) { return \"\"; } var joinedTouches = touchState.queue.jo"
			+ "in(\";\"); touchState.queue = []; return joinedTouches;")
	public static native String touchPoll();

	/** What was typed on the phone keyboard since last time ("\\b" backspace, "\\n" enter). */
	@JSBody(script = "var touchState = window.__aeroTouch; if (!touchState) { return \"\"; } var typedText = touchState.typed; touch"
			+ "State.typed = \"\"; return typedText;")
	public static native String phoneKeyPoll();

	/** Shows (1) or hides (0) the phone keyboard; rects are the text boxes on screen ("x,y,w,h;..."), so a tap there opens it. */
	@JSBody(params = { "wantKeyboard", "rectText" }, script = "var touchState = window.__aeroTouch; if (!touchState || !touchState.input) { return; } touchState.want = wantK"
			+ "eyboard; var rectList = []; if (rectText) { var rectParts = rectText.split(\";\"); for (var partIndex = 0; par"
			+ "tIndex < rectParts.length; partIndex++) { var rectNums = rectParts[partIndex].split(\",\"); if (rectNums.lengt"
			+ "h === 4) { rectList.push([Number(rectNums[0]), Number(rectNums[1]), Number(rectNums[2]), Number(rectNums[3])])"
			+ "; } } } touchState.rects = rectList; var typingFocused = document.activeElement === touchState.input; if (want"
			+ "Keyboard === 0 && typingFocused) { touchState.input.blur(); } else if (wantKeyboard === 1 && !typingFocused &&"
			+ " touchState.lastWant === 0) { try { touchState.input.focus({ preventScroll: true }); } catch (focusErr) { } } "
			+ "touchState.lastWant = wantKeyboard;")
	public static native void phoneKeyboard(int wantKeyboard, String rectText);

	/** A pretend mouse event (x, y from the top left in screen pixels; type 0 move, 1 down, 2 up, 3 wheel). */
	public static void touchMouse(int x, int y, int button, int type, float wheel) {
		PlatformInput.aeroInjectMouse(x, y, button, type, wheel);
	}

	/** A key from the phone keyboard. */
	public static void touchKey(int eagKey, char c) {
		PlatformInput.aeroInjectKey(eagKey, c);
	}

	/** Touch mode: no pointer lock needed. */
	public static void touchMode(boolean on) {
		PlatformInput.aeroSetTouchMode(on);
	}

	/** False again once a real mouse is clicked. */
	public static boolean touchModeOn() {
		return PlatformInput.aeroTouchMode();
	}

	/** True for phones and tablets, going by the browser. */
	public static boolean likelyMobile() {
		return PlatformInput.aeroLikelyMobile();
	}

	// ---------------- VR (aerovr.js: WebXR on Meta Quest and other headsets) ----------------

	@JSBody(params = { "vrCode" }, script = "try { if (!window.aeroVR) { (new Function(vrCode))(); } } catch (vrError) { }")
	private static native void vrInstallImpl(String vrCode);

	@JSBody(params = { "vrContext" }, script = "var aeroVrApi = window.aeroVR; if (aeroVrApi) { aeroVrApi.setGL(vrContext); }")
	private static native void vrSetGL(JSObject vrContext);

	/** Puts aerovr.js in the page (once) and gives it the game's WebGL. */
	public static void vrInstall(String code) {
		try {
			vrInstallImpl(code);
			vrSetGL(PlatformRuntime.webgl);
		} catch (Throwable t) {
		}
	}

	@JSBody(script = "var aeroVrApi = window.aeroVR; return !!(aeroVrApi && aeroVrApi.supported());")
	public static native boolean vrSupported();

	@JSBody(script = "var aeroVrApi = window.aeroVR; return !!(aeroVrApi && aeroVrApi.active());")
	public static native boolean vrActive();

	@JSBody(params = { "vrShow" }, script = "var aeroVrApi = window.aeroVR; if (aeroVrApi) { aeroVrApi.showButton(vrShow); }")
	public static native void vrShowButton(boolean vrShow);

	@JSBody(params = { "vrShow" }, script = "var aeroVrApi = window.aeroVR; if (aeroVrApi) { aeroVrApi.showPrompt(vrShow); }")
	public static native void vrShowPrompt(boolean vrShow);

	@JSBody(params = { "vrScale" }, script = "var aeroVrApi = window.aeroVR; if (aeroVrApi) { aeroVrApi.setScale(vrScale); }")
	public static native void vrSetScale(float vrScale);

	@JSBody(script = "var aeroVrApi = window.aeroVR; if (aeroVrApi) { aeroVrApi.end(); }")
	public static native void vrExit();

	/** Aero Client: true in the Quest app (it's VR only: there's no window to leave VR to). */
	@JSBody(script = "return !!window.AERO_QUEST_APP;")
	public static native boolean vrAppMode();

	@JSBody(params = { "vrHand", "vrStrength", "vrMillis" }, script = "var aeroVrApi = window.aeroVR; if (aeroVrApi) { aeroVrApi.haptic(vrHand, vrStrength, vrMillis); }")
	public static native void vrHaptic(int vrHand, float vrStrength, int vrMillis);

	@JSBody(script = "var aeroVrApi = window.aeroVR; return aeroVrApi && aeroVrApi.model ? aeroVrApi.model() : '';")
	public static native String vrModel();

	@JSBody(script = "var aeroVrApi = window.aeroVR; return aeroVrApi ? aeroVrApi.info() : '{}';")
	public static native String vrInfo();

	@JSBody(script = "var aeroVrApi = window.aeroVR; return aeroVrApi ? aeroVrApi.data : null;")
	private static native Float32Array vrDataImpl();

	/** Copies this frame's head, eyes and controllers into out (see VR.java); false if there's nothing. */
	public static boolean vrFrame(float[] out) {
		Float32Array d = vrDataImpl();
		if (d == null) {
			return false;
		}
		int n = Math.min(out.length, d.getLength());
		for (int i = 0; i < n; i++) {
			out[i] = d.get(i);
		}
		return true;
	}

	@JSFunctor
	private interface VrDone extends JSObject {
		void done();
	}

	@JSBody(params = { "vrDoneCallback" }, script = "var aeroVrApi = window.aeroVR; if (aeroVrApi) { aeroVrApi.waitFrame(vrDoneCallback); } else { vrDoneCallback(); }")
	private static native void vrWaitJs(VrDone vrDoneCallback);

	@Async
	private static native void vrWaitImpl();

	private static void vrWaitImpl(final AsyncCallback<Void> cb) {
		vrWaitJs(() -> cb.complete(null));
	}

	/** Waits until the headset wants the next picture (at once if VR isn't on). */
	public static void vrWaitFrame() {
		vrWaitImpl();
	}

	@JSBody(params = { "vrEye", "vrFramebuffer", "vrWidth", "vrHeight" }, script = "var aeroVrApi = window.aeroVR; if (aeroVrApi) { aeroVrApi.eyeDone(vrEye, vrFramebuffer, vrWidth, vrHeight); }")
	private static native void vrEyeDoneImpl(int vrEye, WebGLFramebuffer vrFramebuffer, int vrWidth, int vrHeight);

	/** One eye's picture is drawn (in this framebuffer): it goes on the headset. */
	public static void vrEyeDone(int eye, IFramebufferGL fb, int w, int h) {
		vrEyeDoneImpl(eye, ((OpenGLObjects.FramebufferGL) fb).ptr, w, h);
	}

	/** The desktop preview swaps its window here; the headset shows its pictures by itself. */
	public static void vrPresent() {
	}

	/** GUI pixel height of the page (for pointing at menus in VR). */
	public static int vrWindowHeight() {
		return PlatformInput.getWindowHeight();
	}
}
