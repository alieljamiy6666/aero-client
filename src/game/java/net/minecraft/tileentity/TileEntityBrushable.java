package net.minecraft.tileentity;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.AeroBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockSuspicious;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.AeroItems;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): what's buried in a block of Suspicious Sand or
 * Gravel, and how far it has been brushed. Same rules as 1.20's
 * BrushableBlockEntity: one stroke at most every 10 ticks, 10 strokes to
 * finish (DUSTED shows 0-3 along the way), and if nobody brushes for 2
 * seconds the dust settles back 2 strokes at a time. The item is picked the
 * first time the block is brushed.
 */
public class TileEntityBrushable extends TileEntity {
	private static final int STROKES = 10;

	private ItemStack item = ItemStack.field_190927_a;
	/** 1.20's archaeology loot table ("archaeology/ocean_ruin_warm"...), or null for the block's usual loot. */
	@Nullable
	private String lootTable;
	private int brushCount;
	private long resetsAt;
	private long coolDownEndsAt;
	@Nullable
	private EnumFacing hitDirection;

	private int completionState() {
		return this.brushCount == 0 ? 0 : this.brushCount < 3 ? 1 : this.brushCount < 6 ? 2 : 3;
	}

	/** One brush stroke at game time {@code now}. Returns true if the block was finished. */
	public boolean brush(long now, @Nullable EntityPlayer player, EnumFacing side) {
		if (this.hitDirection == null) {
			this.hitDirection = side;
		}

		this.resetsAt = now + 40L;

		if (now < this.coolDownEndsAt || this.world == null || this.world.isRemote) {
			return false;
		}

		this.coolDownEndsAt = now + 10L;
		IBlockState state = this.world.getBlockState(this.pos);

		if (!(state.getBlock() instanceof BlockSuspicious)) {
			return false;
		}

		if (this.item.func_190926_b()) {
			this.item = pickLoot(this.lootTable, ((BlockSuspicious) state.getBlock()).isGravel(), this.world.rand);

			if (this.lootTable != null) {
				// Aero Client (Minecraft 1.20): player_generates_container_loot (Respecting the Remnants)
				net.minecraft.advancements.critereon.AeroEventTrigger.fire(player, "loot:" + this.lootTable);
			}
		}

		int before = this.completionState();

		if (++this.brushCount >= STROKES) {
			this.complete(state);
			return true;
		}

		this.world.scheduleUpdate(this.pos, state.getBlock(), 2);
		int after = this.completionState();

		if (before != after) {
			this.world.setBlockState(this.pos, state.withProperty(BlockSuspicious.DUSTED, Integer.valueOf(after)), 3);
		}

		this.markDirty();
		return false;
	}

	private void complete(IBlockState state) {
		EnumFacing side = this.hitDirection == null ? EnumFacing.UP : this.hitDirection;
		double x = this.pos.getX() + 0.5D + side.getFrontOffsetX() * 0.65D;
		double y = this.pos.getY() + 0.5D + side.getFrontOffsetY() * 0.65D;
		double z = this.pos.getZ() + 0.5D + side.getFrontOffsetZ() * 0.65D;
		EntityItem drop = new EntityItem(this.world, x, y, z, this.item.copy());
		drop.motionX = side.getFrontOffsetX() * 0.05D;
		drop.motionY = 0.1D;
		drop.motionZ = side.getFrontOffsetZ() * 0.05D;
		drop.setDefaultPickupDelay();
		this.world.spawnEntityInWorld(drop);
		this.item = ItemStack.field_190927_a;
		// break particles, then the block turns back into plain sand / gravel
		this.world.playEvent(2001, this.pos, Block.getStateId(state));
		this.world.playSound((net.minecraft.entity.player.EntityPlayer) null, this.pos,
				((BlockSuspicious) state.getBlock()).isGravel() ? net.minecraft.init.AeroSounds.BRUSH_GRAVEL_COMPLETE
						: net.minecraft.init.AeroSounds.BRUSH_SAND_COMPLETE,
				net.minecraft.util.SoundCategory.BLOCKS, 1.0F, 1.0F);
		this.world.setBlockState(this.pos, ((BlockSuspicious) state.getBlock()).isGravel()
				? Blocks.GRAVEL.getDefaultState() : Blocks.SAND.getDefaultState(), 3);
	}

	/** Scheduled tick: let the dust settle back if nobody is brushing. */
	public void checkReset(World world, BlockPos pos, IBlockState state) {
		long now = world.getTotalWorldTime();

		if (this.brushCount != 0 && now >= this.resetsAt) {
			int before = this.completionState();
			this.brushCount = Math.max(0, this.brushCount - 2);
			int after = this.completionState();

			if (before != after) {
				world.setBlockState(pos, state.withProperty(BlockSuspicious.DUSTED, Integer.valueOf(after)), 3);
			}

			this.resetsAt = now + 4L;
			this.markDirty();
		}

		if (this.brushCount == 0) {
			this.hitDirection = null;
			this.resetsAt = 0L;
			this.coolDownEndsAt = 0L;
		} else {
			world.scheduleUpdate(pos, state.getBlock(), 2);
		}
	}

	/**
	 * Loot close to 1.20's desert / ocean archaeology tables. The sniffer egg
	 * comes from 1.20's warm ocean ruins (1.12 has no ocean ruins, so ocean
	 * floor gravel has it); torchflower seeds and pitcher pods come only from
	 * sniffers now, like 1.20.
	 */
	public static ItemStack pickLoot(boolean gravel, EaglercraftRandom rand) {
		return pickLoot(null, gravel, rand);
	}

	/**
	 * Loot from 1.20's archaeology tables: the ocean ruins' (warm: suspicious
	 * sand, cold: suspicious gravel) when {@code table} names one, otherwise the
	 * desert's (sand) or the trail ruins' (gravel: 1.12 has no trail ruins, so
	 * river beds hold their finds).
	 */
	public static ItemStack pickLoot(@Nullable String lootTable, boolean gravel, EaglercraftRandom rand) {
		Object[][] ocean = null;

		if ("archaeology/ocean_ruin_warm".equals(lootTable)) {
			ocean = new Object[][] { { "angler", 1 }, { "shelter", 1 }, { "snort", 1 },
					{ Item.getItemFromBlock(AeroBlocks.SNIFFER_EGG), 1 }, { Items.IRON_AXE, 1 }, { Items.EMERALD, 2 },
					{ Items.WHEAT, 2 }, { Items.WOODEN_HOE, 2 }, { Items.COAL, 2 }, { Items.GOLD_NUGGET, 2 } };
		} else if ("archaeology/ocean_ruin_cold".equals(lootTable)) {
			ocean = new Object[][] { { "blade", 1 }, { "explorer", 1 }, { "mourner", 1 }, { "plenty", 1 },
					{ Items.IRON_AXE, 1 }, { Items.EMERALD, 2 }, { Items.WHEAT, 2 }, { Items.WOODEN_HOE, 2 },
					{ Items.COAL, 2 }, { Items.GOLD_NUGGET, 2 } };
		}

		Object[][] table0 = ocean != null ? ocean : gravel
				? new Object[][] { { "burn", 2 }, { "danger", 2 }, { "friend", 2 }, { "heart", 2 },
						{ "heartbreak", 2 }, { "howl", 2 }, { "sheaf", 2 },
						{ Items.EMERALD, 2 }, { Items.WHEAT, 2 }, { Items.COAL, 2 }, { Items.GOLD_NUGGET, 2 },
						// 1.20's trail ruins templates (1.12 has no trail ruins)
						{ Item.getByNameOrId("wayfinder_armor_trim_smithing_template"), 1 },
						{ Item.getByNameOrId("raiser_armor_trim_smithing_template"), 1 },
						{ Item.getByNameOrId("shaper_armor_trim_smithing_template"), 1 },
						{ Item.getByNameOrId("host_armor_trim_smithing_template"), 1 },
						// (1.20's trail_ruins_rare also has the Relic disc, weight 1)
						{ Item.getByNameOrId("music_disc_relic"), 1 } }
				: new Object[][] { { "archer", 3 }, { "miner", 3 }, { "prize", 3 }, { "skull", 3 }, { "arms_up", 2 },
						{ "brewer", 2 }, { Items.DIAMOND, 1 }, { Items.EMERALD, 2 }, { Items.GUNPOWDER, 2 },
						{ Item.getItemFromBlock(Blocks.TNT), 1 }, { Items.BRICK, 2 }, { Items.STICK, 2 } };
		Object[][] table = table0;
		int total = 0;

		for (Object[] e : table) {
			total += (Integer) e[1];
		}

		int r = rand.nextInt(total);

		for (Object[] e : table) {
			r -= (Integer) e[1];

			if (r < 0) {
				return e[0] instanceof String ? new ItemStack(AeroItems.sherd((String) e[0]))
						: new ItemStack((Item) e[0]);
			}
		}

		return new ItemStack(Items.STICK);
	}

	public void readFromNBT(NBTTagCompound compound) {
		super.readFromNBT(compound);
		this.item = compound.hasKey("item", 10) ? new ItemStack(compound.getCompoundTag("item"))
				: ItemStack.field_190927_a;
		this.brushCount = compound.getInteger("brush_count");
		this.lootTable = compound.hasKey("LootTable", 8) ? compound.getString("LootTable").replace("minecraft:", "") : null;
		this.hitDirection = compound.hasKey("hit_direction", 99)
				? EnumFacing.getFront(compound.getInteger("hit_direction")) : null;
	}

	public NBTTagCompound writeToNBT(NBTTagCompound compound) {
		super.writeToNBT(compound);
		if (!this.item.func_190926_b()) {
			compound.setTag("item", this.item.writeToNBT(new NBTTagCompound()));
		}
		compound.setInteger("brush_count", this.brushCount);
		if (this.lootTable != null) {
			compound.setString("LootTable", "minecraft:" + this.lootTable);
		}
		if (this.hitDirection != null) {
			compound.setInteger("hit_direction", this.hitDirection.getIndex());
		}
		return compound;
	}

	/** Used by world generation to bury something specific. */
	public void setItem(ItemStack stack) {
		this.item = stack;
	}

	/** Whether {@code state} is suspicious sand/gravel (shorthand for world gen). */
	public static boolean isSuspicious(IBlockState state) {
		return state.getBlock() == AeroBlocks.SUSPICIOUS_SAND || state.getBlock() == AeroBlocks.SUSPICIOUS_GRAVEL;
	}
}
