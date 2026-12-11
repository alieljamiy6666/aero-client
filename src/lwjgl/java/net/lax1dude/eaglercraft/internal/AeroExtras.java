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
}
