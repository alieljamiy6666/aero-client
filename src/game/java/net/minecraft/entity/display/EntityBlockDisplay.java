package net.minecraft.entity.display;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.world.World;

/** Aero Client (Minecraft 1.20 batch 16): 1.19.4's block display (block_state: {Name, Properties}, 1.20 names). */
public class EntityBlockDisplay extends EntityDisplay {
	public IBlockState blockState = Blocks.AIR.getDefaultState();
	/** The 1.20 block name it was given (beds, heads and banners keep their color or kind in it). */
	public String name120 = "";
	/**
	 * block_state as given, in 1.20's form: saved back as it is, since several 1.20 names mean another block
	 * here (1.20's "grass" is the plant, 1.12's the block).
	 */
	private NBTTagCompound source;

	public EntityBlockDisplay(World worldIn) {
		super(worldIn);
	}

	protected void readDisplay(NBTTagCompound tag) {
		if (tag.hasKey("block_state", 10)) {
			this.source = tag.getCompoundTag("block_state").copy();
			this.blockState = AeroFlattening.state(this.source);
			String n = this.source.getString("Name");
			this.name120 = n.startsWith("minecraft:") ? n.substring(10) : n;
		}
	}

	protected void writeDisplay(NBTTagCompound tag) {
		if (this.source != null) {
			tag.setTag("block_state", this.source.copy());
		} else {
			NBTTagCompound b = new NBTTagCompound();
			NBTUtil.writeBlockState(b, this.blockState);
			tag.setTag("block_state", b);
		}
	}

	protected void writeClientState(NBTTagCompound s) {
		s.setInteger("block", Block.getStateId(this.blockState));
		s.setString("name", this.name120);
	}

	protected void readClientState(NBTTagCompound s) {
		this.blockState = Block.getStateById(s.getInteger("block"));
		this.name120 = s.getString("name");
	}
}
