package net.minecraft.client.renderer.entity;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.model.ModelSniffer;
import net.minecraft.entity.passive.EntitySniffer;
import net.minecraft.util.ResourceLocation;

/** Aero Client (Minecraft 1.20): draws sniffers with Mojang's 1.20 texture (snifflets at half size). */
public class RenderSniffer extends RenderLiving<EntitySniffer> {
	private static final ResourceLocation TEXTURE = new ResourceLocation("textures/entity/sniffer/sniffer.png");

	public RenderSniffer(RenderManager manager) {
		super(manager, new ModelSniffer(), 1.1F);
	}

	protected void preRenderCallback(EntitySniffer entity, float partialTickTime) {
		if (entity.isChild()) {
			GlStateManager.scale(0.5F, 0.5F, 0.5F);
		}
	}

	protected ResourceLocation getEntityTexture(EntitySniffer entity) {
		return TEXTURE;
	}
}
