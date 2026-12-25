package net.aeroclient.world;

import net.lax1dude.eaglercraft.internal.buffer.ByteBuffer;

import net.aeroclient.AeroClient;
import net.aeroclient.util.PngEncoder;
import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.internal.PlatformOpenGL;
import net.lax1dude.eaglercraft.internal.vfs2.VFile2;
import net.minecraft.client.Minecraft;

/**
 * A picture of each singleplayer world for the world list (its icon.png, 64x64, like Minecraft makes on a computer;
 * this browser version never did). Taken once each time you play a world, about 15 seconds in, once the world around
 * you has loaded, from the world alone (no menus or HUD).
 */
public final class WorldPictures {

	private static final int SIZE = 64;

	private static String world;
	private static long since;
	private static boolean done;

	private WorldPictures() {
	}

	/** Called when a singleplayer world starts. */
	public static void reset(String folder) {
		world = folder;
		since = 0L;
		done = false;
	}

	/** Called every frame right after the world is drawn, before the HUD and menus. */
	public static void afterWorldDrawn(Minecraft mc) {
		if (done || world == null || !world.equals(AeroClient.singleplayerWorld) || !mc.isIntegratedServerRunning()
				|| mc.world == null || mc.player == null) {
			return;
		}
		long now = System.currentTimeMillis();
		if (since == 0L) {
			since = now;
			return;
		}
		if (now - since < 15000L || mc.currentScreen != null || mc.player.isDead || mc.player.getHealth() <= 0.0F) {
			return;
		}
		if (mc.renderGlobal.aeroChunksWaiting() > 0 && now - since < 60000L) {
			return; // still building the world around you
		}
		done = true;
		try {
			byte[] png = capture(mc.displayWidth, mc.displayHeight);
			if (png != null) {
				VFile2 icon = mc.getSaveLoader().getFile(world, "icon.png");
				icon.setAllBytes(png);
				AeroClient.LOGGER.info("World picture saved for \"" + world + "\" (" + png.length + " bytes)");
			}
		} catch (Throwable t) {
			AeroClient.LOGGER.warn("Couldn't take the world's picture: " + t);
		}
	}

	/** The middle square of what's drawn right now, made 64x64, as a PNG. */
	private static byte[] capture(int w, int h) {
		int side = Math.min(w, h);
		if (side < SIZE) {
			return null;
		}
		int x0 = (w - side) / 2, y0 = (h - side) / 2;
		ByteBuffer buf = EagRuntime.allocateByteBuffer(side * side * 4);
		byte[] rgb = new byte[SIZE * SIZE * 3];
		try {
			PlatformOpenGL._wglReadPixels(x0, y0, side, side, 0x1908, 0x1401, buf); // RGBA from what's being drawn into
			// average blocks of pixels into 64x64 (smooth), flipping it the right way up
			for (int ty = 0; ty < SIZE; ty++) {
				int ya = ty * side / SIZE, yb = Math.max(ya + 1, (ty + 1) * side / SIZE);
				for (int tx = 0; tx < SIZE; tx++) {
					int xa = tx * side / SIZE, xb = Math.max(xa + 1, (tx + 1) * side / SIZE);
					int r = 0, g = 0, b = 0, n = 0;
					for (int y = ya; y < yb; y += 2) {
						int row = (side - 1 - y) * side * 4;
						for (int x = xa; x < xb; x += 2) {
							int i = row + x * 4;
							r += buf.get(i) & 0xFF;
							g += buf.get(i + 1) & 0xFF;
							b += buf.get(i + 2) & 0xFF;
							n++;
						}
					}
					int o = (ty * SIZE + tx) * 3;
					rgb[o] = (byte) (r / n);
					rgb[o + 1] = (byte) (g / n);
					rgb[o + 2] = (byte) (b / n);
				}
			}
		} finally {
			EagRuntime.freeByteBuffer(buf);
		}
		return new PngEncoder(SIZE, SIZE, rgb).encodeNow();
	}
}
