package net.aeroclient.selftest;

import java.io.OutputStream;
import java.nio.ByteBuffer;

import net.lax1dude.eaglercraft.internal.PlatformInput;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Timer;

/**
 * TEST ONLY: records trailer clips frame by frame. While it's on, the game runs on a steady clock that moves 1/30 of
 * a second every frame (the game, the camera and the world server all follow it), so the video plays smoothly at 30
 * frames a second however slowly the test computer draws. Each frame drawn while recording goes straight to ffmpeg.
 */
public final class Recorder {

	public static final int FPS = 30;
	private static boolean steady;
	private static double clock;
	private static Process ff;
	private static OutputStream out;
	private static ByteBuffer buf;
	private static byte[] row;
	private static int w, h;

	private Recorder() {
	}

	/** From now on the game's clock moves a fixed step per frame. */
	static void steady() {
		if (!steady) {
			clock = Minecraft.getSystemTime();
			Timer.aeroTestClock = (long) clock;
			steady = true;
		}
	}

	/** Seconds of steady time (for cameras and hand moves). */
	static double seconds() {
		return Timer.aeroTestClock >= 0L ? Timer.aeroTestClock / 1000.0D : System.nanoTime() / 1.0E9D;
	}

	static void begin(String path) {
		end();
		w = PlatformInput.getWindowWidth();
		h = PlatformInput.getWindowHeight();
		try {
			ff = new ProcessBuilder("ffmpeg", "-y", "-loglevel", "error", "-f", "rawvideo", "-pix_fmt", "rgba", "-s", w + "x" + h,
					"-r", String.valueOf(FPS), "-i", "-", "-vf", "vflip", "-c:v", "libx264", "-preset", "veryfast", "-crf", "16",
					"-pix_fmt", "yuv420p", path).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.INHERIT).start();
			out = new java.io.BufferedOutputStream(ff.getOutputStream(), 1 << 20);
			buf = org.lwjgl.BufferUtils.createByteBuffer(w * h * 4);
			row = new byte[w * h * 4];
		} catch (Exception e) {
			SelfTest.log("recorder: " + e);
			ff = null;
		}
	}

	static void end() {
		if (ff != null) {
			try {
				out.close();
				ff.waitFor();
			} catch (Exception e) {
				SelfTest.log("recorder: " + e);
			}
			ff = null;
			out = null;
		}
	}

	/** Every frame, before it's shown: the picture to ffmpeg, then the clock one step on. */
	public static void frame() {
		if (ff != null && out != null && PlatformInput.getWindowWidth() == w && PlatformInput.getWindowHeight() == h) {
			try {
				org.lwjgl.opengles.GLES30.glBindFramebuffer(0x8CA8, 0);
				buf.clear();
				org.lwjgl.opengles.GLES30.glReadPixels(0, 0, w, h, 0x1908, 0x1401, buf);
				buf.get(row, 0, row.length);
				out.write(row);
			} catch (Exception e) {
				SelfTest.log("recorder: " + e);
				ff = null;
			}
		}
		if (steady) {
			clock += 1000.0D / FPS;
			Timer.aeroTestClock = (long) clock;
		}
	}
}
