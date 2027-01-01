package net.minecraft.client.renderer.entity.layers;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20): the whirl of water round a player spinning from
 * Riptide (1.20's SpinAttackEffectLayer).
 */
public class LayerRiptide implements LayerRenderer<EntityLivingBase> {
	private static final ResourceLocation TEXTURE = new ResourceLocation("textures/entity/trident_riptide.png");
	private final RenderLivingBase<?> renderer;
	private final ModelRenderer box;

	public LayerRiptide(RenderLivingBase<?> renderer) {
		this.renderer = renderer;
		ModelBase m = new ModelBase() {
		};
		m.textureWidth = 64;
		m.textureHeight = 64;
		this.box = new ModelRenderer(m, 0, 0).setTextureSize(64, 64);
		this.box.addBox(-8.0F, -16.0F, -8.0F, 16, 32, 16);
	}

	public void doRenderLayer(EntityLivingBase entity, float limbSwing, float limbSwingAmount, float partialTicks,
			float ageInTicks, float netHeadYaw, float headPitch, float scale) {
		if (!entity.aeroIsSpinAttacking()) {
			return;
		}

		this.renderer.bindTexture(TEXTURE);
		GlStateManager.disableCull();

		for (int i = 0; i < 3; ++i) {
			GlStateManager.pushMatrix();
			GlStateManager.rotate(ageInTicks * (float) (-(45 + i * 5)), 0.0F, 1.0F, 0.0F);
			float s = 0.75F * (float) i;
			GlStateManager.scale(s, s, s);
			GlStateManager.translate(0.0F, -0.2F + 0.6F * (float) i, 0.0F);
			this.box.render(scale);
			GlStateManager.popMatrix();
		}

		GlStateManager.enableCull();
	}

	public boolean shouldCombineTextures() {
		return false;
	}
}
