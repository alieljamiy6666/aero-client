package net.minecraft.entity.display;

import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20 batch 16): 1.19.4's item display (item, and
 * item_display: none, thirdperson_lefthand, thirdperson_righthand,
 * firstperson_lefthand, firstperson_righthand, head, gui, ground, fixed).
 */
public class EntityItemDisplay extends EntityDisplay {
	public static final String[] MODES = { "none", "thirdperson_lefthand", "thirdperson_righthand", "firstperson_lefthand", "firstperson_righthand",
			"head", "gui", "ground", "fixed" };
	public ItemStack item = ItemStack.field_190927_a;
	public int mode;

	public EntityItemDisplay(World worldIn) {
		super(worldIn);
	}

	/** The item's model view for the mode (1.12's names for them). */
	public ItemCameraTransforms.TransformType transformType() {
		switch (this.mode) {
		case 1:
			return ItemCameraTransforms.TransformType.THIRD_PERSON_LEFT_HAND;
		case 2:
			return ItemCameraTransforms.TransformType.THIRD_PERSON_RIGHT_HAND;
		case 3:
			return ItemCameraTransforms.TransformType.FIRST_PERSON_LEFT_HAND;
		case 4:
			return ItemCameraTransforms.TransformType.FIRST_PERSON_RIGHT_HAND;
		case 5:
			return ItemCameraTransforms.TransformType.HEAD;
		case 6:
			return ItemCameraTransforms.TransformType.GUI;
		case 7:
			return ItemCameraTransforms.TransformType.GROUND;
		case 8:
			return ItemCameraTransforms.TransformType.FIXED;
		default:
			return ItemCameraTransforms.TransformType.NONE;
		}
	}

	protected void readDisplay(NBTTagCompound tag) {
		if (tag.hasKey("item", 10)) {
			this.item = new ItemStack(tag.getCompoundTag("item"));
		}

		if (tag.hasKey("item_display", 8)) {
			String m = tag.getString("item_display");

			for (int i = 0; i < MODES.length; ++i) {
				if (MODES[i].equals(m)) {
					this.mode = i;
				}
			}
		}
	}

	protected void writeDisplay(NBTTagCompound tag) {
		if (!this.item.func_190926_b()) {
			tag.setTag("item", this.item.writeToNBT(new NBTTagCompound()));
		}

		tag.setString("item_display", MODES[this.mode]);
	}

	protected void writeClientState(NBTTagCompound s) {
		s.setTag("item", this.item.writeToNBT(new NBTTagCompound()));
		s.setByte("mode", (byte) this.mode);
	}

	protected void readClientState(NBTTagCompound s) {
		this.item = new ItemStack(s.getCompoundTag("item"));
		this.mode = s.getByte("mode");
	}
}
