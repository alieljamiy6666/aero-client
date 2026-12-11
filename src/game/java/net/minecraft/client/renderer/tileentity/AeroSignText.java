package net.minecraft.client.renderer.tileentity;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiUtilRenderComponents;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.entity.Entity;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.tileentity.TileEntitySign;
import net.minecraft.util.text.ITextComponent;

/**
 * Aero Client (Minecraft 1.20): draws one side of a sign's text the way 1.20's
 * SignRenderer does. Plain text is the dye's color at 40%; glowing text (glow
 * ink sac) is full bright, in the full dye color, with an outline in the dark
 * color (black glowing text gets a cream outline). The outline only shows
 * within 16 blocks, like 1.20. Used by the regular and hanging sign renderers.
 */
public final class AeroSignText {
	/** Set while the edit screen draws its preview: the text is shown at its full color. */
	public static boolean guiPreview;

	private AeroSignText() {
	}

	/** 1.20's SignRenderer.getDarkColor, with black staying black. */
	public static int plainColor(EnumDyeColor color) {
		return TileEntitySign.darkTextColor(color);
	}

	/**
	 * Draws {@code back}'s lines centred on the origin (text space: x right, y
	 * down). {@code lineHeight} and {@code maxWidth} are 10/90 for a regular
	 * sign and 9/60 for a hanging sign.
	 */
	public static void draw(FontRenderer font, TileEntitySign te, boolean back, int lineHeight, int maxWidth) {
		if (font == null) {
			return;
		}

		ITextComponent[] lines = te.getText(back);
		EnumDyeColor dye = te.getColor(back);
		boolean glowing = te.isGlowing(back) && !guiPreview;
		int color, outline = 0;
		boolean drawOutline = false;

		if (guiPreview) {
			color = TileEntitySign.textColor(dye);
		} else if (glowing) {
			color = TileEntitySign.textColor(dye);
			outline = dye == EnumDyeColor.BLACK ? 0xF0EBCC : TileEntitySign.darkTextColor(dye);
			drawOutline = outlineVisible(te);
		} else {
			color = plainColor(dye);
		}

		if (glowing) {
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
		}

		int half = lines.length * lineHeight / 2;
		boolean editing = te.editingBack == back;

		for (int j = 0; j < lines.length; ++j) {
			ITextComponent line = lines[j];

			if (line == null) {
				continue;
			}

			List<ITextComponent> parts = GuiUtilRenderComponents.splitText(line, maxWidth, font, false, true);
			String s = parts != null && !parts.isEmpty() ? parts.get(0).getFormattedText() : "";

			if (editing && j == te.lineBeingEdited) {
				s = "> " + s + " <";
			}

			int x = -font.getStringWidth(s) / 2;
			int y = j * lineHeight - half;

			if (drawOutline && !s.isEmpty()) {
				// 1.20's Font.drawInBatch8xOutline: the text in the outline color, one pixel off in each direction
				String bare = net.minecraft.util.text.TextFormatting.getTextWithoutFormattingCodes(s);

				for (int dx = -1; dx <= 1; ++dx) {
					for (int dy = -1; dy <= 1; ++dy) {
						if (dx != 0 || dy != 0) {
							font.drawString(bare, x + dx, y + dy, outline);
						}
					}
				}
			}

			font.drawString(s, x, y, color);
		}

		if (glowing && te.hasWorldObj()) {
			int light = te.getWorld().getCombinedLight(te.getPos(), 0);
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, (float) (light % 65536),
					(float) (light / 65536));
		}
	}

	/** 1.20's SignRenderer.isOutlineVisible: within 16 blocks of the camera. */
	private static boolean outlineVisible(TileEntitySign te) {
		Entity view = Minecraft.getMinecraft().getRenderViewEntity();

		if (view == null || !te.hasWorldObj()) {
			return true;
		}

		return te.getDistanceSq(view.posX, view.posY, view.posZ) < 256.0D;
	}
}
