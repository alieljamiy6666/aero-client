package net.minecraft.entity.item;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.inventory.InventoryHelper;
import net.minecraft.item.AeroItems;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): a boat with a chest (ChestBoat), in every wood
 * a boat comes in. One passenger, a little forward, and a 27-slot chest at the
 * back: sneak + use (or use when the seat is taken) opens it, breaking the
 * boat spills it, and it travels with the boat between dimensions.
 */
public class EntityChestBoat extends EntityBoat {
	private final InventoryBasic chest = new InventoryBasic("container.chestBoat", false, 27) {
		public boolean isUsableByPlayer(EntityPlayer player) {
			return !EntityChestBoat.this.isDead && player.getDistanceSqToEntity(EntityChestBoat.this) <= 64.0D;
		}

		/** The chest's title is the boat's name, like 1.20 ("Oak Boat with Chest"). */
		public ITextComponent getDisplayName() {
			return EntityChestBoat.this.getDisplayName();
		}
	};

	/** False while the boat leaves for another dimension (the chest goes with it). */
	private boolean dropChestWhenDead = true;

	public EntityChestBoat(World worldIn) {
		super(worldIn);
	}

	public EntityChestBoat(World worldIn, double x, double y, double z) {
		super(worldIn, x, y, z);
	}

	public InventoryBasic getChest() {
		return this.chest;
	}

	public ITextComponent getDisplayName() {
		return this.hasCustomName() ? super.getDisplayName()
				: new TextComponentTranslation(this.getItemBoat().getUnlocalizedName() + ".name");
	}

	public Item getItemBoat() {
		return AeroItems.chestBoatOf(this.getBoatType());
	}

	protected boolean canFitPassenger(Entity passenger) {
		return this.getPassengers().isEmpty();
	}

	/** The only seat is a little forward (1.20's ChestBoat.getSinglePassengerXOffset: 0.15). */
	public void updatePassenger(Entity passenger) {
		super.updatePassenger(passenger);

		if (this.isPassenger(passenger)) {
			Vec3d v = (new Vec3d(0.15D, 0.0D, 0.0D)).rotateYaw(-this.rotationYaw * 0.017453292F - ((float) Math.PI / 2F));
			passenger.setPosition(passenger.posX + v.xCoord, passenger.posY, passenger.posZ + v.zCoord);
		}
	}

	public boolean processInitialInteract(EntityPlayer player, EnumHand hand) {
		if (player.isSneaking() || !this.canFitPassenger(player)) {
			if (!this.world.isRemote) {
				player.displayGUIChest(this.chest);
			}

			return true;
		}

		return super.processInitialInteract(player, hand);
	}

	public void setDead() {
		if (!this.world.isRemote && this.dropChestWhenDead) {
			InventoryHelper.dropInventoryItems(this.world, this, this.chest);
		}

		super.setDead();
	}

	public Entity changeDimension(int dimensionIn) {
		this.dropChestWhenDead = false; // (the new boat gets the chest from this one's saved data)
		return super.changeDimension(dimensionIn);
	}

	protected void writeEntityToNBT(NBTTagCompound compound) {
		super.writeEntityToNBT(compound);
		NBTTagList items = new NBTTagList();

		for (int i = 0; i < this.chest.getSizeInventory(); ++i) {
			ItemStack stack = this.chest.getStackInSlot(i);

			if (!stack.func_190926_b()) {
				NBTTagCompound tag = new NBTTagCompound();
				tag.setByte("Slot", (byte) i);
				stack.writeToNBT(tag);
				items.appendTag(tag);
			}
		}

		compound.setTag("Items", items);
	}

	protected void readEntityFromNBT(NBTTagCompound compound) {
		super.readEntityFromNBT(compound);
		NBTTagList items = compound.getTagList("Items", 10);

		for (int i = 0; i < items.tagCount(); ++i) {
			NBTTagCompound tag = items.getCompoundTagAt(i);
			int slot = tag.getByte("Slot") & 255;

			if (slot < this.chest.getSizeInventory()) {
				this.chest.setInventorySlotContents(slot, new ItemStack(tag));
			}
		}
	}
}
