package net.minecraft.client.renderer.entity;

import net.minecraft.client.model.ModelGoat;
import net.minecraft.entity.passive.EntityGoat;
import net.minecraft.util.ResourceLocation;

/** Aero Client (Minecraft 1.20): 1.20's GoatRenderer (Mojang's goat.png). */
public class RenderGoat extends RenderLiving<EntityGoat> {
	private static final ResourceLocation TEXTURE = new ResourceLocation("textures/entity/goat/goat.png");

	public RenderGoat(RenderManager manager) {
		super(manager, new ModelGoat(), 0.7F);
	}

	protected ResourceLocation getEntityTexture(EntityGoat entity) {
		return TEXTURE;
	}
}
