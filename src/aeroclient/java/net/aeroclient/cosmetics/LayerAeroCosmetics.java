package net.aeroclient.cosmetics;

import net.aeroclient.module.cosmetics.HatsModule;
import net.aeroclient.module.cosmetics.WingsModule;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.math.MathHelper;

/**
 * Draws your hat and wings on your own player model (in third person, the
 * inventory and the Wardrobe), and other Aero players' hats and wings when
 * Aero+ tells us what they're wearing.
 */
public class LayerAeroCosmetics implements LayerRenderer<AbstractClientPlayer> {

	private static final float PX = 1.0F / 16.0F;

	private final RenderPlayer renderer;

	public LayerAeroCosmetics(RenderPlayer renderer) {
		this.renderer = renderer;
	}

	@Override
	public void doRenderLayer(AbstractClientPlayer player, float limbSwing, float limbSwingAmount, float partialTicks,
			float ageInTicks, float netHeadYaw, float headPitch, float scale) {
		if (player.isInvisible()) {
			return;
		}
		boolean self = player == Minecraft.getMinecraft().player;
		// other Aero players' cosmetics come from Aero+
		String hat = self ? HatsModule.current() : net.aeroclient.module.cosmetics.AeroPlusModule.hatOf(player);
		String wings = self ? WingsModule.current() : net.aeroclient.module.cosmetics.AeroPlusModule.wingsOf(player);
		if (hat == null && wings == null) {
			return;
		}
		GlStateManager.disableTexture2D();
		GlStateManager.disableLighting();
		GlStateManager.enableBlend();
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
		if (hat != null) {
			GlStateManager.pushMatrix();
			if (player.isSneaking()) {
				GlStateManager.translate(0.0F, 0.2F, 0.0F);
			}
			this.renderer.getMainModel().bipedHead.postRender(scale);
			drawHat(hat, ageInTicks);
			GlStateManager.popMatrix();
		}
		if (wings != null) {
			GlStateManager.pushMatrix();
			if (player.isSneaking()) {
				GlStateManager.translate(0.0F, 0.2F, 0.0F);
			}
			this.renderer.getMainModel().bipedBody.postRender(scale);
			boolean flying = player.capabilities.isFlying || player.isElytraFlying() || !player.onGround;
			float flap = MathHelper.sin(ageInTicks * (flying ? 0.45F : 0.12F)) * (flying ? 22.0F : 8.0F);
			drawWings(wings, flap);
			GlStateManager.popMatrix();
		}
		GlStateManager.enableTexture2D();
		GlStateManager.enableLighting();
		GlStateManager.disableBlend();
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
	}

	/** Draws a hat at the top of a head (model space: 1/16 per pixel, y down). Also used by menus to show a hat. */
	public static void drawHat(String hat, float age) {
		Tessellator t = Tessellator.getInstance();
		WorldRenderer w = t.getBuffer();
		w.begin(7, DefaultVertexFormats.POSITION_COLOR);
		float top = -8.0F * PX; // the top of the head
		switch (hat) {
		case "Top Hat":
			Shapes.box(w, -5 * PX, top - 0.6F * PX, -5 * PX, 5 * PX, top + 0.3F * PX, 5 * PX, 0xFF1F2328, 1.0F);
			Shapes.box(w, -3.5F * PX, top - 7 * PX, -3.5F * PX, 3.5F * PX, top - 0.6F * PX, 3.5F * PX, 0xFF1F2328, 1.0F);
			Shapes.box(w, -3.6F * PX, top - 2 * PX, -3.6F * PX, 3.6F * PX, top - 0.6F * PX, 3.6F * PX, 0xFFB91C1C, 1.0F);
			break;
		case "Crown": {
			int gold = 0xFFFACC15;
			Shapes.box(w, -4.2F * PX, top - 2 * PX, -4.2F * PX, 4.2F * PX, top + 0.2F * PX, 4.2F * PX, gold, 1.0F);
			for (int i = 0; i < 4; i++) {
				float o = -3.6F + i * 2.4F;
				Shapes.box(w, o * PX, top - 4 * PX, -4.2F * PX, (o + 1.2F) * PX, top - 2 * PX, -3.4F * PX, gold, 1.0F);
				Shapes.box(w, o * PX, top - 4 * PX, 3.4F * PX, (o + 1.2F) * PX, top - 2 * PX, 4.2F * PX, gold, 1.0F);
				Shapes.box(w, -4.2F * PX, top - 4 * PX, o * PX, -3.4F * PX, top - 2 * PX, (o + 1.2F) * PX, gold, 1.0F);
				Shapes.box(w, 3.4F * PX, top - 4 * PX, o * PX, 4.2F * PX, top - 2 * PX, (o + 1.2F) * PX, gold, 1.0F);
			}
			Shapes.box(w, -0.6F * PX, top - 1.6F * PX, -4.4F * PX, 0.6F * PX, top - 0.4F * PX, -4.1F * PX, 0xFFEF4444, 1.0F);
			break;
		}
		case "Party Hat": {
			int[] colors = { 0xFF38BDF8, 0xFFF472B6, 0xFFFACC15, 0xFF4ADE80 };
			for (int i = 0; i < 8; i++) {
				float hw = 3.6F - i * 0.45F;
				Shapes.box(w, -hw * PX, top - (i + 1) * PX, -hw * PX, hw * PX, top - i * PX, hw * PX, colors[i % 4], 1.0F);
			}
			Shapes.box(w, -0.7F * PX, top - 9.4F * PX, -0.7F * PX, 0.7F * PX, top - 8 * PX, 0.7F * PX, 0xFFFFFFFF, 1.0F);
			break;
		}
		case "Cap":
			Shapes.box(w, -4.3F * PX, top - 2.2F * PX, -4.3F * PX, 4.3F * PX, top + 0.8F * PX, 4.3F * PX, 0xFF2563EB, 1.0F);
			Shapes.box(w, -4.3F * PX, top + 0.3F * PX, -8.5F * PX, 4.3F * PX, top + 0.8F * PX, -4.3F * PX, 0xFF1D4ED8, 1.0F);
			Shapes.box(w, -0.6F * PX, top - 2.7F * PX, -0.6F * PX, 0.6F * PX, top - 2.2F * PX, 0.6F * PX, 0xFFFFFFFF, 1.0F);
			break;
		case "Halo": {
			float bob = MathHelper.sin(age * 0.08F) * 0.4F * PX;
			float y = top - 3.5F * PX + bob;
			int c = 0xFFFDE68A;
			Shapes.box(w, -3.5F * PX, y - 0.5F * PX, -3.5F * PX, 3.5F * PX, y + 0.5F * PX, -2.5F * PX, c, 0.95F);
			Shapes.box(w, -3.5F * PX, y - 0.5F * PX, 2.5F * PX, 3.5F * PX, y + 0.5F * PX, 3.5F * PX, c, 0.95F);
			Shapes.box(w, -3.5F * PX, y - 0.5F * PX, -2.5F * PX, -2.5F * PX, y + 0.5F * PX, 2.5F * PX, c, 0.95F);
			Shapes.box(w, 2.5F * PX, y - 0.5F * PX, -2.5F * PX, 3.5F * PX, y + 0.5F * PX, 2.5F * PX, c, 0.95F);
			break;
		}
		case "Santa Hat": { // 3.7.0: Winter Wonderland
			int red = 0xFFD62828, white = 0xFFF8FAFC;
			Shapes.box(w, -4.4F * PX, top - 1.6F * PX, -4.4F * PX, 4.4F * PX, top + 0.6F * PX, 4.4F * PX, white, 1.0F);
			for (int i = 0; i < 6; i++) { // leans back as it goes up
				float hw = 3.8F - i * 0.55F, back = i * 0.5F;
				Shapes.box(w, -hw * PX, top - (i + 2.6F) * PX, (-hw + back) * PX, hw * PX, top - (i + 1.6F) * PX, (hw + back) * PX, red, 1.0F);
			}
			Shapes.box(w, -0.9F * PX, top - 9.4F * PX, 2.1F * PX, 0.9F * PX, top - 7.6F * PX, 3.9F * PX, white, 1.0F);
			break;
		}
		case "Pumpkin Head": { // 3.7.0: Spooky Season
			int orange = 0xFFE67E22, face = 0xFF4A2A06, stem = 0xFF4D7C0F;
			Shapes.box(w, -4.6F * PX, top - 0.6F * PX, -4.6F * PX, 4.6F * PX, top + 8.6F * PX, 4.6F * PX, orange, 1.0F);
			Shapes.box(w, -2.6F * PX, top + 2.0F * PX, -4.7F * PX, -1.0F * PX, top + 3.6F * PX, -4.6F * PX, face, 1.0F);
			Shapes.box(w, 1.0F * PX, top + 2.0F * PX, -4.7F * PX, 2.6F * PX, top + 3.6F * PX, -4.6F * PX, face, 1.0F);
			Shapes.box(w, -2.8F * PX, top + 5.2F * PX, -4.7F * PX, 2.8F * PX, top + 6.4F * PX, -4.6F * PX, face, 1.0F);
			Shapes.box(w, -0.6F * PX, top - 2.2F * PX, -0.6F * PX, 0.6F * PX, top - 0.6F * PX, 0.6F * PX, stem, 1.0F);
			break;
		}
		case "Flower Crown": { // 3.7.0: Spring Bloom
			int leaf = 0xFF4ADE80;
			int[] petals = { 0xFFFDA4AF, 0xFFFDE047, 0xFFFFFFFF, 0xFF93C5FD };
			Shapes.box(w, -4.3F * PX, top - 1.0F * PX, -4.3F * PX, 4.3F * PX, top + 0.2F * PX, 4.3F * PX, leaf, 1.0F);
			for (int i = 0; i < 8; i++) {
				float ang = (float) (i * Math.PI / 4.0D);
				float fx = (float) Math.sin(ang) * 4.2F, fz = (float) Math.cos(ang) * 4.2F;
				Shapes.box(w, (fx - 0.9F) * PX, top - 2.0F * PX, (fz - 0.9F) * PX, (fx + 0.9F) * PX, top - 0.4F * PX, (fz + 0.9F) * PX,
						petals[i % 4], 1.0F);
			}
			break;
		}
		case "Sun Hat": { // 3.7.0: Summer Splash
			int straw = 0xFFE9C46A, band = 0xFF2A9D8F;
			Shapes.box(w, -7.5F * PX, top - 0.4F * PX, -7.5F * PX, 7.5F * PX, top + 0.3F * PX, 7.5F * PX, straw, 1.0F);
			Shapes.box(w, -4.2F * PX, top - 3.6F * PX, -4.2F * PX, 4.2F * PX, top - 0.4F * PX, 4.2F * PX, straw, 1.0F);
			Shapes.box(w, -4.3F * PX, top - 1.6F * PX, -4.3F * PX, 4.3F * PX, top - 0.4F * PX, 4.3F * PX, band, 1.0F);
			break;
		}
		default:
			break;
		}
		t.draw();
	}

	private static void drawWings(String type, float flap) {
		int main, tip;
		float alpha = 1.0F;
		switch (type) {
		case "Dragon":
			main = 0xFF3B0764;
			tip = 0xFF7E22CE;
			break;
		case "Fairy":
			main = 0xFF7DD3FC;
			tip = 0xFFF0ABFC;
			alpha = 0.7F;
			break;
		default: // Angel
			main = 0xFFF8FAFC;
			tip = 0xFFCBD5E1;
			break;
		}
		for (int side = -1; side <= 1; side += 2) {
			GlStateManager.pushMatrix();
			GlStateManager.translate(side * 1.5F * PX, 2.5F * PX, 2.2F * PX);
			GlStateManager.rotate(side * (28.0F + flap), 0.0F, 1.0F, 0.0F);
			GlStateManager.rotate(-12.0F, 0.0F, 0.0F, 1.0F * side);
			Tessellator t = Tessellator.getInstance();
			WorldRenderer w = t.getBuffer();
			w.begin(7, DefaultVertexFormats.POSITION_COLOR);
			// feathers get shorter towards the bottom; the wing reaches out sideways (x)
			for (int i = 0; i < 5; i++) {
				float len = 13.0F - i * 2.0F;
				float y0 = (-4.0F + i * 2.6F) * PX;
				int c = i < 2 ? main : tip;
				Shapes.box(w, side > 0 ? 0 : -len * PX, y0, 0, side > 0 ? len * PX : 0, y0 + 2.4F * PX, 0.6F * PX, c, alpha);
			}
			t.draw();
			GlStateManager.popMatrix();
		}
	}

	@Override
	public boolean shouldCombineTextures() {
		return false;
	}
}
