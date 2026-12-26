package net.minecraft.client.renderer.entity;

import net.minecraft.client.model.ModelStrider;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.passive.EntityStrider;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;

/**
 * Aero Client (Minecraft 1.20): draws striders like 1.20's StriderRenderer:
 * red and warm on lava, purple and shivering when cold, the saddle on top,
 * babies at half size.
 */
public class RenderStrider extends RenderLiving<EntityStrider> {
	private static final ResourceLocation WARM = new ResourceLocation("textures/entity/strider/strider.png");
	private static final ResourceLocation COLD = new ResourceLocation("textures/entity/strider/strider_cold.png");
	private static final ResourceLocation SADDLE = new ResourceLocation("textures/entity/strider/strider_saddle.png");

	public RenderStrider(RenderManager manager) {
		super(manager, new ModelStrider(), 0.5F);
		final RenderStrider self = this;
		this.addLayer(new LayerRenderer<EntityStrider>() {
			private final ModelStrider saddle = new ModelStrider();

			public void doRenderLayer(EntityStrider e, float limbSwing, float limbSwingAmount, float partialTicks,
					float ageInTicks, float netHeadYaw, float headPitch, float scale) {
				if (e.isSaddled()) {
					self.bindTexture(SADDLE);
					this.saddle.setModelAttributes(self.getMainModel());
					this.saddle.render(e, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale);
				}
			}

			public boolean shouldCombineTextures() {
				return false;
			}
		});
	}

	protected ResourceLocation getEntityTexture(EntityStrider entity) {
		return entity.isSuffocating() ? COLD : WARM;
	}

	protected void preRenderCallback(EntityStrider e, float partialTickTime) {
		if (e.isChild()) {
			GlStateManager.scale(0.5F, 0.5F, 0.5F);
			this.shadowSize = 0.25F;
		} else {
			this.shadowSize = 0.5F;
		}
	}

	/** 1.20: a cold strider shakes. */
	protected void rotateCorpse(EntityStrider e, float ageInTicks, float rotationYaw, float partialTicks) {
		if (e.isSuffocating()) {
			rotationYaw += (float) (Math.cos((double) e.ticksExisted * 3.25D) * Math.PI * 0.4D);
		}

		super.rotateCorpse(e, ageInTicks, rotationYaw, partialTicks);
	}
}
