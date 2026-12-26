package net.lax1dude.eaglercraft.internal;

/**
 * Aero Client: the Music Player and Screenshot to Clipboard only work in the
 * browser, so here they just say they can't.
 */
public class AeroExtras {

	public static final int MUSIC_STOPPED = 0, MUSIC_PLAYING = 1, MUSIC_PAUSED = 2, MUSIC_ENDED = 3, MUSIC_FAILED = 4;
	public static final int CLIP_PENDING = 0, CLIP_DONE = 1, CLIP_FAILED = 2;

	/** Self-test: a pretend music player (every song is 3 minutes long), so the Music Player can be tested here. */
	public static boolean testMusic;
	private static int testState = MUSIC_STOPPED;
	private static float testAt;
	private static long testSince;
	public static float testVolume = -1.0F;
	public static int testSongBytes;

	public static boolean musicSupported() {
		return testMusic;
	}

	private static float testPos() {
		float p = testAt + (testState == MUSIC_PLAYING ? (System.currentTimeMillis() - testSince) / 1000.0F : 0.0F);
		return Math.min(180.0F, p);
	}

	public static void musicPlay(byte[] data, String mime, float volume) {
		if (testMusic) {
			testState = MUSIC_PLAYING;
			testAt = 0.0F;
			testSince = System.currentTimeMillis();
			testVolume = volume;
			testSongBytes = data == null ? 0 : data.length;
		}
	}

	public static void musicPause() {
		if (testState == MUSIC_PLAYING) {
			testAt = testPos();
			testState = MUSIC_PAUSED;
		}
	}

	public static void musicResume() {
		if (testState == MUSIC_PAUSED) {
			testSince = System.currentTimeMillis();
			testState = MUSIC_PLAYING;
		}
	}

	public static void musicStop() {
		testState = MUSIC_STOPPED;
		testAt = 0.0F;
	}

	public static void musicSetVolume(float volume) {
		testVolume = volume;
	}

	public static void musicSeek(float seconds) {
		testAt = Math.max(0.0F, Math.min(179.9F, seconds));
		testSince = System.currentTimeMillis();
	}

	public static int musicState() {
		if (testState == MUSIC_PLAYING && testPos() >= 180.0F) {
			testState = MUSIC_ENDED;
		}
		return testState;
	}

	public static float musicPosition() {
		return testState == MUSIC_STOPPED ? 0.0F : testPos();
	}

	public static float musicDuration() {
		return testState == MUSIC_STOPPED ? 0.0F : 180.0F;
	}

	public static void copyImage(byte[] png) {
	}

	public static int copyImageState() {
		return CLIP_FAILED;
	}
	// ---------------- web requests (Aero accounts) ----------------

	public static final int HTTP_PENDING = -1, HTTP_FAILED = 0;

	private static final java.util.concurrent.ConcurrentHashMap<Integer, String[]> HTTP = new java.util.concurrent.ConcurrentHashMap<>();
	private static final java.util.concurrent.atomic.AtomicInteger HTTP_IDS = new java.util.concurrent.atomic.AtomicInteger();

	/** Starts a web request on another thread (body and token may be null). */
	public static int httpStart(final String method, final String url, final String body, final String token) {
		final int id = HTTP_IDS.incrementAndGet();
		HTTP.put(id, new String[] { "-1", "" });
		Thread t = new Thread(() -> {
			String[] result;
			try {
				java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
				c.setRequestMethod(method);
				c.setConnectTimeout(8000);
				c.setReadTimeout(15000);
				if (token != null) {
					c.setRequestProperty("Authorization", "Bearer " + token);
				}
				if (body != null) {
					c.setDoOutput(true);
					c.setRequestProperty("Content-Type", "application/json");
					try (java.io.OutputStream out = c.getOutputStream()) {
						out.write(body.getBytes(java.nio.charset.StandardCharsets.UTF_8));
					}
				}
				int status = c.getResponseCode();
				java.io.InputStream in = status >= 400 ? c.getErrorStream() : c.getInputStream();
				String text = "";
				if (in != null) {
					try (java.io.InputStream i = in) {
						java.io.ByteArrayOutputStream buf = new java.io.ByteArrayOutputStream();
						byte[] b = new byte[4096];
						int n;
						while ((n = i.read(b)) > 0) {
							buf.write(b, 0, n);
						}
						text = new String(buf.toByteArray(), java.nio.charset.StandardCharsets.UTF_8);
					}
				}
				result = new String[] { Integer.toString(status), text };
			} catch (Throwable e) {
				result = new String[] { "0", "" };
			}
			HTTP.put(id, result);
		}, "Aero web request");
		t.setDaemon(true);
		t.start();
		return id;
	}

	public static int httpStatus(int id) {
		String[] r = HTTP.get(id);
		return r == null ? HTTP_FAILED : Integer.parseInt(r[0]);
	}

	public static String httpText(int id) {
		String[] r = HTTP.get(id);
		return r == null ? "" : r[1];
	}

	public static void httpForget(int id) {
		HTTP.remove(id);
	}

	/** For testing only: -Daero.server=http://... picks a different Aero server. */
	public static String serverOverride() {
		return System.getProperty("aero.server");
	}

	/** Only the browser build has a launcher page to tell. */
	public static void bootProgress(float p, String text) {
	}

	/** Only the browser build has a launcher page to tell. */
	public static void gameReady() {
	}

	/** Only the browser build has a launcher page to tell. */
	public static void needKey() {
	}

	/** Only the browser build has a launcher to go back to (the caller closes the game instead). */
	public static void backToLauncher() {
	}

	// ---------------- the Friends Party voice chat (browser only) ----------------

	public static boolean partySupported() {
		return false;
	}

	public static void partyJoin(String json) {
	}

	public static void partyPeers(String json) {
	}

	public static void partySignal(String from, String json) {
	}

	public static String partyTake() {
		return null;
	}

	public static void partyMute(boolean on) {
	}

	public static void partyLeave() {
	}

	public static String partyState() {
		return "off";
	}

	public static String partyTalking() {
		return "[]";
	}

	public static String partyConnected() {
		return "[]";
	}

	public static boolean partyNoMic() {
		return false;
	}

	/** Self-test: pretend to be this device ("kind|maker|name|home"). */
	public static String testDevice = null;

	public static String deviceInfo() {
		return testDevice != null ? testDevice : "computer|||0";
	}

	/** Self-test: the last volume given to each party friend ({volume, pan}). */
	public static final java.util.Map<String, float[]> testVolumes = new java.util.HashMap<>();

	public static String safeArea() {
		return "0,0,0,0,0";
	}

	public static void partyVolume(String name, float vol, float pan) {
		testVolumes.put(name, new float[] { vol, pan });
	}

	// ---------------- calls (voice and screen sharing): browser only ----------------

	public static void callsInstall(String code) {
	}

	public static boolean callsSupported() {
		return false;
	}

	public static boolean callCanShare() {
		return false;
	}

	public static void callStart(String json) {
	}

	public static void callSignal(String json) {
	}

	/** The next connection detail to send to the friend, or null. */
	public static String callTake() {
		return null;
	}

	public static String callState() {
		return "idle";
	}

	public static void callMute(boolean on) {
	}

	public static void callShare(boolean on) {
	}

	public static void callPrepareShare() {
	}

	public static boolean callSharing() {
		return false;
	}

	public static boolean callWatching() {
		return false;
	}

	public static boolean callNoMic() {
		return false;
	}

	public static double callMicLevel() {
		return 0;
	}

	public static double callTheirLevel() {
		return 0;
	}

	public static boolean callSoundBlocked() {
		return false;
	}

	public static void callShowViewer() {
	}

	public static void callHangup() {
	}

	// ---------------- emoji and voice messages ----------------

	/** A picture of an emoji (ARGB, size x size), drawn with Java's fonts, or null. */
	public static int[] emojiPixels(String text, int size) {
		try {
			java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(size, size, java.awt.image.BufferedImage.TYPE_INT_ARGB);
			java.awt.Graphics2D g = img.createGraphics();
			g.setRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING, java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
			java.awt.Font font = null;
			for (String name : new String[] { "Noto Color Emoji", "Segoe UI Emoji", "Apple Color Emoji", "Noto Emoji", "Symbola" }) {
				java.awt.Font f = new java.awt.Font(name, java.awt.Font.PLAIN, (int) (size * 0.8F));
				if (f.getFamily().equals(name) && f.canDisplayUpTo(text) == -1) {
					font = f;
					break;
				}
			}
			if (font == null) {
				font = new java.awt.Font(java.awt.Font.DIALOG, java.awt.Font.PLAIN, (int) (size * 0.8F));
			}
			g.setFont(font);
			g.setColor(new java.awt.Color(0xFFD54F));
			java.awt.FontMetrics fm = g.getFontMetrics();
			g.drawString(text, (size - fm.stringWidth(text)) / 2, (size - fm.getHeight()) / 2 + fm.getAscent());
			g.dispose();
			return img.getRGB(0, 0, size, size, null, 0, size);
		} catch (Throwable t) {
			return null;
		}
	}

	public static boolean voiceSupported() {
		return false;
	}

	public static void voiceRecStart() {
	}

	public static void voiceRecStop(boolean cancel) {
	}

	public static int voiceRecState() {
		return 0;
	}

	public static long voiceRecMillis() {
		return 0L;
	}

	public static String voiceRecMime() {
		return "audio/webm";
	}

	public static byte[] voiceRecBytes() {
		return null;
	}

	public static void voicePlay(byte[] data, String mime) {
	}

	public static void voiceStop() {
	}

	public static double voiceProgress() {
		return -1;
	}

	// ---------------- the built-in network (browser only; here the test server is used instead) ----------------

	public static void netInstall(String code) {
	}

	public static boolean netSupported() {
		return false;
	}

	public static int netStart(String method, String path, String body, String token) {
		return -1;
	}

	public static int netLiveOpen(String token) {
		return -1;
	}

	public static int netLiveState(int id) {
		return 2;
	}

	public static String netLiveNext(int id) {
		return null;
	}

	public static void netLiveSend(int id, String text) {
	}

	public static void netLiveClose(int id) {
	}

	public static int netRelays() {
		return 0;
	}

	// ---------------- Host World (browser only) ----------------

	public static void worldInstall(String code) {
	}

	public static boolean worldSupported() {
		return false;
	}

	public static void worldSetIce(String json) {
	}

	public static boolean worldJoin(String host, String id) {
		return false;
	}

	public static void worldSignal(String from, String id, String json) {
	}

	public static void worldAccept(String peer) {
	}

	public static void worldReject(String peer) {
	}

	public static String worldTake() {
		return null;
	}

	public static String worldEvent() {
		return null;
	}

	public static String worldWaiting() {
		return "[]";
	}

	public static boolean worldIsOpen(String peer) {
		return false;
	}

	public static boolean worldSend(String peer, byte[] bytes) {
		return false;
	}

	public static byte[] worldRecv(String peer) {
		return null;
	}

	public static void worldClose(String peer) {
	}

	public static void worldCloseAll() {
	}

	/** TEST ONLY: the desktop self-test (-Daero.selftest=1): every screen, mod and setting tried. */
	public static void selfTestInstall() {
		if (System.getProperty("aero.selftest") != null) {
			net.aeroclient.selftest.SelfTest.install();
		}
	}

	/** Host World: keep running in a hidden tab (only the web version has tabs). */
	public static void setKeepAwake(boolean on) {
	}

	/** Replays, Save as Video: false (only the browser version makes videos). */
	public static boolean videoStart(int fps) {
		return false;
	}

	/** Replay Editor export: false (only the browser version makes videos). */
	public static boolean videoStartWith(int fps, int bitsPerSecond) {
		return false;
	}

	/** Self-test: what the last export with music asked for (song size, volume, start). */
	public static String testVideoMusic = "";

	public static boolean videoStartWithMusic(int fps, int bitsPerSecond, byte[] song, String mime, float volume, float start) {
		testVideoMusic = (song == null ? 0 : song.length) + " bytes " + mime + " volume " + volume + " from " + start;
		return false;
	}

	/** Replays, Save as Video: false. */
	public static boolean videoStop(String fileName) {
		return false;
	}

	/** Read Chat Aloud: "none" (this version has no voices). */
	public static String speak(String text, float rate) {
		return "none";
	}

	/** Read Chat Aloud: stop talking. */
	public static void speechStop() {
	}

	/** Battery Saver: -1, this version can't see the battery. */
	public static int batteryState() {
		return -1;
	}

	/** Storage: "" (this version doesn't ask the browser). */
	public static String storageEstimate(boolean again) {
		return "";
	}

	// ---------------- Aero Client 4.0.0: phones and tablets ----------------
	// (the desktop version has no touch screen; the self-test pretends with testTouch and testType)
	private static final StringBuilder testTouches = new StringBuilder(), testTyped = new StringBuilder();
	private static int keyboardWanted;

	public static boolean touchDevice() {
		return false;
	}

	public static boolean touchPrimary() {
		return false;
	}

	public static boolean touchStart() {
		return true;
	}

	public static String touchPoll() {
		String s = testTouches.toString();
		testTouches.setLength(0);
		return s;
	}

	/** Self-test: a pretend touch (type 0 start, 1 move, 2 end; screen pixels from the top left). */
	public static void testTouch(int type, int id, int x, int y) {
		if (testTouches.length() > 0) {
			testTouches.append(';');
		}
		testTouches.append(type).append(' ').append(id).append(' ').append(x).append(' ').append(y);
	}

	public static String phoneKeyPoll() {
		String s = testTyped.toString();
		testTyped.setLength(0);
		return s;
	}

	/** Self-test: pretend typing on the phone keyboard. */
	public static void testType(String s) {
		testTyped.append(s);
	}

	public static void phoneKeyboard(int wantKeyboard, String rectText) {
		keyboardWanted = wantKeyboard;
	}

	/** Self-test: whether the phone keyboard would be showing. */
	public static int testKeyboardWanted() {
		return keyboardWanted;
	}

	public static void touchMouse(int x, int y, int button, int type, float wheel) {
		PlatformInput.aeroInjectMouse(x, y, button, type, wheel);
	}

	public static void touchKey(int eagKey, char c) {
		PlatformInput.aeroInjectKey(eagKey, c);
	}

	public static void touchMode(boolean on) {
		PlatformInput.aeroSetTouchMode(on);
	}

	public static boolean touchModeOn() {
		return PlatformInput.aeroTouchMode();
	}

	public static boolean likelyMobile() {
		return PlatformInput.aeroLikelyMobile();
	}
}
