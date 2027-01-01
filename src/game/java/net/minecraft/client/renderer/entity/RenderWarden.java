package net.minecraft.client.renderer.entity;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.RealOpenGLEnums;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelWarden;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.monster.EntityWarden;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;

/**
 * Aero Client (Minecraft 1.20): 1.20's WardenRenderer: the warden with its
 * glowing layers, drawn at full brightness and see-through as in 1.20: the
 * bioluminescent spots, two layers of pulsating spots (taking turns), the
 * tendrils when it hears something, and the heart in its chest beating.
 */
public class RenderWarden extends RenderLiving<EntityWarden> {
	private static final ResourceLocation TEXTURE = new ResourceLocation("textures/entity/warden/warden.png");
	private static final ResourceLocation BIOLUMINESCENT = new ResourceLocation(
			"textures/entity/warden/warden_bioluminescent_layer.png");
	private static final ResourceLocation HEART = new ResourceLocation("textures/entity/warden/warden_heart.png");
	private static final ResourceLocation SPOTS_1 = new ResourceLocation(
			"textures/entity/warden/warden_pulsating_spots_1.png");
	private static final ResourceLocation SPOTS_2 = new ResourceLocation(
			"textures/entity/warden/warden_pulsating_spots_2.png");

	public RenderWarden(RenderManager manager) {
		super(manager, new ModelWarden(), 0.9F);
		this.addLayer(new Glow(BIOLUMINESCENT, 0, ModelWarden.BIOLUMINESCENT));
		this.addLayer(new Glow(SPOTS_1, 1, ModelWarden.PULSATING_SPOTS));
		this.addLayer(new Glow(SPOTS_2, 2, ModelWarden.PULSATING_SPOTS));
		this.addLayer(new Glow(TEXTURE, 3, ModelWarden.TENDRILS));
		this.addLayer(new Glow(HEART, 4, ModelWarden.BODY));
	}

	protected ResourceLocation getEntityTexture(EntityWarden entity) {
		return TEXTURE;
	}

	protected void preRenderCallback(EntityWarden entity, float partialTickTime) {
		float sink = ModelWarden.sinkDepth(entity, partialTickTime);

		if (sink > 0.0F) {
			GlStateManager.translate(0.0F, sink, 0.0F);
		}
	}

	private final class Glow implements LayerRenderer<EntityWarden> {
		private final ResourceLocation texture;
		private final int kind, parts;

		Glow(ResourceLocation texture, int kind, int parts) {
			this.texture = texture;
			this.kind = kind;
			this.parts = parts;
		}

		private float alpha(EntityWarden w, float partialTicks, float age) {
			switch (this.kind) {
			case 0:
				return 1.0F;
			case 1:
				return Math.max(0.0F, MathHelper.cos(age * 0.045F) * 0.25F);
			case 2:
				return Math.max(0.0F, MathHelper.cos(age * 0.045F + (float) Math.PI) * 0.25F);
			case 3:
				return w.getTendrilAnimation(partialTicks);
			default:
				return w.getHeartAnimation(partialTicks);
			}
		}

		public void doRenderLayer(EntityWarden w, float limbSwing, float limbSwingAmount, float partialTicks,
				float ageInTicks, float netHeadYaw, float headPitch, float scale) {
			float a = this.alpha(w, partialTicks, ageInTicks);

			if (a <= 0.003F || w.isInvisible()) {
				return;
			}

			RenderWarden.this.bindTexture(this.texture);
			GlStateManager.enableBlend();
			GlStateManager.blendFunc(RealOpenGLEnums.GL_SRC_ALPHA, RealOpenGLEnums.GL_ONE_MINUS_SRC_ALPHA);
			GlStateManager.alphaFunc(516, 0.003921569F);
			GlStateManager.depthMask(true);
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
			GlStateManager.color(1.0F, 1.0F, 1.0F, a);
			Minecraft.getMinecraft().entityRenderer.func_191514_d(true);
			((ModelWarden) RenderWarden.this.getMainModel()).renderParts(w, limbSwing, limbSwingAmount, ageInTicks,
					netHeadYaw, headPitch, scale, this.parts);
			Minecraft.getMinecraft().entityRenderer.func_191514_d(false);
			int i = w.getBrightnessForRender();
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, (float) (i % 65536), (float) (i / 65536));
			RenderWarden.this.setLightmap(w);
			GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
			GlStateManager.alphaFunc(516, 0.1F);
			GlStateManager.disableBlend();
		}

		public boolean shouldCombineTextures() {
			return false;
		}
	}
}
