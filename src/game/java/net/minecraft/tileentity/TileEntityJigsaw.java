package net.minecraft.tileentity;

import net.minecraft.block.BlockJigsaw;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;

/**
 * Aero Client (Minecraft 1.20 batch 17): the jigsaw block's data (1.20's names): its name, the name of the
 * jigsaw it joins (target), the template pool it pulls a piece from, what it turns into when the piece is placed
 * (final_state) and how a piece may turn on it (joint: rollable or aligned).
 */
public class TileEntityJigsaw extends TileEntityAero {
	public String name = "minecraft:empty", target = "minecraft:empty", pool = "minecraft:empty", finalState = "minecraft:air";
	public String joint = "rollable";

	public void readFromNBT(NBTTagCompound compound) {
		super.readFromNBT(compound);
		this.name = compound.hasKey("name") ? compound.getString("name") : "minecraft:empty";
		this.target = compound.hasKey("target") ? compound.getString("target") : "minecraft:empty";
		this.pool = compound.hasKey("pool") ? compound.getString("pool") : "minecraft:empty";
		this.finalState = compound.hasKey("final_state") ? compound.getString("final_state") : "minecraft:air";
		this.joint = compound.hasKey("joint") ? compound.getString("joint") : (this.vertical() ? "rollable" : "aligned");
	}

	public NBTTagCompound writeToNBT(NBTTagCompound compound) {
		super.writeToNBT(compound);
		compound.setString("name", this.name);
		compound.setString("target", this.target);
		compound.setString("pool", this.pool);
		compound.setString("final_state", this.finalState);
		compound.setString("joint", this.joint);
		return compound;
	}

	public BlockJigsaw.Orientation orientation() {
		IBlockState s = this.world == null ? null : this.world.getBlockState(this.pos);
		return s != null && s.getBlock() instanceof BlockJigsaw ? s.getValue(BlockJigsaw.ORIENTATION) : BlockJigsaw.Orientation.NORTH_UP;
	}

	/** Whether it faces up or down (only those have a joint type). */
	public boolean vertical() {
		return this.world != null && this.orientation().front.getAxis() == net.minecraft.util.EnumFacing.Axis.Y;
	}

	/**
	 * 1.20's JigsawBlockEntity.generate: a piece from the pool whose jigsaw named like this one's target, at the
	 * block in front of this one, then up to "levels" levels of pieces joined to it. Only the pools this version
	 * has (the villages') can be used; whether it made anything.
	 */
	public boolean generate(int levels, boolean keepJigsaws) {
		if (this.world == null || this.world.isRemote) {
			return false;
		}

		return net.minecraft.world.gen.structure.MapGenAeroVillage.aeroJigsawGenerate(this.world, this.pool, this.target, levels,
				this.pos.offset(this.orientation().front), this.world.rand.nextLong());
	}
}
