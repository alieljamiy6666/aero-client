package net.minecraft.tileentity;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

public class TileEntityNote extends TileEntity {
	/** Note to play */
	public byte note;

	/** stores the latest redstone state */
	public boolean previousRedstoneState;

	public NBTTagCompound writeToNBT(NBTTagCompound compound) {
		super.writeToNBT(compound);
		compound.setByte("note", this.note);
		compound.setBoolean("powered", this.previousRedstoneState);
		return compound;
	}

	public void readFromNBT(NBTTagCompound compound) {
		super.readFromNBT(compound);
		this.note = compound.getByte("note");
		this.note = (byte) MathHelper.clamp(this.note, 0, 24);
		this.previousRedstoneState = compound.getBoolean("powered");
	}

	/**
	 * change pitch by -> (currentPitch + 1) % 25
	 */
	public void changePitch() {
		this.note = (byte) ((this.note + 1) % 25);
		this.markDirty();
	}

	public void triggerNote(World worldIn, BlockPos posIn) {
		// Aero Client (Minecraft 1.20): a mob head on top plays its mob's sound (not tuned)
		net.minecraft.tileentity.TileEntity above = worldIn.getTileEntity(posIn.up());

		if (worldIn.getBlockState(posIn.up()).getBlock() == Blocks.SKULL && above instanceof TileEntitySkull) {
			int type = ((TileEntitySkull) above).getSkullType();
			net.minecraft.world.AeroVibrations.emit(worldIn, posIn, net.minecraft.world.AeroVibrations.NOTE_BLOCK_PLAY, null, null);
			net.minecraft.entity.passive.EntityAllay.hearNoteblock(worldIn, posIn);

			if (type >= 0 && type < net.minecraft.init.AeroSounds.NOTE_IMITATE.length
					&& net.minecraft.init.AeroSounds.NOTE_IMITATE[type] != null) {
				worldIn.addBlockEvent(posIn, Blocks.NOTEBLOCK, net.minecraft.block.BlockNote.AERO_HEAD + type, 0);
			}

			return;
		}

		if (worldIn.getBlockState(posIn.up()).getMaterial() == Material.AIR) {
			net.minecraft.world.AeroVibrations.emit(worldIn, posIn, net.minecraft.world.AeroVibrations.NOTE_BLOCK_PLAY, null, null);
			net.minecraft.entity.passive.EntityAllay.hearNoteblock(worldIn, posIn); // (1.20: allays like note blocks)
			IBlockState iblockstate = worldIn.getBlockState(posIn.down());
			Material material = iblockstate.getMaterial();
			int i = 0;

			if (material == Material.ROCK) {
				i = 1;
			}

			if (material == Material.SAND) {
				i = 2;
			}

			if (material == Material.GLASS) {
				i = 3;
			}

			if (material == Material.WOOD) {
				i = 4;
			}

			Block block = iblockstate.getBlock();

			if (block == Blocks.CLAY) {
				i = 5;
			}

			if (block == Blocks.GOLD_BLOCK) {
				i = 6;
			}

			if (block == Blocks.WOOL) {
				i = 7;
			}

			if (block == Blocks.PACKED_ICE) {
				i = 8;
			}

			if (block == Blocks.BONE_BLOCK) {
				i = 9;
			}

			// Aero Client (Minecraft 1.20): 1.14's instruments
			if (block == Blocks.IRON_BLOCK) {
				i = 10;
			} else if (block == Blocks.SOUL_SAND) {
				i = 11;
			} else if (block == net.minecraft.block.AeroBlocks16.PUMPKIN) {
				i = 12;
			} else if (block == Blocks.EMERALD_BLOCK) {
				i = 13;
			} else if (block == Blocks.HAY_BLOCK) {
				i = 14;
			} else if (block == Blocks.GLOWSTONE) {
				i = 15;
			}

			worldIn.addBlockEvent(posIn, Blocks.NOTEBLOCK, i, this.note);
		}
	}
}
