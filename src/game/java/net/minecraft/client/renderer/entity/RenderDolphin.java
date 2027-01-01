package net.minecraft.client.renderer.entity;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelDolphin;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.passive.EntityDolphin;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;

/**
 * Aero Client (Minecraft 1.20): draws dolphins like 1.20's DolphinRenderer
 * (Mojang's dolphin.png), with the item a dolphin plays with held in front of
 * its nose (DolphinCarryingItemLayer).
 */
public class RenderDolphin extends RenderLiving<EntityDolphin> {
	private static final ResourceLocation TEXTURE = new ResourceLocation("textures/entity/dolphin.png");

	public RenderDolphin(RenderManager manager) {
		super(manager, new ModelDolphin(), 0.7F);
		this.addLayer(new CarriedItem());
	}

	protected ResourceLocation getEntityTexture(EntityDolphin entity) {
		return TEXTURE;
	}

	static class CarriedItem implements LayerRenderer<EntityDolphin> {
		public void doRenderLayer(EntityDolphin dolphin, float limbSwing, float limbSwingAmount, float partialTicks,
				float ageInTicks, float netHeadYaw, float headPitch, float scale) {
			boolean right = dolphin.getPrimaryHand() == EnumHandSide.RIGHT;
			ItemStack stack = right ? dolphin.getHeldItemMainhand() : dolphin.getHeldItemOffhand();

			if (stack.func_190926_b()) {
				return;
			}

			GlStateManager.pushMatrix();
			float pitch = dolphin.rotationPitch;
			float f2 = MathHelper.abs(pitch) / 60.0F;

			if (pitch < 0.0F) {
				GlStateManager.translate(0.0F, 1.0F - f2 * 0.5F, -1.0F + f2 * 0.5F);
			} else {
				GlStateManager.translate(0.0F, 1.0F + f2 * 0.8F, -1.0F + f2 * 0.2F);
			}

			// (in the GROUND transform, in the model's space, like 1.20)
			Minecraft.getMinecraft().getItemRenderer().renderItem(dolphin, stack,
					ItemCameraTransforms.TransformType.GROUND);
			GlStateManager.popMatrix();
		}

		public boolean shouldCombineTextures() {
			return false;
		}
	}
}
