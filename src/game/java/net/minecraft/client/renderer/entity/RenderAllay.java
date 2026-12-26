package net.minecraft.client.renderer.entity;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelAllay;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.passive.EntityAllay;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

/** Aero Client (Minecraft 1.20): the allay (1.20's AllayRenderer): always lit, holding its item. */
public class RenderAllay extends RenderLiving<EntityAllay> {
	private static final ResourceLocation TEXTURE = new ResourceLocation("textures/entity/allay/allay.png");

	public RenderAllay(RenderManager manager) {
		super(manager, new ModelAllay(), 0.4F);
		this.addLayer(new LayerRenderer<EntityAllay>() {
			public void doRenderLayer(EntityAllay a, float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks,
					float netHeadYaw, float headPitch, float scale) {
				ItemStack stack = a.getHeldItemMainhand();

				if (stack.func_190926_b()) {
					return;
				}

				ModelAllay m = (ModelAllay) RenderAllay.this.getMainModel();
				GlStateManager.pushMatrix();
				// (1.20's AllayModel.translateToHand)
				m.root.postRender(0.0625F);
				m.body.postRender(0.0625F);
				GlStateManager.translate(0.0F, 0.0625F, 0.1875F);
				GlStateManager.rotate(m.rightArm.rotateAngleX * (180F / (float) Math.PI), 1.0F, 0.0F, 0.0F);
				GlStateManager.scale(0.7F, 0.7F, 0.7F);
				GlStateManager.translate(0.0625F, 0.0F, 0.0F);
				GlStateManager.rotate(-90.0F, 1.0F, 0.0F, 0.0F);
				GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
				GlStateManager.translate(1.0F / 16.0F, 0.125F, -0.625F);
				Minecraft.getMinecraft().getItemRenderer().renderItemSide(a, stack,
						ItemCameraTransforms.TransformType.THIRD_PERSON_RIGHT_HAND, false);
				GlStateManager.popMatrix();
			}

			public boolean shouldCombineTextures() {
				return false;
			}
		});
	}

	protected ResourceLocation getEntityTexture(EntityAllay entity) {
		return TEXTURE;
	}
}
