package net.minecraft.client.renderer.entity;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.RealOpenGLEnums;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelPhantom;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.monster.EntityPhantom;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20): 1.20's PhantomRenderer: bigger phantoms drawn
 * bigger, tilted with their pitch, and the glowing eyes (phantom_eyes.png).
 */
public class RenderPhantom extends RenderLiving<EntityPhantom> {
	private static final ResourceLocation TEXTURE = new ResourceLocation("textures/entity/phantom.png");
	private static final ResourceLocation EYES = new ResourceLocation("textures/entity/phantom_eyes.png");

	public RenderPhantom(RenderManager manager) {
		super(manager, new ModelPhantom(), 0.75F);
		this.addLayer(new LayerRenderer<EntityPhantom>() {
			public void doRenderLayer(EntityPhantom e, float limbSwing, float limbSwingAmount, float partialTicks,
					float ageInTicks, float netHeadYaw, float headPitch, float scale) {
				RenderPhantom.this.bindTexture(EYES);
				GlStateManager.enableBlend();
				GlStateManager.disableAlpha();
				GlStateManager.blendFunc(RealOpenGLEnums.GL_ONE, RealOpenGLEnums.GL_ONE);
				GlStateManager.depthMask(false); // (1.20's eyes render type writes no depth)
				OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
				GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
				Minecraft.getMinecraft().entityRenderer.func_191514_d(true);
				RenderPhantom.this.getMainModel().render(e, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw,
						headPitch, scale);
				Minecraft.getMinecraft().entityRenderer.func_191514_d(false);
				RenderPhantom.this.setLightmap(e);
				GlStateManager.depthMask(true);
				GlStateManager.disableBlend();
				GlStateManager.enableAlpha();
			}

			public boolean shouldCombineTextures() {
				return false;
			}
		});
	}

	protected ResourceLocation getEntityTexture(EntityPhantom entity) {
		return TEXTURE;
	}

	protected void preRenderCallback(EntityPhantom e, float partialTickTime) {
		float f = 1.0F + 0.15F * e.getPhantomSize();
		GlStateManager.scale(f, f, f);
		GlStateManager.translate(0.0F, 1.3125F, 0.1875F);
	}

	protected void rotateCorpse(EntityPhantom e, float ageInTicks, float rotationYaw, float partialTicks) {
		super.rotateCorpse(e, ageInTicks, rotationYaw, partialTicks);
		GlStateManager.rotate(e.rotationPitch, 1.0F, 0.0F, 0.0F);
	}
}
