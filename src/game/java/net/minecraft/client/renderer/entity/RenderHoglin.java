package net.minecraft.client.renderer.entity;

import net.minecraft.client.model.ModelHoglin;
import net.minecraft.entity.monster.EntityHoglin;
import net.minecraft.util.ResourceLocation;

/** Aero Client (Minecraft 1.20): draws hoglins with Mojang's 1.20 texture. */
public class RenderHoglin extends RenderLiving<EntityHoglin> {
	private static final ResourceLocation TEXTURE = new ResourceLocation("textures/entity/hoglin/hoglin.png");

	public RenderHoglin(RenderManager manager) {
		super(manager, new ModelHoglin(), 0.7F);
	}

	protected ResourceLocation getEntityTexture(EntityHoglin entity) {
		return TEXTURE;
	}
}
