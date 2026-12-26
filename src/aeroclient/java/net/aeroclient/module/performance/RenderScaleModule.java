package net.aeroclient.module.performance;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.NumberSetting;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;

/**
 * Draws the world with fewer pixels and stretches it to fill the screen, while
 * the hotbar, chat, menus and HUD stay sharp. Drawing pixels is the slowest
 * part on most Chromebooks and laptops (and on screens with lots of tiny
 * pixels), so 75% scale draws only about half as many and is often much
 * faster. "Auto" picks the scale by itself to stay near your target FPS.
 */
public class RenderScaleModule extends Module {

	private static RenderScaleModule instance;

	private final NumberSetting scale = add(new NumberSetting("Scale (%)",
			"How much of the full resolution the world is drawn at.", 75, 25, 100, 5));
	private final BooleanSetting smooth = add(new BooleanSetting("Smooth",
			"On: blended, softer picture. Off: sharp, blocky pixels.", true));
	private final BooleanSetting auto = add(new BooleanSetting("Auto",
			"Lower the scale by itself when FPS drops below the target, and raise it again when there's room.",
			false));
	private final NumberSetting target = add(new NumberSetting("Target FPS",
			"With Auto on: the frame rate to aim for.", 30, 20, 60, 5));
	{
		this.target.visibleWhen(() -> this.auto.isOn());
	}

	private final ScaledWorldFramebuffer framebuffer = new ScaledWorldFramebuffer();
	/** The scale in use, 0.25 to 1. With Auto, it moves between 50% and the Scale setting. */
	private float current = 1.0F;
	private long lastAutoCheck;
	private boolean drawing;
	private int realWidth, realHeight;
	private int drawnWidth, drawnHeight; // the size the world was drawn at this frame
	private boolean effects; // Color Filter or Motion Blur wants the picture this frame
	private int[] box; // Replay Editor: the box the game is drawn in this frame, or null

	public RenderScaleModule() {
		super("Render Scale", "Draws the world with fewer pixels for more FPS. Menus stay sharp.",
				Category.PERFORMANCE, 0);
		instance = this;
	}

	@Override
	protected void onEnable() {
		this.current = (float) (this.scale.get() / 100.0D);
		this.lastAutoCheck = System.currentTimeMillis();
	}

	@Override
	protected void onDisable() {
		this.framebuffer.destroy();
	}

	/** Used by the Low-end preset: 75%, smooth. */
	void applyLowEnd() {
		this.scale.set(75.0D);
		this.smooth.set(true);
		this.current = 0.75F;
	}

	/** The scale the world is drawn at right now, as a percentage (100 when full size). */
	public static int currentPercent() {
		if (instance == null) {
			return 100;
		}
		float own = instance.isEnabled() ? instance.current : 1.0F;
		return Math.round(Math.min(own, AutoSmoothModule.scale()) * 100.0F);
	}

	/** True when Render Scale's own Auto is in charge of the scale (Auto Smooth then leaves it alone). */
	public static boolean autoOn() {
		return instance != null && instance.isEnabled() && instance.auto.isOn();
	}

	/**
	 * Called just before the world is drawn. If the world should be drawn
	 * smaller, starts drawing into the smaller picture and returns true;
	 * {@link #endWorld} must then be called after the world is drawn.
	 */
	public static boolean beginWorld(Minecraft mc) {
		RenderScaleModule m = instance;
		if (m == null) {
			return false;
		}
		float scale = 1.0F;
		if (m.isEnabled()) {
			m.updateScale();
			scale = m.current;
		}
		scale = Math.min(scale, AutoSmoothModule.scale()); // Auto Smooth: fewer pixels while it's laggy
		// the Replay Editor shows the game in a box: the world is drawn as a picture that size
		int[] box = net.aeroclient.replay.editor.ReplayEditor.viewport();
		m.box = box;
		// Color Filter and Motion Blur also need the world as a picture (at full size if Render Scale is off)
		m.effects = box == null && net.aeroclient.module.render.ScreenEffects.wanted();
		if (scale >= 0.999F && !m.effects && box == null) {
			net.aeroclient.module.render.ScreenEffects.skipped();
			if (!m.isEnabled()) {
				m.framebuffer.destroy(); // nothing needs the picture now: free it (does nothing if it's gone already)
			}
			return false;
		}
		if (scale >= 0.999F) {
			scale = 1.0F;
		}
		m.realWidth = mc.displayWidth;
		m.realHeight = mc.displayHeight;
		int w = Math.max(1, Math.round((box != null ? box[2] : m.realWidth) * scale));
		int h = Math.max(1, Math.round((box != null ? box[3] : m.realHeight) * scale));
		m.drawnWidth = w;
		m.drawnHeight = h;
		m.framebuffer.begin(w, h);
		GlStateManager.viewport(0, 0, w, h);
		// the world reads the screen size for its viewport and shape, so it sees the smaller size
		mc.displayWidth = w;
		mc.displayHeight = h;
		m.drawing = true;
		return true;
	}

	/** Called after the world is drawn: puts the real size back and stretches the picture over the screen. */
	public static void endWorld(Minecraft mc) {
		RenderScaleModule m = instance;
		if (m == null || !m.drawing) {
			return;
		}
		m.drawing = false;
		mc.displayWidth = m.realWidth;
		mc.displayHeight = m.realHeight;
		m.framebuffer.end();
		if (m.box != null) { // the Replay Editor's box
			GlStateManager.viewport(m.box[0], m.box[1], m.box[2], m.box[3]);
		} else {
			GlStateManager.viewport(0, 0, m.realWidth, m.realHeight);
		}
		m.framebuffer.setSmooth(!m.isEnabled() || m.smooth.isOn());
		if (m.effects) {
			net.aeroclient.module.render.ScreenEffects.present(m.framebuffer.getTexture(), m.drawnWidth, m.drawnHeight,
					m.realWidth, m.realHeight);
			return;
		}

		GlStateManager.matrixMode(5889); // projection
		GlStateManager.pushMatrix();
		GlStateManager.loadIdentity();
		GlStateManager.ortho(0.0D, 1.0D, 0.0D, 1.0D, -1.0D, 1.0D);
		GlStateManager.matrixMode(5888); // model view
		GlStateManager.pushMatrix();
		GlStateManager.loadIdentity();
		GlStateManager.disableDepth();
		GlStateManager.depthMask(false);
		GlStateManager.disableBlend();
		GlStateManager.disableAlpha();
		GlStateManager.disableFog();
		GlStateManager.disableLighting();
		GlStateManager.enableTexture2D();
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);

		Tessellator tessellator = Tessellator.getInstance();
		WorldRenderer buffer = tessellator.getBuffer();
		buffer.begin(7, DefaultVertexFormats.POSITION_TEX);
		buffer.pos(0.0D, 0.0D, 0.0D).tex(0.0D, 0.0D).endVertex();
		buffer.pos(1.0D, 0.0D, 0.0D).tex(1.0D, 0.0D).endVertex();
		buffer.pos(1.0D, 1.0D, 0.0D).tex(1.0D, 1.0D).endVertex();
		buffer.pos(0.0D, 1.0D, 0.0D).tex(0.0D, 1.0D).endVertex();
		tessellator.draw();

		GlStateManager.depthMask(true);
		GlStateManager.enableDepth();
		GlStateManager.enableAlpha();
		GlStateManager.matrixMode(5889);
		GlStateManager.popMatrix();
		GlStateManager.matrixMode(5888);
		GlStateManager.popMatrix();
		if (m.box != null) {
			GlStateManager.viewport(0, 0, m.realWidth, m.realHeight);
		}
	}

	/** Without Auto: the Scale setting. With Auto: every 2 seconds, a step down or up toward the target FPS. */
	private void updateScale() {
		float max = (float) (this.scale.get() / 100.0D);
		if (!this.auto.isOn()) {
			this.current = max;
			return;
		}
		long now = System.currentTimeMillis();
		if (now - this.lastAutoCheck < 2000L) {
			this.current = Math.min(this.current, max);
			return;
		}
		this.lastAutoCheck = now;
		int fps = Minecraft.getDebugFPS();
		double goal = this.target.get();
		float min = Math.min(0.5F, max);
		if (fps < goal * 0.9D) {
			this.current = Math.max(min, this.current - 0.1F);
		} else if (fps > goal * 1.3D) {
			this.current = Math.min(max, this.current + 0.05F);
		}
		this.current = Math.max(min, Math.min(max, this.current));
	}
}
