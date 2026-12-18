package net.minecraft.tileentity;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.block.BlockBeehive;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.passive.EntityBee;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ITickable;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;

/**
 * Aero Client (Minecraft 1.20): what's inside a bee nest or beehive (1.20's
 * BeehiveBlockEntity): up to 3 bees and the honey level (0-5). A bee that
 * comes home with nectar stays 2 minutes, one without 30 seconds; nobody
 * comes out at night or in the rain. Each bee that delivered nectar adds a
 * honey level. Fire right next to it drives every bee out.
 */
public class TileEntityBeehive extends TileEntityAero implements ITickable {
	public static final int MAX_OCCUPANTS = 3;
	public static final int MAX_HONEY = 5;
	private static final int MIN_TICKS_WITH_NECTAR = 2400;
	private static final int MIN_TICKS_WITHOUT_NECTAR = 600;

	private final List<BeeData> stored = new ArrayList<BeeData>();
	private int honeyLevel;
	@Nullable
	private BlockPos savedFlowerPos;
	/** Set when a player breaks it with silk touch: the bees go into the dropped item. */
	public boolean keepBeesForDrop;

	public enum ReleaseStatus {
		HONEY_DELIVERED, BEE_RELEASED, EMERGENCY
	}

	static final class BeeData {
		final NBTTagCompound entityData;
		int ticksInHive;
		final int minOccupationTicks;

		BeeData(NBTTagCompound entityData, int ticksInHive, int minOccupationTicks) {
			this.entityData = entityData;
			this.ticksInHive = ticksInHive;
			this.minOccupationTicks = minOccupationTicks;
		}
	}

	public int getHoneyLevel() {
		return this.honeyLevel;
	}

	/**
	 * Sets the honey level. The block itself only stores "full or not" (its
	 * metadata has room for the facing and one more bit); the exact level
	 * lives here and is shown through the block's actual state.
	 */
	public void setHoneyLevel(int level) {
		this.honeyLevel = Math.max(0, Math.min(MAX_HONEY, level));

		if (this.world != null) {
			IBlockState state = this.world.getBlockState(this.pos);

			if (state.getBlock() instanceof BlockBeehive) {
				int stored = this.honeyLevel >= MAX_HONEY ? MAX_HONEY : 0;

				if (((Integer) state.getValue(BlockBeehive.HONEY_LEVEL)).intValue() != stored) {
					this.world.setBlockState(this.pos,
							state.withProperty(BlockBeehive.HONEY_LEVEL, Integer.valueOf(stored)), 3);
				}

				this.world.updateComparatorOutputLevel(this.pos, state.getBlock());
			}

			this.sync();
		}
	}

	public boolean isEmpty() {
		return this.stored.isEmpty();
	}

	public boolean isFull() {
		return this.stored.size() >= MAX_OCCUPANTS;
	}

	public int getOccupantCount() {
		return this.stored.size();
	}

	/** Fire in the 3x3x3 around the hive (1.20's isFireNearby). */
	public boolean isFireNearby() {
		if (this.world == null) {
			return false;
		}

		for (int dx = -1; dx <= 1; ++dx) {
			for (int dy = -1; dy <= 1; ++dy) {
				for (int dz = -1; dz <= 1; ++dz) {
					if (this.world.getBlockState(this.pos.add(dx, dy, dz)).getBlock() == Blocks.FIRE) {
						return true;
					}
				}
			}
		}

		return false;
	}

	/** A bee goes in (1.20's addOccupant). */
	public void addOccupant(EntityBee bee, boolean hasNectar) {
		if (this.stored.size() >= MAX_OCCUPANTS) {
			return;
		}

		bee.dismountRidingEntity();
		bee.removePassengers();
		NBTTagCompound tag = new NBTTagCompound();

		if (!bee.writeToNBTAtomically(tag)) {
			return;
		}

		this.storeBee(tag, 0, hasNectar);

		if (this.world != null) {
			if (bee.savedFlowerPos != null && (this.savedFlowerPos == null || this.world.rand.nextBoolean())) {
				this.savedFlowerPos = bee.savedFlowerPos;
			}

			this.world.playSound((EntityPlayer) null, this.pos, AeroSounds.BEEHIVE_ENTER, SoundCategory.BLOCKS, 1.0F,
					1.0F);
		}

		bee.setDead();
		this.markDirty();
	}

	/** Stores a bee from its saved data (also used by world generation). */
	public void storeBee(NBTTagCompound entityData, int ticksInHive, boolean hasNectar) {
		entityData.removeTag("Passengers");
		entityData.removeTag("Leash");
		entityData.removeTag("UUIDMost");
		entityData.removeTag("UUIDLeast");
		this.stored.add(new BeeData(entityData, ticksInHive,
				hasNectar ? MIN_TICKS_WITH_NECTAR : MIN_TICKS_WITHOUT_NECTAR));
	}

	/** Lets every bee out; with a player, the ones close to the player go after them (1.20's emptyAllLivingFromHive). */
	public void emptyAllLivingFromHive(@Nullable EntityPlayer player, IBlockState state, ReleaseStatus status) {
		List<EntityBee> released = new ArrayList<EntityBee>();
		Iterator<BeeData> it = this.stored.iterator();

		while (it.hasNext()) {
			BeeData data = it.next();

			if (this.releaseOccupant(state, data, released, status)) {
				it.remove();
			}
		}

		this.markDirty();

		if (player != null && !player.capabilities.isCreativeMode && !player.isSpectator()) {
			for (EntityBee bee : released) {
				if (player.getDistanceSqToEntity(bee) <= 16.0D) {
					if (!BlockBeehive.isSedated(this.world, this.pos)) {
						bee.startAngerAt(player);
					} else {
						bee.setStayOutOfHiveCountdown(400);
					}
				}
			}
		}
	}

	private boolean releaseOccupant(IBlockState state, BeeData data, @Nullable List<EntityBee> released,
			ReleaseStatus status) {
		if (this.world == null || this.world.isRemote) {
			return false;
		}

		if ((!this.world.isDaytime() || this.world.isRaining()) && status != ReleaseStatus.EMERGENCY) {
			return false;
		}

		EnumFacing facing = state.getBlock() instanceof BlockBeehive ? (EnumFacing) state.getValue(BlockBeehive.FACING)
				: EnumFacing.SOUTH;
		BlockPos front = this.pos.offset(facing);
		boolean blocked = this.world.getBlockState(front).getCollisionBoundingBox(this.world, front) != null;

		if (blocked && status != ReleaseStatus.EMERGENCY) {
			return false;
		}

		NBTTagCompound tag = data.entityData.copy();
		Entity entity = EntityList.createEntityFromNBT(tag, this.world);

		if (entity == null) {
			return true; // broken data: drop it
		}

		if (entity instanceof EntityBee) {
			EntityBee bee = (EntityBee) entity;

			if (this.savedFlowerPos != null && bee.savedFlowerPos == null && this.world.rand.nextFloat() < 0.9F) {
				bee.savedFlowerPos = this.savedFlowerPos;
			}

			if (status == ReleaseStatus.HONEY_DELIVERED) {
				bee.dropOffNectar();

				if (state.getBlock() instanceof BlockBeehive && this.honeyLevel < MAX_HONEY) {
					int add = this.world.rand.nextInt(100) == 0 ? 2 : 1;
					this.setHoneyLevel(Math.min(MAX_HONEY, this.honeyLevel + add));
				}
			}

			int age = bee.getGrowingAge();

			if (age < 0) {
				bee.setGrowingAge(Math.min(0, age + data.ticksInHive));
			} else if (age > 0) {
				bee.setGrowingAge(Math.max(0, age - data.ticksInHive));
			}

			bee.setHivePos(this.pos);
			bee.setStayOutOfHiveCountdown(400);

			if (released != null) {
				released.add(bee);
			}
		}

		double out = blocked ? 0.0D : 0.55D + entity.width / 2.0F;
		double x = this.pos.getX() + 0.5D + out * facing.getFrontOffsetX();
		double y = this.pos.getY() + 0.5D - entity.height / 2.0F;
		double z = this.pos.getZ() + 0.5D + out * facing.getFrontOffsetZ();
		entity.setLocationAndAngles(x, y, z, facing.getHorizontalAngle(), 0.0F);
		this.world.playSound((EntityPlayer) null, this.pos, AeroSounds.BEEHIVE_EXIT, SoundCategory.BLOCKS, 1.0F, 1.0F);
		return this.world.spawnEntityInWorld(entity);
	}

	public void update() {
		if (this.world == null || this.world.isRemote) {
			return;
		}

		IBlockState state = this.world.getBlockState(this.pos);

		if (!(state.getBlock() instanceof BlockBeehive)) {
			return;
		}

		if (this.honeyLevel < MAX_HONEY && ((Integer) state.getValue(BlockBeehive.HONEY_LEVEL)).intValue() >= MAX_HONEY) {
			this.honeyLevel = MAX_HONEY; // placed full with /setblock
		}

		if (!this.stored.isEmpty() && this.world.getTotalWorldTime() % 20L == 0L && this.isFireNearby()) {
			this.emptyAllLivingFromHive((EntityPlayer) null, state, ReleaseStatus.EMERGENCY);
			return;
		}

		boolean changed = false;
		Iterator<BeeData> it = this.stored.iterator();

		while (it.hasNext()) {
			BeeData data = it.next();

			if (data.ticksInHive > data.minOccupationTicks) {
				ReleaseStatus status = data.entityData.getBoolean("HasNectar") ? ReleaseStatus.HONEY_DELIVERED
						: ReleaseStatus.BEE_RELEASED;

				if (this.releaseOccupant(state, data, null, status)) {
					changed = true;
					it.remove();
				}
			}

			++data.ticksInHive;
		}

		if (changed) {
			this.markDirty();
		}

		if (!this.stored.isEmpty() && this.world.rand.nextDouble() < 0.005D) {
			this.world.playSound((EntityPlayer) null, this.pos.getX() + 0.5D, this.pos.getY() + 0.5D,
					this.pos.getZ() + 0.5D, AeroSounds.BEEHIVE_WORK, SoundCategory.BLOCKS, 1.0F, 1.0F);
		}
	}

	// ---------------------------------------------------------------- saving

	public void readFromNBT(NBTTagCompound compound) {
		super.readFromNBT(compound);
		this.stored.clear();
		NBTTagList list = compound.getTagList("Bees", 10);

		for (int i = 0; i < list.tagCount(); ++i) {
			NBTTagCompound t = list.getCompoundTagAt(i);
			this.stored.add(new BeeData(t.getCompoundTag("EntityData"), t.getInteger("TicksInHive"),
					t.getInteger("MinOccupationTicks")));
		}

		this.honeyLevel = Math.max(0, Math.min(MAX_HONEY, compound.getInteger("HoneyLevel")));
		this.savedFlowerPos = compound.hasKey("FlowerPos") ? NBTUtil.getPosFromTag(compound.getCompoundTag("FlowerPos"))
				: null;
	}

	public NBTTagCompound writeToNBT(NBTTagCompound compound) {
		super.writeToNBT(compound);
		compound.setTag("Bees", this.writeBees());
		compound.setInteger("HoneyLevel", this.honeyLevel);

		if (this.savedFlowerPos != null) {
			compound.setTag("FlowerPos", NBTUtil.createPosTag(this.savedFlowerPos));
		}

		return compound;
	}

	/** The bees as a list tag (also what a silk-touched hive item carries). */
	public NBTTagList writeBees() {
		NBTTagList list = new NBTTagList();

		for (BeeData data : this.stored) {
			NBTTagCompound t = new NBTTagCompound();
			t.setTag("EntityData", data.entityData.copy());
			t.setInteger("TicksInHive", data.ticksInHive);
			t.setInteger("MinOccupationTicks", data.minOccupationTicks);
			list.appendTag(t);
		}

		return list;
	}

	/** The client only needs the honey level, not the bees. */
	public NBTTagCompound getUpdateTag() {
		NBTTagCompound tag = super.writeToNBT(new NBTTagCompound());
		tag.setInteger("HoneyLevel", this.honeyLevel);
		return tag;
	}

}
