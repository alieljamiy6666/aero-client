package net.minecraft.client.renderer.entity;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelAeroVillager;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.entity.layers.LayerCustomHead;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.passive.EntityWanderingTrader;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20): the wandering trader: 1.20's villager model
 * (its hat too) with the trader's own texture, and what it holds (the potion
 * or milk it drinks) in its crossed arms.
 */
public class RenderWanderingTrader extends RenderLiving<EntityWanderingTrader> {
	private static final ResourceLocation TEXTURE = new ResourceLocation("textures/entity/wandering_trader.png");

	public RenderWanderingTrader(RenderManager renderManagerIn) {
		super(renderManagerIn, new ModelAeroVillager(), 0.5F);
		this.addLayer(new LayerCustomHead(((ModelAeroVillager) this.getMainModel()).villagerHead));
		this.addLayer(new LayerRenderer<EntityWanderingTrader>() {
			public void doRenderLayer(EntityWanderingTrader e, float limbSwing, float limbSwingAmount, float partialTicks,
					float ageInTicks, float netHeadYaw, float headPitch, float scale) {
				ItemStack held = e.getHeldItemMainhand();

				if (held.func_190926_b()) {
					return;
				}

				// (1.20's CrossedArmsItemLayer)
				GlStateManager.pushMatrix();
				GlStateManager.translate(0.0F, 0.4F, -0.4F);
				GlStateManager.rotate(180.0F, 1.0F, 0.0F, 0.0F);
				Minecraft.getMinecraft().getItemRenderer().renderItem(e, held, ItemCameraTransforms.TransformType.GROUND);
				GlStateManager.popMatrix();
			}

			public boolean shouldCombineTextures() {
				return false;
			}
		});
	}

	protected ResourceLocation getEntityTexture(EntityWanderingTrader entity) {
		return TEXTURE;
	}

	protected void preRenderCallback(EntityWanderingTrader e, float partialTickTime) {
		GlStateManager.scale(0.9375F, 0.9375F, 0.9375F);
	}
}
