package net.minecraft.client.renderer.entity;

import net.minecraft.client.model.ModelAxolotl;
import net.minecraft.entity.passive.EntityAxolotl;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20): draws axolotls like 1.20's AxolotlRenderer,
 * in their five colors.
 */
public class RenderAxolotl extends RenderLiving<EntityAxolotl> {
	private static final ResourceLocation[] TEXTURES = new ResourceLocation[EntityAxolotl.VARIANTS.length];

	static {
		for (int i = 0; i < TEXTURES.length; ++i) {
			TEXTURES[i] = new ResourceLocation("textures/entity/axolotl/axolotl_" + EntityAxolotl.VARIANTS[i] + ".png");
		}
	}

	public RenderAxolotl(RenderManager manager) {
		super(manager, new ModelAxolotl(), 0.5F);
	}

	protected ResourceLocation getEntityTexture(EntityAxolotl entity) {
		return TEXTURES[entity.getVariant()];
	}
}
