package net.minecraft.client.renderer.entity;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.model.ModelAeroFish;
import net.minecraft.entity.passive.EntityCod;
import net.minecraft.entity.passive.EntityPufferfish;
import net.minecraft.entity.passive.EntitySalmon;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;

/**
 * Aero Client (Minecraft 1.20): draws the cod, the salmon and the pufferfish
 * like 1.20's CodRenderer, SalmonRenderer and PufferfishRenderer: wiggling
 * as they swim and lying on their side out of water; the pufferfish bobs and
 * swaps its model as it puffs up.
 */
public final class RenderAeroFish {
	private RenderAeroFish() {
	}

	public static class Cod extends RenderLiving<EntityCod> {
		private static final ResourceLocation TEXTURE = new ResourceLocation("textures/entity/fish/cod.png");

		public Cod(RenderManager manager) {
			super(manager, new ModelAeroFish.Cod(), 0.3F);
		}

		protected ResourceLocation getEntityTexture(EntityCod entity) {
			return TEXTURE;
		}

		protected void rotateCorpse(EntityCod e, float ageInTicks, float rotationYaw, float partialTicks) {
			super.rotateCorpse(e, ageInTicks, rotationYaw, partialTicks);
			GlStateManager.rotate(4.3F * MathHelper.sin(0.6F * ageInTicks), 0.0F, 1.0F, 0.0F);

			if (!e.isInWater()) {
				GlStateManager.translate(0.1F, 0.1F, -0.1F);
				GlStateManager.rotate(90.0F, 0.0F, 0.0F, 1.0F);
			}
		}
	}

	public static class Salmon extends RenderLiving<EntitySalmon> {
		private static final ResourceLocation TEXTURE = new ResourceLocation("textures/entity/fish/salmon.png");

		public Salmon(RenderManager manager) {
			super(manager, new ModelAeroFish.Salmon(), 0.4F);
		}

		protected ResourceLocation getEntityTexture(EntitySalmon entity) {
			return TEXTURE;
		}

		protected void rotateCorpse(EntitySalmon e, float ageInTicks, float rotationYaw, float partialTicks) {
			super.rotateCorpse(e, ageInTicks, rotationYaw, partialTicks);
			float f = 1.0F, f1 = 1.0F;

			if (!e.isInWater()) {
				f = 1.3F;
				f1 = 1.7F;
			}

			GlStateManager.rotate(f * 4.3F * MathHelper.sin(f1 * 0.6F * ageInTicks), 0.0F, 1.0F, 0.0F);
			GlStateManager.translate(0.0F, 0.0F, -0.4F);

			if (!e.isInWater()) {
				GlStateManager.translate(0.2F, 0.1F, 0.0F);
				GlStateManager.rotate(90.0F, 0.0F, 0.0F, 1.0F);
			}
		}
	}

	public static class Pufferfish extends RenderLiving<EntityPufferfish> {
		private static final ResourceLocation TEXTURE = new ResourceLocation("textures/entity/fish/pufferfish.png");
		private final ModelAeroFish.Pufferfish[] models = { new ModelAeroFish.Pufferfish(0),
				new ModelAeroFish.Pufferfish(1), new ModelAeroFish.Pufferfish(2) };

		public Pufferfish(RenderManager manager) {
			super(manager, new ModelAeroFish.Pufferfish(2), 0.2F);
		}

		public void doRender(EntityPufferfish entity, double x, double y, double z, float entityYaw, float partialTicks) {
			int puff = Math.max(0, Math.min(2, entity.getPuffState()));
			this.mainModel = this.models[puff];
			this.shadowSize = 0.1F + 0.1F * (float) puff;
			super.doRender(entity, x, y, z, entityYaw, partialTicks);
		}

		protected ResourceLocation getEntityTexture(EntityPufferfish entity) {
			return TEXTURE;
		}

		protected void rotateCorpse(EntityPufferfish e, float ageInTicks, float rotationYaw, float partialTicks) {
			GlStateManager.translate(0.0F, MathHelper.cos(ageInTicks * 0.05F) * 0.08F, 0.0F);
			super.rotateCorpse(e, ageInTicks, rotationYaw, partialTicks);
		}
	}
}
