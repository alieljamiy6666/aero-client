package net.minecraft.tileentity;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;

/**
 * Aero Client (Minecraft 1.20): a hanging sign's text. Like 1.20, the two
 * sides of the board have their own text: {@link #signText} is the front and
 * {@link #backText} the back. Right-clicking the sign edits the side the
 * player stands on; placing it edits the front. Each side's text can be
 * dyed, and honeycomb waxes the sign so it can't be edited any more. Drawn by
 * {@link net.minecraft.client.renderer.tileentity.TileEntityHangingSignRenderer}.
 */
public class TileEntityHangingSign extends TileEntitySign {
	/** 1.20's HangingSignBlockEntity: lines are 9 pixels apart and at most 60 pixels wide. */
	public static final int LINE_HEIGHT = 9;
	public static final int MAX_LINE_WIDTH = 60;

	public final ITextComponent[] backText = new ITextComponent[] { new TextComponentString(""),
			new TextComponentString(""), new TextComponentString(""), new TextComponentString("") };

	/**
	 * Which side the open edit screen changes. Set by the server just before it
	 * opens the editor and sent to the client with the sign (never saved).
	 */
	public boolean editingBack;

	/** 1.20: the text color of each side (a dye), and whether the sign is waxed. */
	public net.minecraft.item.EnumDyeColor frontColor = net.minecraft.item.EnumDyeColor.BLACK;
	public net.minecraft.item.EnumDyeColor backColor = net.minecraft.item.EnumDyeColor.BLACK;
	public boolean waxed;

	public net.minecraft.item.EnumDyeColor getColor(boolean back) {
		return back ? this.backColor : this.frontColor;
	}

	public void setColor(boolean back, net.minecraft.item.EnumDyeColor color) {
		if (back) {
			this.backColor = color;
		} else {
			this.frontColor = color;
		}
	}

	/** True if that side has any text (1.20 only dyes a side with text on it). */
	public boolean hasText(boolean back) {
		for (ITextComponent line : this.getText(back)) {
			if (line != null && !line.getUnformattedText().isEmpty()) {
				return true;
			}
		}

		return false;
	}

	/** 1.20's DyeColor text colors. */
	private static final int[] TEXT_COLORS = { 16777215, 16738335, 16711935, 10141901, 16776960, 12582656, 16738740,
			8421504, 13882323, 65535, 10494192, 255, 10506797, 65280, 16711680, 0 };

	/** 1.20's DyeColor.getTextColor (the edit screen shows the text at full color). */
	public static int textColor(net.minecraft.item.EnumDyeColor color) {
		return TEXT_COLORS[color.getMetadata()];
	}

	/** 1.20's SignRenderer.getDarkColor: a sign's text is drawn at 40% of its dye's color. */
	public static int darkTextColor(net.minecraft.item.EnumDyeColor color) {
		int c = TEXT_COLORS[color.getMetadata()];
		int r = (int) (((c >> 16) & 255) * 0.4D), g = (int) (((c >> 8) & 255) * 0.4D), b = (int) ((c & 255) * 0.4D);
		return r << 16 | g << 8 | b;
	}

	/** The lines of one side. */
	public ITextComponent[] getText(boolean back) {
		return back ? this.backText : this.signText;
	}

	/**
	 * 1.20's SignBlock.isFacingFrontText: true if the player is on the front
	 * side of a board turned {@code rotationDegrees} (0 = text faces south).
	 */
	public static boolean isFacingFront(EntityPlayer player, float rotationDegrees, double cx, double cz) {
		float rad = rotationDegrees * 0.017453292F;
		double nx = (double) (-MathHelper.sin(rad));
		double nz = (double) MathHelper.cos(rad);
		return (player.posX - cx) * nx + (player.posZ - cz) * nz >= 0.0D;
	}

	public NBTTagCompound writeToNBT(NBTTagCompound compound) {
		super.writeToNBT(compound);

		for (int i = 0; i < 4; ++i) {
			compound.setString("BackText" + (i + 1), ITextComponent.Serializer.componentToJson(this.backText[i]));
		}

		compound.setString("FrontColor", this.frontColor.getName());
		compound.setString("BackColor", this.backColor.getName());
		compound.setBoolean("IsWaxed", this.waxed);
		return compound;
	}

	public void readFromNBT(NBTTagCompound compound) {
		super.readFromNBT(compound);

		for (int i = 0; i < 4; ++i) {
			String json = compound.getString("BackText" + (i + 1));
			ITextComponent line = null;

			if (!json.isEmpty()) {
				try {
					line = ITextComponent.Serializer.jsonToComponent(json);
				} catch (RuntimeException e) {
					line = new TextComponentString(json);
				}
			}

			this.backText[i] = line == null ? new TextComponentString("") : line;
		}

		this.editingBack = compound.getBoolean("AeroEditingBack");
		this.frontColor = colorNamed(compound.getString("FrontColor"));
		this.backColor = colorNamed(compound.getString("BackColor"));
		this.waxed = compound.getBoolean("IsWaxed");
	}

	private static net.minecraft.item.EnumDyeColor colorNamed(String name) {
		for (net.minecraft.item.EnumDyeColor c : net.minecraft.item.EnumDyeColor.values()) {
			if (c.getName().equals(name)) {
				return c;
			}
		}

		return net.minecraft.item.EnumDyeColor.BLACK;
	}

	public NBTTagCompound getUpdateTag() {
		NBTTagCompound tag = super.getUpdateTag();

		if (this.editingBack) {
			tag.setBoolean("AeroEditingBack", true);
		}

		return tag;
	}
}
