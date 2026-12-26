package net.minecraft.network.play.server;

import java.io.IOException;
import java.util.Collection;
import net.minecraft.network.Packet;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.INetHandlerPlayClient;
import net.minecraft.world.storage.MapData;
import net.minecraft.world.storage.MapDecoration;

public class SPacketMaps implements Packet<INetHandlerPlayClient> {
	private int mapId;
	private byte mapScale;
	private boolean trackingPosition;
	/** Aero Client (Minecraft 1.14+): a map locked at the cartography table (sent with the tracking flag). */
	private boolean aeroLocked;
	private MapDecoration[] icons;
	private int minX;
	private int minZ;
	private int columns;
	private int rows;
	private byte[] mapDataBytes;

	public SPacketMaps() {
	}

	public SPacketMaps aeroLocked(boolean locked) {
		this.aeroLocked = locked;
		return this;
	}

	public SPacketMaps(int mapIdIn, byte mapScaleIn, boolean trackingPositionIn, Collection<MapDecoration> iconsIn,
			byte[] p_i46937_5_, int minXIn, int minZIn, int columnsIn, int rowsIn) {
		this.mapId = mapIdIn;
		this.mapScale = mapScaleIn;
		this.trackingPosition = trackingPositionIn;
		this.icons = (MapDecoration[]) iconsIn.toArray(new MapDecoration[iconsIn.size()]);
		this.minX = minXIn;
		this.minZ = minZIn;
		this.columns = columnsIn;
		this.rows = rowsIn;
		this.mapDataBytes = new byte[columnsIn * rowsIn];

		for (int i = 0; i < columnsIn; ++i) {
			for (int j = 0; j < rowsIn; ++j) {
				this.mapDataBytes[i + j * columnsIn] = p_i46937_5_[minXIn + i + (minZIn + j) * 128];
			}
		}
	}

	/**
	 * Reads the raw packet data from the data stream.
	 */
	public void readPacketData(PacketBuffer buf) throws IOException {
		this.mapId = buf.readVarIntFromBuffer();
		this.mapScale = buf.readByte();
		byte flags = buf.readByte();
		this.trackingPosition = (flags & 1) != 0;
		this.aeroLocked = (flags & 2) != 0;
		this.icons = new MapDecoration[buf.readVarIntFromBuffer()];

		for (int i = 0; i < this.icons.length; ++i) {
			short short1 = (short) buf.readByte();
			// (Aero Client: type 15 means the real type follows in a byte of its own; 1.12 never sends it)
			byte type = (byte) (short1 >> 4 & 15);
			if (type == 15) {
				type = buf.readByte();
			}
			this.icons[i] = new MapDecoration(MapDecoration.Type.func_191159_a(type),
					buf.readByte(), buf.readByte(), (byte) (short1 & 15));
		}

		this.columns = buf.readUnsignedByte();

		if (this.columns > 0) {
			this.rows = buf.readUnsignedByte();
			this.minX = buf.readUnsignedByte();
			this.minZ = buf.readUnsignedByte();
			this.mapDataBytes = buf.readByteArray();
		}
	}

	/**
	 * Writes the raw packet data to the data stream.
	 */
	public void writePacketData(PacketBuffer buf) throws IOException {
		buf.writeVarIntToBuffer(this.mapId);
		buf.writeByte(this.mapScale);
		buf.writeByte((this.trackingPosition ? 1 : 0) | (this.aeroLocked ? 2 : 0));
		buf.writeVarIntToBuffer(this.icons.length);

		for (MapDecoration mapdecoration : this.icons) {
			if (mapdecoration.getType() >= 15) {
				buf.writeByte(15 << 4 | mapdecoration.getRotation() & 15);
				buf.writeByte(mapdecoration.getType());
			} else {
				buf.writeByte((mapdecoration.getType() & 15) << 4 | mapdecoration.getRotation() & 15);
			}
			buf.writeByte(mapdecoration.getX());
			buf.writeByte(mapdecoration.getY());
		}

		buf.writeByte(this.columns);

		if (this.columns > 0) {
			buf.writeByte(this.rows);
			buf.writeByte(this.minX);
			buf.writeByte(this.minZ);
			buf.writeByteArray(this.mapDataBytes);
		}
	}

	/**
	 * Passes this Packet on to the NetHandler for processing.
	 */
	public void processPacket(INetHandlerPlayClient handler) {
		handler.handleMaps(this);
	}

	public int getMapId() {
		return this.mapId;
	}

	/**
	 * Sets new MapData from the packet to given MapData param
	 */
	public void setMapdataTo(MapData mapdataIn) {
		mapdataIn.scale = this.mapScale;
		mapdataIn.trackingPosition = this.trackingPosition;
		mapdataIn.locked = this.aeroLocked;
		mapdataIn.mapDecorations.clear();

		for (int i = 0; i < this.icons.length; ++i) {
			MapDecoration mapdecoration = this.icons[i];
			mapdataIn.mapDecorations.put("icon-" + i, mapdecoration);
		}

		for (int j = 0; j < this.columns; ++j) {
			for (int k = 0; k < this.rows; ++k) {
				mapdataIn.colors[this.minX + j + (this.minZ + k) * 128] = this.mapDataBytes[j + k * this.columns];
			}
		}
	}
}
