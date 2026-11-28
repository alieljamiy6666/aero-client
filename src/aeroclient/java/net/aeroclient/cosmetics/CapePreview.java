package net.aeroclient.cosmetics;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.profile.EaglerProfile;
import net.lax1dude.eaglercraft.profile.SkinModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.util.ResourceLocation;

/**
 * Draws your player (with your Eaglercraft skin) wearing a cape, for the
 * Cosmetics menu. Works on the title screen too, where there's no world.
 */
public final class CapePreview {

	private static ModelPlayer steve, alex;

	private CapePreview() {
	}

	/**
	 * Draws the player standing with their feet at (x, y).
	 *
	 * @param size  roughly half the player's height in pixels
	 * @param yaw   which way the player faces, in degrees (180 = back to you)
	 * @param cape  the cape picture, or null for no cape
	 */
	public static void draw(float x, float y, float size, float yaw, ResourceLocation cape) {
		if (steve == null) {
			steve = new ModelPlayer(0.0F, false);
			steve.isChild = false;
			alex = new ModelPlayer(0.0F, true);
			alex.isChild = false;
		}
		Minecraft mc = Minecraft.getMinecraft();
		ModelPlayer model = EaglerProfile.getActiveSkinModel() == SkinModel.ALEX ? alex : steve;
		long now = Minecraft.getSystemTime();
		float age = (now % 2000000L) / 50.0F; // arms gently sway, like standing still in game

		GlStateManager.enableTexture2D();
		GlStateManager.disableBlend();
		GlStateManager.disableCull();
		GlStateManager.enableDepth();
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		GlStateManager.pushMatrix();
		GlStateManager.translate(x, y - size * 1.5F, 100.0F);
		GlStateManager.scale(size, size, size);
		GlStateManager.rotate(180.0F, 1.0F, 0.0F, 0.0F);
		GlStateManager.scale(1.0F, -1.0F, 1.0F);
		RenderHelper.enableGUIStandardItemLighting();
		GlStateManager.translate(0.0F, 0.5F, 0.0F);
		GlStateManager.rotate(-8.0F, 1.0F, 0.0F, 0.0F); // look down on the player a little
		GlStateManager.rotate(yaw, 0.0F, 1.0F, 0.0F);
		GlStateManager.translate(0.0F, -0.5F, 0.0F);

		mc.getTextureManager().bindTexture(EaglerProfile.getActiveSkinResourceLocation());
		model.render(null, 0.0F, 0.0F, age, 0.0F, 0.0F, 0.0625F);

		if (cape != null) {
			mc.getTextureManager().bindTexture(cape);
			GlStateManager.pushMatrix();
			GlStateManager.translate(0.0F, 0.0F, 0.125F);
			// the cape hangs back a little and sways slowly, like in a light breeze
			GlStateManager.rotate(8.0F + 3.0F * (float) Math.sin(now / 700.0D), 1.0F, 0.0F, 0.0F);
			GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
			model.renderCape(0.0625F);
			GlStateManager.popMatrix();
		}

		GlStateManager.popMatrix();
		RenderHelper.disableStandardItemLighting();
		GlStateManager.disableLighting();
		GlStateManager.enableCull();
	}
}
