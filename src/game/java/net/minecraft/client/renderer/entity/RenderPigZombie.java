package net.minecraft.client.renderer.entity;

import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelZombifiedPiglin;
import net.minecraft.client.renderer.entity.layers.LayerBipedArmor;
import net.minecraft.entity.monster.EntityPigZombie;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20): the zombified piglin (1.12's zombie pigman),
 * drawn like 1.20 draws it: the piglin's model with zombie arms, Mojang's
 * zombified piglin texture, and its armor.
 */
public class RenderPigZombie extends RenderBiped<EntityPigZombie> {
	private static final ResourceLocation ZOMBIFIED_PIGLIN_TEXTURE = new ResourceLocation(
			"textures/entity/piglin/zombified_piglin.png");

	public RenderPigZombie(RenderManager renderManagerIn) {
		super(renderManagerIn, new ModelZombifiedPiglin(), 0.5F);
		this.addLayer(new LayerBipedArmor(this) {
			protected void initArmor() {
				this.modelLeggings = new ModelBiped(0.5F);
				this.modelArmor = new ModelBiped(1.02F);
			}
		});
	}

	/**
	 * Returns the location of an entity's texture. Doesn't seem to be called unless
	 * you call Render.bindEntityTexture.
	 */
	protected ResourceLocation getEntityTexture(EntityPigZombie entity) {
		return ZOMBIFIED_PIGLIN_TEXTURE;
	}
}
