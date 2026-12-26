package net.minecraft.client.renderer.tileentity;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.tileentity.TileEntityBell;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20): the bell's body (1.20's BellModel), swinging
 * for a while after it rings, in the direction it was hit.
 */
public class TileEntityBellRenderer extends TileEntitySpecialRenderer<TileEntityBell> {
	private static final ResourceLocation TEXTURE = new ResourceLocation("textures/entity/bell/bell_body.png");
	private final ModelBase model = new ModelBase() {
	};
	private final ModelRenderer body;

	public TileEntityBellRenderer() {
		this.model.textureWidth = 32;
		this.model.textureHeight = 32;
		this.body = new ModelRenderer(this.model, 0, 0);
		this.body.addBox(-3.0F, -6.0F, -3.0F, 6, 7, 6);
		this.body.setRotationPoint(8.0F, 12.0F, 8.0F);
		ModelRenderer base = new ModelRenderer(this.model, 0, 13);
		base.addBox(4.0F, 4.0F, 4.0F, 8, 2, 8);
		base.setRotationPoint(-8.0F, -12.0F, -8.0F);
		this.body.addChild(base);
	}

	public void func_192841_a(TileEntityBell te, double x, double y, double z, float partialTicks, int destroyStage,
			float alpha) {
		float g = te.ticks + partialTicks;
		float h = 0.0F, k = 0.0F;

		if (te.shaking) {
			float l = net.minecraft.util.math.MathHelper.sin(g / (float) Math.PI) / (4.0F + g / 3.0F);

			if (te.clickDirection == EnumFacing.NORTH) {
				h = -l;
			} else if (te.clickDirection == EnumFacing.SOUTH) {
				h = l;
			} else if (te.clickDirection == EnumFacing.EAST) {
				k = -l;
			} else if (te.clickDirection == EnumFacing.WEST) {
				k = l;
			}
		}

		this.body.rotateAngleX = h;
		this.body.rotateAngleZ = k;

		if (destroyStage >= 0) {
			this.bindTexture(DESTROY_STAGES[destroyStage]);
			GlStateManager.matrixMode(5890);
			GlStateManager.pushMatrix();
			GlStateManager.scale(4.0F, 4.0F, 1.0F);
			GlStateManager.translate(0.0625F, 0.0625F, 0.0625F);
			GlStateManager.matrixMode(5888);
		} else {
			this.bindTexture(TEXTURE);
		}

		GlStateManager.pushMatrix();
		GlStateManager.enableRescaleNormal();
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		GlStateManager.translate((float) x, (float) y, (float) z);
		this.body.render(0.0625F);
		GlStateManager.popMatrix();

		if (destroyStage >= 0) {
			GlStateManager.matrixMode(5890);
			GlStateManager.popMatrix();
			GlStateManager.matrixMode(5888);
		}
	}
}
