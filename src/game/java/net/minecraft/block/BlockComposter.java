package net.minecraft.block;

import java.util.HashMap;
import java.util.Map;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Items;
import net.minecraft.inventory.ISidedInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the composter. Plant matter added to it (by
 * hand or a hopper above) has 1.20's chance of raising the level; at 7 it
 * finishes a second later, and at 8 it gives bone meal (to a hand or a hopper
 * below). Comparators read the level.
 */
public class BlockComposter extends Block {
	public static final PropertyInteger LEVEL = PropertyInteger.create("level", 0, 8);
	private static final AxisAlignedBB[] SHAPES = new AxisAlignedBB[9];
	private static Map<String, Float> compostables;

	static {
		for (int i = 0; i < 9; ++i) {
			SHAPES[i] = new AxisAlignedBB(0.0D, 0.0D, 0.0D, 1.0D, Math.max(2, 1 + i * 2) / 16.0D, 1.0D);
		}
	}

	public BlockComposter() {
		super(Material.WOOD, MapColor.WOOD);
		this.setDefaultState(this.blockState.getBaseState().withProperty(LEVEL, Integer.valueOf(0)));
		this.setCreativeTab(CreativeTabs.DECORATIONS);
		this.setHardness(0.6F);
		this.setSoundType(SoundType.WOOD);
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { LEVEL });
	}

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(LEVEL, Integer.valueOf(Math.min(8, meta)));
	}

	public int getMetaFromState(IBlockState state) {
		return state.getValue(LEVEL).intValue();
	}

	public boolean isOpaqueCube(IBlockState state) {
		return false;
	}

	public boolean isFullCube(IBlockState state) {
		return false;
	}

	/** (the inside: the bottom rises with the compost; walls are drawn by the model) */
	public void addCollisionBoxToList(IBlockState state, World worldIn, BlockPos pos, AxisAlignedBB entityBox,
			java.util.List<AxisAlignedBB> collidingBoxes, Entity entityIn, boolean p_185477_7_) {
		addCollisionBoxToList(pos, entityBox, collidingBoxes, SHAPES[state.getValue(LEVEL).intValue()]);
		addCollisionBoxToList(pos, entityBox, collidingBoxes, new AxisAlignedBB(0.0D, 0.0D, 0.0D, 0.125D, 1.0D, 1.0D));
		addCollisionBoxToList(pos, entityBox, collidingBoxes, new AxisAlignedBB(0.875D, 0.0D, 0.0D, 1.0D, 1.0D, 1.0D));
		addCollisionBoxToList(pos, entityBox, collidingBoxes, new AxisAlignedBB(0.0D, 0.0D, 0.0D, 1.0D, 1.0D, 0.125D));
		addCollisionBoxToList(pos, entityBox, collidingBoxes, new AxisAlignedBB(0.0D, 0.0D, 0.875D, 1.0D, 1.0D, 1.0D));
	}

	/** 1.20's ComposterBlock.COMPOSTABLES (chance of a new layer), for the items that exist here. */
	public static float chance(ItemStack stack) {
		if (stack.func_190926_b()) {
			return 0.0F;
		}

		if (compostables == null) {
			compostables = new HashMap<String, Float>();
			add(0.3F, "leaves", "leaves2", "sapling", "beetroot_seeds", "dried_kelp", "tallgrass@1", "kelp",
					"melon_seeds", "pumpkin_seeds", "seagrass", "sweet_berries", "glow_berries", "wheat_seeds",
					"moss_carpet", "pink_petals", "small_dripleaf", "hanging_roots", "mangrove_roots",
					"torchflower_seeds", "pitcher_pod", "azalea_leaves", "cherry_leaves", "mangrove_leaves",
					"cherry_sapling", "mangrove_propagule", "poplar_leaves", "poplar_sapling");
			add(0.5F, "dried_kelp_block", "double_plant@2", "flowering_azalea_leaves", "cactus", "reeds", "vine",
					"nether_sprouts", "weeping_vines", "twisting_vines", "melon", "glow_lichen");
			add(0.65F, "sea_pickle", "waterlily", "pumpkin", "aero_pumpkin", "lit_pumpkin", "melon_block", "apple", "beetroot",
					"carrot", "dye@3", "potato", "wheat", "brown_mushroom", "red_mushroom", "mushroom_stem",
					"crimson_fungus", "warped_fungus", "nether_wart", "crimson_roots", "warped_roots", "shroomlight",
					"yellow_flower", "red_flower", "cornflower", "lily_of_the_valley", "wither_rose", "tallgrass@2",
					"double_plant@0", "double_plant@1", "double_plant@3", "double_plant@4", "double_plant@5",
					"spore_blossom", "azalea", "moss_block", "big_dripleaf");
			add(0.85F, "hay_block", "brown_mushroom_block", "red_mushroom_block", "nether_wart_block",
					"warped_wart_block", "flowering_azalea", "bread", "baked_potato", "cookie", "torchflower",
					"pitcher_plant");
			add(1.0F, "cake", "pumpkin_pie");
		}

		ResourceLocation id = Item.REGISTRY.getNameForObject(stack.getItem());

		if (id == null) {
			return 0.0F;
		}

		String name = id.getResourcePath();
		Float f = compostables.get(name + "@" + stack.getMetadata());

		if (f == null) {
			f = compostables.get(name);
		}

		return f == null ? 0.0F : f.floatValue();
	}

	private static void add(float chance, String... names) {
		for (String n : names) {
			compostables.put(n, Float.valueOf(chance));
		}
	}

	public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state, EntityPlayer playerIn,
			EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
		int level = state.getValue(LEVEL).intValue();
		ItemStack stack = playerIn.getHeldItem(hand);

		if (level < 8 && chance(stack) > 0.0F) {
			if (level < 7 && !worldIn.isRemote) {
				boolean raised = this.addItem(worldIn, pos, state, stack) != state;

				if (!playerIn.capabilities.isCreativeMode) {
					stack.func_190918_g(1);
				}

				playSound(worldIn, pos, raised ? AeroSounds.COMPOSTER_FILL_SUCCESS : AeroSounds.COMPOSTER_FILL);
				particles(worldIn, pos, raised);
			}

			return true;
		}

		if (level == 8) {
			if (!worldIn.isRemote) {
				double x = worldIn.rand.nextFloat() * 0.7D + 0.15D;
				double y = worldIn.rand.nextFloat() * 0.7D + 0.06D + 0.6D;
				double z = worldIn.rand.nextFloat() * 0.7D + 0.15D;
				EntityItem item = new EntityItem(worldIn, pos.getX() + x, pos.getY() + y, pos.getZ() + z,
						new ItemStack(Items.DYE, 1, 15));
				item.setDefaultPickupDelay();
				worldIn.spawnEntityInWorld(item);
			}

			this.empty(worldIn, pos, state);
			return true;
		}

		return false;
	}

	/** Adds one item: 1.20's roll (the first layer always takes). Returns the new state. */
	IBlockState addItem(World world, BlockPos pos, IBlockState state, ItemStack stack) {
		int level = state.getValue(LEVEL).intValue();
		float f = chance(stack);

		if ((level != 0 || f <= 0.0F) && world.rand.nextDouble() >= f) {
			return state;
		}

		IBlockState next = state.withProperty(LEVEL, Integer.valueOf(level + 1));
		world.setBlockState(pos, next, 3);

		if (level + 1 == 7) {
			world.scheduleUpdate(pos, this, 20);
		}

		return next;
	}

	private void empty(World world, BlockPos pos, IBlockState state) {
		world.setBlockState(pos, state.withProperty(LEVEL, Integer.valueOf(0)), 3);
		playSound(world, pos, AeroSounds.COMPOSTER_EMPTY);
	}

	private static void playSound(World world, BlockPos pos, net.minecraft.util.SoundEvent sound) {
		world.playSound((EntityPlayer) null, pos, sound, SoundCategory.BLOCKS, 1.0F, 1.0F);
	}

	/** 1.20's composter particles (green specks over the compost). */
	private static void particles(World world, BlockPos pos, boolean raised) {
		if (world instanceof net.minecraft.world.WorldServer) {
			IBlockState s = world.getBlockState(pos);
			double top = (s.getBlock() instanceof BlockComposter ? SHAPES[s.getValue(LEVEL).intValue()].maxY : 0.5D)
					+ 0.03125D;
			((net.minecraft.world.WorldServer) world).spawnParticle(EnumParticleTypes.VILLAGER_HAPPY,
					pos.getX() + 0.5D, pos.getY() + top, pos.getZ() + 0.5D, raised ? 10 : 4, 0.25D, 0.0D, 0.25D, 0.0D);
		}
	}

	public void updateTick(World worldIn, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
		if (state.getValue(LEVEL).intValue() == 7) {
			worldIn.setBlockState(pos, state.withProperty(LEVEL, Integer.valueOf(8)), 3);
			playSound(worldIn, pos, AeroSounds.COMPOSTER_READY);
		}
	}

	public void onBlockAdded(World worldIn, BlockPos pos, IBlockState state) {
		if (state.getValue(LEVEL).intValue() == 7) {
			worldIn.scheduleUpdate(pos, this, 20);
		}
	}

	public boolean hasComparatorInputOverride(IBlockState state) {
		return true;
	}

	public int getComparatorInputOverride(IBlockState blockState, World worldIn, BlockPos pos) {
		return blockState.getValue(LEVEL).intValue();
	}

	/** What a hopper sees: put compostables in from above, take bone meal out from below. */
	public ISidedInventory hopperInventory(final World world, final BlockPos pos) {
		return new ISidedInventory() {
			private int level() {
				IBlockState s = world.getBlockState(pos);
				return s.getBlock() instanceof BlockComposter ? s.getValue(LEVEL).intValue() : 0;
			}

			public int[] getSlotsForFace(EnumFacing side) {
				int l = this.level();
				return side == EnumFacing.UP && l < 7 || side == EnumFacing.DOWN && l == 8 ? new int[] { 0 }
						: new int[0];
			}

			public boolean canInsertItem(int index, ItemStack stack, EnumFacing direction) {
				return direction == EnumFacing.UP && this.level() < 7 && chance(stack) > 0.0F;
			}

			public boolean canExtractItem(int index, ItemStack stack, EnumFacing direction) {
				return direction == EnumFacing.DOWN && this.level() == 8 && stack.getItem() == Items.DYE;
			}

			public int getSizeInventory() {
				return 1;
			}

			public boolean func_191420_l() {
				return this.level() != 8;
			}

			public ItemStack getStackInSlot(int index) {
				return this.level() == 8 ? new ItemStack(Items.DYE, 1, 15) : ItemStack.field_190927_a;
			}

			public ItemStack decrStackSize(int index, int count) {
				if (this.level() != 8 || count <= 0) {
					return ItemStack.field_190927_a;
				}

				BlockComposter.this.empty(world, pos, world.getBlockState(pos));
				return new ItemStack(Items.DYE, 1, 15);
			}

			public ItemStack removeStackFromSlot(int index) {
				return this.decrStackSize(index, 1);
			}

			public void setInventorySlotContents(int index, ItemStack stack) {
				if (!stack.func_190926_b() && this.level() < 7) {
					IBlockState s = world.getBlockState(pos);
					boolean raised = BlockComposter.this.addItem(world, pos, s, stack) != s;
					playSound(world, pos, raised ? AeroSounds.COMPOSTER_FILL_SUCCESS : AeroSounds.COMPOSTER_FILL);
					particles(world, pos, raised);
				}
			}

			public int getInventoryStackLimit() {
				return 1;
			}

			public void markDirty() {
			}

			public boolean isUsableByPlayer(EntityPlayer player) {
				return false;
			}

			public void openInventory(EntityPlayer player) {
			}

			public void closeInventory(EntityPlayer player) {
			}

			public boolean isItemValidForSlot(int index, ItemStack stack) {
				return chance(stack) > 0.0F;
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
			}

			public String getName() {
				return "composter";
			}

			public boolean hasCustomName() {
				return false;
			}

			public ITextComponent getDisplayName() {
				return new TextComponentString("Composter");
			}
		};
	}

	/** (its textures have see-through parts) */
	public net.minecraft.util.BlockRenderLayer getBlockLayer() {
		return net.minecraft.util.BlockRenderLayer.CUTOUT;
	}
}
