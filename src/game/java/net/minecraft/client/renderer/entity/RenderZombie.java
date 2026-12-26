package net.minecraft.client.renderer.entity;

import net.minecraft.client.model.ModelZombie;
import net.minecraft.client.renderer.entity.layers.LayerBipedArmor;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.util.ResourceLocation;

public class RenderZombie extends RenderBiped<EntityZombie> {
	private static final ResourceLocation ZOMBIE_TEXTURES = new ResourceLocation("textures/entity/zombie/zombie.png");

	public RenderZombie(RenderManager renderManagerIn) {
		super(renderManagerIn, new ModelZombie(), 0.5F);
		LayerBipedArmor layerbipedarmor = new LayerBipedArmor(this) {
			protected void initArmor() {
				this.modelLeggings = new ModelZombie(0.5F, true);
				this.modelArmor = new ModelZombie(1.0F, true);
			}
		};
		this.addLayer(layerbipedarmor);
	}

	/**
	 * Returns the location of an entity's texture. Doesn't seem to be called unless
	 * you call Render.bindEntityTexture.
	 */
	protected ResourceLocation getEntityTexture(EntityZombie entity) {
		return ZOMBIE_TEXTURES;
	}

	/** Aero Client (Minecraft 1.20): shaking while it turns into a drowned under water. */
	protected void rotateCorpse(EntityZombie entity, float ageInTicks, float rotationYaw, float partialTicks) {
		if (entity.aeroIsUnderWaterConverting()) {
			rotationYaw += (float) (Math.cos((double) entity.ticksExisted * 3.25D) * Math.PI * 0.25D);
		}

		super.rotateCorpse(entity, ageInTicks, rotationYaw, partialTicks);
	}
}
