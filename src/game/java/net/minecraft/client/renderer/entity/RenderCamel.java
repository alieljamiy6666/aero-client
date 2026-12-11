package net.minecraft.client.renderer.entity;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.model.ModelCamel;
import net.minecraft.entity.passive.EntityCamel;
import net.minecraft.util.ResourceLocation;

/** Aero Client (Minecraft 1.20): draws camels with Mojang's 1.20 texture (babies at 45% size). */
public class RenderCamel extends RenderLiving<EntityCamel> {
	private static final ResourceLocation TEXTURE = new ResourceLocation("textures/entity/camel/camel.png");

	public RenderCamel(RenderManager manager) {
		super(manager, new ModelCamel(), 0.7F);
	}

	protected void preRenderCallback(EntityCamel entity, float partialTickTime) {
		if (entity.isChild()) {
			GlStateManager.scale(0.45F, 0.45F, 0.45F);
		}
	}

	protected ResourceLocation getEntityTexture(EntityCamel entity) {
		return TEXTURE;
	}
}
