package net.minecraft.client.renderer.entity;

import net.minecraft.entity.display.EntityInteraction;
import net.minecraft.util.ResourceLocation;

/** Aero Client (Minecraft 1.20 batch 16): the interaction entity can't be seen (its box shows with F3+B). */
public class RenderInteraction extends Render<EntityInteraction> {
	public RenderInteraction(RenderManager manager) {
		super(manager);
	}

	protected ResourceLocation getEntityTexture(EntityInteraction entity) {
		return null;
	}

	public void doRender(EntityInteraction entity, double x, double y, double z, float entityYaw, float partialTicks) {
		super.doRender(entity, x, y, z, entityYaw, partialTicks);
	}
}
