package net.minecraft.client.renderer.entity;

import net.minecraft.client.model.ModelRavager;
import net.minecraft.entity.monster.EntityRavager;
import net.minecraft.util.ResourceLocation;

/** Aero Client (Minecraft 1.20): 1.20's RavagerRenderer (Mojang's ravager.png). */
public class RenderRavager extends RenderLiving<EntityRavager> {
	private static final ResourceLocation TEXTURE = new ResourceLocation("textures/entity/illager/ravager.png");

	public RenderRavager(RenderManager manager) {
		super(manager, new ModelRavager(), 1.1F);
	}

	protected ResourceLocation getEntityTexture(EntityRavager entity) {
		return TEXTURE;
	}
}
