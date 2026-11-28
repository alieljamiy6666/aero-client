package net.aeroclient.cosmetics;

import java.io.InputStream;

import net.aeroclient.AeroClient;
import net.lax1dude.eaglercraft.opengl.ImageData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.util.ResourceLocation;

/**
 * One cape you can pick: its id (saved in your settings), its name, and its
 * picture. A cape picture can be animated: a strip of 64x32 pictures stacked
 * top to bottom, shown one after another ({@link #FRAME_MS} apart).
 *
 * The picture is only loaded the first time the cape is shown, and only the
 * current frame is sent to the graphics card, so animated capes cost almost
 * nothing.
 */
public final class Cape {

	/** Milliseconds each animation frame is shown (keep in sync with tools/make_capes.py). */
	public static final long FRAME_MS = 90L;
	private static final int FRAME_PIXELS = 64 * 32;

	/** Which group the cape is shown in. */
	public enum Group {
		AERO("Aero Client"), YC("Youth Center SMP"), YOURS("Your Cape");

		public final String title;

		Group(String title) {
			this.title = title;
		}
	}

	public final String id;
	public final String name;
	public final Group group;

	private final ResourceLocation source; // the picture in the game files, or null for your own
	private final ResourceLocation location; // the cape texture the game draws with
	private final ResourceLocation elytraLocation; // the full picture, for elytra wings
	private int[] strip; // every frame's pixels, one 64x32 frame after another
	private int frames;
	/**
	 * Eaglercraft's player model reads capes from a 32x32 texture (only the
	 * 22x17 cape part), so the cape gets its own small texture; elytra wings
	 * use the full 64x32 picture.
	 */
	private DynamicTexture texture, elytra;
	private int shownFrame = -1, shownElytraFrame = -1;
	private boolean failed;

	/** A built-in cape whose picture is in the game files. */
	Cape(String id, String name, Group group, ResourceLocation source) {
		this.id = id;
		this.name = name;
		this.group = group;
		this.source = source;
		this.location = new ResourceLocation("aeroclient:capes/live/" + id);
		this.elytraLocation = new ResourceLocation("aeroclient:capes/elytra/" + id);
	}

	/** A cape made from pixels you already have (64 x 32*frames). */
	Cape(String id, String name, Group group, int[] strip, int frames) {
		this(id, name, group, null);
		this.strip = strip;
		this.frames = frames;
	}

	/** How many pictures the animation has (1 = it doesn't move). */
	public int frameCount() {
		load();
		return Math.max(1, this.frames);
	}

	/**
	 * The texture to draw this cape with, showing the right animation frame
	 * for right now. Null if the picture couldn't be loaded.
	 */
	public ResourceLocation texture() {
		if (!load()) {
			return null;
		}
		int frame = currentFrame();
		if (frame != this.shownFrame) {
			int[] data = this.texture.getTextureData();
			int from = frame * FRAME_PIXELS;
			for (int y = 0; y < 17; ++y) { // the 22x17 cape part, into the 32x32 texture
				System.arraycopy(this.strip, from + y * 64, data, y * 32, 22);
			}
			this.texture.updateDynamicTexture();
			this.shownFrame = frame;
		}
		return this.location;
	}

	/** The texture for elytra wings (the full 64x32 picture, right frame for now), or null. */
	public ResourceLocation elytraTexture() {
		if (!load()) {
			return null;
		}
		if (this.elytra == null) {
			this.elytra = new DynamicTexture(64, 32);
			Minecraft.getMinecraft().getTextureManager().loadTexture(this.elytraLocation, this.elytra);
			this.shownElytraFrame = -1;
		}
		int frame = currentFrame();
		if (frame != this.shownElytraFrame) {
			System.arraycopy(this.strip, frame * FRAME_PIXELS, this.elytra.getTextureData(), 0, FRAME_PIXELS);
			this.elytra.updateDynamicTexture();
			this.shownElytraFrame = frame;
		}
		return this.elytraLocation;
	}

	private int currentFrame() {
		return this.frames <= 1 || !Capes.animated() ? 0 : (int) ((Minecraft.getSystemTime() / FRAME_MS) % this.frames);
	}

	private boolean load() {
		if (this.texture != null) {
			return true;
		}
		if (this.failed) {
			return false;
		}
		try {
			if (this.strip == null) {
				ImageData img;
				try (InputStream in = Minecraft.getMinecraft().getResourceManager().getResource(this.source).getInputStream()) {
					img = TextureUtil.readBufferedImage(in);
				}
				if (img == null || img.width != 64 || img.height < 32 || img.height % 32 != 0) {
					throw new IllegalStateException("cape picture must be 64 wide and 32 x frames tall");
				}
				this.strip = img.pixels;
				this.frames = img.height / 32;
			}
			this.texture = new DynamicTexture(32, 32);
			Minecraft.getMinecraft().getTextureManager().loadTexture(this.location, this.texture);
			this.shownFrame = -1;
			return true;
		} catch (Throwable t) {
			this.failed = true;
			AeroClient.LOGGER.error("Couldn't load cape " + this.id + ": " + t);
			return false;
		}
	}

	/** Frees the texture (used when your own cape is replaced or removed). */
	void free() {
		if (this.texture != null) {
			Minecraft.getMinecraft().getTextureManager().deleteTexture(this.location);
			this.texture = null;
		}
		if (this.elytra != null) {
			Minecraft.getMinecraft().getTextureManager().deleteTexture(this.elytraLocation);
			this.elytra = null;
		}
	}
}
