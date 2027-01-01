package net.minecraft.client.renderer.entity;

import net.minecraft.client.model.ModelFrog;
import net.minecraft.entity.passive.EntityFrog;
import net.minecraft.util.ResourceLocation;

/** Aero Client (Minecraft 1.20): frogs, in their three colors. */
public class RenderFrog extends RenderLiving<EntityFrog> {
	private static final ResourceLocation[] TEXTURES = new ResourceLocation[EntityFrog.VARIANTS.length];

	static {
		for (int i = 0; i < TEXTURES.length; ++i) {
			TEXTURES[i] = new ResourceLocation("textures/entity/frog/" + EntityFrog.VARIANTS[i] + "_frog.png");
		}
	}

	public RenderFrog(RenderManager manager) {
		super(manager, new ModelFrog(), 0.3F);
	}

	protected ResourceLocation getEntityTexture(EntityFrog entity) {
		return TEXTURES[entity.getVariant()];
	}
}
