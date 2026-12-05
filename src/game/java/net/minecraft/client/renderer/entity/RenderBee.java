package net.minecraft.client.renderer.entity;

import net.minecraft.client.model.ModelBee;
import net.minecraft.entity.passive.EntityBee;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20): draws bees with Mojang's 1.20 textures: the
 * normal bee, angry (red eyes), and the two "with pollen" versions.
 */
public class RenderBee extends RenderLiving<EntityBee> {
	private static final ResourceLocation ANGRY_NECTAR = new ResourceLocation("textures/entity/bee/bee_angry_nectar.png");
	private static final ResourceLocation ANGRY = new ResourceLocation("textures/entity/bee/bee_angry.png");
	private static final ResourceLocation NECTAR = new ResourceLocation("textures/entity/bee/bee_nectar.png");
	private static final ResourceLocation BEE = new ResourceLocation("textures/entity/bee/bee.png");

	public RenderBee(RenderManager manager) {
		super(manager, new ModelBee(), 0.4F);
	}

	protected ResourceLocation getEntityTexture(EntityBee entity) {
		if (entity.isAngry()) {
			return entity.hasNectar() ? ANGRY_NECTAR : ANGRY;
		}

		return entity.hasNectar() ? NECTAR : BEE;
	}
}
