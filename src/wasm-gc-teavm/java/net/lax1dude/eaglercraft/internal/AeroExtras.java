package net.lax1dude.eaglercraft.internal;

/**
 * Aero Client: the Music Player and Screenshot to Clipboard only work in the
 * browser, so here they just say they can't.
 */
public class AeroExtras {

	public static final int MUSIC_STOPPED = 0, MUSIC_PLAYING = 1, MUSIC_PAUSED = 2, MUSIC_ENDED = 3, MUSIC_FAILED = 4;
	public static final int CLIP_PENDING = 0, CLIP_DONE = 1, CLIP_FAILED = 2;

	public static boolean musicSupported() {
		return false;
	}

	public static void musicPlay(byte[] data, String mime, float volume) {
	}

	public static void musicPause() {
	}

	public static void musicResume() {
	}

	public static void musicStop() {
	}

	public static void musicSetVolume(float volume) {
	}

	public static int musicState() {
		return MUSIC_STOPPED;
	}

	public static float musicPosition() {
		return 0.0F;
	}

	public static float musicDuration() {
		return 0.0F;
	}

	public static void copyImage(byte[] png) {
	}

	public static int copyImageState() {
		return CLIP_FAILED;
	}
	// ---------------- web requests (Aero accounts): not in this build ----------------

	public static final int HTTP_PENDING = -1, HTTP_FAILED = 0;

	public static int httpStart(String method, String url, String body, String token) {
		return -1;
	}

	public static int httpStatus(int id) {
		return HTTP_FAILED;
	}

	public static String httpText(int id) {
		return "";
	}

	public static void httpForget(int id) {
	}

	public static String serverOverride() {
		return null;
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

	public static String deviceInfo() {
		return "computer|||0";
	}

	public static String safeArea() {
		return "0,0,0,0,0";
	}

	public static void partyVolume(String name, float vol, float pan) {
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

	public static int[] emojiPixels(String text, int size) {
		return null;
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

	/** The self-test only runs on the desktop test build. */
	public static void selfTestInstall() {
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

	public static boolean videoStartWithMusic(int fps, int bitsPerSecond, byte[] song, String mime, float volume, float start) {
		return false;
	}

	public static void musicSeek(float seconds) {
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
	// (not in the WebAssembly version yet: these do nothing)
	public static boolean touchDevice() {
		return false;
	}

	public static boolean touchPrimary() {
		return false;
	}

	public static boolean touchStart() {
		return false;
	}

	public static String touchPoll() {
		return "";
	}

	public static String phoneKeyPoll() {
		return "";
	}

	public static void phoneKeyboard(int wantKeyboard, String rectText) {
	}

	public static void touchMouse(int x, int y, int button, int type, float wheel) {
	}

	public static void touchKey(int eagKey, char c) {
	}

	public static void touchMode(boolean on) {
	}

	public static boolean touchModeOn() {
		return false;
	}

	public static boolean likelyMobile() {
		return false;
	}

	// VR isn't in this version (the JavaScript version has it)
	public static void vrInstall(String code) {
	}

	public static boolean vrSupported() {
		return false;
	}

	public static boolean vrActive() {
		return false;
	}

	public static void vrShowButton(boolean show) {
	}

	public static void vrShowPrompt(boolean show) {
	}

	public static void vrSetScale(float scale) {
	}

	public static void vrExit() {
	}

	public static boolean vrAppMode() {
		return false;
	}

	public static void vrHaptic(int hand, float strength, int millis) {
	}

	public static String vrInfo() {
		return "{}";
	}

	public static String vrModel() {
		return "";
	}

	public static boolean vrFrame(float[] out) {
		return false;
	}

	public static void vrWaitFrame() {
	}

	public static void vrEyeDone(int eye, IFramebufferGL fb, int w, int h) {
	}

	public static void vrPresent() {
	}

	public static int vrWindowHeight() {
		return PlatformInput.getWindowHeight();
	}
}
