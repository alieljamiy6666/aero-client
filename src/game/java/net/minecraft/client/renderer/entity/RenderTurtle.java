package net.minecraft.client.renderer.entity;

import net.minecraft.client.model.ModelTurtle;
import net.minecraft.entity.passive.EntityTurtle;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20): draws sea turtles like 1.20's TurtleRenderer
 * (Mojang's big_sea_turtle.png; babies have half the shadow).
 */
public class RenderTurtle extends RenderLiving<EntityTurtle> {
	private static final ResourceLocation TEXTURE = new ResourceLocation("textures/entity/turtle/big_sea_turtle.png");

	public RenderTurtle(RenderManager manager) {
		super(manager, new ModelTurtle(), 0.7F);
	}

	public void doRender(EntityTurtle entity, double x, double y, double z, float entityYaw, float partialTicks) {
		this.shadowSize = entity.isChild() ? 0.35F : 0.7F;
		super.doRender(entity, x, y, z, entityYaw, partialTicks);
	}

	protected ResourceLocation getEntityTexture(EntityTurtle entity) {
		return TEXTURE;
	}
}
