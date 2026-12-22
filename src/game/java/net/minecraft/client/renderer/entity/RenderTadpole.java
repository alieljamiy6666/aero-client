package net.minecraft.client.renderer.entity;

import net.minecraft.client.model.ModelTadpole;
import net.minecraft.entity.passive.EntityTadpole;
import net.minecraft.util.ResourceLocation;

/** Aero Client (Minecraft 1.20): tadpoles. */
public class RenderTadpole extends RenderLiving<EntityTadpole> {
	private static final ResourceLocation TEXTURE = new ResourceLocation("textures/entity/tadpole/tadpole.png");

	public RenderTadpole(RenderManager manager) {
		super(manager, new ModelTadpole(), 0.14F);
	}

	protected ResourceLocation getEntityTexture(EntityTadpole entity) {
		return TEXTURE;
	}
}
