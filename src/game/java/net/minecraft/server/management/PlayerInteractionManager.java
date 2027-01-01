package net.minecraft.server.management;

import net.minecraft.block.Block;
import net.minecraft.block.BlockChest;
import net.minecraft.block.BlockCommandBlock;
import net.minecraft.block.BlockStructure;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.network.play.server.SPacketBlockChange;
import net.minecraft.network.play.server.SPacketPlayerListItem;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameType;
import net.minecraft.world.ILockableContainer;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

public class PlayerInteractionManager {
	/** The world object that this object is connected to. */
	public World theWorld;

	/** The EntityPlayerMP object that this object is connected to. */
	public EntityPlayerMP thisPlayerMP;
	private GameType gameType = GameType.NOT_SET;

	/** True if the player is destroying a block */
	private boolean isDestroyingBlock;
	private int initialDamage;
	private BlockPos destroyPos = BlockPos.ORIGIN;
	private int curblockDamage;

	/**
	 * Set to true when the "finished destroying block" packet is received but the
	 * block wasn't fully damaged yet. The block will not be destroyed while this is
	 * false.
	 */
	private boolean receivedFinishDiggingPacket;
	private BlockPos delayedDestroyPos = BlockPos.ORIGIN;
	private int initialBlockDamage;
	private int durabilityRemainingOnBlock = -1;

	public PlayerInteractionManager(World worldIn) {
		this.theWorld = worldIn;
	}

	public void setGameType(GameType type) {
		this.gameType = type;
		type.configurePlayerCapabilities(this.thisPlayerMP.capabilities);
		this.thisPlayerMP.sendPlayerAbilities();
		this.thisPlayerMP.mcServer.getPlayerList().sendPacketToAllPlayers(new SPacketPlayerListItem(
				SPacketPlayerListItem.Action.UPDATE_GAME_MODE, new EntityPlayerMP[] { this.thisPlayerMP }));
	}

	public GameType getGameType() {
		return this.gameType;
	}

	public boolean survivalOrAdventure() {
		return this.gameType.isSurvivalOrAdventure();
	}

	/**
	 * Get if we are in creative game mode.
	 */
	public boolean isCreative() {
		return this.gameType.isCreative();
	}

	/**
	 * if the gameType is currently NOT_SET then change it to par1
	 */
	public void initializeGameType(GameType type) {
		if (this.gameType == GameType.NOT_SET) {
			this.gameType = type;
		}

		this.setGameType(this.gameType);
	}

	public void updateBlockRemoving() {
		++this.curblockDamage;

		if (this.receivedFinishDiggingPacket) {
			int i = this.curblockDamage - this.initialBlockDamage;
			IBlockState iblockstate = this.theWorld.getBlockState(this.delayedDestroyPos);

			if (iblockstate.getMaterial() == Material.AIR) {
				this.receivedFinishDiggingPacket = false;
			} else {
				float f = iblockstate.getPlayerRelativeBlockHardness(this.thisPlayerMP, this.thisPlayerMP.world,
						this.delayedDestroyPos) * (float) (i + 1);
				int j = (int) (f * 10.0F);

				if (j != this.durabilityRemainingOnBlock) {
					this.theWorld.sendBlockBreakProgress(this.thisPlayerMP.getEntityId(), this.delayedDestroyPos, j);
					this.durabilityRemainingOnBlock = j;
				}

				if (f >= 1.0F) {
					this.receivedFinishDiggingPacket = false;
					this.tryHarvestBlock(this.delayedDestroyPos);
				}
			}
		} else if (this.isDestroyingBlock) {
			IBlockState iblockstate1 = this.theWorld.getBlockState(this.destroyPos);

			if (iblockstate1.getMaterial() == Material.AIR) {
				this.theWorld.sendBlockBreakProgress(this.thisPlayerMP.getEntityId(), this.destroyPos, -1);
				this.durabilityRemainingOnBlock = -1;
				this.isDestroyingBlock = false;
			} else {
				int k = this.curblockDamage - this.initialDamage;
				float f1 = iblockstate1.getPlayerRelativeBlockHardness(this.thisPlayerMP, this.thisPlayerMP.world,
						this.delayedDestroyPos) * (float) (k + 1);
				int l = (int) (f1 * 10.0F);

				if (l != this.durabilityRemainingOnBlock) {
					this.theWorld.sendBlockBreakProgress(this.thisPlayerMP.getEntityId(), this.destroyPos, l);
					this.durabilityRemainingOnBlock = l;
				}
			}
		}
	}

	/**
	 * If not creative, it calls sendBlockBreakProgress until the block is broken
	 * first. tryHarvestBlock can also be the result of this call.
	 */
	public void onBlockClicked(BlockPos pos, EnumFacing side) {
		// Aero Client (Minecraft 1.20 batch 17): attacking with the debug stick picks a property, and breaks nothing
		if (net.minecraft.item.ItemDebugStick.is(this.thisPlayerMP.getHeldItemMainhand())) {
			net.minecraft.item.ItemDebugStick.handle(this.thisPlayerMP, this.theWorld.getBlockState(pos), this.theWorld, pos, false,
					this.thisPlayerMP.getHeldItemMainhand());
			this.thisPlayerMP.connection.sendPacket(new net.minecraft.network.play.server.SPacketBlockChange(this.theWorld, pos));
			return;
		}

		if (this.isCreative()) {
			if (!this.theWorld.extinguishFire((EntityPlayer) null, pos, side)) {
				this.tryHarvestBlock(pos);
			}
		} else {
			IBlockState iblockstate = this.theWorld.getBlockState(pos);
			Block block = iblockstate.getBlock();

			if (this.gameType.isAdventure()) {
				if (this.gameType == GameType.SPECTATOR) {
					return;
				}

				if (!this.thisPlayerMP.isAllowEdit()) {
					ItemStack itemstack = this.thisPlayerMP.getHeldItemMainhand();

					if (itemstack.func_190926_b()) {
						return;
					}

					if (!itemstack.canDestroy(block)) {
						return;
					}
				}
			}

			this.theWorld.extinguishFire((EntityPlayer) null, pos, side);
			this.initialDamage = this.curblockDamage;
			float f = 1.0F;

			if (iblockstate.getMaterial() != Material.AIR) {
				block.onBlockClicked(this.theWorld, pos, this.thisPlayerMP);
				f = iblockstate.getPlayerRelativeBlockHardness(this.thisPlayerMP, this.thisPlayerMP.world, pos);
			}

			if (iblockstate.getMaterial() != Material.AIR && f >= 1.0F) {
				this.tryHarvestBlock(pos);
			} else {
				this.isDestroyingBlock = true;
				this.destroyPos = pos;
				int i = (int) (f * 10.0F);
				this.theWorld.sendBlockBreakProgress(this.thisPlayerMP.getEntityId(), pos, i);
				this.durabilityRemainingOnBlock = i;
			}
		}
	}

	public void blockRemoving(BlockPos pos) {
		if (pos.equals(this.destroyPos)) {
			int i = this.curblockDamage - this.initialDamage;
			IBlockState iblockstate = this.theWorld.getBlockState(pos);

			if (iblockstate.getMaterial() != Material.AIR) {
				float f = iblockstate.getPlayerRelativeBlockHardness(this.thisPlayerMP, this.thisPlayerMP.world, pos)
						* (float) (i + 1);

				if (f >= 0.7F) {
					this.isDestroyingBlock = false;
					this.theWorld.sendBlockBreakProgress(this.thisPlayerMP.getEntityId(), pos, -1);
					this.tryHarvestBlock(pos);
				} else if (!this.receivedFinishDiggingPacket) {
					this.isDestroyingBlock = false;
					this.receivedFinishDiggingPacket = true;
					this.delayedDestroyPos = pos;
					this.initialBlockDamage = this.initialDamage;
				}
			}
		}
	}

	/**
	 * Stops the block breaking process
	 */
	public void cancelDestroyingBlock() {
		this.isDestroyingBlock = false;
		this.theWorld.sendBlockBreakProgress(this.thisPlayerMP.getEntityId(), this.destroyPos, -1);
	}

	/**
	 * Removes a block and triggers the appropriate events
	 */
	private boolean removeBlock(BlockPos pos) {
		IBlockState iblockstate = this.theWorld.getBlockState(pos);
		iblockstate.getBlock().onBlockHarvested(this.theWorld, pos, iblockstate, this.thisPlayerMP);
		boolean flag = this.theWorld.setBlockToAir(pos);

		if (flag) {
			iblockstate.getBlock().onBlockDestroyedByPlayer(this.theWorld, pos, iblockstate);
		}

		return flag;
	}

	/**
	 * Attempts to harvest a block
	 */
	public boolean tryHarvestBlock(BlockPos pos) {
		if (net.minecraft.item.ItemDebugStick.is(this.thisPlayerMP.getHeldItemMainhand())) {
			return false;
		} else if (this.gameType.isCreative() && !this.thisPlayerMP.getHeldItemMainhand().func_190926_b()
				&& (this.thisPlayerMP.getHeldItemMainhand().getItem() instanceof ItemSword
						|| this.thisPlayerMP.getHeldItemMainhand().getItem() instanceof net.minecraft.item.ItemTrident)) {
			return false;
		} else {
			IBlockState iblockstate = this.theWorld.getBlockState(pos);
			TileEntity tileentity = this.theWorld.getTileEntity(pos);
			Block block = iblockstate.getBlock();

			if ((block instanceof BlockCommandBlock || block instanceof BlockStructure)
					&& !this.thisPlayerMP.canUseCommandBlock()) {
				this.theWorld.notifyBlockUpdate(pos, iblockstate, iblockstate, 3);
				return false;
			} else {
				if (this.gameType.isAdventure()) {
					if (this.gameType == GameType.SPECTATOR) {
						return false;
					}

					if (!this.thisPlayerMP.isAllowEdit()) {
						ItemStack itemstack = this.thisPlayerMP.getHeldItemMainhand();

						if (itemstack.func_190926_b()) {
							return false;
						}

						if (!itemstack.canDestroy(block)) {
							return false;
						}
					}
				}

				this.theWorld.playEvent(this.thisPlayerMP, 2001, pos, Block.getStateId(iblockstate));
				boolean flag1 = this.removeBlock(pos);

				if (flag1) {
					// Aero Client (1.20): breaking a block is a vibration
					net.minecraft.world.AeroVibrations.emit(this.theWorld, pos, net.minecraft.world.AeroVibrations.BLOCK_DESTROY,
							this.thisPlayerMP, iblockstate);
				}

				// Aero Client (1.20): piglins guard their gold
				if (flag1 && (block == net.minecraft.init.Blocks.GOLD_BLOCK || block == net.minecraft.init.Blocks.GOLD_ORE
						|| block == net.minecraft.block.AeroBlocks.GILDED_BLACKSTONE)) {
					net.minecraft.entity.monster.EntityPiglin.angerNearby(this.thisPlayerMP);
				}

				if (this.isCreative()) {
					this.thisPlayerMP.connection.sendPacket(new SPacketBlockChange(this.theWorld, pos));
				} else {
					ItemStack itemstack1 = this.thisPlayerMP.getHeldItemMainhand();
					ItemStack itemstack2 = itemstack1.func_190926_b() ? ItemStack.field_190927_a : itemstack1.copy();
					boolean flag = this.thisPlayerMP.canHarvestBlock(iblockstate);

					if (!itemstack1.func_190926_b()) {
						itemstack1.onBlockDestroyed(this.theWorld, iblockstate, pos, this.thisPlayerMP);
					}

					if (flag1 && flag) {
						// Aero Client (Minecraft 1.20 batch 18): a data pack's loot table for the block drops in place
						// of its own drops (stats, hunger and experience as usual)
						java.util.List<ItemStack> pack = this.theWorld instanceof net.minecraft.world.WorldServer
								? net.minecraft.world.storage.loot.AeroLoot.blockDrops((net.minecraft.world.WorldServer) this.theWorld,
										this.thisPlayerMP, pos, iblockstate, tileentity, itemstack2)
								: null;
						net.minecraft.world.storage.loot.AeroLoot.suppressDrops = pack != null;

						try {
							iblockstate.getBlock().harvestBlock(this.theWorld, this.thisPlayerMP, pos, iblockstate,
									tileentity, itemstack2);
						} finally {
							net.minecraft.world.storage.loot.AeroLoot.suppressDrops = false;
						}

						if (pack != null) {
							for (ItemStack st : pack) {
								Block.spawnAsEntity(this.theWorld, pos, st);
							}
						}
					}
				}

				return flag1;
			}
		}
	}

	public EnumActionResult processRightClick(EntityPlayer player, World worldIn, ItemStack stack, EnumHand hand) {
		if (this.gameType == GameType.SPECTATOR) {
			return EnumActionResult.PASS;
		} else if (player.getCooldownTracker().hasCooldown(stack.getItem())) {
			return EnumActionResult.PASS;
		} else {
			int i = stack.func_190916_E();
			int j = stack.getMetadata();
			ActionResult<ItemStack> actionresult = stack.useItemRightClick(worldIn, player, hand);
			ItemStack itemstack = actionresult.getResult();

			if (itemstack == stack && itemstack.func_190916_E() == i && itemstack.getMaxItemUseDuration() <= 0
					&& itemstack.getMetadata() == j) {
				return actionresult.getType();
			} else if (actionresult.getType() == EnumActionResult.FAIL && itemstack.getMaxItemUseDuration() > 0
					&& !player.isHandActive()) {
				return actionresult.getType();
			} else {
				player.setHeldItem(hand, itemstack);

				if (this.isCreative()) {
					itemstack.func_190920_e(i);

					if (itemstack.isItemStackDamageable()) {
						itemstack.setItemDamage(j);
					}
				}

				if (itemstack.func_190926_b()) {
					player.setHeldItem(hand, ItemStack.field_190927_a);
				}

				if (!player.isHandActive()) {
					((EntityPlayerMP) player).sendContainerToPlayer(player.inventoryContainer);
				}

				return actionresult.getType();
			}
		}
	}

	public EnumActionResult processRightClickBlock(EntityPlayer player, World worldIn, ItemStack stack, EnumHand hand,
			BlockPos pos, EnumFacing facing, float hitX, float hitY, float hitZ) {
		// Aero Client (1.20): placing a block, opening a door, flipping a lever... are vibrations
		BlockPos side = pos.offset(facing);
		IBlockState before = net.minecraft.world.AeroVibrations.actual(worldIn, pos),
				beforeSide = net.minecraft.world.AeroVibrations.actual(worldIn, side);
		EnumActionResult r = this.aeroRightClickBlock(player, worldIn, stack, hand, pos, facing, hitX, hitY, hitZ);

		if (r == EnumActionResult.SUCCESS && this.gameType != GameType.SPECTATOR) {
			net.minecraft.world.AeroVibrations.afterUse(worldIn, player, pos, before, side, beforeSide);
		}

		return r;
	}

	private EnumActionResult aeroRightClickBlock(EntityPlayer player, World worldIn, ItemStack stack, EnumHand hand,
			BlockPos pos, EnumFacing facing, float hitX, float hitY, float hitZ) {
		if (this.gameType == GameType.SPECTATOR) {
			TileEntity tileentity = worldIn.getTileEntity(pos);

			if (tileentity instanceof ILockableContainer) {
				Block block1 = worldIn.getBlockState(pos).getBlock();
				ILockableContainer ilockablecontainer = (ILockableContainer) tileentity;

				if (ilockablecontainer instanceof TileEntityChest && block1 instanceof BlockChest) {
					ilockablecontainer = ((BlockChest) block1).getLockableContainer(worldIn, pos);
				}

				if (ilockablecontainer != null) {
					player.displayGUIChest(ilockablecontainer);
					return EnumActionResult.SUCCESS;
				}
			} else if (tileentity instanceof IInventory) {
				player.displayGUIChest((IInventory) tileentity);
				return EnumActionResult.SUCCESS;
			}

			return EnumActionResult.PASS;
		} else {
			if (!player.isSneaking()
					|| player.getHeldItemMainhand().func_190926_b() && player.getHeldItemOffhand().func_190926_b()) {
				IBlockState iblockstate = worldIn.getBlockState(pos);

				if (iblockstate.getBlock().onBlockActivated(worldIn, pos, iblockstate, player, hand, facing, hitX, hitY,
						hitZ)) {
					return EnumActionResult.SUCCESS;
				}
			}

			if (stack.func_190926_b()) {
				return EnumActionResult.PASS;
			} else if (player.getCooldownTracker().hasCooldown(stack.getItem())) {
				return EnumActionResult.PASS;
			} else {
				if (stack.getItem() instanceof ItemBlock && !player.canUseCommandBlock()) {
					Block block = ((ItemBlock) stack.getItem()).getBlock();

					if (block instanceof BlockCommandBlock || block instanceof BlockStructure) {
						return EnumActionResult.FAIL;
					}
				}

				if (this.isCreative()) {
					int j = stack.getMetadata();
					int i = stack.func_190916_E();
					EnumActionResult enumactionresult = stack.onItemUse(player, worldIn, pos, hand, facing, hitX, hitY,
							hitZ);
					stack.setItemDamage(j);
					stack.func_190920_e(i);
					return enumactionresult;
				} else {
					return stack.onItemUse(player, worldIn, pos, hand, facing, hitX, hitY, hitZ);
				}
			}
		}
	}

	/**
	 * Sets the world instance.
	 */
	public void setWorld(WorldServer serverWorld) {
		this.theWorld = serverWorld;
	}
}
