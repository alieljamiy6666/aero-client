package net.minecraft.client.renderer.tileentity;

import net.lax1dude.eaglercraft.opengl.EaglercraftGPU;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.block.Block;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.model.ModelSign;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntitySign;
import net.minecraft.util.ResourceLocation;

public class TileEntitySignRenderer extends TileEntitySpecialRenderer<TileEntitySign> {
	private static final ResourceLocation SIGN_TEXTURE = new ResourceLocation("textures/entity/sign.png");

	/** The ModelSign instance for use in this renderer */
	private final ModelSign model = new ModelSign();

	/**
	 * Aero Client: set while the sign editing screen draws its sign. The 1.20
	 * wood signs are block models in the world; on that screen this renderer
	 * draws their board with the wood's 1.20 sign texture, like 1.20 does.
	 */
	public static boolean drawBlockModel;
	private static final java.util.Map<Block, ResourceLocation> WOOD_TEXTURES = new java.util.HashMap<Block, ResourceLocation>();

	private static ResourceLocation woodTexture(Block block) {
		ResourceLocation r = WOOD_TEXTURES.get(block);

		if (r == null) {
			r = new ResourceLocation("textures/entity/signs/" + net.minecraft.block.AeroWoodSigns.woodOf(block) + ".png");
			WOOD_TEXTURES.put(block, r);
		}

		return r;
	}

	public void func_192841_a(TileEntitySign p_192841_1_, double p_192841_2_, double p_192841_4_, double p_192841_6_,
			float p_192841_8_, int p_192841_9_, float p_192841_10_) {
		Block block = p_192841_1_.getBlockType();
		// Aero Client (Minecraft 1.20): signs of the other woods are block models (it draws their cracks too)
		boolean modelSign = net.minecraft.block.AeroWoodSigns.isModelSign(block);

		if (modelSign && p_192841_9_ >= 0) {
			return;
		}

		boolean drawBoard = !modelSign || drawBlockModel;

		GlStateManager.pushMatrix();
		float f = 0.6666667F;

		if (block instanceof net.minecraft.block.BlockStandingSign) {
			GlStateManager.translate((float) p_192841_2_ + 0.5F, (float) p_192841_4_ + 0.5F,
					(float) p_192841_6_ + 0.5F);
			float f1 = (float) (p_192841_1_.getBlockMetadata() * 360) / 16.0F;
			GlStateManager.rotate(-f1, 0.0F, 1.0F, 0.0F);
			this.model.signStick.showModel = true;
		} else {
			int k = p_192841_1_.getBlockMetadata();
			float f2 = 0.0F;

			if (k == 2) {
				f2 = 180.0F;
			}

			if (k == 4) {
				f2 = 90.0F;
			}

			if (k == 5) {
				f2 = -90.0F;
			}

			GlStateManager.translate((float) p_192841_2_ + 0.5F, (float) p_192841_4_ + 0.5F,
					(float) p_192841_6_ + 0.5F);
			GlStateManager.rotate(-f2, 0.0F, 1.0F, 0.0F);
			GlStateManager.translate(0.0F, -0.3125F, -0.4375F);
			this.model.signStick.showModel = false;
		}

		if (p_192841_9_ >= 0) {
			this.bindTexture(DESTROY_STAGES[p_192841_9_]);
			GlStateManager.matrixMode(5890);
			GlStateManager.pushMatrix();
			GlStateManager.scale(4.0F, 2.0F, 1.0F);
			GlStateManager.translate(0.0625F, 0.0625F, 0.0625F);
			GlStateManager.matrixMode(5888);
		} else if (drawBoard) {
			this.bindTexture(modelSign ? woodTexture(block) : SIGN_TEXTURE);
		}

		GlStateManager.enableRescaleNormal();

		if (drawBoard) {
			GlStateManager.pushMatrix();
			GlStateManager.scale(0.6666667F, -0.6666667F, -0.6666667F);
			this.model.renderSign();
			GlStateManager.popMatrix();
		}

		FontRenderer fontrenderer = this.getFontRenderer();

		if (p_192841_9_ < 0) {
			// Aero Client (1.20): both sides of the board have text, each with its own dye and glow
			for (int side = 0; side < 2; ++side) {
				GlStateManager.pushMatrix();

				if (side == 1) {
					GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
				}

				GlStateManager.translate(0.0F, 0.33333334F, 0.046666667F);
				GlStateManager.scale(0.010416667F, -0.010416667F, 0.010416667F);
				EaglercraftGPU.glNormal3f(0.0F, 0.0F, -0.010416667F);
				GlStateManager.depthMask(false);
				AeroSignText.draw(fontrenderer, p_192841_1_, side == 1, 10, 90);
				GlStateManager.depthMask(true);
				GlStateManager.popMatrix();
			}
		}

		GlStateManager.depthMask(true);
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		GlStateManager.popMatrix();

		if (p_192841_9_ >= 0) {
			GlStateManager.matrixMode(5890);
			GlStateManager.popMatrix();
			GlStateManager.matrixMode(5888);
		}
	}
}
