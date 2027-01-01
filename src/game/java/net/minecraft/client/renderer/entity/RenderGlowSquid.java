package net.minecraft.client.renderer.entity;

import net.minecraft.entity.passive.EntitySquid;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20): the glow squid, the squid model with Mojang's
 * glow squid texture. Its brightness comes from EntityGlowSquid.
 */
public class RenderGlowSquid extends RenderSquid {
	private static final ResourceLocation TEXTURE = new ResourceLocation("textures/entity/squid/glow_squid.png");

	public RenderGlowSquid(RenderManager manager) {
		super(manager);
	}

	protected ResourceLocation getEntityTexture(EntitySquid entity) {
		return TEXTURE;
	}
}
