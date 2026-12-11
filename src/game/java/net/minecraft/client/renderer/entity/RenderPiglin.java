package net.minecraft.client.renderer.entity;

import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelPiglin;
import net.minecraft.client.renderer.entity.layers.LayerBipedArmor;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.monster.EntityPiglinBrute;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20): draws piglins and piglin brutes with Mojang's
 * textures, with their weapons, the gold they admire and their armor.
 */
public class RenderPiglin extends RenderBiped<EntityLiving> {
	private static final ResourceLocation PIGLIN = new ResourceLocation("textures/entity/piglin/piglin.png");
	private static final ResourceLocation BRUTE = new ResourceLocation("textures/entity/piglin/piglin_brute.png");

	public RenderPiglin(RenderManager manager) {
		super(manager, new ModelPiglin(), 0.5F);
		this.addLayer(new LayerBipedArmor(this) {
			protected void initArmor() {
				this.modelLeggings = new ModelBiped(0.5F);
				this.modelArmor = new ModelBiped(1.02F);
			}
		});
	}

	protected ResourceLocation getEntityTexture(EntityLiving entity) {
		return entity instanceof EntityPiglinBrute ? BRUTE : PIGLIN;
	}
}
