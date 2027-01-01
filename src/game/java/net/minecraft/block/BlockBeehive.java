package net.minecraft.block;

import java.util.List;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityBee;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Blocks;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.AeroItems;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.stats.StatList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityBeehive;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the Bee Nest (found on trees) and the
 * Beehive (crafted). Bees live in them and fill them with honey; at honey
 * level 5 the front shows honey and drips. Shears take 3 honeycomb, a glass
 * bottle takes a honey bottle, and both make the bees inside come out angry
 * unless a lit campfire smokes the hive from up to 5 blocks below. Breaking one
 * without silk touch angers
 * the bees too; a nest only drops itself with silk touch (and then keeps its
 * bees), a hive always drops itself.
 *
 * The block's metadata holds the facing and whether it's full; the exact honey
 * level (0-5) is in {@link TileEntityBeehive} and shown through the actual
 * state, so the 1.20 blockstate file works as it is.
 */
public class BlockBeehive extends BlockContainer {
	public static final PropertyDirection FACING = BlockHorizontal.FACING;
	public static final PropertyInteger HONEY_LEVEL = PropertyInteger.create("honey_level", 0, 5);
	private final boolean nest;

	public BlockBeehive(boolean nest) {
		super(Material.WOOD, nest ? MapColor.YELLOW : MapColor.WOOD);
		this.nest = nest;
		this.setDefaultState(this.blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH)
				.withProperty(HONEY_LEVEL, Integer.valueOf(0)));
		this.setCreativeTab(CreativeTabs.DECORATIONS);
	}

	public boolean isNest() {
		return this.nest;
	}

	public TileEntity createNewTileEntity(World worldIn, int meta) {
		return new TileEntityBeehive();
	}

	public EnumBlockRenderType getRenderType(IBlockState state) {
		return EnumBlockRenderType.MODEL;
	}

	// ---------------------------------------------------------------- state

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(meta & 3))
				.withProperty(HONEY_LEVEL, Integer.valueOf((meta & 4) != 0 ? TileEntityBeehive.MAX_HONEY : 0));
	}

	public int getMetaFromState(IBlockState state) {
		return ((EnumFacing) state.getValue(FACING)).getHorizontalIndex()
				| (((Integer) state.getValue(HONEY_LEVEL)).intValue() >= TileEntityBeehive.MAX_HONEY ? 4 : 0);
	}

	public IBlockState getActualState(IBlockState state, IBlockAccess worldIn, BlockPos pos) {
		TileEntity te = worldIn.getTileEntity(pos);

		if (te instanceof TileEntityBeehive && ((Integer) state.getValue(HONEY_LEVEL)).intValue() < TileEntityBeehive.MAX_HONEY) {
			return state.withProperty(HONEY_LEVEL, Integer.valueOf(((TileEntityBeehive) te).getHoneyLevel()));
		}

		return state;
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { FACING, HONEY_LEVEL });
	}

	public IBlockState withRotation(IBlockState state, Rotation rot) {
		return state.withProperty(FACING, rot.rotate((EnumFacing) state.getValue(FACING)));
	}

	public IBlockState withMirror(IBlockState state, Mirror mirrorIn) {
		return state.withRotation(mirrorIn.toRotation((EnumFacing) state.getValue(FACING)));
	}

	public IBlockState onBlockPlaced(World worldIn, BlockPos pos, EnumFacing facing, float hitX, float hitY, float hitZ,
			int meta, EntityLivingBase placer) {
		return this.getDefaultState().withProperty(FACING, placer.getHorizontalFacing().getOpposite());
	}

	public void onBlockPlacedBy(World worldIn, BlockPos pos, IBlockState state, EntityLivingBase placer,
			ItemStack stack) {
		// a silk-touched hive keeps its honey: make the block's "full" bit match
		TileEntity te = worldIn.getTileEntity(pos);

		if (!worldIn.isRemote && te instanceof TileEntityBeehive) {
			TileEntityBeehive hive = (TileEntityBeehive) te;
			hive.setHoneyLevel(hive.getHoneyLevel());
		}
	}

	/** The honey level (0-5): the block entity's, or 5 if the block itself says it's full. */
	public static int getHoneyLevel(World world, BlockPos pos) {
		IBlockState state = world.getBlockState(pos);

		if (state.getBlock() instanceof BlockBeehive
				&& ((Integer) state.getValue(HONEY_LEVEL)).intValue() >= TileEntityBeehive.MAX_HONEY) {
			return TileEntityBeehive.MAX_HONEY;
		}

		TileEntity te = world.getTileEntity(pos);
		return te instanceof TileEntityBeehive ? ((TileEntityBeehive) te).getHoneyLevel() : 0;
	}

	public boolean hasComparatorInputOverride(IBlockState state) {
		return true;
	}

	public int getComparatorInputOverride(IBlockState blockState, World worldIn, BlockPos pos) {
		return getHoneyLevel(worldIn, pos);
	}

	// ---------------------------------------------------------------- smoke and anger

	/** 1.20's CampfireBlock.VIRTUAL_FENCE_POST: the column smoke rises through. */
	private static final AxisAlignedBB SMOKE_COLUMN = new AxisAlignedBB(0.375D, 0.0D, 0.375D, 0.625D, 1.0D, 0.625D);

	/**
	 * 1.20's CampfireBlock.isSmokeyPos: a lit campfire up to 5 blocks below, and
	 * nothing in the way of the smoke (a block in the way only counts when the
	 * campfire is right under it).
	 */
	public static boolean isSedated(World world, BlockPos pos) {
		for (int i = 1; i <= 5; ++i) {
			BlockPos p = pos.down(i);
			IBlockState s = world.getBlockState(p);

			if (BlockCampfire.isLitCampfire(s)) {
				return true;
			}

			AxisAlignedBB box = s.getCollisionBoundingBox(world, p);

			if (box != null && box.intersectsWith(SMOKE_COLUMN)) {
				return BlockCampfire.isLitCampfire(world.getBlockState(p.down()));
			}
		}

		return false;
	}

	/** 1.20's angerNearbyBees: the bees around without a target go after a player near the hive. */
	private void angerNearbyBees(World world, BlockPos pos) {
		AxisAlignedBB box = new AxisAlignedBB(pos).expand(8.0D, 6.0D, 8.0D);
		List<EntityBee> bees = world.<EntityBee>getEntitiesWithinAABB(EntityBee.class, box);

		if (bees.isEmpty()) {
			return;
		}

		List<EntityPlayer> players = world.<EntityPlayer>getEntitiesWithinAABB(EntityPlayer.class, box);
		players.removeIf(p -> p.capabilities.isCreativeMode || p.isSpectator());

		if (players.isEmpty()) {
			return;
		}

		for (EntityBee bee : bees) {
			if (bee.getAttackTarget() == null) {
				bee.startAngerAt(players.get(world.rand.nextInt(players.size())));
			}
		}
	}

	// ---------------------------------------------------------------- harvesting honey

	public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state, EntityPlayer playerIn,
			EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
		ItemStack held = playerIn.getHeldItem(hand);
		int honey = getHoneyLevel(worldIn, pos);

		if (honey < TileEntityBeehive.MAX_HONEY) {
			return false;
		}

		boolean harvested = false;

		if (held.getItem() == Items.SHEARS) {
			worldIn.playSound(playerIn, playerIn.posX, playerIn.posY, playerIn.posZ, AeroSounds.BEEHIVE_SHEAR,
					SoundCategory.NEUTRAL, 1.0F, 1.0F);

			if (!worldIn.isRemote) {
				spawnAsEntity(worldIn, pos, new ItemStack(AeroItems.HONEYCOMB, 3));
				held.damageItem(1, playerIn);
			}

			harvested = true;
		} else if (held.getItem() == Items.GLASS_BOTTLE) {
			worldIn.playSound(playerIn, playerIn.posX, playerIn.posY, playerIn.posZ, SoundEvents.ITEM_BOTTLE_FILL,
					SoundCategory.NEUTRAL, 1.0F, 1.0F);

			if (!worldIn.isRemote && isSedated(worldIn, pos)) {
				net.minecraft.advancements.critereon.AeroEventTrigger.fire(playerIn, "husbandry/safely_harvest_honey"); // (1.20's advancement: bottled over a campfire's smoke)
			}

			if (!worldIn.isRemote) {
				ItemStack bottle = new ItemStack(AeroItems.HONEY_BOTTLE);

				if (!playerIn.capabilities.isCreativeMode) {
					held.func_190918_g(1);
				}

				if (held.func_190926_b()) {
					playerIn.setHeldItem(hand, bottle);
				} else if (!playerIn.inventory.addItemStackToInventory(bottle)) {
					playerIn.dropItem(bottle, false);
				}
			}

			harvested = true;
		}

		if (!harvested) {
			return false;
		}

		if (!worldIn.isRemote) {
			playerIn.addStat(StatList.getObjectUseStats(held.getItem()));
			TileEntity te = worldIn.getTileEntity(pos);

			if (!isSedated(worldIn, pos)) {
				if (te instanceof TileEntityBeehive && !((TileEntityBeehive) te).isEmpty()) {
					this.angerNearbyBees(worldIn, pos);
				}

				if (te instanceof TileEntityBeehive) {
					((TileEntityBeehive) te).emptyAllLivingFromHive(playerIn, state,
							TileEntityBeehive.ReleaseStatus.EMERGENCY);
				}
			}

			if (te instanceof TileEntityBeehive) {
				((TileEntityBeehive) te).setHoneyLevel(0);
			}
		}

		return true;
	}

	/** 1.20's honey drips under a full hive (they fall and land with the drip sound). */
	public void randomDisplayTick(IBlockState stateIn, World worldIn, BlockPos pos, EaglercraftRandom rand) {
		if (getHoneyLevel(worldIn, pos) < TileEntityBeehive.MAX_HONEY || rand.nextFloat() < 0.3F) {
			return;
		}

		IBlockState under = worldIn.getBlockState(pos.down());

		if (under.isFullCube() || under.getMaterial().isLiquid()) {
			return;
		}

		double x = pos.getX() + rand.nextDouble();
		double z = pos.getZ() + rand.nextDouble();
		worldIn.spawnParticle(EnumParticleTypes.DRIPPING_HONEY, x, pos.getY() - 0.05D, z, 0.0D, 0.0D, 0.0D, new int[0]);
	}

	// ---------------------------------------------------------------- breaking

	public void onBlockHarvested(World worldIn, BlockPos pos, IBlockState state, EntityPlayer player) {
		TileEntity te = worldIn.getTileEntity(pos);

		if (worldIn.isRemote || !(te instanceof TileEntityBeehive)) {
			return;
		}

		TileEntityBeehive hive = (TileEntityBeehive) te;

		if (player.capabilities.isCreativeMode) {
			// 1.20: in creative a hive with bees or honey drops itself with them
			if (!hive.isEmpty() || hive.getHoneyLevel() > 0) {
				spawnAsEntity(worldIn, pos, this.itemWithContents(hive));
			}

			hive.keepBeesForDrop = true;
			return;
		}

		if (EnchantmentHelper.getEnchantmentLevel(Enchantments.SILK_TOUCH, player.getHeldItemMainhand()) > 0) {
			hive.keepBeesForDrop = true;
		} else {
			hive.emptyAllLivingFromHive(player, state, TileEntityBeehive.ReleaseStatus.EMERGENCY);
			hive.keepBeesForDrop = true;
			this.angerNearbyBees(worldIn, pos);
		}
	}

	public void breakBlock(World worldIn, BlockPos pos, IBlockState state) {
		TileEntity te = worldIn.getTileEntity(pos);

		if (!worldIn.isRemote && te instanceof TileEntityBeehive && !((TileEntityBeehive) te).keepBeesForDrop) {
			// blown up, burnt, pushed... the bees come out
			((TileEntityBeehive) te).emptyAllLivingFromHive((EntityPlayer) null, state,
					TileEntityBeehive.ReleaseStatus.EMERGENCY);
		}

		super.breakBlock(worldIn, pos, state);
	}

	public void harvestBlock(World worldIn, EntityPlayer player, BlockPos pos, IBlockState state,
			@Nullable TileEntity te, ItemStack stack) {
		player.addStat(StatList.getBlockStats(this));
		player.addExhaustion(0.005F);

		if (EnchantmentHelper.getEnchantmentLevel(Enchantments.SILK_TOUCH, stack) > 0
				&& te instanceof TileEntityBeehive) {
			if (this.nest && ((TileEntityBeehive) te).getOccupantCount() == 3) {
				net.minecraft.advancements.critereon.AeroEventTrigger.fire(player, "husbandry/silk_touch_nest"); // (1.20's advancement: a nest with 3 bees, silk touch)
			}

			spawnAsEntity(worldIn, pos, this.itemWithContents((TileEntityBeehive) te));
		} else if (!this.nest) {
			spawnAsEntity(worldIn, pos, new ItemStack(this));
		}
	}

	/** The block as an item that keeps its bees and honey (BlockEntityTag). */
	private ItemStack itemWithContents(TileEntityBeehive hive) {
		ItemStack stack = new ItemStack(this);
		NBTTagCompound bet = new NBTTagCompound();
		bet.setTag("Bees", hive.writeBees());
		bet.setInteger("HoneyLevel", hive.getHoneyLevel());
		NBTTagCompound tag = new NBTTagCompound();
		tag.setTag("BlockEntityTag", bet);
		stack.setTagCompound(tag);
		return stack;
	}

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return this.nest ? Items.AIR : Item.getItemFromBlock(this);
	}

	public int quantityDropped(EaglercraftRandom random) {
		return this.nest ? 0 : 1;
	}
}
