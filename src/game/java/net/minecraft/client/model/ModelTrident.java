package net.minecraft.client.model;

/**
 * Aero Client (Minecraft 1.20): the trident (1.20's TridentModel, 32x32): the
 * pole, its base and three spikes. Drawn for a thrown trident and for one held
 * in hand.
 */
public class ModelTrident extends ModelBase {
	private final ModelRenderer pole;

	public ModelTrident() {
		this.textureWidth = 32;
		this.textureHeight = 32;
		this.pole = new ModelRenderer(this, 0, 6).setTextureSize(32, 32);
		this.pole.addBox(-0.5F, 2.0F, -0.5F, 1, 25, 1);
		ModelRenderer base = new ModelRenderer(this, 4, 0).setTextureSize(32, 32);
		base.addBox(-1.5F, 0.0F, -0.5F, 3, 2, 1);
		this.pole.addChild(base);
		ModelRenderer left = new ModelRenderer(this, 4, 3).setTextureSize(32, 32);
		left.addBox(-2.5F, -3.0F, -0.5F, 1, 4, 1);
		this.pole.addChild(left);
		ModelRenderer middle = new ModelRenderer(this, 0, 0).setTextureSize(32, 32);
		middle.addBox(-0.5F, -4.0F, -0.5F, 1, 4, 1);
		this.pole.addChild(middle);
		ModelRenderer right = new ModelRenderer(this, 4, 3).setTextureSize(32, 32);
		right.mirror = true;
		right.addBox(1.5F, -3.0F, -0.5F, 1, 4, 1);
		this.pole.addChild(right);
	}

	public void renderTrident() {
		this.pole.render(0.0625F);
	}

	public static final net.minecraft.util.ResourceLocation TEXTURE = new net.minecraft.util.ResourceLocation(
			"textures/entity/trident.png");
	private static final net.minecraft.util.ResourceLocation GLINT = new net.minecraft.util.ResourceLocation(
			"textures/misc/enchanted_item_glint.png");

	/** Draws the trident, with the enchantment glint over it if {@code foil}. */
	public void renderWithGlint(boolean foil) {
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getMinecraft();
		mc.getTextureManager().bindTexture(TEXTURE);
		this.renderTrident();

		if (!foil) {
			return;
		}

		// (like LayerArmorBase.renderEnchantedGlint)
		float t = (float) (net.minecraft.client.renderer.RenderItem.aeroGlintTime() % 3000L) / 3000.0F * 8.0F;
		mc.getTextureManager().bindTexture(GLINT);
		net.lax1dude.eaglercraft.opengl.GlStateManager.enableBlend();
		net.lax1dude.eaglercraft.opengl.GlStateManager.depthFunc(514);
		net.lax1dude.eaglercraft.opengl.GlStateManager.depthMask(false);

		for (int i = 0; i < 2; ++i) {
			net.lax1dude.eaglercraft.opengl.GlStateManager.disableLighting();
			net.lax1dude.eaglercraft.opengl.GlStateManager.blendFunc(
					net.lax1dude.eaglercraft.opengl.RealOpenGLEnums.GL_SRC_COLOR,
					net.lax1dude.eaglercraft.opengl.RealOpenGLEnums.GL_ONE);
			float aeroK = net.minecraft.client.renderer.RenderItem.aeroGlintStrengthFactor();
			net.lax1dude.eaglercraft.opengl.GlStateManager.color(Math.min(1.0F, 0.38F * aeroK), Math.min(1.0F, 0.19F * aeroK), Math.min(1.0F, 0.608F * aeroK), 1.0F);
			net.lax1dude.eaglercraft.opengl.GlStateManager.matrixMode(5890);
			net.lax1dude.eaglercraft.opengl.GlStateManager.loadIdentity();
			net.lax1dude.eaglercraft.opengl.GlStateManager.scale(0.33333334F, 0.33333334F, 0.33333334F);
			net.lax1dude.eaglercraft.opengl.GlStateManager.rotate(30.0F - (float) i * 60.0F, 0.0F, 0.0F, 1.0F);
			net.lax1dude.eaglercraft.opengl.GlStateManager.translate(0.0F, t * (0.001F + (float) i * 0.003F) * 20.0F,
					0.0F);
			net.lax1dude.eaglercraft.opengl.GlStateManager.matrixMode(5888);
			this.renderTrident();
			net.lax1dude.eaglercraft.opengl.GlStateManager.blendFunc(
					net.lax1dude.eaglercraft.opengl.RealOpenGLEnums.GL_ONE,
					net.lax1dude.eaglercraft.opengl.RealOpenGLEnums.GL_ZERO);
		}

		net.lax1dude.eaglercraft.opengl.GlStateManager.matrixMode(5890);
		net.lax1dude.eaglercraft.opengl.GlStateManager.loadIdentity();
		net.lax1dude.eaglercraft.opengl.GlStateManager.matrixMode(5888);
		net.lax1dude.eaglercraft.opengl.GlStateManager.enableLighting();
		net.lax1dude.eaglercraft.opengl.GlStateManager.depthMask(true);
		net.lax1dude.eaglercraft.opengl.GlStateManager.depthFunc(515);
		net.lax1dude.eaglercraft.opengl.GlStateManager.disableBlend();
		net.lax1dude.eaglercraft.opengl.GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		mc.getTextureManager().bindTexture(TEXTURE);
	}
}
