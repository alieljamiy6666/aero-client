package net.minecraft.block;

import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.datafix.DataFixer;
import net.minecraft.util.datafix.FixTypes;
import net.minecraft.util.datafix.walkers.ItemStackData;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public class BlockJukebox extends BlockContainer {
	public static final PropertyBool HAS_RECORD = PropertyBool.create("has_record");

	public static void registerFixesJukebox(DataFixer fixer) {
		fixer.registerWalker(FixTypes.BLOCK_ENTITY,
				new ItemStackData(BlockJukebox.TileEntityJukebox.class, new String[] { "RecordItem" }));
	}

	protected BlockJukebox() {
		super(Material.WOOD, MapColor.DIRT);
		this.setDefaultState(this.blockState.getBaseState().withProperty(HAS_RECORD, Boolean.valueOf(false)));
		this.setCreativeTab(CreativeTabs.DECORATIONS);
	}

	public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state, EntityPlayer playerIn,
			EnumHand hand, EnumFacing heldItem, float side, float hitX, float hitY) {
		if (((Boolean) state.getValue(HAS_RECORD)).booleanValue()) {
			this.dropRecord(worldIn, pos, state);
			state = state.withProperty(HAS_RECORD, Boolean.valueOf(false));
			worldIn.setBlockState(pos, state, 2);
			return true;
		} else {
			return false;
		}
	}

	public void insertRecord(World worldIn, BlockPos pos, IBlockState state, ItemStack recordStack) {
		TileEntity tileentity = worldIn.getTileEntity(pos);

		if (tileentity instanceof BlockJukebox.TileEntityJukebox) {
			ItemStack one = recordStack.copy();
			one.func_190920_e(1);
			((BlockJukebox.TileEntityJukebox) tileentity).setRecord(one);
			worldIn.setBlockState(pos, state.withProperty(HAS_RECORD, Boolean.valueOf(true)), 2);
			net.minecraft.entity.passive.EntityAllay.hearJukebox(worldIn, pos, true); // (1.20: allays dance)
			((BlockJukebox.TileEntityJukebox) tileentity).aeroStartPlaying();
		}
	}

	// ---- Aero Client (Minecraft 1.20 batch 17): 1.19.4's jukebox gives a redstone signal of 15 while it plays

	public boolean canProvidePower(IBlockState state) {
		return true;
	}

	public int getWeakPower(IBlockState blockState, net.minecraft.world.IBlockAccess blockAccess, BlockPos pos, EnumFacing side) {
		TileEntity te = blockAccess.getTileEntity(pos);
		return te instanceof BlockJukebox.TileEntityJukebox && ((BlockJukebox.TileEntityJukebox) te).aeroPlaying ? 15 : 0;
	}

	/** How long a disc plays, in ticks (1.20's lengths). */
	public static int aeroLengthTicks(Item disc) {
		int seconds;

		if (disc == Items.RECORD_13) {
			seconds = 178;
		} else if (disc == Items.RECORD_CAT) {
			seconds = 185;
		} else if (disc == Items.RECORD_BLOCKS) {
			seconds = 345;
		} else if (disc == Items.RECORD_CHIRP) {
			seconds = 185;
		} else if (disc == Items.RECORD_FAR) {
			seconds = 174;
		} else if (disc == Items.RECORD_MALL) {
			seconds = 197;
		} else if (disc == Items.RECORD_MELLOHI) {
			seconds = 96;
		} else if (disc == Items.RECORD_STAL) {
			seconds = 150;
		} else if (disc == Items.RECORD_STRAD) {
			seconds = 188;
		} else if (disc == Items.RECORD_WARD) {
			seconds = 251;
		} else if (disc == Items.RECORD_11) {
			seconds = 71;
		} else if (disc == Items.RECORD_WAIT) {
			seconds = 238;
		} else if (disc == net.minecraft.item.AeroItems.MUSIC_DISC_PIGSTEP) {
			seconds = 149;
		} else if (disc == net.minecraft.item.AeroItems.MUSIC_DISC_OTHERSIDE) {
			seconds = 195;
		} else if (disc == net.minecraft.item.AeroItems.MUSIC_DISC_5) {
			seconds = 178;
		} else if (disc == net.minecraft.item.AeroItems.MUSIC_DISC_RELIC) {
			seconds = 218;
		} else {
			seconds = 180;
		}

		return seconds * 20;
	}

	private void dropRecord(World worldIn, BlockPos pos, IBlockState state) {
		if (!worldIn.isRemote) {
			TileEntity tileentity = worldIn.getTileEntity(pos);

			if (tileentity instanceof BlockJukebox.TileEntityJukebox) {
				BlockJukebox.TileEntityJukebox blockjukebox$tileentityjukebox = (BlockJukebox.TileEntityJukebox) tileentity;
				ItemStack itemstack = blockjukebox$tileentityjukebox.getRecord();

				if (!itemstack.func_190926_b()) {
					worldIn.playEvent(1010, pos, 0);
					worldIn.playRecord(pos, (SoundEvent) null);
					blockjukebox$tileentityjukebox.setRecord(ItemStack.field_190927_a);
					blockjukebox$tileentityjukebox.aeroStopPlaying();
					net.minecraft.entity.passive.EntityAllay.hearJukebox(worldIn, pos, false);
					float f = 0.7F;
					double d0 = (double) (worldIn.rand.nextFloat() * 0.7F) + 0.15000000596046448D;
					double d1 = (double) (worldIn.rand.nextFloat() * 0.7F) + 0.06000000238418579D + 0.6D;
					double d2 = (double) (worldIn.rand.nextFloat() * 0.7F) + 0.15000000596046448D;
					ItemStack itemstack1 = itemstack.copy();
					EntityItem entityitem = new EntityItem(worldIn, (double) pos.getX() + d0, (double) pos.getY() + d1,
							(double) pos.getZ() + d2, itemstack1);
					entityitem.setDefaultPickupDelay();
					worldIn.spawnEntityInWorld(entityitem);
				}
			}
		}
	}

	/**
	 * Called serverside after this block is replaced with another in Chunk, but
	 * before the Tile Entity is updated
	 */
	public void breakBlock(World worldIn, BlockPos pos, IBlockState state) {
		this.dropRecord(worldIn, pos, state);
		super.breakBlock(worldIn, pos, state);
	}

	/**
	 * Spawns this Block's drops into the World as EntityItems.
	 */
	public void dropBlockAsItemWithChance(World worldIn, BlockPos pos, IBlockState state, float chance, int fortune) {
		if (!worldIn.isRemote) {
			super.dropBlockAsItemWithChance(worldIn, pos, state, chance, 0);
		}
	}

	/**
	 * Returns a new instance of a block's tile entity class. Called on placing the
	 * block.
	 */
	public TileEntity createNewTileEntity(World worldIn, int meta) {
		return new BlockJukebox.TileEntityJukebox();
	}

	public boolean hasComparatorInputOverride(IBlockState state) {
		return true;
	}

	public int getComparatorInputOverride(IBlockState blockState, World worldIn, BlockPos pos) {
		TileEntity tileentity = worldIn.getTileEntity(pos);

		if (tileentity instanceof BlockJukebox.TileEntityJukebox) {
			ItemStack itemstack = ((BlockJukebox.TileEntityJukebox) tileentity).getRecord();

			if (!itemstack.func_190926_b()) {
				// Aero Client (1.20): the discs 1.12 doesn't have
				Item disc = itemstack.getItem();

				if (disc == net.minecraft.item.AeroItems.MUSIC_DISC_PIGSTEP) {
					return 13;
				} else if (disc == net.minecraft.item.AeroItems.MUSIC_DISC_OTHERSIDE
						|| disc == net.minecraft.item.AeroItems.MUSIC_DISC_RELIC) {
					return 14;
				} else if (disc == net.minecraft.item.AeroItems.MUSIC_DISC_5) {
					return 15;
				}

				return Item.getIdFromItem(itemstack.getItem()) + 1 - Item.getIdFromItem(Items.RECORD_13);
			}
		}

		return 0;
	}

	/**
	 * The type of render function called. MODEL for mixed tesr and static model,
	 * MODELBLOCK_ANIMATED for TESR-only, LIQUID for vanilla liquids, INVISIBLE to
	 * skip all rendering
	 */
	public EnumBlockRenderType getRenderType(IBlockState state) {
		return EnumBlockRenderType.MODEL;
	}

	/**
	 * Convert the given metadata into a BlockState for this Block
	 */
	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(HAS_RECORD, Boolean.valueOf(meta > 0));
	}

	/**
	 * Convert the BlockState into the correct metadata value
	 */
	public int getMetaFromState(IBlockState state) {
		return ((Boolean) state.getValue(HAS_RECORD)).booleanValue() ? 1 : 0;
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { HAS_RECORD });
	}

	/**
	 * Aero Client (Minecraft 1.20 batch 17): the jukebox plays a disc for as long as the disc lasts (giving a
	 * redstone signal and note particles meanwhile), and hoppers and droppers can put discs in and take them out.
	 */
	public static class TileEntityJukebox extends TileEntity implements net.minecraft.util.ITickable, net.minecraft.inventory.IInventory {
		private ItemStack record = ItemStack.field_190927_a;
		public boolean aeroPlaying;
		private long aeroTickCount, aeroStartTick, aeroSinceEvent;

		public void readFromNBT(NBTTagCompound compound) {
			super.readFromNBT(compound);

			if (compound.hasKey("RecordItem", 10)) {
				this.setRecord(new ItemStack(compound.getCompoundTag("RecordItem")));
			} else if (compound.getInteger("Record") > 0) {
				this.setRecord(new ItemStack(Item.getItemById(compound.getInteger("Record"))));
			}

			this.aeroPlaying = compound.getBoolean("IsPlaying");
			this.aeroStartTick = compound.getLong("RecordStartTick");
			this.aeroTickCount = compound.getLong("TickCount");
		}

		public NBTTagCompound writeToNBT(NBTTagCompound compound) {
			super.writeToNBT(compound);

			if (!this.getRecord().func_190926_b()) {
				compound.setTag("RecordItem", this.getRecord().writeToNBT(new NBTTagCompound()));
			}

			compound.setBoolean("IsPlaying", this.aeroPlaying);
			compound.setLong("RecordStartTick", this.aeroStartTick);
			compound.setLong("TickCount", this.aeroTickCount);
			return compound;
		}

		public void aeroStartPlaying() {
			this.aeroStartTick = this.aeroTickCount;
			this.aeroSinceEvent = 20;
			this.aeroSetPlaying(true);
		}

		public void aeroStopPlaying() {
			this.aeroSetPlaying(false);
		}

		private void aeroSetPlaying(boolean on) {
			if (this.aeroPlaying != on) {
				this.aeroPlaying = on;
				this.markDirty();

				if (this.world != null && !this.world.isRemote) {
					this.world.notifyNeighborsOfStateChange(this.pos, this.getBlockType(), false);
				}
			}
		}

		/** 1.20's JukeboxBlockEntity.tick: note particles each second while the disc plays, then it stops. */
		public void update() {
			if (this.world == null || this.world.isRemote) {
				return;
			}

			++this.aeroSinceEvent;

			if (this.aeroPlaying) {
				if (this.record.func_190926_b()) {
					this.aeroStopPlaying();
				} else if (this.aeroTickCount >= this.aeroStartTick + aeroLengthTicks(this.record.getItem()) + 20) {
					this.aeroStopPlaying();
					net.minecraft.entity.passive.EntityAllay.hearJukebox(this.world, this.pos, false);
				} else if (this.aeroSinceEvent >= 20) {
					this.aeroSinceEvent = 0;

					if (this.world instanceof net.minecraft.world.WorldServer) {
						float f = (float) this.world.rand.nextInt(4) / 24.0F;
						((net.minecraft.world.WorldServer) this.world).spawnParticle(net.minecraft.util.EnumParticleTypes.NOTE,
								(double) this.pos.getX() + 0.5D, (double) this.pos.getY() + 1.2D, (double) this.pos.getZ() + 0.5D, 0,
								(double) f, 0.0D, 0.0D, 1.0D);
					}
				}
			}

			++this.aeroTickCount;
		}

		// ---- the disc, for hoppers and droppers (1.19.4)

		public int getSizeInventory() {
			return 1;
		}

		public boolean func_191420_l() {
			return this.record.func_190926_b();
		}

		public ItemStack getStackInSlot(int index) {
			return index == 0 ? this.record : ItemStack.field_190927_a;
		}

		public ItemStack decrStackSize(int index, int count) {
			return index == 0 && count > 0 ? this.removeStackFromSlot(0) : ItemStack.field_190927_a;
		}

		public ItemStack removeStackFromSlot(int index) {
			if (index != 0 || this.record.func_190926_b()) {
				return ItemStack.field_190927_a;
			}

			ItemStack r = this.record;
			this.setRecord(ItemStack.field_190927_a);
			this.aeroStopPlaying();

			if (this.world != null && !this.world.isRemote) {
				this.world.playEvent(1010, this.pos, 0);
				IBlockState state = this.world.getBlockState(this.pos);

				if (state.getBlock() instanceof BlockJukebox) {
					this.world.setBlockState(this.pos, state.withProperty(HAS_RECORD, Boolean.valueOf(false)), 2);
				}

				net.minecraft.entity.passive.EntityAllay.hearJukebox(this.world, this.pos, false);
			}

			return r;
		}

		public void setInventorySlotContents(int index, ItemStack stack) {
			if (index != 0) {
				return;
			}

			if (stack.func_190926_b()) {
				this.removeStackFromSlot(0);
			} else if (stack.getItem() instanceof net.minecraft.item.ItemRecord && this.world != null && !this.world.isRemote) {
				IBlockState state = this.world.getBlockState(this.pos);

				if (state.getBlock() instanceof BlockJukebox) {
					((BlockJukebox) state.getBlock()).insertRecord(this.world, this.pos, state, stack);
					this.world.playEvent((EntityPlayer) null, 1010, this.pos, Item.getIdFromItem(stack.getItem()));
				}
			}
		}

		public int getInventoryStackLimit() {
			return 1;
		}

		public boolean isUsableByPlayer(EntityPlayer player) {
			return false;
		}

		public void openInventory(EntityPlayer player) {
		}

		public void closeInventory(EntityPlayer player) {
		}

		public boolean isItemValidForSlot(int index, ItemStack stack) {
			return index == 0 && stack.getItem() instanceof net.minecraft.item.ItemRecord && this.record.func_190926_b();
		}

		public int getField(int id) {
			return 0;
		}

		public void setField(int id, int value) {
		}

		public int getFieldCount() {
			return 0;
		}

		public void clear() {
			this.removeStackFromSlot(0);
		}

		public String getName() {
			return "container.jukebox";
		}

		public boolean hasCustomName() {
			return false;
		}

		public net.minecraft.util.text.ITextComponent getDisplayName() {
			return new net.minecraft.util.text.TextComponentTranslation(this.getName());
		}

		public ItemStack getRecord() {
			return this.record;
		}

		public void setRecord(ItemStack recordStack) {
			this.record = recordStack;
			this.markDirty();
		}
	}
}
