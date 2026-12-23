package net.minecraft.entity.ai;

import javax.annotation.Nullable;

import net.minecraft.block.AeroOceanBlocks;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

/**
 * Aero Client (Minecraft 1.20): zombies (and drowned, husks, zombie villagers)
 * go for turtle eggs within 24 blocks (3 up or down) when mobGriefing is on,
 * stomp on them for 3 seconds and break the whole clutch (1.20's
 * ZombieAttackTurtleEggGoal, a RemoveBlockGoal).
 */
public class AeroAIRemoveTurtleEgg extends AeroAIMoveToBlock {
	private int ticksSinceReachedGoal;

	public AeroAIRemoveTurtleEgg(EntityCreature mob, double speed, int verticalRange) {
		super(mob, speed, 24, verticalRange);
	}

	public boolean shouldExecute() {
		if (!this.mob.world.getGameRules().getBoolean("mobGriefing")) {
			return false;
		} else if (this.nextStartTick > 0) {
			--this.nextStartTick;
			return false;
		} else if (this.findNearestBlock()) {
			this.nextStartTick = 7; // (20 ticks: 1.12 checks every 3)
			return true;
		} else {
			this.nextStartTick = this.nextStartTick(this.mob);
			return false;
		}
	}

	public void resetTask() {
		this.mob.fallDistance = 1.0F;
	}

	public void startExecuting() {
		super.startExecuting();
		this.ticksSinceReachedGoal = 0;
	}

	public double acceptedDistance() {
		return 1.14D;
	}

	public void updateTask() {
		super.updateTask();
		World world = this.mob.world;
		BlockPos here = new BlockPos(this.mob);
		BlockPos egg = this.getPosWithBlock(here, world);

		if (this.isReachedTarget() && egg != null) {
			if (this.ticksSinceReachedGoal > 0) {
				this.mob.motionY = 0.3D;

				if (world instanceof WorldServer) {
					((WorldServer) world).spawnParticle(EnumParticleTypes.ITEM_CRACK, (double) egg.getX() + 0.5D,
							(double) egg.getY() + 0.7D, (double) egg.getZ() + 0.5D, 3,
							((double) this.mob.getRNG().nextFloat() - 0.5D) * 0.08D,
							((double) this.mob.getRNG().nextFloat() - 0.5D) * 0.08D,
							((double) this.mob.getRNG().nextFloat() - 0.5D) * 0.08D, 0.15D, Item.getIdFromItem(Items.EGG), 0);
				}
			}

			if (this.ticksSinceReachedGoal % 2 == 0) {
				this.mob.motionY = -0.3D;

				if (this.ticksSinceReachedGoal % 6 == 0) {
					world.playSound((EntityPlayer) null, this.blockPos, AeroSounds.ZOMBIE_DESTROY_EGG, SoundCategory.HOSTILE,
							0.5F, 0.9F + this.mob.getRNG().nextFloat() * 0.2F);
				}
			}

			if (this.ticksSinceReachedGoal > 60) {
				world.setBlockToAir(egg);

				if (world instanceof WorldServer) {
					for (int i = 0; i < 20; ++i) {
						((WorldServer) world).spawnParticle(EnumParticleTypes.EXPLOSION_NORMAL, (double) egg.getX() + 0.5D,
								(double) egg.getY(), (double) egg.getZ() + 0.5D, 1, this.mob.getRNG().nextGaussian() * 0.02D,
								this.mob.getRNG().nextGaussian() * 0.02D, this.mob.getRNG().nextGaussian() * 0.02D, 0.15D);
					}

					world.playSound((EntityPlayer) null, egg, AeroSounds.TURTLE_EGG_BREAK, SoundCategory.BLOCKS, 0.7F,
							0.9F + this.mob.getRNG().nextFloat() * 0.2F);
				}
			}

			++this.ticksSinceReachedGoal;
		}
	}

	@Nullable
	private BlockPos getPosWithBlock(BlockPos pos, World world) {
		if (world.getBlockState(pos).getBlock() == AeroOceanBlocks.TURTLE_EGG) {
			return pos;
		}

		for (BlockPos p : new BlockPos[] { pos.down(), pos.west(), pos.east(), pos.north(), pos.south(), pos.down(2) }) {
			if (world.getBlockState(p).getBlock() == AeroOceanBlocks.TURTLE_EGG) {
				return p;
			}
		}

		return null;
	}

	protected boolean isValidTarget(World world, BlockPos pos) {
		return world.isBlockLoaded(pos) && world.getBlockState(pos).getBlock() == AeroOceanBlocks.TURTLE_EGG
				&& world.isAirBlock(pos.up()) && world.isAirBlock(pos.up(2));
	}
}
