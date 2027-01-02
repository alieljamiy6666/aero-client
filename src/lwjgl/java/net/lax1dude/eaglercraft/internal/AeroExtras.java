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

	// ---------------- VR: on the desktop, a side-by-side preview with a pretend headset (for the self-test) ----------------

	/** Self-test: pretend a VR headset is there (the preview draws each eye on half the window). */
	public static boolean testVR;
	private static boolean testVrOn;
	/** Self-test: the pretend head (turn in degrees, height in meters, and where it stands) and controllers. */
	public static float testHeadYaw, testHeadPitch, testHeadX, testHeadY = 1.6F, testHeadZ;
	public static final float[] testTrigger = new float[2], testGrip = new float[2], testStickX = new float[2], testStickY = new float[2];
	public static final boolean[] testA = new boolean[2], testB = new boolean[2], testStickClick = new boolean[2];
	/** Self-test: moves a controller (room meters, added to where it normally is). */
	public static final float[] testHandX = new float[2], testHandY = new float[2], testHandZ = new float[2];
	/** Self-test: where the right controller points (degrees, relative to the head). */
	public static float testAimYaw, testAimPitch = -10.0F;
	/** Self-test: where the left controller points (degrees, relative to the head). */
	public static float testLeftYaw, testLeftPitch = -10.0F;
	public static int testVrFrames, testVrEyes;
	private static long testVrLast;

	public static void vrInstall(String code) {
	}

	public static boolean vrSupported() {
		return testVR;
	}

	public static boolean vrActive() {
		return testVR && testVrOn;
	}

	public static void vrShowButton(boolean show) {
	}

	/** (On the desktop the pretend headset starts at once: there's no real tap to wait for.) */
	public static void vrShowPrompt(boolean show) {
		if (show && testVR) {
			testVrOn = true;
		}
	}

	public static void vrSetScale(float scale) {
	}

	public static void vrExit() {
		testVrOn = false;
	}

	/** Self-test: pretend to be the Quest app. */
	public static boolean testAppMode;

	public static boolean vrAppMode() {
		return testAppMode;
	}

	public static int testHaptics;

	public static void vrHaptic(int hand, float strength, int millis) {
		testHaptics++;
	}

	public static String vrModel() {
		return testVR ? "Pretend headset" : "";
	}

	public static String vrInfo() {
		return "{\"supported\":" + testVR + ",\"active\":" + vrActive() + ",\"frames\":" + testVrFrames + "}";
	}

	private static void putPose(float[] d, int at, float x, float y, float z, float yawDeg, float pitchDeg) {
		d[at] = x;
		d[at + 1] = y;
		d[at + 2] = z;
		// yaw around up (turning left is positive, like WebXR), then pitch around the side
		double hy = Math.toRadians(yawDeg) / 2.0D, hp = Math.toRadians(pitchDeg) / 2.0D;
		double cy = Math.cos(hy), sy = Math.sin(hy), cp = Math.cos(hp), sp = Math.sin(hp);
		d[at + 3] = (float) (cy * sp);
		d[at + 4] = (float) (sy * cp);
		d[at + 5] = (float) (-sy * sp);
		d[at + 6] = (float) (cy * cp);
	}

	private static float[] rotate(float yawDeg, float x, float y, float z) {
		double a = Math.toRadians(yawDeg);
		return new float[] { (float) (x * Math.cos(a) + z * Math.sin(a)), y, (float) (-x * Math.sin(a) + z * Math.cos(a)) };
	}

	/** Trailer clips: one eye filling the window (not two side by side), and its field of view (degrees, up to down). */
	public static boolean testOneEye;
	public static float testEyeFov = 90.0F;
	/** Trailer clips: runs every frame (a smooth camera). */
	public static Runnable testEachFrame;

	/** Self-test: runs before each VR frame's poses (to move the hands smoothly, like a real swing). */
	public static Runnable testVrEachFrame;

	public static boolean vrFrame(float[] d) {
		if (!vrActive()) {
			d[0] = 0;
			return false;
		}
		if (testVrEachFrame != null) {
			testVrEachFrame.run();
		}
		java.util.Arrays.fill(d, 0.0F);
		int views = testOneEye ? 1 : 2; // (trailer clips: one eye filling the window)
		int ew = Math.max(1, PlatformInput.getWindowWidth() / views), eh = Math.max(1, PlatformInput.getWindowHeight());
		d[0] = 1;
		d[1] = views;
		putPose(d, 2, testHeadX, testHeadY, testHeadZ, testHeadYaw, testHeadPitch);
		float f = (float) (1.0D / Math.tan(Math.toRadians(testEyeFov * 0.5D))), n = 0.05F, far = 1000.0F, aspect = (float) ew / (float) eh;
		for (int i = 0; i < views; i++) {
			int b = 10 + i * 30;
			d[b] = i * ew;
			d[b + 1] = 0;
			d[b + 2] = ew;
			d[b + 3] = eh;
			d[b + 4] = f / aspect;
			d[b + 9] = f;
			d[b + 14] = (far + n) / (n - far);
			d[b + 15] = -1.0F;
			d[b + 18] = 2.0F * far * n / (n - far);
			float[] off = rotate(testHeadYaw, i == 0 ? -0.032F : 0.032F, 0.0F, 0.0F);
			putPose(d, b + 20, testHeadX + off[0], testHeadY + off[1], testHeadZ + off[2], testHeadYaw, testHeadPitch);
		}
		for (int h = 0; h < 2; h++) {
			int c = 80 + h * 40;
			d[c] = 1;
			float[] off = rotate(testHeadYaw, h == 0 ? -0.22F : 0.22F, -0.4F, -0.35F);
			float yaw = testHeadYaw + (h == 1 ? testAimYaw : testLeftYaw), pitch = h == 1 ? testAimPitch : testLeftPitch;
			float hx = testHeadX + off[0] + testHandX[h], hy = testHeadY + off[1] + testHandY[h], hz = testHeadZ + off[2] + testHandZ[h];
			putPose(d, c + 1, hx, hy, hz, yaw, pitch);
			putPose(d, c + 8, hx, hy, hz, yaw, pitch);
			d[c + 15] = testTrigger[h];
			d[c + 16] = testGrip[h];
			d[c + 17] = testStickClick[h] ? 1 : 0;
			d[c + 18] = testA[h] ? 1 : 0;
			d[c + 19] = testB[h] ? 1 : 0;
			d[c + 20] = testStickX[h];
			d[c + 21] = testStickY[h];
		}
		d[200] = ew * 2;
		d[201] = eh;
		d[202] = testVrFrames;
		return true;
	}

	public static void vrWaitFrame() {
		long now = System.currentTimeMillis();
		long wait = 14L - (now - testVrLast);
		if (wait > 0) {
			try {
				Thread.sleep(wait);
			} catch (InterruptedException e) {
			}
		}
		testVrLast = System.currentTimeMillis();
		testVrFrames++;
	}

	/** The preview: each eye's picture on its half of the window. */
	public static void vrEyeDone(int eye, IFramebufferGL fb, int w, int h) {
		int ew = Math.max(1, PlatformInput.getWindowWidth() / (testOneEye ? 1 : 2)), eh = Math.max(1, PlatformInput.getWindowHeight());
		org.lwjgl.opengles.GLES30.glBindFramebuffer(0x8CA8, ((OpenGLObjects.FramebufferGL) fb).ptr);
		org.lwjgl.opengles.GLES30.glBindFramebuffer(0x8CA9, 0);
		boolean scissor = org.lwjgl.opengles.GLES30.glIsEnabled(0x0C11);
		if (scissor) {
			org.lwjgl.opengles.GLES30.glDisable(0x0C11);
		}
		org.lwjgl.opengles.GLES30.glBlitFramebuffer(0, 0, w, h, eye * ew, 0, eye * ew + ew, eh, 0x4000, 0x2601);
		if (scissor) {
			org.lwjgl.opengles.GLES30.glEnable(0x0C11);
		}
		org.lwjgl.opengles.GLES30.glBindFramebuffer(0x8D40, ((OpenGLObjects.FramebufferGL) fb).ptr);
		java.nio.ByteBuffer px = org.lwjgl.BufferUtils.createByteBuffer(4); // (the middle of this eye's view, for the depth test)
		org.lwjgl.opengles.GLES30.glReadPixels(w / 2, h / 2, 1, 1, 0x1908, 0x1401, px);
		testCenterColor[eye & 1] = (px.get(0) & 255) << 16 | (px.get(1) & 255) << 8 | (px.get(2) & 255);
		testVrEyes++;
	}

	/** Self-test: the color in the middle of each eye's last picture (0xRRGGBB). */
	public static final int[] testCenterColor = new int[2];

	/** The preview window shows what was drawn (and reads the keyboard and mouse). */
	public static void vrPresent() {
		PlatformInput.update();
	}

	public static int vrWindowHeight() {
		return PlatformInput.getWindowHeight();
	}
}
