package net.aeroclient.cosmetics;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.aeroclient.AeroClient;
import net.lax1dude.eaglercraft.internal.vfs2.VFile2;
import net.lax1dude.eaglercraft.opengl.ImageData;
import net.minecraft.util.ResourceLocation;

/**
 * Every cape you can choose. The built-in ones are pixel-art pictures that
 * come with the client (made by tools/make_capes.py). "Your Cape" is a picture
 * you load yourself; it's kept in the browser's storage so it's still there
 * after a reload.
 *
 * Capes are drawn on your computer only. Other players see them only if the
 * server supports Aero's cape sharing and you turned it on (see
 * {@link CosmeticsSync}).
 */
public final class Capes {

	/** The id meaning "no Aero cape" (your normal Eaglercraft cape shows, if you have one). */
	public static final String NONE = "none";
	/** The id of the cape image you loaded yourself. */
	public static final String CUSTOM = "custom";

	private static final List<Cape> BUILT_IN = new ArrayList<>();
	private static final String CUSTOM_FILE = "aeroclient/capes/custom.png";
	/** Most animation frames a cape picture of your own may have. */
	private static final int MAX_FRAMES = 64;
	/** Biggest cape file we accept (a normal one is a few KB). */
	private static final int MAX_FILE_BYTES = 512 * 1024;

	private static Cape custom;
	private static boolean customLoaded = false;

	static {
		add("aero_classic", "Aero Classic", Cape.Group.AERO);
		add("aero_sky", "Aero Sky", Cape.Group.AERO);
		add("aero_midnight", "Aero Midnight", Cape.Group.AERO);
		add("aero_sunset", "Aero Sunset", Cape.Group.AERO);
		add("aero_storm", "Aero Storm", Cape.Group.AERO);
		add("aero_galaxy", "Aero Galaxy", Cape.Group.AERO);
		add("aero_frost", "Aero Frost", Cape.Group.AERO);
		add("aero_ember", "Aero Ember", Cape.Group.AERO);
		add("aero_ocean", "Aero Ocean", Cape.Group.AERO);
		add("aero_neon", "Aero Neon", Cape.Group.AERO);
		add("yc_classic", "YC Classic", Cape.Group.YC);
		add("yc_lava", "YC Floor is Lava", Cape.Group.YC);
		add("yc_bedwars", "YC Bedwars", Cape.Group.YC);
		add("yc_oneblock", "YC OneBlock", Cape.Group.YC);
		add("yc_parkour", "YC Parkour", Cape.Group.YC);
		add("yc_kitpvp", "YC KitPvP", Cape.Group.YC);
		add("yc_pillars", "YC Pillars", Cape.Group.YC);
		add("yc_champion", "YC Champion", Cape.Group.YC);
	}

	private Capes() {
	}

	private static void add(String id, String name, Cape.Group group) {
		BUILT_IN.add(new Cape(id, name, group, new ResourceLocation("aeroclient/capes/" + id + ".png")));
	}

	/** True if capes play their animation (the Cosmetics module's Animated Capes setting). */
	public static boolean animated() {
		return net.aeroclient.module.cosmetics.CosmeticsModule.animatedCapes();
	}

	/** The capes that come with the client, in menu order. */
	public static List<Cape> builtIn() {
		return Collections.unmodifiableList(BUILT_IN);
	}

	/** The cape with this id, or null (also for "none", or "custom" when no image is loaded). */
	public static Cape get(String id) {
		if (id == null) {
			return null;
		}
		if (CUSTOM.equals(id)) {
			return custom();
		}
		for (int i = 0; i < BUILT_IN.size(); ++i) {
			Cape c = BUILT_IN.get(i);
			if (c.id.equals(id)) {
				return c;
			}
		}
		return null;
	}

	/** True if this is one of the built-in capes (the only ones a server can share). */
	public static boolean isBuiltIn(String id) {
		return id != null && !CUSTOM.equals(id) && get(id) != null;
	}

	/** The cape you loaded yourself, or null if there isn't one. Loads it from storage the first time. */
	public static Cape custom() {
		if (!customLoaded) {
			customLoaded = true;
			try {
				VFile2 f = new VFile2(CUSTOM_FILE);
				if (f.exists()) {
					String error = useCustom(f.getAllBytes());
					if (error != null) {
						AeroClient.LOGGER.warn("Saved custom cape couldn't be loaded: " + error);
					}
				}
			} catch (Throwable t) {
				AeroClient.LOGGER.error("Couldn't read the saved custom cape");
			}
		}
		return custom;
	}

	/**
	 * Uses a picture as your own cape and saves it for next time. Returns null
	 * if it worked, or a short message saying what's wrong with the picture.
	 */
	public static String loadCustom(byte[] file, String fileName) {
		if (file == null || file.length == 0) {
			return "That file is empty.";
		}
		if (file.length > MAX_FILE_BYTES) {
			return "That file is too big (a cape is a small picture).";
		}
		custom(); // load the saved one first, so a bad new picture doesn't lose it
		String error = useCustom(file);
		if (error == null) {
			try {
				new VFile2(CUSTOM_FILE).setAllBytes(file);
			} catch (Throwable t) {
				return "It works for now, but couldn't be saved for next time.";
			}
		}
		return error;
	}

	/** Removes your own cape picture (from storage too). */
	public static void removeCustom() {
		customLoaded = true;
		try {
			new VFile2(CUSTOM_FILE).delete();
		} catch (Throwable t) {
			// nothing saved
		}
		if (custom != null) {
			custom.free();
		}
		custom = null;
	}

	/**
	 * Turns a picture into a cape. Accepts normal cape files (64x32, or bigger
	 * HD ones like 128x64 that are twice as wide as tall), animated ones (the
	 * same, with frames stacked top to bottom, like 64x128 for 4 frames), and
	 * pictures of just the cape's back (22x17, or bigger in that shape).
	 */
	private static String useCustom(byte[] file) {
		ImageData img;
		try {
			img = ImageData.loadImageFile(file, "image/png");
		} catch (Throwable t) {
			img = null;
		}
		if (img == null || img.width <= 0 || img.height <= 0) {
			return "That isn't a picture the game can read (use a PNG).";
		}
		int[] out;
		int frames = 1;
		int frameH = img.width / 2;
		if (img.width >= 64 && img.width % 64 == 0 && img.height % frameH == 0) {
			// a full cape texture (maybe HD, maybe animated): shrink each frame to 64x32 by picking pixels
			frames = img.height / frameH;
			if (frames > MAX_FRAMES) {
				return "That animation has too many frames (" + frames + "). The most is " + MAX_FRAMES + ".";
			}
			out = new int[64 * 32 * frames];
			for (int f = 0; f < frames; ++f) {
				for (int y = 0; y < 32; ++y) {
					for (int x = 0; x < 64; ++x) {
						out[f * 2048 + y * 64 + x] = img.pixels[(f * frameH + y * frameH / 32) * img.width
								+ (x * img.width / 64)];
					}
				}
			}
		} else if (img.width * 17 == img.height * 22) {
			out = new int[64 * 32];
			// just the cape area (22x17 or bigger)
			for (int y = 0; y < 17; ++y) {
				for (int x = 0; x < 22; ++x) {
					out[y * 64 + x] = img.pixels[(y * img.height / 17) * img.width + (x * img.width / 22)];
				}
			}
		} else {
			return "Cape pictures must be 64x32 (or 128x64, or frames stacked like 64x128). Yours is " + img.width + "x"
					+ img.height + ".";
		}
		if (custom != null) {
			custom.free();
		}
		custom = new Cape(CUSTOM, "Your Cape", Cape.Group.YOURS, out, frames);
		return null;
	}
}
