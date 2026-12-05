package net.minecraft.tileentity;

import net.minecraft.block.AeroBlocks;
import net.minecraft.init.Items;
import net.minecraft.item.AeroItems;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20): what each side of a Decorated Pot is made of.
 * Saved like 1.20 does it: a "sherds" list of four item names in the order
 * back, left, right, front (a plain side is "minecraft:brick").
 */
public class TileEntityDecoratedPot extends TileEntityAero {
	public static final int BACK = 0, LEFT = 1, RIGHT = 2, FRONT = 3;

	/**
	 * null = a plain brick side. (Items.BRICK is NOT used here directly: this class
	 * is created while items are still being registered, before Items is ready.)
	 */
	private final Item[] sides = new Item[4];

	public Item getSide(int side) {
		return this.sides[side] == null ? Items.BRICK : this.sides[side];
	}

	public void setSides(Item back, Item left, Item right, Item front) {
		this.sides[BACK] = valid(back);
		this.sides[LEFT] = valid(left);
		this.sides[RIGHT] = valid(right);
		this.sides[FRONT] = valid(front);
	}

	/** Only pottery sherds are kept; a brick (or anything else) is a plain side (null). */
	private static Item valid(Item item) {
		String name = item == null ? null : AeroItems.sherdName(item);
		return name != null && !"brick".equals(name) ? item : null;
	}

	public boolean isPlain() {
		for (Item side : this.sides) {
			if (side != null) {
				return false;
			}
		}

		return true;
	}

	public void readSides(NBTTagCompound compound) {
		for (int i = 0; i < 4; ++i) {
			this.sides[i] = null;
		}

		if (compound != null && compound.hasKey("sherds", 9)) {
			NBTTagList list = compound.getTagList("sherds", 8);

			for (int i = 0; i < 4 && i < list.tagCount(); ++i) {
				this.sides[i] = valid(Item.getByNameOrId(list.getStringTagAt(i)));
			}
		}
	}

	public NBTTagCompound writeSides(NBTTagCompound compound) {
		NBTTagList list = new NBTTagList();

		for (int i = 0; i < 4; ++i) {
			ResourceLocation name = Item.REGISTRY.getNameForObject(this.getSide(i));
			list.appendTag(new NBTTagString(name == null ? "minecraft:brick" : name.toString()));
		}

		compound.setTag("sherds", list);
		return compound;
	}

	public void readFromNBT(NBTTagCompound compound) {
		super.readFromNBT(compound);
		this.readSides(compound);
	}

	public NBTTagCompound writeToNBT(NBTTagCompound compound) {
		super.writeToNBT(compound);
		return this.writeSides(compound);
	}

	/** Reads the sides from a pot item (for drawing it in the inventory). */
	public void readFromItem(ItemStack stack) {
		this.readSides(stack.getSubCompound("BlockEntityTag"));
	}

	/** The pot as an item, keeping its sherds (a plain pot has no extra data, like 1.20). */
	public ItemStack toItem() {
		return makeItem(this.getSide(BACK), this.getSide(LEFT), this.getSide(RIGHT), this.getSide(FRONT));
	}

	public static ItemStack makeItem(Item back, Item left, Item right, Item front) {
		ItemStack stack = new ItemStack(AeroBlocks.DECORATED_POT);
		TileEntityDecoratedPot pot = new TileEntityDecoratedPot();
		pot.setSides(back, left, right, front);

		if (!pot.isPlain()) {
			stack.setTagInfo("BlockEntityTag", pot.writeSides(new NBTTagCompound()));
		}

		return stack;
	}
}
