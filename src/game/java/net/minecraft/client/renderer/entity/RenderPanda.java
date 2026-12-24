package net.minecraft.client.renderer.entity;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelPanda;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.passive.EntityPanda;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;

/**
 * Aero Client (Minecraft 1.20): 1.20's PandaRenderer: a texture per look
 * (gene), the roll, sitting and lying-on-its-back turns, and the bamboo it
 * holds while sitting (1.20's PandaHoldsItemLayer).
 */
public class RenderPanda extends RenderLiving<EntityPanda> {
	private static final ResourceLocation[] TEXTURES = new ResourceLocation[EntityPanda.Gene.values().length];

	static {
		for (EntityPanda.Gene g : EntityPanda.Gene.values()) {
			TEXTURES[g.ordinal()] = new ResourceLocation(
					"textures/entity/panda/" + (g == EntityPanda.Gene.NORMAL ? "panda" : g.name + "_panda") + ".png");
		}
	}

	public RenderPanda(RenderManager manager) {
		super(manager, new ModelPanda(), 0.9F);
		this.addLayer(new LayerRenderer<EntityPanda>() {
			public void doRenderLayer(EntityPanda p, float limbSwing, float limbSwingAmount, float partialTicks,
					float ageInTicks, float netHeadYaw, float headPitch, float scale) {
				ItemStack held = p.getHeldItemMainhand();

				if (held.func_190926_b() || !p.isPandaSitting() || p.isScared()) {
					return;
				}

				float z = -0.6F, y = 1.4F;

				if (p.isEating()) {
					z -= 0.2F * MathHelper.sin(ageInTicks * 0.6F) + 0.2F;
					y -= 0.09F * MathHelper.sin(ageInTicks * 0.6F);
				}

				GlStateManager.pushMatrix();
				GlStateManager.translate(0.1F, y, z);
				Minecraft.getMinecraft().getItemRenderer().renderItem(p, held, ItemCameraTransforms.TransformType.GROUND);
				GlStateManager.popMatrix();
			}

			public boolean shouldCombineTextures() {
				return false;
			}
		});
	}

	protected ResourceLocation getEntityTexture(EntityPanda entity) {
		return TEXTURES[entity.getVariant().ordinal()];
	}

	private static float getAngle(float cur, float next, int nextStep, float pt, float maxStep) {
		return nextStep < maxStep ? cur + (next - cur) * pt : cur;
	}

	/** 1.20's PandaRenderer.setupRotations. */
	protected void rotateCorpse(EntityPanda e, float ageInTicks, float rotationYaw, float partialTicks) {
		super.rotateCorpse(e, ageInTicks, rotationYaw, partialTicks);

		if (e.rollCounter > 0) {
			int i = e.rollCounter, j = i + 1;
			float f1 = e.isChild() ? 0.3F : 0.8F;

			if (i < 8) {
				float a = getAngle(90.0F * i / 7.0F, 90.0F * j / 7.0F, j, partialTicks, 8.0F);
				GlStateManager.translate(0.0F, (f1 + 0.2F) * (a / 90.0F), 0.0F);
				GlStateManager.rotate(-a, 1.0F, 0.0F, 0.0F);
			} else if (i < 16) {
				float a = getAngle(90.0F + 90.0F * (i - 8.0F) / 7.0F, 90.0F + 90.0F * (j - 8.0F) / 7.0F, j, partialTicks, 16.0F);
				GlStateManager.translate(0.0F, f1 + 0.2F + (f1 - 0.2F) * (a - 90.0F) / 90.0F, 0.0F);
				GlStateManager.rotate(-a, 1.0F, 0.0F, 0.0F);
			} else if (i < 24) {
				float a = getAngle(180.0F + 90.0F * (i - 16.0F) / 7.0F, 180.0F + 90.0F * (j - 16.0F) / 7.0F, j, partialTicks,
						24.0F);
				GlStateManager.translate(0.0F, f1 + f1 * (270.0F - a) / 90.0F, 0.0F);
				GlStateManager.rotate(-a, 1.0F, 0.0F, 0.0F);
			} else if (i < 32) {
				float a = getAngle(270.0F + 90.0F * (i - 24.0F) / 7.0F, 270.0F + 90.0F * (j - 24.0F) / 7.0F, j, partialTicks,
						32.0F);
				GlStateManager.translate(0.0F, f1 * ((360.0F - a) / 90.0F), 0.0F);
				GlStateManager.rotate(-a, 1.0F, 0.0F, 0.0F);
			}
		}

		float sit = e.getSitAmount(partialTicks);

		if (sit > 0.0F) {
			GlStateManager.translate(0.0F, 0.8F * sit, 0.0F);
			GlStateManager.rotate(e.rotationPitch + 90.0F * sit, 1.0F, 0.0F, 0.0F);
			GlStateManager.translate(0.0F, -1.0F * sit, 0.0F);

			if (e.isScared()) {
				float f7 = (float) (Math.cos(ageInTicks * 1.25D) * Math.PI * 0.05F);
				GlStateManager.rotate(f7, 0.0F, 1.0F, 0.0F);

				if (e.isChild()) {
					GlStateManager.translate(0.0F, 0.8F, 0.55F);
				}
			}
		}

		float back = e.getLieOnBackAmount(partialTicks);

		if (back > 0.0F) {
			float f9 = e.isChild() ? 0.5F : 1.3F;
			GlStateManager.translate(0.0F, f9 * back, 0.0F);
			GlStateManager.rotate(e.rotationPitch + 180.0F * back, 1.0F, 0.0F, 0.0F);
		}
	}
}
