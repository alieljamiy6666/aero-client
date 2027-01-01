package net.minecraft.block;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Items;
import net.minecraft.item.AeroItems;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntitySign;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.Style;
import net.minecraft.util.text.event.ClickEvent;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): right-clicking a sign (1.20's SignBlock.use),
 * shared by regular and hanging signs. The side the player stands on is the
 * one that changes: dye colors its text, a glow ink sac lights it up, an ink
 * sac turns the glow off, honeycomb waxes the whole sign, and an empty hand
 * (or any other item) opens the editor for that side. A waxed sign can't be
 * changed.
 */
public final class AeroSigns {
	private AeroSigns() {
	}

	/**
	 * The color a dye item puts on a sign, or null. Like 1.20, only real dyes:
	 * not the ink sac, cocoa beans, lapis lazuli or bone meal that 1.12 also
	 * counts as dyes.
	 */
	public static EnumDyeColor signDye(ItemStack stack) {
		if (stack.getItem() == Items.DYE) {
			int m = stack.getMetadata();

			if (m == 0 || m == 3 || m == 4 || m == 15) {
				return null;
			}
		}

		return net.minecraft.item.AeroDyes.colorOf(stack);
	}

	public static boolean isInkSac(ItemStack stack) {
		return stack.getItem() == Items.DYE && stack.getMetadata() == 0;
	}

	public static boolean isGlowInkSac(ItemStack stack) {
		return AeroItems.GLOW_INK_SAC != null && stack.getItem() == AeroItems.GLOW_INK_SAC;
	}

	private static boolean hasCommand(TileEntitySign sign) {
		for (ITextComponent line : sign.signText) {
			Style style = line == null ? null : line.getStyle();

			if (style != null && style.getClickEvent() != null
					&& style.getClickEvent().getAction() == ClickEvent.Action.RUN_COMMAND) {
				return true;
			}
		}

		return false;
	}

	/** 1.20's otherPlayerIsEditingSign. */
	private static boolean someoneElseEditing(TileEntitySign sign, EntityPlayer player) {
		EntityPlayer editor = sign.getPlayer();
		return sign.getIsEditable() && editor != null && editor != player && !editor.isDead;
	}

	/**
	 * Right-click on a sign. {@code rotationDegrees} is the way its front faces
	 * (0 = south). Returns what onBlockActivated returns.
	 */
	public static boolean use(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand,
			float rotationDegrees) {
		TileEntity te = world.getTileEntity(pos);

		if (!(te instanceof TileEntitySign)) {
			return false;
		}

		TileEntitySign sign = (TileEntitySign) te;
		ItemStack held = player.getHeldItem(hand);
		EnumDyeColor dye = signDye(held);
		boolean honeycomb = held.getItem() == AeroItems.HONEYCOMB;
		boolean glowInk = isGlowInkSac(held), ink = isInkSac(held);

		if (world.isRemote) {
			if (honeycomb && !sign.waxed) {
				AeroCopper.waxParticles(world, pos, 0.97D, 0.63D, 0.1D);
			}

			return true;
		}

		// the side is sent with the sign before the edit screen opens (same connection, in order)
		boolean back = !TileEntitySign.isFacingFront(player, rotationDegrees, (double) pos.getX() + 0.5D,
				(double) pos.getZ() + 0.5D);
		boolean command = !back && hasCommand(sign);

		if (command) {
			sign.executeCommand(player);
		}

		if (sign.waxed) {
			world.playSound((EntityPlayer) null, pos, AeroSounds.SIGN_WAXED_INTERACT_FAIL, SoundCategory.BLOCKS, 1.0F,
					1.0F);
			return true;
		}

		boolean mayBuild = player.capabilities.allowEdit && !someoneElseEditing(sign, player);
		SoundEvent applied = null;

		if (mayBuild) {
			if (honeycomb) {
				sign.waxed = true;
				applied = AeroSounds.HONEYCOMB_WAX_ON;
			} else if (dye != null && sign.hasText(back) && sign.getColor(back) != dye) {
				sign.setColor(back, dye);
				applied = AeroSounds.DYE_USE;
			} else if (glowInk && sign.hasText(back) && !sign.isGlowing(back)) {
				sign.setGlowing(back, true);
				applied = AeroSounds.GLOW_INK_SAC_USE;
				net.minecraft.advancements.critereon.AeroEventTrigger.fire(player, "husbandry/make_a_sign_glow"); // (1.20's advancement)
			} else if (ink && sign.hasText(back) && sign.isGlowing(back)) {
				sign.setGlowing(back, false);
				applied = AeroSounds.INK_SAC_USE;
			}
		}

		if (applied != null) {
			world.playSound((EntityPlayer) null, pos, applied, SoundCategory.BLOCKS, 1.0F, 1.0F);

			if (!player.capabilities.isCreativeMode) {
				held.func_190918_g(1);
			}

			sign.markDirty();
			world.notifyBlockUpdate(pos, state, state, 3);
			return true;
		}

		if (command || !mayBuild) {
			return true;
		}

		sign.editingBack = back;
		sign.setEditable(true);
		sign.setPlayer(player);

		if (player instanceof EntityPlayerMP) {
			((EntityPlayerMP) player).connection.sendPacket(sign.getUpdatePacket());
		}

		player.openEditSign(sign);
		return true;
	}
}
