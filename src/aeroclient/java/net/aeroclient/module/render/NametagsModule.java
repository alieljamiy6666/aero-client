package net.aeroclient.module.render;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.ColorSetting;
import net.aeroclient.module.setting.NumberSetting;
import net.aeroclient.util.RenderUtil;
import net.lax1dude.eaglercraft.opengl.EaglercraftGPU;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;

/**
 * AeroNametag (was "Nametags"): cleaner name tags above players and named
 * mobs: a softer, rounded background in any color (or none), optional text
 * shadow, your own size, and tags that fade out far away. It can also show
 * your own name tag in third person.
 *
 * The game calls {@link #draw} instead of drawing its own name tag while this
 * is on, and asks {@link #showOwn} whether to draw yours.
 */
public class NametagsModule extends Module {

	private static NametagsModule instance;
	private static final int SEE_THROUGH_TEXT = 0x20FFFFFF; // the faint text you see through walls

	private final BooleanSetting background = add(
			new BooleanSetting("Background", "Draw a box behind the name.", true));
	private final NumberSetting opacity = add(
			new NumberSetting("Background Opacity", "How dark the box is.", 0.3, 0.05, 1.0, 0.05));
	private final BooleanSetting rounded = add(new BooleanSetting("Rounded", "Round the box's corners.", true));
	private final BooleanSetting shadow = add(new BooleanSetting("Text Shadow", "Draw a shadow under the name.", true));
	private final NumberSetting size = add(new NumberSetting("Size", "How big name tags are.", 1, 0.5, 2, 0.1));
	private final BooleanSetting own = add(
			new BooleanSetting("Show Own", "Show your own name tag in third person.", false));
	private final ColorSetting bgColor = add(new ColorSetting("Background Color", "The color of the box.", 0xFF000000,
			false));
	private final BooleanSetting fade = add(new BooleanSetting("Fade Far Away",
			"Name tags fade a little when the player is far away, so close ones stand out.", false));

	public NametagsModule() {
		super("AeroNametag", "Cleaner name tags in your colors, with an option to show your own.", Category.RENDER, 0);
		renamedFrom("Nametags");
		instance = this;
		this.bgColor.visibleWhen(this.background::isOn);
		this.opacity.visibleWhen(this.background::isOn);
		this.rounded.visibleWhen(this.background::isOn);
	}

	public static boolean isActive() {
		return instance != null && instance.isEnabled();
	}

	/** True when your own name tag should be drawn (third person only). */
	public static boolean showOwn() {
		return isActive() && instance.own.isOn() && Minecraft.getMinecraft().gameSettings.thirdPersonView != 0;
	}

	/** Draws one name tag. Same inputs as the game's own name tag drawing. */
	public static void draw(FontRenderer font, String text, float x, float y, float z, int verticalShift,
			float viewerYaw, float viewerPitch, boolean thirdPersonFrontal, boolean sneaking) {
		NametagsModule m = instance;
		float scale = 0.025F * m.size.getFloat();
		float alpha = 1.0F;
		if (m.fade.isOn()) {
			float dist = (float) Math.sqrt(x * x + y * y + z * z);
			alpha = Math.max(0.35F, Math.min(1.0F, 1.0F - (dist - 16.0F) / 40.0F));
		}
		GlStateManager.pushMatrix();
		GlStateManager.translate(x, y, z);
		EaglercraftGPU.glNormal3f(0.0F, 1.0F, 0.0F);
		GlStateManager.rotate(-viewerYaw, 0.0F, 1.0F, 0.0F);
		GlStateManager.rotate((thirdPersonFrontal ? -1 : 1) * viewerPitch, 1.0F, 0.0F, 0.0F);
		GlStateManager.scale(-scale, -scale, scale);
		GlStateManager.disableLighting();
		GlStateManager.depthMask(false);
		if (!sneaking) {
			GlStateManager.disableDepth(); // visible through walls, like vanilla
		}

		int half = font.getStringWidth(text) / 2;
		Minecraft.getMinecraft().entityRenderer.disableLightmap(); // the same brightness by day and night
		if (m.background.isOn()) {
			int bg = (Math.round(m.opacity.getFloat() * alpha * 255.0F) << 24) | (m.bgColor.getColor() & 0xFFFFFF);
			float bx = -half - 2, by = verticalShift - 2, bw = half * 2 + 4, bh = 11;
			if (m.rounded.isOn()) {
				RenderUtil.roundedRect(bx, by, bw, bh, 3.0F, bg);
			} else {
				RenderUtil.rect(bx, by, bx + bw, by + bh, bg);
			}
		}
		GlStateManager.enableBlend();
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
		GlStateManager.enableTexture2D();
		if (!sneaking) {
			font.drawString(text, -half, verticalShift, SEE_THROUGH_TEXT, false);
			GlStateManager.enableDepth();
		}
		GlStateManager.depthMask(true);
		int textColor = sneaking ? SEE_THROUGH_TEXT : (Math.max(8, Math.round(alpha * 255.0F)) << 24) | 0xFFFFFF;
		font.drawString(text, -half, verticalShift, textColor, m.shadow.isOn() && !sneaking);
		net.aeroclient.module.cosmetics.AeroPlusModule.drawBadge(font, -half - 2, verticalShift - 1.5F);
		Minecraft.getMinecraft().entityRenderer.enableLightmap();
		GlStateManager.enableLighting();
		GlStateManager.disableBlend();
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		GlStateManager.popMatrix();
	}
}
