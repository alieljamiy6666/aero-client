package net.minecraft.block;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Aero Client (26.3 backport): tiny public subclasses of vanilla blocks whose
 * constructors are protected, so the Poplar wood set and the colored stairs
 * can reuse vanilla behaviour exactly.
 */
public final class BlockAeroWrappers {

	private BlockAeroWrappers() {
	}

	/** Stairs made from any full block (poplar planks, wool, concrete). */
	public static class Stairs extends BlockStairs {
		public Stairs(IBlockState modelState) {
			super(modelState);
		}
	}

	/** A wooden door that drops its own door item (vanilla hardcodes the item list). */
	public static class Door extends BlockDoor {
		// Not "Items.AIR" here: blocks are registered before items exist, so touching
		// the Items class this early crashes the game on startup.
		private Item doorItem = null;

		public Door(Material materialIn) {
			super(materialIn);
		}

		public void setDoorItem(Item item) {
			this.doorItem = item;
		}

		public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
			return state.getValue(HALF) == BlockDoor.EnumDoorHalf.UPPER || this.doorItem == null ? Items.AIR
					: this.doorItem;
		}

		public ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
			return this.doorItem == null ? ItemStack.field_190927_a : new ItemStack(this.doorItem);
		}
	}

	public static class TrapDoor extends BlockTrapDoor {
		public TrapDoor(Material materialIn) {
			super(materialIn);
		}
	}

	public static class Button extends BlockButtonWood {
		public Button() {
			super();
		}
	}

	public static class PressurePlate extends BlockPressurePlate {
		public PressurePlate() {
			super(Material.WOOD, BlockPressurePlate.Sensitivity.EVERYTHING);
		}
	}

	/** Minecraft 1.20: a stone-type button (polished blackstone). */
	public static class StoneButton extends BlockButtonStone {
		public StoneButton() {
			super();
		}
	}

	/** Minecraft 1.20: a stone-type pressure plate (polished blackstone: only mobs press it). */
	public static class StonePressurePlate extends BlockPressurePlate {
		public StonePressurePlate() {
			super(Material.ROCK, BlockPressurePlate.Sensitivity.MOBS);
		}
	}

	/** Minecraft 1.20: a block with an axis (basalt, polished basalt). */
	public static class Pillar extends BlockRotatedPillar {
		public Pillar(Material material, net.minecraft.block.material.MapColor color) {
			super(material, color);
			this.setCreativeTab(net.minecraft.creativetab.CreativeTabs.BUILDING_BLOCKS);
		}
	}
}
