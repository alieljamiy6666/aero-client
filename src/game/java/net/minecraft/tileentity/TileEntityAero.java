package net.minecraft.tileentity;

import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;

/**
 * Aero Client: base for the new block entities whose data the client needs to
 * draw them (decorated pot sherds, chiseled bookshelf books, hanging sign
 * text). The server sends their full NBT with type {@link #UPDATE_TYPE}, which
 * {@link net.minecraft.client.network.NetHandlerPlayClient} accepts for any
 * TileEntityAero. Vanilla servers never send that type.
 */
public abstract class TileEntityAero extends TileEntity {
	public static final int UPDATE_TYPE = 120;

	public NBTTagCompound getUpdateTag() {
		return this.writeToNBT(new NBTTagCompound());
	}

	public SPacketUpdateTileEntity getUpdatePacket() {
		return new SPacketUpdateTileEntity(this.pos, UPDATE_TYPE, this.getUpdateTag());
	}

	/** Saves and sends the new data to every client watching this block. */
	public void sync() {
		this.markDirty();

		if (this.world != null && !this.world.isRemote) {
			IBlockState state = this.world.getBlockState(this.pos);
			this.world.notifyBlockUpdate(this.pos, state, state, 3);
		}
	}
}
