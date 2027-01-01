package net.minecraft.client.renderer.entity;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.model.ModelIllager;
import net.minecraft.client.renderer.entity.layers.LayerCustomHead;
import net.minecraft.client.renderer.entity.layers.LayerHeldItem;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20): 1.20's PillagerRenderer (an IllagerRenderer):
 * the crossbow always in hand, and a captain's ominous banner on its head.
 */
public class RenderPillager extends RenderLiving<EntityMob> {
	private static final ResourceLocation TEXTURE = new ResourceLocation("textures/entity/illager/pillager.png");

	public RenderPillager(RenderManager manager) {
		super(manager, new ModelIllager(0.0F, 0.0F, 64, 64), 0.5F);
		this.addLayer(new LayerHeldItem(this) {
			protected void func_191361_a(EnumHandSide side) {
				((ModelIllager) this.livingEntityRenderer.getMainModel()).func_191216_a(side).postRender(0.0625F);
			}
		});
		this.addLayer(new LayerCustomHead(((ModelIllager) this.getMainModel()).field_191217_a));
	}

	protected ResourceLocation getEntityTexture(EntityMob entity) {
		return TEXTURE;
	}

	protected void preRenderCallback(EntityMob entitylivingbaseIn, float partialTickTime) {
		GlStateManager.scale(0.9375F, 0.9375F, 0.9375F);
	}
}
