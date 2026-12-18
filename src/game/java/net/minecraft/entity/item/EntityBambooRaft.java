package net.minecraft.entity.item;

import net.minecraft.block.AeroBlocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.inventory.InventoryHelper;
import net.minecraft.item.AeroItems;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the bamboo raft and the bamboo chest raft. A
 * boat with 1.20's raft shape: passengers sit higher (0.25 instead of -0.1),
 * it breaks into bamboo planks, and it drops its own item. The chest raft
 * carries one passenger and a 27-slot chest (sneak + use, or use when the seat
 * is taken, to open it); breaking it spills the chest.
 */
public class EntityBambooRaft extends EntityBoat {
	private static final DataParameter<Boolean> CHEST = EntityDataManager.<Boolean>createKey(38,
			DataSerializers.BOOLEAN);

	private final InventoryBasic chest = new InventoryBasic("item.bambooChestRaft.name", false, 27) {
		public boolean isUsableByPlayer(EntityPlayer player) {
			return !EntityBambooRaft.this.isDead && player.getDistanceSqToEntity(EntityBambooRaft.this) <= 64.0D;
		}
	};

	/** False while the raft leaves for another dimension (the chest goes with it). */
	private boolean dropChestWhenDead = true;

	public EntityBambooRaft(World worldIn) {
		super(worldIn);
	}

	public EntityBambooRaft(World worldIn, double x, double y, double z, boolean withChest) {
		super(worldIn, x, y, z);
		this.dataManager.set(CHEST, Boolean.valueOf(withChest));
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(CHEST, Boolean.valueOf(false));
	}

	public boolean hasChest() {
		return ((Boolean) this.dataManager.get(CHEST)).booleanValue();
	}

	public InventoryBasic getChest() {
		return this.chest;
	}

	public ITextComponent getDisplayName() {
		return new TextComponentTranslation(this.hasChest() ? "item.bambooChestRaft.name" : "item.bambooRaft.name");
	}

	public Item getItemBoat() {
		return this.hasChest() ? AeroItems.BAMBOO_CHEST_RAFT : AeroItems.BAMBOO_RAFT;
	}

	protected ItemStack crashPlanks() {
		return new ItemStack(AeroBlocks.BAMBOO.planks);
	}

	/** 1.20's Boat.getPassengersRidingOffset for bamboo. */
	public double getMountedYOffset() {
		return 0.25D;
	}

	protected boolean canFitPassenger(Entity passenger) {
		return this.getPassengers().size() < (this.hasChest() ? 1 : 2);
	}

	/** A chest raft's only seat is a little forward (1.20's ChestBoat.getSinglePassengerXOffset). */
	public void updatePassenger(Entity passenger) {
		super.updatePassenger(passenger);

		if (this.hasChest() && this.isPassenger(passenger)) {
			Vec3d v = (new Vec3d(0.15D, 0.0D, 0.0D)).rotateYaw(-this.rotationYaw * 0.017453292F - ((float) Math.PI / 2F));
			passenger.setPosition(passenger.posX + v.xCoord, passenger.posY, passenger.posZ + v.zCoord);
		}
	}

	public boolean processInitialInteract(EntityPlayer player, EnumHand hand) {
		if (this.hasChest() && (player.isSneaking() || !this.canFitPassenger(player))) {
			if (!this.world.isRemote) {
				player.displayGUIChest(this.chest);
			}

			return true;
		}

		return super.processInitialInteract(player, hand);
	}

	public void setDead() {
		if (!this.world.isRemote && this.dropChestWhenDead && this.hasChest()) {
			InventoryHelper.dropInventoryItems(this.world, this, this.chest);
		}

		super.setDead();
	}

	public Entity changeDimension(int dimensionIn) {
		this.dropChestWhenDead = false;
		return super.changeDimension(dimensionIn);
	}

	protected void writeEntityToNBT(NBTTagCompound compound) {
		super.writeEntityToNBT(compound);
		compound.setBoolean("AeroChest", this.hasChest());

		if (this.hasChest()) {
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
	}

	protected void readEntityFromNBT(NBTTagCompound compound) {
		super.readEntityFromNBT(compound);
		this.dataManager.set(CHEST, Boolean.valueOf(compound.getBoolean("AeroChest")));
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
