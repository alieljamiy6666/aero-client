package net.minecraft.client.renderer.entity;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.model.ModelTrident;
import net.minecraft.entity.projectile.EntityTrident;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20): draws a thrown trident (1.20's
 * ThrownTridentRenderer): the trident model pointing the way it flies,
 * glinting if it's enchanted.
 */
public class RenderTrident extends Render<EntityTrident> {
	private final ModelTrident model = new ModelTrident();

	public RenderTrident(RenderManager renderManagerIn) {
		super(renderManagerIn);
	}

	public void doRender(EntityTrident entity, double x, double y, double z, float entityYaw, float partialTicks) {
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		GlStateManager.pushMatrix();
		GlStateManager.translate((float) x, (float) y, (float) z);
		GlStateManager.rotate(entity.prevRotationYaw + (entity.rotationYaw - entity.prevRotationYaw) * partialTicks - 90.0F,
				0.0F, 1.0F, 0.0F);
		GlStateManager.rotate(
				entity.prevRotationPitch + (entity.rotationPitch - entity.prevRotationPitch) * partialTicks + 90.0F,
				0.0F, 0.0F, 1.0F);
		GlStateManager.enableRescaleNormal();
		this.model.renderWithGlint(entity.isFoil());
		GlStateManager.disableRescaleNormal();
		GlStateManager.popMatrix();
		super.doRender(entity, x, y, z, entityYaw, partialTicks);
	}

	protected ResourceLocation getEntityTexture(EntityTrident entity) {
		return ModelTrident.TEXTURE;
	}
}
