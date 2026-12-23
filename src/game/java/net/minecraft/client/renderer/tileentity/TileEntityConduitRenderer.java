package net.minecraft.client.renderer.tileentity;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.tileentity.TileEntityConduit;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;

/**
 * Aero Client (Minecraft 1.20): draws the conduit like 1.20's ConduitRenderer.
 * Inactive: the shell (base.png). Active: the cage turning about a tilted
 * axis and bobbing, the wind (two boxes, animated, switching between
 * horizontal and vertical every 66 ticks) and the eye, which always faces the
 * camera and opens when the conduit hunts.
 */
public class TileEntityConduitRenderer extends TileEntitySpecialRenderer<TileEntityConduit> {
	private static final ResourceLocation SHELL_TEXTURE = new ResourceLocation("textures/entity/conduit/base.png");
	private static final ResourceLocation CAGE_TEXTURE = new ResourceLocation("textures/entity/conduit/cage.png");
	private static final ResourceLocation WIND_TEXTURE = new ResourceLocation("textures/entity/conduit/wind.png");
	private static final ResourceLocation VERTICAL_WIND_TEXTURE = new ResourceLocation(
			"textures/entity/conduit/wind_vertical.png");
	private static final ResourceLocation OPEN_EYE_TEXTURE = new ResourceLocation("textures/entity/conduit/open_eye.png");
	private static final ResourceLocation CLOSED_EYE_TEXTURE = new ResourceLocation(
			"textures/entity/conduit/closed_eye.png");
	/** The wind textures' animation (wind.png.mcmeta): 22 frames of 32 pixels, 3 ticks each. */
	private static final int WIND_FRAMES = 22;
	private static final int WIND_FRAME_TIME = 3;

	private final ModelRenderer shell = part(32, 16, -3.0F, -3.0F, -3.0F, 6, 6, 6, 0.0F);
	private final ModelRenderer cage = part(32, 16, -4.0F, -4.0F, -4.0F, 8, 8, 8, 0.0F);
	private final ModelRenderer wind = part(64, 32 * WIND_FRAMES, -8.0F, -8.0F, -8.0F, 16, 16, 16, 0.0F);
	private final ModelRenderer eye = part(16, 16, -4.0F, -4.0F, 0.0F, 8, 8, 0, 0.01F);

	private static ModelRenderer part(int texW, int texH, float x, float y, float z, int w, int h, int d, float grow) {
		ModelBase base = new ModelBase() {
		};
		base.textureWidth = texW;
		base.textureHeight = texH;
		ModelRenderer r = new ModelRenderer(base, 0, 0);
		r.addBox(x, y, z, w, h, d, grow);
		return r;
	}

	public void func_192841_a(TileEntityConduit te, double x, double y, double z, float partialTicks, int destroyStage,
			float alpha) {
		float f = (float) te.tickCount + partialTicks;
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		GlStateManager.enableRescaleNormal();

		if (!te.isActive()) {
			float f5 = te.getActiveRotation(0.0F);
			this.bindTexture(SHELL_TEXTURE);
			GlStateManager.pushMatrix();
			GlStateManager.translate((float) x + 0.5F, (float) y + 0.5F, (float) z + 0.5F);
			GlStateManager.rotate(f5, 0.0F, 1.0F, 0.0F);
			this.shell.render(0.0625F);
			GlStateManager.popMatrix();
			return;
		}

		float f1 = te.getActiveRotation(partialTicks) * (180F / (float) Math.PI);
		float f2 = MathHelper.sin(f * 0.1F) / 2.0F + 0.5F;
		f2 = f2 * f2 + f2;
		GlStateManager.disableCull();

		// the cage, turning about (0.5, 1, 0.5)
		this.bindTexture(CAGE_TEXTURE);
		GlStateManager.pushMatrix();
		GlStateManager.translate((float) x + 0.5F, (float) y + 0.3F + f2 * 0.2F, (float) z + 0.5F);
		float n = MathHelper.sqrt(0.5F * 0.5F + 1.0F + 0.5F * 0.5F);
		GlStateManager.rotate(f1, 0.5F / n, 1.0F / n, 0.5F / n);
		this.cage.render(0.0625F);
		GlStateManager.popMatrix();

		// the wind: horizontal, then around x, then around z (66 ticks each)
		int i = te.tickCount / 66 % 3;
		this.bindTexture(i == 1 ? VERTICAL_WIND_TEXTURE : WIND_TEXTURE);
		long time = te.hasWorldObj() ? te.getWorld().getTotalWorldTime() : 0L;
		int frame = (int) (time / (long) WIND_FRAME_TIME % (long) WIND_FRAMES);
		GlStateManager.matrixMode(5890);
		GlStateManager.pushMatrix();
		GlStateManager.loadIdentity();
		GlStateManager.translate(0.0F, (float) frame / (float) WIND_FRAMES, 0.0F);
		GlStateManager.matrixMode(5888);
		GlStateManager.pushMatrix();
		GlStateManager.translate((float) x + 0.5F, (float) y + 0.5F, (float) z + 0.5F);

		if (i == 1) {
			GlStateManager.rotate(90.0F, 1.0F, 0.0F, 0.0F);
		} else if (i == 2) {
			GlStateManager.rotate(90.0F, 0.0F, 0.0F, 1.0F);
		}

		this.wind.render(0.0625F);
		GlStateManager.popMatrix();
		GlStateManager.pushMatrix();
		GlStateManager.translate((float) x + 0.5F, (float) y + 0.5F, (float) z + 0.5F);
		GlStateManager.scale(0.875F, 0.875F, 0.875F);
		GlStateManager.rotate(180.0F, 1.0F, 0.0F, 0.0F);
		GlStateManager.rotate(180.0F, 0.0F, 0.0F, 1.0F);
		this.wind.render(0.0625F);
		GlStateManager.popMatrix();
		GlStateManager.matrixMode(5890);
		GlStateManager.popMatrix();
		GlStateManager.matrixMode(5888);

		// the eye, facing the camera
		RenderManager rm = Minecraft.getMinecraft().getRenderManager();
		this.bindTexture(te.isHunting() ? OPEN_EYE_TEXTURE : CLOSED_EYE_TEXTURE);
		GlStateManager.pushMatrix();
		GlStateManager.translate((float) x + 0.5F, (float) y + 0.3F + f2 * 0.2F, (float) z + 0.5F);
		GlStateManager.scale(0.5F, 0.5F, 0.5F);
		GlStateManager.rotate(-rm.playerViewY, 0.0F, 1.0F, 0.0F);
		GlStateManager.rotate(rm.playerViewX, 1.0F, 0.0F, 0.0F);
		GlStateManager.rotate(180.0F, 0.0F, 0.0F, 1.0F);
		GlStateManager.scale(1.3333334F, 1.3333334F, 1.3333334F);
		this.eye.render(0.0625F);
		GlStateManager.popMatrix();
		GlStateManager.enableCull();
	}

	public boolean isGlobalRenderer(TileEntityConduit te) {
		return true;
	}
}
