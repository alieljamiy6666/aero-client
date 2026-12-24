package net.minecraft.client.renderer.entity;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelFox;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.passive.EntityFox;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20): 1.20's FoxRenderer: red or snow fox (awake or
 * asleep textures), tilted while pouncing, with what it carries in its mouth
 * (1.20's FoxHeldItemLayer).
 */
public class RenderFox extends RenderLiving<EntityFox> {
	private static final ResourceLocation RED = new ResourceLocation("textures/entity/fox/fox.png");
	private static final ResourceLocation RED_SLEEP = new ResourceLocation("textures/entity/fox/fox_sleep.png");
	private static final ResourceLocation SNOW = new ResourceLocation("textures/entity/fox/snow_fox.png");
	private static final ResourceLocation SNOW_SLEEP = new ResourceLocation("textures/entity/fox/snow_fox_sleep.png");

	public RenderFox(RenderManager manager) {
		super(manager, new ModelFox(), 0.4F);
		this.addLayer(new LayerRenderer<EntityFox>() {
			public void doRenderLayer(EntityFox fox, float limbSwing, float limbSwingAmount, float partialTicks,
					float ageInTicks, float netHeadYaw, float headPitch, float scale) {
				ItemStack held = fox.getItemStackFromSlot(EntityEquipmentSlot.MAINHAND);

				if (held.func_190926_b()) {
					return;
				}

				ModelFox model = (ModelFox) RenderFox.this.getMainModel();
				boolean sleeping = fox.isFoxSleeping();
				GlStateManager.pushMatrix();

				if (fox.isChild()) {
					GlStateManager.scale(0.75F, 0.75F, 0.75F);
					GlStateManager.translate(0.0F, 0.5F, 0.209375F);
				}

				GlStateManager.translate(model.head.rotationPointX / 16.0F, model.head.rotationPointY / 16.0F,
						model.head.rotationPointZ / 16.0F);
				GlStateManager.rotate(fox.getHeadRollAngle(partialTicks) * 57.29578F, 0.0F, 0.0F, 1.0F);
				GlStateManager.rotate(netHeadYaw, 0.0F, 1.0F, 0.0F);
				GlStateManager.rotate(headPitch, 1.0F, 0.0F, 0.0F);

				if (fox.isChild()) {
					if (sleeping) {
						GlStateManager.translate(0.4F, 0.26F, 0.15F);
					} else {
						GlStateManager.translate(0.06F, 0.26F, -0.5F);
					}
				} else if (sleeping) {
					GlStateManager.translate(0.46F, 0.26F, 0.22F);
				} else {
					GlStateManager.translate(0.06F, 0.27F, -0.5F);
				}

				GlStateManager.rotate(90.0F, 1.0F, 0.0F, 0.0F);

				if (sleeping) {
					GlStateManager.rotate(90.0F, 0.0F, 0.0F, 1.0F);
				}

				Minecraft.getMinecraft().getItemRenderer().renderItem(fox, held, ItemCameraTransforms.TransformType.GROUND);
				GlStateManager.popMatrix();
			}

			public boolean shouldCombineTextures() {
				return false;
			}
		});
	}

	protected ResourceLocation getEntityTexture(EntityFox fox) {
		if (fox.getFoxType() == EntityFox.TYPE_SNOW) {
			return fox.isFoxSleeping() ? SNOW_SLEEP : SNOW;
		}

		return fox.isFoxSleeping() ? RED_SLEEP : RED;
	}

	protected void rotateCorpse(EntityFox fox, float ageInTicks, float rotationYaw, float partialTicks) {
		super.rotateCorpse(fox, ageInTicks, rotationYaw, partialTicks);

		if (fox.isPouncing() || fox.isFaceplanted()) {
			float f = -(fox.prevRotationPitch + (fox.rotationPitch - fox.prevRotationPitch) * partialTicks);
			GlStateManager.rotate(f, 1.0F, 0.0F, 0.0F);
		}
	}
}
