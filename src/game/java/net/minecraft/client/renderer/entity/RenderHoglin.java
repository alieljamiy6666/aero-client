package net.minecraft.client.renderer.entity;

import net.minecraft.client.model.ModelHoglin;
import net.minecraft.entity.monster.EntityHoglin;
import net.minecraft.entity.monster.EntityZoglin;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20): draws hoglins and zoglins with Mojang's 1.20
 * textures. A hoglin out of the Nether shakes while it turns into a zoglin.
 */
public class RenderHoglin extends RenderLiving<EntityHoglin> {
	private static final ResourceLocation TEXTURE = new ResourceLocation("textures/entity/hoglin/hoglin.png");
	private static final ResourceLocation ZOGLIN = new ResourceLocation("textures/entity/hoglin/zoglin.png");

	public RenderHoglin(RenderManager manager) {
		super(manager, new ModelHoglin(), 0.7F);
	}

	protected ResourceLocation getEntityTexture(EntityHoglin entity) {
		return entity instanceof EntityZoglin ? ZOGLIN : TEXTURE;
	}

	protected void rotateCorpse(EntityHoglin entityLiving, float ageInTicks, float rotationYaw, float partialTicks) {
		if (entityLiving.isConverting()) {
			rotationYaw += (float) (Math.cos((double) entityLiving.ticksExisted * 3.25D) * Math.PI * 0.4D);
		}

		super.rotateCorpse(entityLiving, ageInTicks, rotationYaw, partialTicks);
	}
}
