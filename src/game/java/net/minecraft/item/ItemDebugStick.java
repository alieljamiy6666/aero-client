package net.minecraft.item;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20 batch 17): 1.13's debug stick (operators in creative). Attacking a block picks the
 * next of its properties (shift: the one before); using it on a block changes that property's value (shift:
 * back). The pick is kept per block in the stick ("DebugProperty"). Only the properties a block keeps (in its
 * block data) can change here; ones 1.12 works out from the neighbours (fence sides, stair shapes...) can't.
 */
public class ItemDebugStick extends Item {
	public ItemDebugStick() {
		this.setMaxStackSize(1);
		this.setUnlocalizedName("debugStick");
	}

	public boolean hasEffect(ItemStack stack) {
		return true;
	}

	public EnumActionResult onItemUse(EntityPlayer player, World worldIn, BlockPos pos, EnumHand hand, EnumFacing facing, float hitX, float hitY,
			float hitZ) {
		if (!worldIn.isRemote) {
			handle(player, worldIn.getBlockState(pos), worldIn, pos, true, player.getHeldItem(hand));
		}

		return EnumActionResult.SUCCESS;
	}

	/** The properties of a block this stick can change: those its block data keeps. */
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public static List<IProperty<?>> changeable(IBlockState state) {
		List<IProperty<?>> out = new ArrayList<IProperty<?>>();
		Block b = state.getBlock();

		for (IProperty p : state.getPropertyNames()) {
			if ("variant".equals(p.getName()) || "color".equals(p.getName())) {
				continue; // (what 1.12 keeps as a variant or colour is a block of its own in 1.20)
			}

			for (Object v : p.getAllowedValues()) {
				if (v.equals(state.getValue(p))) {
					continue;
				}

				IBlockState other = state.withProperty(p, (Comparable) v);

				try {
					if (b.getStateFromMeta(b.getMetaFromState(other)) == other) {
						out.add(p);
						break;
					}
				} catch (RuntimeException e) {
					// (a state this block can't keep)
				}
			}
		}

		return out;
	}

	@SuppressWarnings({ "rawtypes", "unchecked" })
	static String valueName(IBlockState state, IProperty p) {
		return p.getName(state.getValue(p));
	}

	@SuppressWarnings({ "rawtypes", "unchecked" })
	static IBlockState cycle(IBlockState state, IProperty p, boolean back) {
		Block b = state.getBlock();
		List<Object> values = new ArrayList<Object>((Collection) p.getAllowedValues());
		int i = values.indexOf(state.getValue(p));

		for (int n = 0; n < values.size(); ++n) {
			i = (i + (back ? -1 : 1) + values.size()) % values.size();
			IBlockState other = state.withProperty(p, (Comparable) values.get(i));

			try {
				if (b.getStateFromMeta(b.getMetaFromState(other)) == other) {
					return other;
				}
			} catch (RuntimeException e) {
				// (skip a value the block can't keep)
			}
		}

		return state;
	}

	/** 1.20's DebugStickItem.handleInteraction: pick a property (attack) or change its value (use). */
	public static boolean handle(EntityPlayer player, IBlockState state, World world, BlockPos pos, boolean update, ItemStack stack) {
		if (!player.canUseCommandBlock()) {
			return false;
		}

		Block block = state.getBlock();
		String id = String.valueOf(Block.REGISTRY.getNameForObject(block));
		List<IProperty<?>> props = changeable(state);

		if (props.isEmpty()) {
			player.addChatComponentMessage(new TextComponentTranslation("item.minecraft.debug_stick.empty", new Object[] { id }), true);
			return false;
		}

		NBTTagCompound tag = stack.func_190925_c("DebugProperty");
		String picked = tag.getString(id);
		IProperty<?> p = null;

		for (IProperty<?> q : props) {
			if (q.getName().equals(picked)) {
				p = q;
			}
		}

		if (update) {
			if (p == null) {
				p = props.get(0);
			}

			IBlockState changed = cycle(state, p, player.isSneaking());
			world.setBlockState(pos, changed, 2);
			player.addChatComponentMessage(new TextComponentTranslation("item.minecraft.debug_stick.update",
					new Object[] { p.getName(), valueName(changed, p) }), true);
		} else {
			int i = p == null ? -1 : props.indexOf(p);
			p = props.get(((player.isSneaking() ? i - 1 : i + 1) % props.size() + props.size()) % props.size());
			tag.setString(id, p.getName());
			player.addChatComponentMessage(new TextComponentTranslation("item.minecraft.debug_stick.select",
					new Object[] { p.getName(), valueName(state, p) }), true);
		}

		return true;
	}

	/** Whether this is a debug stick (it never breaks blocks). */
	public static boolean is(ItemStack stack) {
		return !stack.func_190926_b() && stack.getItem() instanceof ItemDebugStick;
	}
}
