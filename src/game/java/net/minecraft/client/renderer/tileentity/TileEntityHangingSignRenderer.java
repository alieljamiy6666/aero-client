package net.minecraft.client.renderer.tileentity;

import java.util.List;

import net.lax1dude.eaglercraft.opengl.EaglercraftGPU;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.block.BlockHangingSignBase;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiUtilRenderComponents;
import net.minecraft.tileentity.TileEntityHangingSign;
import net.minecraft.util.text.ITextComponent;

/**
 * Aero Client (Minecraft 1.20): draws the text of a hanging sign (the sign
 * itself is a block model). Placement and size follow 1.20's
 * HangingSignRenderer: the board's middle, text scale 0.9, lines 9 pixels apart.
 * Each side of the board shows its own text (front and back, like 1.20).
 */
public class TileEntityHangingSignRenderer extends TileEntitySpecialRenderer<TileEntityHangingSign> {

	public void func_192841_a(TileEntityHangingSign te, double x, double y, double z, float partialTicks,
			int destroyStage, float alpha) {
		if (destroyStage >= 0) {
			return;
		}

		float rotation = 0.0F;

		if (te.hasWorldObj()) {
			IBlockState state = te.getWorld().getBlockState(te.getPos());

			if (state.getBlock() instanceof BlockHangingSignBase) {
				rotation = ((BlockHangingSignBase) state.getBlock()).rotationDegrees(state);
			}
		}

		GlStateManager.pushMatrix();
		GlStateManager.translate((float) x + 0.5F, (float) y + 0.9375F, (float) z + 0.5F);
		GlStateManager.rotate(-rotation, 0.0F, 1.0F, 0.0F);
		GlStateManager.translate(0.0F, -0.3125F, 0.0F);
		this.drawText(te, true);
		GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
		this.drawText(te, false);
		GlStateManager.popMatrix();
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
	}

	private void drawText(TileEntityHangingSign te, boolean front) {
		FontRenderer font = this.getFontRenderer();

		if (font == null) {
			return;
		}

		GlStateManager.pushMatrix();
		GlStateManager.translate(0.0F, -0.32F, 0.073F);
		float f = 0.015625F * 0.9F;
		GlStateManager.scale(f, -f, f);
		EaglercraftGPU.glNormal3f(0.0F, 0.0F, -f);
		GlStateManager.depthMask(false);
		int half = 4 * TileEntityHangingSign.LINE_HEIGHT / 2;

		ITextComponent[] lines = te.getText(!front);

		for (int j = 0; j < lines.length; ++j) {
			ITextComponent line = lines[j];

			if (line == null) {
				continue;
			}

			List<ITextComponent> parts = GuiUtilRenderComponents.splitText(line,
					TileEntityHangingSign.MAX_LINE_WIDTH, font, false, true);
			String s = parts != null && !parts.isEmpty() ? parts.get(0).getFormattedText() : "";

			if (front != te.editingBack && j == te.lineBeingEdited) {
				s = "> " + s + " <";
			}

			font.drawString(s, -font.getStringWidth(s) / 2, j * TileEntityHangingSign.LINE_HEIGHT - half,
					TileEntityHangingSign.darkTextColor(te.getColor(!front)));
		}

		GlStateManager.depthMask(true);
		GlStateManager.popMatrix();
	}
}
