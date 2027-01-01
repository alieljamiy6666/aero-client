package net.minecraft.client.renderer.entity;

import net.minecraft.client.model.ModelCow;
import net.minecraft.client.renderer.entity.layers.LayerMooshroomMushroom;
import net.minecraft.entity.passive.EntityMooshroom;
import net.minecraft.util.ResourceLocation;

public class RenderMooshroom extends RenderLiving<EntityMooshroom> {
	// Aero Client (Minecraft 1.20 batch 18): 1.20's red and brown mooshrooms
	private static final ResourceLocation MOOSHROOM_TEXTURES = new ResourceLocation("textures/entity/cow/red_mooshroom.png");
	private static final ResourceLocation BROWN_MOOSHROOM_TEXTURES = new ResourceLocation("textures/entity/cow/brown_mooshroom.png");

	public RenderMooshroom(RenderManager p_i47200_1_) {
		super(p_i47200_1_, new ModelCow(), 0.7F);
		this.addLayer(new LayerMooshroomMushroom(this));
	}

	public ModelCow getMainModel() {
		return (ModelCow) super.getMainModel();
	}

	/**
	 * Returns the location of an entity's texture. Doesn't seem to be called unless
	 * you call Render.bindEntityTexture.
	 */
	protected ResourceLocation getEntityTexture(EntityMooshroom entity) {
		return entity.isBrown() ? BROWN_MOOSHROOM_TEXTURES : MOOSHROOM_TEXTURES;
	}
}
