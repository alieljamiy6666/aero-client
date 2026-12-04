package net.minecraft.tileentity;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.AeroBlocks;
import net.minecraft.block.BlockSuspicious;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.item.EntityItem;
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
 * Gravel, and how far it has been brushed. The item is picked the first time
 * the block is brushed; brushing 4 steps (DUSTED 0..3, then done) pops it out
 * and turns the block back into plain sand or gravel.
 */
public class TileEntityBrushable extends TileEntity {
	/** Brush "strokes" per DUSTED step (a stroke happens every 4 ticks while you hold right-click). */
	private static final int STROKES_PER_STEP = 3;

	/** Ticks without brushing before the dust starts settling back. */
	public static final int DECAY_TICKS = 40;

	private ItemStack item = ItemStack.field_190927_a;
	private int strokes;
	private long lastBrush;

	/** One brush stroke from {@code side}. Returns true if the block was finished. */
	public boolean brush(World world, BlockPos pos, EnumFacing side) {
		IBlockState state = world.getBlockState(pos);

		if (!(state.getBlock() instanceof BlockSuspicious)) {
			return false;
		}

		if (this.item.func_190926_b()) {
			this.item = pickLoot(((BlockSuspicious) state.getBlock()).isGravel(), world.rand);
		}

		++this.strokes;
		int step = this.strokes / STROKES_PER_STEP;
		this.lastBrush = world.getTotalWorldTime();
		this.markDirty();

		if (step > 3) {
			double x = pos.getX() + 0.5D + side.getFrontOffsetX() * 0.65D;
			double y = pos.getY() + 0.5D + side.getFrontOffsetY() * 0.65D;
			double z = pos.getZ() + 0.5D + side.getFrontOffsetZ() * 0.65D;
			EntityItem drop = new EntityItem(world, x, y, z, this.item.copy());
			drop.motionX = side.getFrontOffsetX() * 0.1D;
			drop.motionY = 0.1D;
			drop.motionZ = side.getFrontOffsetZ() * 0.1D;
			drop.setDefaultPickupDelay();
			world.spawnEntityInWorld(drop);
			world.setBlockState(pos, ((BlockSuspicious) state.getBlock()).isGravel() ? Blocks.GRAVEL.getDefaultState()
					: Blocks.SAND.getDefaultState(), 3);
			return true;
		}

		if (((Integer) state.getValue(BlockSuspicious.DUSTED)).intValue() != step) {
			world.setBlockState(pos, state.withProperty(BlockSuspicious.DUSTED, Integer.valueOf(step)), 3);
		}

		world.scheduleUpdate(pos, state.getBlock(), DECAY_TICKS);
		return false;
	}

	/**
	 * Scheduled tick: if nobody has brushed for a while, the block goes back one
	 * DUSTED step (like 1.20). Returns true while it still has dust to lose.
	 */
	public boolean decay(World world, BlockPos pos, IBlockState state) {
		if (world.getTotalWorldTime() - this.lastBrush < DECAY_TICKS || this.strokes <= 0) {
			return this.strokes > 0;
		}

		int step = Math.max(0, this.strokes / STROKES_PER_STEP - 1);
		this.strokes = step * STROKES_PER_STEP;
		this.lastBrush = world.getTotalWorldTime();
		this.markDirty();
		world.setBlockState(pos, state.withProperty(BlockSuspicious.DUSTED, Integer.valueOf(step)), 3);
		return this.strokes > 0;
	}

	/** Loot close to 1.20's desert / ocean archaeology tables (plus the sniffer's seeds). */
	public static ItemStack pickLoot(boolean gravel, EaglercraftRandom rand) {
		Object[][] table = gravel
				? new Object[][] { { "angler", 2 }, { "shelter", 2 }, { "snort", 2 }, { "blade", 2 },
						{ "explorer", 2 }, { "mourner", 2 }, { "plenty", 2 }, { "burn", 1 }, { "danger", 1 },
						{ "friend", 1 }, { "heart", 1 }, { "heartbreak", 1 }, { "howl", 1 }, { "sheaf", 1 },
						{ Items.EMERALD, 2 }, { Items.WHEAT, 2 }, { Items.COAL, 2 }, { Items.GOLD_NUGGET, 2 },
						{ Items.IRON_AXE, 1 }, { Items.TORCHFLOWER_SEEDS, 2 }, { Items.PITCHER_POD, 2 } }
				: new Object[][] { { "archer", 3 }, { "miner", 3 }, { "prize", 3 }, { "skull", 3 }, { "arms_up", 2 },
						{ "brewer", 2 }, { Items.DIAMOND, 1 }, { Items.EMERALD, 2 }, { Items.GUNPOWDER, 2 },
						{ Item.getItemFromBlock(Blocks.TNT), 1 }, { Items.BRICK, 2 }, { Items.STICK, 2 },
						{ Items.TORCHFLOWER_SEEDS, 2 }, { Items.PITCHER_POD, 2 } };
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
		this.strokes = compound.getInteger("strokes");
		this.lastBrush = compound.getLong("last_brush");
	}

	public NBTTagCompound writeToNBT(NBTTagCompound compound) {
		super.writeToNBT(compound);
		if (!this.item.func_190926_b()) {
			compound.setTag("item", this.item.writeToNBT(new NBTTagCompound()));
		}
		compound.setInteger("strokes", this.strokes);
		compound.setLong("last_brush", this.lastBrush);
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
