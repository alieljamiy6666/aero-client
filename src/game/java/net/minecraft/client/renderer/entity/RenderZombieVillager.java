package net.minecraft.client.renderer.entity;

import net.minecraft.client.renderer.entity.layers.LayerVillagerArmor;
import net.minecraft.entity.monster.EntityZombieVillager;
import net.minecraft.util.ResourceLocation;

public class RenderZombieVillager extends RenderBiped<EntityZombieVillager> {
	/** Aero Client (1.20): the bare zombie villager; its clothes are LayerAeroVillagerClothes. */
	private static final ResourceLocation ZOMBIE_VILLAGER_TEXTURES = new ResourceLocation(
			"textures/entity/aero_zombie_villager/zombie_villager.png");

	public RenderZombieVillager(RenderManager p_i47186_1_) {
		super(p_i47186_1_, new net.minecraft.client.model.ModelAeroZombieVillager(), 0.5F);
		this.addLayer(new net.minecraft.client.renderer.entity.layers.LayerAeroVillagerClothes(this, true));
		this.addLayer(new LayerVillagerArmor(this));
	}

	protected ResourceLocation getEntityTexture(EntityZombieVillager entity) {
		return ZOMBIE_VILLAGER_TEXTURES;
	}

	protected void rotateCorpse(EntityZombieVillager entityLiving, float p_77043_2_, float p_77043_3_,
			float partialTicks) {
		if (entityLiving.isConverting()) {
			p_77043_3_ += (float) (Math.cos((double) entityLiving.ticksExisted * 3.25D) * Math.PI * 0.25D);
		}

		super.rotateCorpse(entityLiving, p_77043_2_, p_77043_3_, partialTicks);
	}
}
