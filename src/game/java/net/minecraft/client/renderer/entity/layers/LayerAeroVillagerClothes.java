package net.minecraft.client.renderer.entity.layers;

import net.minecraft.client.model.ModelAeroVillagerHat;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityZombieVillager;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20): 1.20's VillagerProfessionLayer. Over the
 * bare villager (or zombie villager), the clothes of its biome's type, then
 * its job's (not on a baby) and the badge of its level (not a nitwit's). A
 * job's full hat hides the type's head layer, like 1.20 (the hat sizes come
 * from 1.20's .mcmeta files).
 */
public class LayerAeroVillagerClothes implements LayerRenderer<EntityLivingBase> {
	private static final int NONE = 0, PARTIAL = 1, FULL = 2;
	/** 1.20's "hat" of each type (EntityVillager.AERO_TYPES) and job (EntityVillager.AERO_JOBS). */
	private static final int[] TYPE_HAT = { NONE, FULL, NONE, NONE, FULL, NONE, NONE };
	private static final int[] JOB_HAT = { NONE, NONE, PARTIAL, NONE, NONE, FULL, FULL, FULL, NONE, FULL, NONE, NONE, FULL, NONE, NONE };
	private static final String[] LEVELS = { "stone", "iron", "gold", "emerald", "diamond" };
	private static final int NITWIT = 11;

	private final RenderLivingBase<?> renderer;
	private final ResourceLocation[] types, jobs, levels;

	public LayerAeroVillagerClothes(RenderLivingBase<?> renderer, boolean zombie) {
		this.renderer = renderer;
		String dir = "textures/entity/" + (zombie ? "aero_zombie_villager" : "aero_villager") + "/";
		this.types = new ResourceLocation[EntityVillager.AERO_TYPES.length];
		this.jobs = new ResourceLocation[EntityVillager.AERO_JOBS.length];
		this.levels = new ResourceLocation[LEVELS.length];

		for (int i = 0; i < this.types.length; ++i) {
			this.types[i] = new ResourceLocation(dir + "type/" + EntityVillager.AERO_TYPES[i] + ".png");
		}

		for (int i = 1; i < this.jobs.length; ++i) {
			this.jobs[i] = new ResourceLocation(dir + "profession/" + EntityVillager.AERO_JOBS[i] + ".png");
		}

		for (int i = 0; i < LEVELS.length; ++i) {
			this.levels[i] = new ResourceLocation(dir + "profession_level/" + LEVELS[i] + ".png");
		}
	}

	public void doRenderLayer(EntityLivingBase e, float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks,
			float netHeadYaw, float headPitch, float scale) {
		if (e.isInvisible()) {
			return;
		}

		int type, job, level;

		if (e instanceof EntityVillager) {
			EntityVillager v = (EntityVillager) e;
			type = v.aeroType();
			job = v.aeroJob();
			level = v.aeroLevel();
		} else if (e instanceof EntityZombieVillager) {
			EntityZombieVillager z = (EntityZombieVillager) e;
			type = z.aeroType();
			job = z.aeroJob();
			level = z.aeroLevel();
		} else {
			return;
		}

		ModelBase m = this.renderer.getMainModel();
		ModelAeroVillagerHat h = (ModelAeroVillagerHat) m;
		int typeHat = TYPE_HAT[type], jobHat = JOB_HAT[job];
		h.aeroHatVisible(jobHat == NONE || jobHat == PARTIAL && typeHat != FULL);
		this.renderer.bindTexture(this.types[type]);
		m.render(e, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale);
		h.aeroHatVisible(true);

		if (job != 0 && !e.isChild()) {
			this.renderer.bindTexture(this.jobs[job]);
			m.render(e, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale);

			if (job != NITWIT) {
				this.renderer.bindTexture(this.levels[level - 1]);
				m.render(e, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale);
			}
		}
	}

	public boolean shouldCombineTextures() {
		return false;
	}
}
