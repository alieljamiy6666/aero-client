package net.aeroclient.world;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import net.lax1dude.eaglercraft.EaglerZLIB;
import net.lax1dude.eaglercraft.internal.AeroExtras;
import net.lax1dude.eaglercraft.internal.EnumEaglerConnectionState;
import net.minecraft.network.EnumPacketDirection;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

/**
 * Your game's connection to a friend's hosted world (Host World). The packets
 * go on the WebRTC data channel that world.js opened (through the relay), in
 * the same pieces the host's world server uses for players who aren't the
 * host (IntegratedServerPlayerNetworkManager):
 *
 * <ul>
 * <li>to the host: [0] + packet, or [1] + piece ... [0] + last piece</li>
 * <li>from the host: the same, or compressed: [2] + length (4 bytes) + zlib,
 * in pieces [1] ... [2] when it's big</li>
 * </ul>
 */
public class AeroWorldNetworkManager extends NetworkManager {

	private static final int PIECE = 0xFF00 - 1;
	private final String host;
	private final List<byte[]> pieces = new ArrayList<>();
	private byte[] inflateBuffer = new byte[0x20000];
	private boolean wasOpen = false;

	public AeroWorldNetworkManager(String host) {
		super("aeroworld:" + host);
		this.host = host;
	}

	public String host() {
		return this.host;
	}

	@Override
	public void connect() {
		// world.js has the channel already
	}

	@Override
	public EnumEaglerConnectionState getConnectStatus() {
		boolean open = AeroExtras.worldIsOpen(this.host);
		if (open) {
			this.wasOpen = true;
		}
		return open ? EnumEaglerConnectionState.CONNECTED : this.wasOpen ? EnumEaglerConnectionState.CLOSED
				: EnumEaglerConnectionState.CONNECTING;
	}

	@Override
	public void closeChannel(ITextComponent reason) {
		AeroExtras.worldClose(this.host);
		if (this.nethandler != null) {
			this.nethandler.onDisconnect(reason);
		}
		this.pieces.clear();
		this.clientDisconnected = true;
	}

	@Override
	public void processReceivedPackets() throws IOException {
		if (this.nethandler == null) {
			return;
		}
		byte[] frame;
		int n = 0;
		while (n++ < 4096 && (frame = AeroExtras.worldRecv(this.host)) != null) {
			if (frame.length == 0) {
				continue;
			}
			byte[] full = assemble(frame);
			if (full != null) {
				handle(full);
			}
		}
	}

	/** Puts the pieces back together: a whole packet, or null while more pieces are coming. */
	private byte[] assemble(byte[] frame) throws IOException {
		int type = frame[0] & 0xFF;
		if (type == 1) {
			this.pieces.add(frame);
			return null;
		}
		byte[] data;
		if (this.pieces.isEmpty()) {
			data = new byte[frame.length - 1];
			System.arraycopy(frame, 1, data, 0, data.length);
		} else {
			this.pieces.add(frame);
			int len = 0;
			for (byte[] p : this.pieces) {
				len += p.length - 1;
			}
			data = new byte[len];
			len = 0;
			for (byte[] p : this.pieces) {
				System.arraycopy(p, 1, data, len, p.length - 1);
				len += p.length - 1;
			}
			this.pieces.clear();
		}
		if (type == 0) {
			return data;
		}
		if (type == 2) { // compressed: the size, then zlib
			if (data.length < 4) {
				throw new IOException("Compressed packet too short");
			}
			int size = ((data[0] & 0xFF) << 24) | ((data[1] & 0xFF) << 16) | ((data[2] & 0xFF) << 8) | (data[3] & 0xFF);
			if (size < 0 || size > 16 * 1024 * 1024) {
				throw new IOException("Compressed packet is too big: " + size);
			}
			if (this.inflateBuffer.length < size) {
				this.inflateBuffer = new byte[size];
			}
			int got = EaglerZLIB.inflateFull(data, 4, data.length - 4, this.inflateBuffer, 0, size);
			if (got != size) {
				throw new IOException("Compressed packet was " + got + " bytes, not " + size);
			}
			byte[] out = new byte[size];
			System.arraycopy(this.inflateBuffer, 0, out, 0, size);
			return out;
		}
		logger.error("A piece of an unknown type from the host: {}", type);
		return null;
	}

	private void handle(byte[] next) {
		++this.debugPacketCounter;
		try {
			ByteBuf nettyBuffer = Unpooled.buffer(next, next.length);
			nettyBuffer.writerIndex(next.length);
			PacketBuffer input = new PacketBuffer(nettyBuffer);
			int pktId = input.readVarIntFromBuffer();
			Packet pkt;
			try {
				pkt = this.packetState.getPacket(EnumPacketDirection.CLIENTBOUND, pktId);
			} catch (IllegalAccessException | InstantiationException ex) {
				throw new IOException("Received a packet with type " + pktId + " which is invalid!");
			}
			if (pkt == null) {
				throw new IOException("Received packet type " + pktId + " which is undefined in state " + this.packetState);
			}
			pkt.readPacketData(input);
			try {
				pkt.processPacket(this.nethandler);
			} catch (Throwable t) {
				logger.error("Failed to process {}! It'll be skipped.", pkt.getClass().getSimpleName());
				logger.error(t);
			}
		} catch (Throwable t) {
			logger.error("Failed to read packet {} from the host's world: {}", this.debugPacketCounter, t.toString());
		}
	}

	@Override
	public void sendPacket(Packet pkt) {
		if (!isChannelOpen()) {
			logger.error("Packet was sent on a closed connection: {}", pkt.getClass().getSimpleName());
			return;
		}
		int id;
		try {
			id = this.packetState.getPacketId(EnumPacketDirection.SERVERBOUND, pkt);
		} catch (Throwable t) {
			logger.error("Incorrect packet for state: {}", pkt.getClass().getSimpleName());
			return;
		}
		this.temporaryBuffer.clear();
		this.temporaryBuffer.writeVarIntToBuffer(id);
		try {
			pkt.writePacketData(this.temporaryBuffer);
		} catch (IOException ex) {
			logger.error("Failed to write packet {}!", pkt.getClass().getSimpleName());
			return;
		}
		int len = this.temporaryBuffer.writerIndex();
		int off = 0;
		do { // [1] + piece for each piece but the last, then [0] + the last
			int take = Math.min(PIECE, len - off);
			byte[] frame = new byte[take + 1];
			frame[0] = off + take < len ? (byte) 1 : (byte) 0;
			this.temporaryBuffer.getBytes(off, frame, 1, take);
			AeroExtras.worldSend(this.host, frame);
			off += take;
		} while (off < len);
	}

	@Override
	public boolean checkDisconnected() {
		if (getConnectStatus() == EnumEaglerConnectionState.CLOSED) {
			try {
				processReceivedPackets(); // a kick message, if there was one
			} catch (IOException e) {
			}
			doClientDisconnect(new TextComponentTranslation("disconnect.endOfStream"));
			return true;
		}
		return false;
	}

	@Override
	public boolean isLocalChannel() {
		return false;
	}
}
