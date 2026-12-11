package net.minecraft.entity.item;

import net.minecraft.init.AeroSounds;
import net.minecraft.item.AeroItems;
import net.minecraft.item.Item;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the glow item frame. An item frame whose frame
 * and item are drawn bright even in the dark (see RenderItemFrame), with its
 * own sounds. Crafted from an item frame and a glow ink sac.
 */
public class EntityGlowItemFrame extends EntityItemFrame {
	public EntityGlowItemFrame(World worldIn) {
		super(worldIn);
	}

	public EntityGlowItemFrame(World worldIn, BlockPos pos, EnumFacing facing) {
		super(worldIn, pos, facing);
	}

	protected SoundEvent removeItemSound() {
		return AeroSounds.GLOW_ITEM_FRAME_REMOVE_ITEM;
	}

	protected SoundEvent breakSound() {
		return AeroSounds.GLOW_ITEM_FRAME_BREAK;
	}

	protected SoundEvent placeSound() {
		return AeroSounds.GLOW_ITEM_FRAME_PLACE;
	}

	protected SoundEvent addItemSound() {
		return AeroSounds.GLOW_ITEM_FRAME_ADD_ITEM;
	}

	protected SoundEvent rotateItemSound() {
		return AeroSounds.GLOW_ITEM_FRAME_ROTATE_ITEM;
	}

	protected Item getFrameItem() {
		return AeroItems.GLOW_ITEM_FRAME;
	}

	/** 1.20's ItemFrameRenderer: a glow item frame's block light is at least 5. */
	public int getBrightnessForRender() {
		int i = super.getBrightnessForRender();
		int block = Math.max(5, i >> 4 & 15);
		return (i & 0xFF0000) | block << 4;
	}
}
