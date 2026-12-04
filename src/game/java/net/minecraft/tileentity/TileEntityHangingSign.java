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
 * player stands on; placing it edits the front. Drawn by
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
	}

	public NBTTagCompound getUpdateTag() {
		NBTTagCompound tag = super.getUpdateTag();

		if (this.editingBack) {
			tag.setBoolean("AeroEditingBack", true);
		}

		return tag;
	}
}
