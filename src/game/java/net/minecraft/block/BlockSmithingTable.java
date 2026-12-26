package net.minecraft.block;

import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ContainerSmithing;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.IInteractionObject;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the Smithing Table. Right-click it to open the
 * 1.20 smithing screen: smithing template + item + material. Armor trims and the
 * Netherite upgrade are made here (see {@link ContainerSmithing}).
 */
public class BlockSmithingTable extends Block {
	public static final String GUI_ID = "minecraft:smithing";

	public BlockSmithingTable() {
		super(Material.WOOD, MapColor.WOOD);
		this.setCreativeTab(CreativeTabs.DECORATIONS);
	}

	public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state, EntityPlayer playerIn,
			EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
		if (!worldIn.isRemote) {
			playerIn.displayGui(new Interface(worldIn, pos));
		}

		return true;
	}

	public static class Interface implements IInteractionObject {
		private final World world;
		private final BlockPos position;

		public Interface(World worldIn, BlockPos pos) {
			this.world = worldIn;
			this.position = pos;
		}

		public String getName() {
			return "smithing";
		}

		public boolean hasCustomName() {
			return false;
		}

		public ITextComponent getDisplayName() {
			return new TextComponentTranslation("container.upgrade", new Object[0]);
		}

		public Container createContainer(InventoryPlayer playerInventory, EntityPlayer playerIn) {
			return new ContainerSmithing(playerInventory, this.world, this.position);
		}

		public String getGuiID() {
			return GUI_ID;
		}
	}
}
